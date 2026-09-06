/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.gtreeAssess.FlagTreeByPhyloPyPruner;
/*~~  */




import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Choice;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.JLabel;

import mesquite.gtreeAssess.lib.PhyloPyPrunerUtil;
import mesquite.gtreeAssess.lib.TreeFlagger;
import mesquite.gtreeAssess.lib.TreeFlags;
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
public class FlagTreeByPhyloPyPruner extends TreeFlagger implements ActionListener, ProcessWatcher {
	MesquiteBoolean useSelectedTaxaAsOutgroups = new MesquiteBoolean(false);
	String otherOptions = "";
	int threads = 0;
	
	// threads
	// other options
	
	//			arguments += "  --min-taxa 10 --min-otu-occupancy 0.1 --min-gene-occupancy 0.1 --trim-freq-paralogs 4 --trim-divergent 1.25 --jackknife 1> standardOut.txt 2> standardErr.txt";

	
	static final int pruneLS=0;  //Largest Subtree
	static final int pruneMI=1;  //Maximum Inclusion
	static final int pruneRT=2;
	static final int pruneMO=3;
	static final int prune1to1 = 4;
	
	int pruneMethod = pruneLS;
	
	

	String phyloPyPrunerPath = "";
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (!MesquiteThread.isScripting())
			if (!queryOptions())
				return false;
		
