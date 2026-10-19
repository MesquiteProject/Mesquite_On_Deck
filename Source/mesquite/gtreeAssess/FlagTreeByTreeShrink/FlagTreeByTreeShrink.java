/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.gtreeAssess.FlagTreeByTreeShrink;
/*~~  */




import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.zip.CRC32;

import mesquite.gtreeAssess.lib.TreeFlagger;
import mesquite.gtreeAssess.lib.TreeFlaggerBranches;
import mesquite.gtreeAssess.lib.TreeFlaggerTips;
import mesquite.gtreeAssess.lib.TreeFlaggerWhole;
import mesquite.gtreeAssess.lib.TreeFlags;
import mesquite.gtreeAssess.lib.TreeShrinkUtil;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerField;
import mesquite.lib.Listable;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.ProcessWatcher;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.duties.TreeSourceDefinite;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ListDialog;
import mesquite.lib.ui.SingleLineTextField;

/* ======================================================================== */
public class FlagTreeByTreeShrink extends TreeFlagger implements ProcessWatcher, TreeFlaggerTips {
	double alpha = 0.05;
	int kValue = 0;
	String kScaling=null;

//	String treeShrinkPath = "";
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (!MesquiteThread.isScripting())
			if (!queryOptions())
				return false;

		addMenuItem("TreeShrink Options...", new MesquiteCommand("queryOptions", this));
		//	treeSourceTask = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
		return true;
	}
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "TreeShrink";
	}
	public String explainFlag(){
		String params = " -q \"" + MesquiteDouble.toString4(alpha) + "\"";
		if (kValue>0)
			params += " -k \"" + kValue + "\"";;
		if (StringUtil.notEmpty(kScaling))
			params +=  " -s  \"" + kScaling+"\"";
		
		return "TreeShrink (" + params + ")";
	}

	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
//		StringUtil.appendXMLTag(buffer, 2, "treeShrinkPath", StringUtil.tokenize(treeShrinkPath));  
		StringUtil.appendXMLTag(buffer, 2, "alpha", alpha);  
		StringUtil.appendXMLTag(buffer, 2, "kValue", kValue);  
		StringUtil.appendXMLTag(buffer, 2, "kScaling", kScaling);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
