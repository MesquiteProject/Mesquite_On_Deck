/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.FlagTreeByTreeShrink;
/*~~  */




import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Choice;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.secateur.lib.TreeFlagger;
import mesquite.secateur.lib.TreeFlaggerTips;
import mesquite.secateur.lib.TreeFlags;

/* ======================================================================== */
public class FlagTreeByTreeShrink extends TreeFlagger implements ActionListener, ProcessWatcher, TreeFlaggerTips {
	static double alphaDEFAULT = 0.05;
	static int kValueDEFAULT = 0;
	static int kScalingADEFAULT =5;
	static int kScalingBDEFAULT = 2;
	static boolean useKJustLessThanHalfDEFAULT = false;
	static int modeAUTO=0;
	static int modePERSPECIES=1;
	static int modeALLGENES=2;
	static int modePERGENE=3;
	static int modeDEFAULT = modeAUTO;
	static int bOptionDEFAULT = 5;
	static boolean centroidRerootDEFAULT = false;
	static boolean useSelectedTaxaAsExceptionsDEFAULT = false;
	static String additionalOptionsDEFAULT = "";



	double alpha = alphaDEFAULT;
	int kValue = kValueDEFAULT;
	boolean useKJustLessThanHalf = useKJustLessThanHalfDEFAULT;
	int kScalingA =kScalingADEFAULT;
	int kScalingB = kScalingBDEFAULT;
	int mode = modeDEFAULT;
	int bOption = bOptionDEFAULT;
	boolean centroidReroot = centroidRerootDEFAULT;
	boolean useSelectedTaxaAsExceptions = useSelectedTaxaAsExceptionsDEFAULT;
	String additionalOptions = additionalOptionsDEFAULT;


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
		if (useKJustLessThanHalf)
			params += " -k \"<set dynamically to just less than half number of taxa>\"";
		else if (kValue>0)
			params += " -k \"" + kValue + "\"";
		if (bOption>0)
			params += " -b " + bOption;
		params +=  " -s  \"" + kScalingA +","+kScalingB+"\"";
		if (centroidReroot)
			params +=  " -c";

