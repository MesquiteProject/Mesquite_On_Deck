/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.FlagTerminalsByExternalTreeShrink;
/*~~  */

import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

import mesquite.externalCommunication.lib.PythonUtil;
import mesquite.genomic.lib.TreeShrinkUtil;
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.OutputFileProcessor;
import mesquite.lib.Parser;
import mesquite.lib.ProcessWatcher;
import mesquite.lib.ShellScriptRunner;
import mesquite.lib.ShellScriptUtil;
import mesquite.lib.StatsUtil;
import mesquite.lib.StringUtil;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.lists.lib.TreeListUtility;

/* ======================================================================== */
public class FlagTerminalsByExternalTreeShrink extends TreeListUtility implements OutputFileProcessor,  ProcessWatcher, ActionListener{ 
	String treeShrinkPath = "";
	double alpha = 0.05;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		loadPreferences();
		return true;
	}
	/** if returns true, then requests to remain on even after operateData is called.  Default is false*/
	public boolean pleaseLeaveMeOn(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean isPrerelease(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return true;  
	}

	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "treeShrinkPath", StringUtil.tokenize(treeShrinkPath));  
		StringUtil.appendXMLTag(buffer, 2, "alpha", alpha);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("treeShrinkPath".equalsIgnoreCase(tag)){
			treeShrinkPath = parser.getFirstToken(content);
		}
		if ("alpha".equalsIgnoreCase(tag)){
			alpha = MesquiteDouble.fromString(content);
		}
}
	
	SingleLineTextField treeShrinkPathField;

	/*.................................................................................................................*/
	boolean queryOptions(){
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Tree Shrink Options",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		treeShrinkPathField = dialog.addTextField ("Path to run_treeshrink.py:", treeShrinkPath, 60, true);
		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		programBrowseButton.setActionCommand("programBrowse");
		
		DoubleField alphaField = dialog.addDoubleField("alpha: ", alpha, 8, 0.0, 1.0);

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			treeShrinkPath = treeShrinkPathField.getText();
			double alphaTemp = alphaField.getValue();
			if (MesquiteDouble.isCombinable(alphaTemp))
				alpha=alphaTemp;

			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("programBrowse")) {
			String pathTemp = MesquiteFile.openFileDialog("Choose path to run_treeshrink.py: ", null, null);
			if (!StringUtil.blank(pathTemp)) {
				treeShrinkPath = pathTemp;
				if (treeShrinkPathField != null)
					treeShrinkPathField.setText(treeShrinkPath);
			}
		} 
	}

	NameReference spotTypeNR = NameReference.getNameReference("spotMultiType");
	NameReference spotSizeNR = NameReference.getNameReference("spotMultiSize");
	NameReference spotColorNR = NameReference.getNameReference("spotMultiColor");

	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnTrees(TreeVector trees){
		if (trees == null)
			return false;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		if (!queryOptions())
			return false;
		
		int kValue = 0;
		String kScaling=null;

		Bits[] flaggedTerminals = TreeShrinkUtil.getSequencesToRemoveFromTreeShrinkRun(this,  trees,  treeShrinkPath,  alpha,  kValue,  kScaling);

		int numNodeSpaces = MesquiteTree.standardNumNodeSpaces(taxa);
		int numTrees = trees.size();
		int outlierMarked = 0;


		for (int cTree=0; cTree<numTrees; cTree++){
			for (int iT = 0; iT<numTaxa; iT++){
				if (flaggedTerminals[cTree].isBitOn(iT)){
					MesquiteTree tree = (MesquiteTree)trees.getTree(cTree);
					int branchFound = tree.nodeOfTaxonNumber(iT);
					tree.setAssociatedLong(spotTypeNR, branchFound, 0);
					tree.setAssociatedLong(spotSizeNR, branchFound, 24);
					tree.setAssociatedString(spotColorNR, branchFound, "#ff00ff");
					tree.notifyListeners(this, new Notification(MesquiteListener.ANNOTATION_CHANGED));
					outlierMarked++;
				}

			}
		}
		if (outlierMarked>0) {
			logln(""  + outlierMarked + " outliers found");
			trees.notifyListeners(this, new Notification(MesquiteListener.ELEMENT_CHANGED));
		}
		else

			logln("No outliers found");


		return true;

	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Mark Tips by TreeShrink";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Marks terminal taxa in trees if they would be removed according to the results in an output file from an external TreeShrink analysis.";
	}

	public boolean loadModule() {
		return false;
	}
	public String[] modifyOutputPaths(String[] outputFilePaths) {
		return null;
	}
	public boolean continueProcess(Process proc) {
		return true;
	}
	public boolean userAborted() {
		return false;
	}
	public boolean fatalErrorDetected() {
		return false;
	}
	public boolean warnIfError() {
		return false;
	}
	public void processOutputFile(String[] outputFilePaths, int fileNum) {

	}
	public void processCompletedOutputFiles(String[] outputFilePaths) {

	}
}