//		if ("treeShrinkPath".equalsIgnoreCase(tag)){
//			treeShrinkPath = parser.getFirstToken(content);
//		}
		if ("alpha".equalsIgnoreCase(tag)){
			alpha = MesquiteDouble.fromString(content);
		}
		if ("kValue".equalsIgnoreCase(tag)){
			kValue = MesquiteInteger.fromString(content);
		}
		if ("kScaling".equalsIgnoreCase(tag)){
			kScaling = parser.getFirstToken(content);
		}
	}
	/*.................................................................................................................*/
	SingleLineTextField treeShrinkPathField;

	/*.................................................................................................................*/
	boolean queryOptions(){
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Tree Shrink Options",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		dialog.appendToHelpString("From the TreeShrink help system, here are notes about the options.<br> ");
		dialog.appendToHelpString("alpha: The quantile(s) to set threshold. Default is 0.05<br>\n"
				+ "k: The maximum number of leaves that can be removed. Default (which you can choose by entering 0): auto-select based on the data; see also kScaling. <br>\n"
				+ "kScaling: If k is not given, we use k=min(n/a,b*sqrt(n)) by default; using this option, you can set the a,b constants; Default: '5,2'  <br>");

		dialog.addLabel("Tree Shrink Options");
//		treeShrinkPathField = dialog.addTextField ("Path to run_treeshrink.py:", treeShrinkPath, 40, true);
//		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
//		programBrowseButton.setActionCommand("programBrowse");

		DoubleField alphaField = dialog.addDoubleField("alpha: ", alpha, 8, 0.0, 1.0);
		IntegerField kValueField = dialog.addIntegerField("k: ", kValue, 8, 0,  MesquiteInteger.infinite);
		SingleLineTextField kScalingField = dialog.addTextField("kScaling (\"a, b\"): ", kScaling, 12);
		dialog.addLabelSmallText("Mesquite requires TreeShrink version 1.4.0 or higher.");

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
//			treeShrinkPath = treeShrinkPathField.getText();
			double alphaTemp = alphaField.getValue();
			if (MesquiteDouble.isCombinable(alphaTemp))
				alpha=alphaTemp;
			int kValueTemp = kValueField.getValue();
			if (MesquiteInteger.isCombinable(kValueTemp))
				kValue=kValueTemp;
			kScaling = kScalingField.getText();
			kScaling = StringUtil.removeCharacters(kScaling, "\"'");
			recalculationNeeded = true;   // this provokes a recalculation
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*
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

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("alpha " + alpha);
		temp.addLine("kScaling " + kScaling);
		temp.addLine("kValue " + kValue);
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				deassignCalculations();
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets alpha.", "[decimal number]", commandName, "alpha")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp != alpha){
				alpha = temp; 
				deassignCalculations();
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets kScaling.", "[string, e.g. 5,2]", commandName, "kScaling")) {
			String temp = arguments;
			if (temp!=null && temp.equalsIgnoreCase(kScaling)){
				kScaling = temp; 
				deassignCalculations();
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets k.", "[integer]", commandName, "kValue")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != kValue){
				kValue = temp; 
				deassignCalculations();
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/*.................................................................................................................*/
	/** passes which object changed, along with optional integer (e.g. for character) (from MesquiteListener interface)*
	public void changed(Object caller, Object obj, Notification notification){
		parametersChanged();
	}
	 */

	Bits[] flaggedTerminals;
	TreeVector treesUsed;
	long treesVersion;
	int whichTree(Tree target, TreeVector trees){
		for (int i = 0; i< trees.size(); i++){
			MesquiteTree treeI = (MesquiteTree)trees.elementAt(i);
			if (treeI.equalsTopology((MesquiteTree)target, true))
				return i;
		}
		return -1;
	}
	boolean recalculationNeeded = true;
	boolean checkChecksum = true;
	long previousChecksum = 0;
	
	boolean programViabilityChecked = false;
	
	
	
	public void deassignCalculations(){
		recalculationNeeded = true;
	}
	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted) {

		
		if (tree == null)
			return flags;
		else if (!tree.hasBranchLengths()) {
			logln("TreeShrink cannot do calculations on tree as the tree has not branch lengths.");
			return flags;
		}
		else if ( context == null) {
			return flags;
		}
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		if (!programViabilityChecked)
			if (!TreeShrinkUtil.checkViabilityOfTreeShrink(this, null)) {
				MesquiteMessage.discreetNotifyUser("TreeShrink can not be run.");
				return flags;
			} 
		programViabilityChecked = true;
		boolean recalc = flaggedTerminals == null || recalculationNeeded || treesUsed == null || context != treesUsed || treesVersion != context.getVersionNumber();
		long currentChecksum = 0;
		if (!recalc && checkChecksum){
			CRC32 crc32 = new CRC32();
			crc32.reset();
			context.getVersionsChecksum(crc32);
			currentChecksum = crc32.getValue();
			if (currentChecksum != previousChecksum)
				recalc = true;
			previousChecksum = currentChecksum;
		}


		if (recalc) {
			if (currentChecksum == 0 && checkChecksum){ //hadn't been calculated
				CRC32 crc32 = new CRC32();
				crc32.reset();
				context.getVersionsChecksum(crc32);
				previousChecksum = crc32.getValue();
			}
			flaggedTerminals = TreeShrinkUtil.getSequencesToRemoveFromTreeShrinkRun(this,  context,  null,  alpha, kValue, kScaling, userAborted);
			if (userAborted.getValue())
				return null;
		}
		treesUsed = context;
		treesVersion = context.getVersionNumber();
		if (flaggedTerminals == null){
			Debugg.errln("TREESHRINK found nothing ");
		}
		else {
			int wT = context.whichTreeByForm(tree);
			if (wT >=0){

				for (int iT = 0; iT<tree.getNumTaxa(); iT++){
					if (flaggedTerminals[wT].isBitOn(iT)) {
						flags.setTaxonFlag(iT, true);
					}
				}
			}
			else Debugg.errln("TREE NOT FOUND ");
			recalculationNeeded = false;
		}

		return flags;

	}

	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease() {
		return true;  
	}

	/*.................................................................................................................*/
	public boolean showCitation(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "TreeShrink";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		return "TreeShrink";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags taxa according to TreeStrink — if they are participating in an especially long branch in the tree, compared to other trees." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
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


}