		if (StringUtil.notEmpty(additionalOptions))
			params+=" " + additionalOptions;
		return "TreeShrink (" + params + ")";
	}

	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		//		StringUtil.appendXMLTag(buffer, 2, "treeShrinkPath", StringUtil.tokenize(treeShrinkPath));  
		StringUtil.appendXMLTag(buffer, 2, "alpha", alpha);  
		StringUtil.appendXMLTag(buffer, 2, "kValue", kValue);  
		StringUtil.appendXMLTag(buffer, 2, "kScalingA", kScalingA);  
		StringUtil.appendXMLTag(buffer, 2, "kScalingB", kScalingB);  
		StringUtil.appendXMLTag(buffer, 2, "mode", mode);  
		StringUtil.appendXMLTag(buffer, 2, "bOption", bOption);  
		StringUtil.appendXMLTag(buffer, 2, "useKJustLessThanHalf", useKJustLessThanHalf);  
		StringUtil.appendXMLTag(buffer, 2, "centroidReroot", centroidReroot);  
		StringUtil.appendXMLTag(buffer, 2, "useSelectedTaxaAsExceptions", useSelectedTaxaAsExceptions);  
		StringUtil.appendXMLTag(buffer, 2, "additionalOptions", additionalOptions);  
		return buffer.toString();
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("mode " + mode);
		temp.addLine("alpha " + alpha);
		temp.addLine("kScalingA " + kScalingA);
		temp.addLine("kScalingB " + kScalingB);
		temp.addLine("kValue " + kValue);
		temp.addLine("bOption " + bOption);
		temp.addLine("centroidReroot " + centroidReroot);
		temp.addLine("useKJustLessThanHalf " + useKJustLessThanHalf);
		temp.addLine("useSelectedTaxaAsExceptions " + useSelectedTaxaAsExceptions);
		temp.addLine("additionalOptions " + additionalOptions);
		return temp;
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
		if ("kScalingA".equalsIgnoreCase(tag)){
			kScalingA = MesquiteInteger.fromString(content);
		}
		if ("kScalingB".equalsIgnoreCase(tag)){
			kScalingB = MesquiteInteger.fromString(content);
		}
		if ("centroidReroot".equalsIgnoreCase(tag)){
			centroidReroot = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("useKJustLessThanHalf".equalsIgnoreCase(tag)){
			useKJustLessThanHalf = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("useSelectedTaxaAsExceptions".equalsIgnoreCase(tag)){
			useSelectedTaxaAsExceptions = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("mode".equalsIgnoreCase(tag)){
			mode = MesquiteInteger.fromString(content);
		}
		if ("bOption".equalsIgnoreCase(tag)){
			bOption = MesquiteInteger.fromString(content);
		}
		if ("additionalOptions".equalsIgnoreCase(tag)){
			additionalOptions = StringUtil.cleanXMLEscapeCharacters(content);
		}
	}
	/*.................................................................................................................*/
	String getModeOption () {
		switch (mode) {
		case 0: 
			return "";
		case 1: 
			return " -m per-species";
		case 2: 
			return " -m all-genes";
		case 3: 
			return " -m per-gene";
		default: 
			return "";
		}
	}


	Choice modeChoice = null;
	DoubleField alphaField = null;
	IntegerField kValueField = null;
	Checkbox kHalfCB = null;
	IntegerField kValueAField = null;
	IntegerField kValueBField = null;
	IntegerField bOptionField = null;
	Checkbox centroidRerootBox = null;
	Checkbox useSelectedTaxaAsExceptionsBox = null;
	SingleLineTextField additionalOptionsField = null;

	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("setToDefaults")) {
			modeChoice.select(modeDEFAULT);
			alphaField.setValue(alphaDEFAULT);
			kValueField.setValue(kValueDEFAULT);
			kValueAField.setValue(kScalingADEFAULT);
			kValueBField.setValue(kScalingBDEFAULT);
			bOptionField.setValue(bOptionDEFAULT);
			centroidRerootBox.setState(centroidRerootDEFAULT);
			kHalfCB.setState(useKJustLessThanHalfDEFAULT);
			useSelectedTaxaAsExceptionsBox.setState(useSelectedTaxaAsExceptionsDEFAULT);
			additionalOptionsField.setText("");
		} else	if (e.getActionCommand().equalsIgnoreCase("setToAlternativeDefaults")) {
			modeChoice.select(modeALLGENES);
			//	kValueField.setValue(20);   //WAYNECHECK:  instead of 20 here set this to just less than half the number of taxa.  e.g., if 19 taxa, set it to 9, if 20 set to 9.  
			// Would have to have a global variable in here that contains that number, but queryOptions is called in startJob, and there we don't know what the TreeVector is yet.  
			bOptionField.setValue(30);
			kHalfCB.setState(true);
		} 
	}

	/*.................................................................................................................*/
	boolean queryOptions(){
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Tree Shrink Options",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		dialog.appendToHelpString("From the TreeShrink help system, here are notes about the options.<br> ");
		dialog.appendToHelpString("<b>mode</b>: If set to auto, TreeShrink will select the appropriate mode.<br>"
				+"<b>alpha</b> (-q option): The quantile to set threshold. Default is 0.05. Mesquite only accepts a single value.<br>\n"
				+ "<b>k</b>: The maximum number of leaves that can be removed from a tree. Default (which you can choose by entering 0): auto-select based on the data; see also kScaling. <br>\n"
				+ "<b>kScaling</b> (-s option): If k is not given (or set to 0), we calculate k using the formula k=min(n/a,b*sqrt(n)) by default; using this option, you can set the a,b constants; Default: '5,2'.  n is the total number of species in the data set.  <br>"
				+"<b>-b option</b>: Do not remove species on the per-species test if their impact on diameter is less than x% where x is the given value. Default: 5.<br>\n"
				+"<b>-c option</b>: Do centroid reroot in preprocessing. Highly recommended for large trees. Default: NO<br>\n"
				+"<b>exceptions option</b>: If you choose to prevent flagging of any selected taxon, then any selected taxon will not be flagged for any gene tree.<br>\n");

		dialog.addLabel("Tree Shrink Options");
		//		treeShrinkPathField = dialog.addTextField ("Path to run_treeshrink.py:", treeShrinkPath, 40, true);
		//		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		//		programBrowseButton.setActionCommand("programBrowse");

		modeChoice = dialog.addPopUpMenu("mode",   new String[] {"auto", "per-species", "all-genes", "per-gene"}, mode);
		alphaField = dialog.addDoubleField("alpha (-q option): ", alpha, 8, 0.0, 1.0);

		dialog.addHorizontalLine(1);
		kValueField = dialog.addIntegerField("k: ", kValue, 4, 0,  MesquiteInteger.infinite);
		kHalfCB = dialog.addCheckBox("Use k = just below half number of taxa", useKJustLessThanHalf);
		//SingleLineTextField kScalingField = dialog.addTextField("kScaling (-s option) (enter as \"a, b\"): ", kScaling, 12);
		dialog.addLabelSmallText("Set k to 0 to use kScaling calculation instead.");
		dialog.addLabel("kScaling (-s option).");
		dialog.suppressNewPanel();
		kValueAField = dialog.addIntegerField("a: ", kScalingA, 4, 1,  MesquiteInteger.infinite);
		dialog.suppressNewPanel();
		kValueBField = dialog.addIntegerField("b: ", kScalingB, 4, 1,  MesquiteInteger.infinite);
		dialog.addLabelSmallText("if k is set to 0, then k=min(n/a,b*sqrt(n)).");
		dialog.addHorizontalLine(1);

		bOptionField = dialog.addIntegerField("-b option (--minImpact): ", bOption, 8, 0,  MesquiteInteger.infinite);
		centroidRerootBox = dialog.addCheckBox("centroid reroot", centroidReroot);
		useSelectedTaxaAsExceptionsBox = dialog.addCheckBox("do not flag any selected taxon (exceptions option)",useSelectedTaxaAsExceptions );
		additionalOptionsField = dialog.addTextField("Additional options: ", additionalOptions, 20);
		dialog.addNewDialogPanel();
		
		Button useAlternativeDefaultsButton = null;
		useAlternativeDefaultsButton = dialog.addAListenedButton("Set to Alternative Defaults", null, this);
		useAlternativeDefaultsButton.setActionCommand("setToAlternativeDefaults");

		Button useDefaultsButton = null;
		useDefaultsButton = dialog.addAListenedButton("Set to TreeShrink Defaults", null, this);
		useDefaultsButton.setActionCommand("setToDefaults");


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
			int kScalingATemp = kValueAField.getValue();
			if (MesquiteInteger.isCombinable(kScalingATemp))
				kScalingA=kScalingATemp;
			int kScalingBTemp = kValueBField.getValue();
			if (MesquiteInteger.isCombinable(kScalingBTemp))
				kScalingB=kScalingBTemp;
			int bTemp = bOptionField.getValue();
			if (MesquiteInteger.isCombinable(bTemp))
				bOption=bTemp;
			mode = modeChoice.getSelectedIndex();
			centroidReroot = centroidRerootBox.getState();
			useKJustLessThanHalf = kHalfCB.getState();
			useSelectedTaxaAsExceptions = useSelectedTaxaAsExceptionsBox.getState();
			recalculationNeeded = true;   // this provokes a recalculation
			additionalOptions = additionalOptionsField.getText();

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
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets useSelectedTaxaAsExceptions boolean.", "[true false]", commandName, "useSelectedTaxaAsExceptions")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(arguments);
			useSelectedTaxaAsExceptions = temp;
			recalculationNeeded = true;
			if (!MesquiteThread.isScripting())
				parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Sets centroid reroot boolean.", "[true false]", commandName, "centroidReroot")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(arguments);
			centroidReroot = temp;
			recalculationNeeded = true;
			if (!MesquiteThread.isScripting())
				parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Sets useKJustLessThanHalf boolean.", "[true false]", commandName, "useKJustLessThanHalf")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(arguments);
			useKJustLessThanHalf = temp;
			recalculationNeeded = true;
			if (!MesquiteThread.isScripting())
				parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Sets alpha.", "[decimal number]", commandName, "alpha")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp != alpha){
				alpha = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the a value within the kScaling formula.", "[integer]", commandName, "kScalingA")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp> 0 && temp != kScalingA){
				kScalingA = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the a value within the kScaling formula.", "[integer]", commandName, "kScalingB")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != kScalingB){
				kScalingB = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets k.", "[integer]", commandName, "kValue")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != kValue){
				kValue = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets b.", "[integer]", commandName, "bOption")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != bOption){
				bOption = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets mode.", "[integer]", commandName, "mode")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != mode){
				kValue = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets additional options", "[string]", commandName, "additionalOptions")) {
			String temp = arguments;
			if (temp!=null && temp.equalsIgnoreCase(additionalOptions)){
				additionalOptions = temp; 
				recalculationNeeded = true;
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



	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted) {

		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		flags.clear();
		if (tree == null)
			return flags;
		else if (!tree.hasBranchLengths()) {
			logln("TreeShrink cannot do calculations as the tree has no branch lengths.");
			return flags;
		}
		else if ( context == null) {
			return flags;
		}

		if (!programViabilityChecked)
			if (!checkViabilityOfTreeShrink(null)) {
				MesquiteMessage.discreetNotifyUser("TreeShrink can not be run.");
				return flags;
			} 
		programViabilityChecked = true;
		boolean recalc = flaggedTerminals == null || recalculationNeeded || treesUsed == null || context != treesUsed;
		long currentChecksum = 0;
		if (!recalc && checkChecksum){
			currentChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0); //false for error checking; true for speed once confident
			if (currentChecksum != previousChecksum)
				recalc = true;
			previousChecksum = currentChecksum;
		}

		if (recalc) {
			if (currentChecksum == 0 && checkChecksum ) //hadn't been calculated
				previousChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0);//false for error checking; true for speed once confident

			flaggedTerminals = getSequencesToRemoveFromTreeShrinkRun(context,  null, userAborted);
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
	/* ###########################################################################################*/
	/* ###########################################################################################*/
	/*.................................................................................................................*/
	Bits[] processTreeShrinkOutputFile(String output, Taxa taxa, Bits[] flaggedTerminals) {
		if (flaggedTerminals==null)
			return null;
		Parser treeShrinkParser = new Parser(output);
		Parser subParser = new Parser();
		int treeCount = 0;
		boolean foundOne = false;
		while (!treeShrinkParser.atEnd()) {
			String line = treeShrinkParser.getRawNextLine();
			if (StringUtil.notEmpty(line)) {
				foundOne=true;
				subParser.setString(line);
				while (!subParser.atEnd()) {
					String taxonName = subParser.getNextToken();
					int taxonNumber = taxa.getTaxonNumberFromName(taxonName);
					if (treeCount<flaggedTerminals.length && taxonNumber>=0 && taxonNumber<flaggedTerminals[treeCount].getSize()) {
						flaggedTerminals[treeCount].setBit(taxonNumber);
					}
				}
			}
			treeCount++;
		}
		return flaggedTerminals;
	}

	/*.................................................................................................................*/
	String getPHYLIPTreeFileToExport(TreeVector treeVector) { 
		Tree tree;
		StringBuffer outputBuffer = new StringBuffer();
		if (treeVector !=null && treeVector.size()>0) {
			for (int iTree = 0; iTree < treeVector.size(); iTree++) {
				tree = (Tree)treeVector.elementAt(iTree);
				outputBuffer.append(tree.writeTreeSimpleByNames());  
				outputBuffer.append(StringUtil.lineEnding());
			}
		}
		return outputBuffer.toString();
	}
	final static String treeFileName="trees.phy";
	/*.................................................................................................................*/
	String getTreeShrinkOptions(TreeVector trees, String outputFilePrefix) {
		String treeShrinkOptions = "-t "+ treeFileName + " -O \"" + outputFilePrefix +  "\" -q \"" + MesquiteDouble.toString(alpha)+"\"";
		treeShrinkOptions +=  getModeOption();
		if (useKJustLessThanHalf)
			treeShrinkOptions +=  " -k  \"" + getKValue(trees)+"\"";
		else if (kValue>0)
			treeShrinkOptions +=  " -k  \"" + kValue+"\""; //DAVIDCHECK: should getKValue be used here?
		else 			
			treeShrinkOptions +=  " -s  \"" + kScalingA + "," + kScalingB+"\"";
		//		treeShrinkOptions +=  " -b  \"" + bOption+"\"";
		if (bOption>0)
			treeShrinkOptions +=  " -b  " + bOption;
		if (centroidReroot)
			treeShrinkOptions +=  " -c  ";
		String exceptionsList = "";
		if (useSelectedTaxaAsExceptions && trees !=null) {
			exceptionsList = trees.getSelectedTaxaList(" ");
			if (StringUtil.notEmpty(exceptionsList)) 
				treeShrinkOptions +=  " -x  \"" + exceptionsList + "\"";
		}
		if (StringUtil.notEmpty(additionalOptions))
			treeShrinkOptions+=" " + additionalOptions;
		return treeShrinkOptions;
	}
	/*.................................................................................................................*/
	int getKValue (TreeVector trees) {
		//k=min(n/a,b*sqrt(n))
		int n = trees.getTaxa().getNumTaxa();
		if (useKJustLessThanHalf){
			if (n/2*2 == n)
				return n/2 -1;
			return (int)(n/2);
		}
		else if (kScalingA==0) {  // TODO: give warning  DAVIDCHECK: I think I had cases where n/2 for even, i.e. equal halves, did weird things. Maybe better as above?
			return (int)(n/2);
		}
		int na = Math.floorDiv(n,kScalingA);
		int nb = (int)(kScalingB*Math.sqrt(n));
		return Math.min(na,  nb);
	}
	/*.................................................................................................................*/
	String runTreeShrink(TreeVector trees, String treeShrinkPath, MesquiteBoolean userAborted) {
		String directoryPath = createSupportDirectory();
		String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
		String contents = getPHYLIPTreeFileToExport(trees);
		MesquiteFile.putFileContents(treeFilePath, contents, true);
		Random rng  = new Random(System.currentTimeMillis());
		String outputFilePrefix = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFilePath = directoryPath + MesquiteFile.fileSeparator + "trees_treeshrink" + MesquiteFile.fileSeparator + outputFilePrefix+".txt";
		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(getProject(), "Python script in progress");
		progressIndicator.start();
		//			String treeShrinkOptions = "-t "+ treeFileName + " -q \"" + MesquiteDouble.toString(alpha)+"\"";
		String treeShrinkOptions = getTreeShrinkOptions(trees, outputFilePrefix);
		logln("Running TreeShrink with the following command:  run_treeshrink.py " + treeShrinkOptions);
		if (useKJustLessThanHalf)
			logln("k is calculated has just less than half the number of taxa, i.e. k = " + getKValue(trees));
		else if (kValue<=0)
			logln("k is calculated using kScaling; calculated k value = " + getKValue(trees));


		String[] outputFilePaths = new String[1];
		outputFilePaths[0] = outputFilePath;
		ShellScriptRunner scriptRunner;
		String unique = MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String runningFilePath = directoryPath+ MesquiteFile.fileSeparator + "running" + MesquiteFile.massageStringToFilePathSafe(unique);
		StringBuffer shellScript = new StringBuffer(1000);
		shellScript.append(ShellScriptUtil.getChangeDirectoryCommand(MesquiteTrunk.isWindows(), directoryPath));
		//			shellScript.append("echo \"hello world\" > hello.txt "+StringUtil.lineEnding());

		/* Report from Wayne: (1) treeShrinkPath confusion. 
		 * (2) when I changed the below to just run_treeshrink.py, it couldnt' seem to find the output files
		 * (3) suggestion: before harvesting the results, check if the expected output exists and tell user if not (currently pumps stack trace of exception
		 * 
		 */
		//shellScript.append(ShellScriptUtil.protectForShellScript(treeShrinkPath) + " "+treeShrinkOptions+" > treeShrinkLog.txt"+StringUtil.lineEnding());
		shellScript.append("run_treeshrink.py "+treeShrinkOptions+" > treeShrinkLog.txt"+StringUtil.lineEnding());
		shellScript.append(ShellScriptUtil.getRemoveCommand(MesquiteTrunk.isWindows(), runningFilePath));

		String scriptPath = directoryPath +MesquiteFile.fileSeparator +"treeShrinkScript" + MesquiteFile.massageStringToFilePathSafe(unique) + ".bat";
		MesquiteFile.putFileContents(scriptPath, shellScript.toString(), false);
		//	public ShellScriptRunner(String scriptPath, String runningFilePath, String runningFileMessage, boolean appendRemoveCommand, String name, String[] outputFilePaths, OutputFileProcessor outputFileProcessor, ProcessWatcher watcher, boolean visibleTerminal){

		ProcessWatcher pw= null;
		if (this instanceof ProcessWatcher)
			pw=(ProcessWatcher)this;
		scriptRunner = new ShellScriptRunner(scriptPath, runningFilePath, null, true, "Tree Shrink", outputFilePaths, null, pw, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
		success = scriptRunner.executeInShell(true);
		if (success)
			success = scriptRunner.monitorAndCleanUpShell(progressIndicator);
		else
			showSupportDirectory();

		if (progressIndicator.isAborted())
			userAborted.setValue(true);

		if (success) {
			String output = MesquiteFile.getFileContentsAsString(outputFilePath);
			if (progressIndicator.isAborted())
				logln("TreeShrink analysis stopped by user\n");
			else 
				logln("TreeShrink analysis completed");
			progressIndicator.goAway();
			return output;
		}
		return null;

	}


	/*.................................................................................................................*/
	Bits[] storeFlaggedTerminals (String output, int numTrees, Taxa taxa, int numTaxa) {
		if (output==null || output.length()<=1)
			return null;
		Bits[] flaggedTerminals = new Bits[numTrees];
		for (int i = 0; i<flaggedTerminals.length; i++) {
			flaggedTerminals[i]=new Bits(numTaxa);
		}
		if (StringUtil.blank(output))   // return empty flagged terminals;
			return flaggedTerminals;
		return processTreeShrinkOutputFile(output, taxa, flaggedTerminals);
	}

	/*.................................................................................................................*/
	int getNumTaxa(TreeVector trees) {
		if (trees == null)
			return 0;
		Taxa taxa = trees.getTaxa();
		return taxa.getNumTaxa();

	}
	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	Bits[] getSequencesToRemoveFromTreeShrinkRun(TreeVector trees, String treeShrinkPath, MesquiteBoolean userAborted){
		if (trees == null)
			return null;
		int numTaxa = getNumTaxa(trees);


		String output = runTreeShrink(trees, treeShrinkPath, userAborted);
		if (output==null)
			return null;
		return storeFlaggedTerminals(output, trees.getNumberOfTrees(), trees.getTaxa(), numTaxa);
	}


	/*.................................................................................................................*/
	boolean checkViabilityOfTreeShrink(String treeShrinkPath){

		String directoryPath = createSupportDirectory();
		String outputFilePath = directoryPath + MesquiteFile.fileSeparator +"version.txt";

		boolean success = false;
		String treeShrinkOptions = "-v ";

		String[] outputFilePaths = new String[1];
		outputFilePaths[0] = outputFilePath;
		ShellScriptRunner scriptRunner;
		StringBuffer shellScript = new StringBuffer(1000);
		shellScript.append(ShellScriptUtil.getChangeDirectoryCommand(MesquiteTrunk.isWindows(), directoryPath));
		shellScript.append("run_treeshrink.py "+treeShrinkOptions+" > version.txt"+StringUtil.lineEnding());

		Random rng  = new Random(System.currentTimeMillis());
		String unique = MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String scriptPath = directoryPath +MesquiteFile.fileSeparator +"treeShrinkVersionScript" + MesquiteFile.massageStringToFilePathSafe(unique) + ".bat";
		MesquiteFile.putFileContents(scriptPath, shellScript.toString(), false);

		ProcessWatcher pw= null;
		if (this instanceof ProcessWatcher)
			pw=(ProcessWatcher)this;
		scriptRunner = new ShellScriptRunner(scriptPath, null, null, true, "Tree Shrink", outputFilePaths, null, pw, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
		success = scriptRunner.executeInShell(true);
		if (success) {
			String output = MesquiteFile.getFileContentsAsString(outputFilePath);
			if (StringUtil.notEmpty(output)) {
				Parser parser = new Parser(output);
				logln("TreeShrink version " + parser.getRawNextDarkLine() + " ready to be run");
				return true;
			}
		}
		return false;

	}
	/* ###########################################################################################*/
	/* ###########################################################################################*/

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



