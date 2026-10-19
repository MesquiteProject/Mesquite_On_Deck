/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.TreesFromMatrixBootstrapping;
/* created May 02 */

import java.util.Vector;

import mesquite.lib.Debugg;
import mesquite.lib.ListableVector;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.RandomBetween;
import mesquite.lib.ResultCodes;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.duties.MatrixSourceCoord;
import mesquite.lib.duties.TreeInferer;
import mesquite.lib.duties.TreeSearcherFromMatrix;
import mesquite.lib.table.MesquiteTable;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.RadioButtons;
import mesquite.lists.lib.CharMatricesListUtilitySecondary;

/* ======================================================================== */
public class TreesFromMatrixBootstrapping extends CharMatricesListUtilitySecondary {
	/*.................................................................................................................*/
	public String getName() {
		return "Locus Bootstrapping Tree Inference";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Locus Bootstrapping Tree Inference...";
	}

	public String getExplanation() {
		return "Does bootstrapping at the locus level, i.e. assuming that each matrix is a locus, then in each replicate, loci are resampled to produce a concatenated from which a tree is inferred." ;
	}
	TreeSearcherFromMatrix inferenceTask;
	MatrixSourceCoord matrixSourceTask;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		inferenceTask = (TreeSearcherFromMatrix)hireCompatibleEmployee(TreeSearcherFromMatrix.class, "acceptImposedMatrixSource", "Tree inference method");
		matrixSourceTask = new MyListOfMatrices(this);
		if (inferenceTask == null || matrixSourceTask == null)
			return false;
		inferenceTask.setMatrixSource(matrixSourceTask);
		return true;
	}
	/*.................................................................................................................*/
	/** if returns true, then requests to remain on even after operateOnTaxas is called.  Default is false*/
	public boolean pleaseLeaveMeOn(){
		return false;
	}

	/* ................................................................................................................. *
	public boolean queryOptions() {

		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog queryDialog = new ExtensibleDialog(containerOfModule(), "Inferring trees from matrices", buttonPressed);
		queryDialog.addLargeOrSmallTextLabel("Where to save trees inferred from the matrices?");

		RadioButtons whereToSave = queryDialog.addRadioButtons (new String[] {"In single tree block", "In separate tree block for each matrix", "In external tree files"}, storageChoice);


		queryDialog.completeAndShowDialog(true);

		boolean OK = buttonPressed.getValue() == 0;
		if (OK) {
			storageChoice = whereToSave.getValue();
			storePreferences();

		}
		queryDialog.dispose();
		return (OK);
	}

	/*.................................................................................................................*
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer();
		StringUtil.appendXMLTag(buffer, 2, "storageChoice", storageChoice);  
		return buffer.toString();
	}
	/*.................................................................................................................*
	public void processSingleXMLPreference (String tag, String content) {
		if ("storageChoice".equalsIgnoreCase(tag)) {
			storageChoice = MesquiteInteger.fromString(content);
		}
	}
	 */
	MCharactersDistribution currentMatrix = null;
	public MCharactersDistribution getCurrentMatrix(Taxa taxa) {
		return currentMatrix;
	}

	boolean compatibleMatrix(CharacterData data) {
		if (data.getNumTaxaWithAnyApplicable() <  4)
			return false;
		return data.isCompatible(inferenceTask.getCharacterClass(), getProject(), null, null);
	}

	/** Called to operate on the CharacterData blocks.  Returns true if taxa altered*/
	public boolean operateOnDatas(ListableVector datas, MesquiteTable table){
		if (datas.size() == 0)
			return false;
		if (getProject() != null)
			getProject().incrementProjectWindowSuppression();
		Taxa taxa = null;
		for (int im = 0; im < datas.size(); im++){
			CharacterData data = (CharacterData)datas.elementAt(im);
			if (compatibleMatrix(data)) {
				if (taxa == null)
					taxa = data.getTaxa();
				else if (taxa != data.getTaxa()) {
					discreetAlert("Sorry, trees can't be inferred for the selected matrices in a single request because the matrices pertain to different taxa blocks.");
					return false;
				}
			}
		}
		inferenceTask.initialize(taxa);
		inferenceTask.setMultipleMatrixMode(true);
		TreeInferer inferer = inferenceTask.getTreeInferer();
		if (inferer!= null){
			inferer.setAlwaysPrepareForAnyMatrices(true);
		}

		TreeVector bootstrapTrees = new TreeVector(((CharacterData)datas.elementAt(0)).getTaxa());

		Vector v = pauseAllPausables();

		long startTime = System.currentTimeMillis();
		int replicatesDone = 0;
		int numFailed =0;
		String stringFailed = "";
		RandomBetween rnd = new RandomBetween(System.currentTimeMillis());
		int replicates = MesquiteInteger.queryInteger(containerOfModule(), "Number of bootstrap replicates", "Number of bootstrap replicates", 100, 1, 10000, true);
		if (!MesquiteInteger.isCombinable(replicates))
			return false;
			
		ProgressIndicator progIndicator = new ProgressIndicator(getProject(),"Locus bootstrapping", "", replicates, true);
		progIndicator.start();
		boolean stopped = false;
		progIndicator.toFront();
		
		MesquiteThread.setThreadMaxLogLevel(MesquiteMessage.HIGH_PRIORITY);

		//===DONG THE REPLICATES =============================================
		boolean success = true;
		for (int replicate = 0; replicate<replicates && success && !stopped; replicate++){
			CharacterData concatenation = null;
			//DOES DATA NEED TO BE RELEASED FROM FILE?
			progIndicator.setText("Resampling loci (matrices) to produce concatenated matrix for replicate " + (replicatesDone+1));
			for (int im = 0; im < datas.size() && success && !stopped; im++){
				int gumball = rnd.randomIntBetween(0, datas.size()-1);
				CharacterData data = (CharacterData)datas.elementAt(gumball);
				progIndicator.setSecondaryMessage("Adding resampled matrix # " + (im+1));
				if (concatenation == null){
					concatenation = data.cloneData();
					concatenation.setProject(getProject());
				}
				else
					success = concatenation.concatenate(data, false, true, false); 
			}
			progIndicator.setSecondaryMessage("");
			if (replicate%10 == 0)
				progIndicator.toFront();

			if (success && !stopped){
				currentMatrix = concatenation.getMCharactersDistribution();
				logln("Inferring trees from matrix concatenated from  " + datas.size() + " matrices (total number of characters: " + currentMatrix.getNumChars() + ")"); 
				progIndicator.setText("Inferring tree for replicate " + (replicatesDone+1));
				MesquiteThread.setHintToSuppressProgressIndicatorCurrentThread(true);
				TreeInferer inf2 = inferenceTask.getTreeInferer();
				int result = inferenceTask.fillTreeBlock(bootstrapTrees);
				MesquiteThread.setHintToSuppressProgressIndicatorCurrentThread(false);
				if (result == ResultCodes.USERCANCELONINITIALIZE) {
					logln("User cancelled the analyses."); 
					success = false;
				}
				else if (result<0){ //error
					logln("Error in tree inference! Tree inference will be stopped."); 
					success = false;
				}
				else {
					replicatesDone++;
					progIndicator.setText("Completed " + replicatesDone + " of " + replicates + " locus bootstrapping replicates");
					progIndicator.setCurrentValue(replicatesDone);
				}
			}
			if (progIndicator.isAborted())
				stopped=true;
			concatenation.dispose();
		}
		MesquiteThread.releaseThreadMaxLogLevel();
		//===============================================================
		
		progIndicator.goAway();
		progIndicator = null;
		if (stopped){
			logln("Matrix bootstrapping stopped after " + replicatesDone + " replicates."); 
		}
		if (success) {
			if (System.currentTimeMillis()- startTime>100000)
				MesquiteMessage.beep();
			bootstrapTrees.setName("Trees from matrix bootstrapping (" + inferenceTask.getName() + ")");
			String annot = bootstrapTrees.getAnnotation();
			bootstrapTrees.setAnnotation(annot, false);
			bootstrapTrees.addToFile(getProject().getHomeFile(), getProject(), findElementManager(Tree.class));

		}
		long totalTime = System.currentTimeMillis() - startTime;
		logln("Time used for tree inference: " + (totalTime/1000) +" seconds."); 
		unpauseAllPausables(v);
		if (getProject() != null)
			getProject().decrementProjectWindowSuppression();
		getProject().getTreeVectors().notifyListeners(this, new Notification(MesquiteListener.PARTS_ADDED));

		resetAllMenuBars();
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;  
	}
	public void endJob() {
		super.endJob();
	}

}

class MyListOfMatrices extends MatrixSourceCoord  {
	TreesFromMatrixBootstrapping owner;
	Taxa taxa = null;
	public MyListOfMatrices(TreesFromMatrixBootstrapping owner) {
		this.owner = owner;
	}
	/** Called to provoke any necessary initialization.  This helps prevent the module's intialization queries to the user from
  	happening at inopportune times (e.g., while a long chart calculation is in mid-progress)*/
	public void initialize(Taxa taxa) {
		this.taxa = taxa;
	}
	int count = 0;
	/** gets the current matrix.*/
	public MCharactersDistribution getCurrentMatrix(Taxa taxa) {
		Debugg.errln("getCurrentMatrix count " + count++);
		return owner.getCurrentMatrix(taxa);
	}

	public void initialize(Tree tree){
		if (tree==null) return;
		else initialize(tree.getTaxa());
	}

	public boolean usesTree() {
		return false;
	}
	public MCharactersDistribution getCurrentMatrix(Tree tree){
		if (tree==null) return null;
		else return getCurrentMatrix(tree.getTaxa());
	}
	/*.................................................................................................................*/
	public  String getCurrentMatrixName(Taxa taxa) {
		return "";
	}

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}

	public String getName() {
		return null;
	}

}

