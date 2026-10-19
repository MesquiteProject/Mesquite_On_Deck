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

import java.util.Random;
import java.util.zip.CRC32;

import mesquite.gtreeAssess.lib.*;
import mesquite.lib.*;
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
import mesquite.lib.ui.ProgressIndicator;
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

//DAVIDCHECK: is this supposed to be here?
		if (!programViabilityChecked)
			if (!checkViabilityOfTreeShrink(null)) {
				MesquiteMessage.discreetNotifyUser("TreeShrink can not be run.");
				return flags;
			} 
		programViabilityChecked = true;
// until here
		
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
			flaggedTerminals = getSequencesToRemoveFromTreeShrinkRun(context,  null,  alpha, kValue, kScaling, userAborted);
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
	String runTreeShrink(TreeVector trees, String treeShrinkPath, double alpha, int kValue, String kScaling, MesquiteBoolean userAborted) {

		String directoryPath = createSupportDirectory();
		String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
		String contents = getPHYLIPTreeFileToExport(trees);
		MesquiteFile.putFileContents(treeFilePath, contents, true);
		Random rng  = new Random(System.currentTimeMillis());
//		String outputFilePrefix = "output";
		String outputFilePrefix = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFilePath = directoryPath + MesquiteFile.fileSeparator + "trees_treeshrink" + MesquiteFile.fileSeparator + outputFilePrefix+".txt";

		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(getProject(), "Python script in progress");
		progressIndicator.start();
		//			String treeShrinkOptions = "-t "+ treeFileName + " -q \"" + MesquiteDouble.toString(alpha)+"\"";
		String treeShrinkOptions = "-t "+ treeFileName + " -O \"" + outputFilePrefix +  "\" -q \"" + MesquiteDouble.toString(alpha)+"\"";
		if (kValue>0)
			treeShrinkOptions +=  " -k  \"" + kValue+"\"";
		if (StringUtil.notEmpty(kScaling))
			treeShrinkOptions +=  " -s  \"" + kScaling+"\"";
		logln("Running TreeShrink with the following command:  run_treeshrink.py " + treeShrinkOptions);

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
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	Bits[] getSequencesToRemoveFromTreeShrinkRun(TreeVector trees, String treeShrinkPath, double alpha, int kValue, String kScaling, MesquiteBoolean userAborted){
		if (trees == null)
			return null;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		

		String output = runTreeShrink(trees, treeShrinkPath, alpha, kValue, kScaling, userAborted);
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