		addMenuItem("PhyloPyPruner Options...", new MesquiteCommand("queryOptions", this));
	//	treeSourceTask = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
	return true;
	}
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "PhyPyPrun";
	}
	public String explainFlag(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "PhyloPyPruner";
	}

	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "phyloPyPrunerPath", StringUtil.tokenize(phyloPyPrunerPath));  
		StringUtil.appendXMLTag(buffer, 2, "useSelectedTaxaAsOutgroups", useSelectedTaxaAsOutgroups);  
		StringUtil.appendXMLTag(buffer, 2, "threads", threads);  
		StringUtil.appendXMLTag(buffer, 2, "otherOptions", otherOptions);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("phyloPyPrunerPath".equalsIgnoreCase(tag)){
			phyloPyPrunerPath = StringUtil.cleanXMLEscapeCharacters(content);
		}
		if ("otherOptions".equalsIgnoreCase(tag)){
			otherOptions = StringUtil.cleanXMLEscapeCharacters(content);
		}
		if ("useSelectedTaxaAsOutgroups".equalsIgnoreCase(tag)){
			useSelectedTaxaAsOutgroups.setFromTrueFalseString(content);
		}
		if ("threads".equalsIgnoreCase(tag)){
			threads = MesquiteInteger.fromString(content);
		}
	}
	/*.................................................................................................................*/
	SingleLineTextField phyloPyPrunerPathField;

	/*.................................................................................................................*/
	boolean queryOptions(){
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "PhyloPyPruner Options",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
/*		dialog.appendToHelpString("From the TreeShrink help system, here are notes about the options.<br> ");
		dialog.appendToHelpString("alpha: The quantile(s) to set threshold. Default is 0.05<br>\n"
				+ "k: The maximum number of leaves that can be removed. Default (which you can choose by entering 0): auto-select based on the data; see also kScaling. <br>\n"
				+ "kScaling: If k is not given, we use k=min(n/a,b*sqrt(n)) by default; using this option, you can set the a,b constants; Default: '5,2'  <br>");
*/
		dialog.addLabel("PhyloPyPruner Options");
		phyloPyPrunerPathField = dialog.addTextField ("Path to PhyloPyPruner:", phyloPyPrunerPath, 40, true);
		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		programBrowseButton.setActionCommand("programBrowse");
		Choice pruneChoice = dialog.addPopUpMenu ("Pruning Methods", new String[]  {"Largest Subtree", "Maximum Inclusion", "Rooted Tree", "Monophyletic Outgroups", "1to1 Orthologs"},  pruneMethod);
		SingleLineTextField otherOptionsField = dialog.addTextField("Other options:", otherOptions, 80);
		Checkbox useSelectedTaxaAsOutgroupsField = dialog.addCheckBox("use selected taxa as outgroups",useSelectedTaxaAsOutgroups.getValue() );
		
/*		DoubleField alphaField = dialog.addDoubleField("alpha: ", alpha, 8, 0.0, 1.0);
		IntegerField kValueField = dialog.addIntegerField("k: ", kValue, 8, 0,  MesquiteInteger.infinite);
		*/

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			phyloPyPrunerPath = phyloPyPrunerPathField.getText();
		
			pruneMethod = pruneChoice.getSelectedIndex();
		
			otherOptions = otherOptionsField.getText();

			useSelectedTaxaAsOutgroups.setValue(useSelectedTaxaAsOutgroupsField.getState());
/*			double alphaTemp = alphaField.getValue();
			if (MesquiteDouble.isCombinable(alphaTemp))
				alpha=alphaTemp;
			int kValueTemp = kValueField.getValue();
			if (MesquiteInteger.isCombinable(kValueTemp))
				kValue=kValueTemp;
			kScaling = kScalingField.getText();
			kScaling = StringUtil.removeCharacters(kScaling, "\"'");
			*/
			recalculationNeeded = true;   // this provokes a recalculation
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("programBrowse")) {
			String pathTemp = MesquiteFile.openFileDialog("Choose path to phyloPyPruner: ", null, null);
			if (!StringUtil.blank(pathTemp)) {
				phyloPyPrunerPath = pathTemp;
				if (phyloPyPrunerPathField != null)
					phyloPyPrunerPathField.setText(phyloPyPrunerPath);
			}
		} 
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("useSelectedTaxaAsOutgroups " + useSelectedTaxaAsOutgroups.getValue());
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets useSelectedTaxaAsOutgroups.", "[boolean]", commandName, "useSelectedTaxaAsOutgroups")) {
			boolean previousValue = useSelectedTaxaAsOutgroups.getValue();
			useSelectedTaxaAsOutgroups.setFromTrueFalseString(arguments);
			double temp = MesquiteDouble.fromString(arguments);
			if (useSelectedTaxaAsOutgroups.getValue() != previousValue){
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
/*		else if (checker.compare(this.getClass(), "Sets kScaling.", "[string, e.g. 5,2]", commandName, "kScaling")) {
			String temp = arguments;
			if (temp!=null && temp.equalsIgnoreCase(kScaling)){
				kScaling = temp; 
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets k.", "[integer]", commandName, "kValue")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != kValue){
				kValue = temp; 
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
*/		else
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
		public void deassignCalculations(){
		}
		/*.................................................................................................................*/
		private String pruneOptionFromInt(int pruneMethod) {
			switch (pruneMethod) {
			case pruneLS: 
				return "LS";
			case pruneMI:
				return "MI";
			case pruneRT:
				return "RT";
			case pruneMO:
				return "MO";
			case prune1to1:
				return "1to1";
			}
			return "";
		}
		/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted) {
		
		if (tree == null) {
			//Debugg.errln("FLAG TREE NO TREE");
			return flags;
		}
		else if ( context == null) {
			//Debugg.errln("FLAG TREE NO VECTOR ");
			return flags;
		}
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		
		/* 
		 * -- if this is a new treevector, add listener 
		 * -- cache results and recalculate only if context changes or tree changes
		 * */
		boolean recalc = recalculationNeeded || flaggedTerminals == null;
		recalc = recalc || treesUsed == null || context != treesUsed || treesVersion != context.getVersionNumber();
		
		if (recalc) {
//			arguments += "  --min-taxa 10 --min-otu-occupancy 0.1 --min-gene-occupancy 0.1 --trim-freq-paralogs 4 --trim-divergent 1.25 --jackknife";
			String arguments=" ";
			String prune = pruneOptionFromInt(pruneMethod);
			if (StringUtil.notEmpty(prune))
				arguments += "--prune "+prune;
			arguments += " --trim-freq-paralogs 4 --trim-divergent 1.25 --jackknife";
			if (StringUtil.notEmpty(otherOptions))
				arguments += " "+otherOptions;
			arguments+=" --no-plot ";
			arguments += " 1> standardOut.txt 2> standardErr.txt";
			Debugg.println("*********** \n"+arguments + "\n***********");
			flaggedTerminals = PhyloPyPrunerUtil.getSequencesToRemoveFromRun(this,  context,  phyloPyPrunerPath,  useSelectedTaxaAsOutgroups.getValue(), arguments, userAborted);
			if (userAborted.getValue())
				return null;
		}
		treesUsed = context;
		treesVersion = context.getVersionNumber();
		if (flaggedTerminals == null){
			Debugg.errln("PhyloPyPruner found nothing ");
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
		return "PhyloPyPruner";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		return "PhyloPyPruner";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags taxa according to PhyloPyPruner." ;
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
		Debugg.println("||||||||||||||||||||||  User Aborted ||||||||||||||||||||");
		return false;
	}
	@Override
	public boolean fatalErrorDetected() {
		return false;
	}
	@Override
	public boolean warnIfError() {
		return false;
	}


}



