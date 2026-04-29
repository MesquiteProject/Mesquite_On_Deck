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
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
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
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.lists.lib.TreeListUtility;

/* ======================================================================== */
public class FlagTerminalsByExternalTreeShrink extends TreeListUtility implements OutputFileProcessor,  ProcessWatcher, ActionListener{ 
	Bits[] flaggedTerminals=null;
	double alpha = 0.002;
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

	NameReference spotTypeNR = NameReference.getNameReference("spotMultiType");
	NameReference spotSizeNR = NameReference.getNameReference("spotMultiSize");
	NameReference spotColorNR = NameReference.getNameReference("spotMultiColor");

	/*.................................................................................................................*/
	boolean processTreeShrinkOutputFile(String output, Taxa taxa) {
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
		return foundOne;
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "treeShrinkPath", StringUtil.tokenize(treeShrinkPath));  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("treeShrinkPath".equalsIgnoreCase(tag)){
			treeShrinkPath = parser.getFirstToken(content);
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
		
	//	dialog.addIntegerField("alpha: ", MOUSEEXIT, MOUSEDOWN, SINGLE_CELL, MAXPRIORITY);

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			treeShrinkPath = treeShrinkPathField.getText();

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

	/*.................................................................................................................*/
	protected String getPHYLIPTreeFileToExport(TreeVector treeVector) { 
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
	final String treeFileName="trees.phy";
	boolean scriptBased = true;
	String treeShrinkPath = "";
	/*.................................................................................................................*/
	public String runTreeShrink(TreeVector trees) {
		
		if (!queryOptions())
			return null;
		String directoryPath = createSupportDirectory();
		String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
		String contents = getPHYLIPTreeFileToExport(trees);
		MesquiteFile.putFileContents(treeFilePath, contents, true);
		String outputFilePath = directoryPath + MesquiteFile.fileSeparator + "trees_treeshrink" + MesquiteFile.fileSeparator + "output.txt";

		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(getProject(), "Python script in progress");
		progressIndicator.start();

		if (scriptBased) {
			String treeShrinkOptions = "-t "+ treeFileName + " -q \"" + MesquiteDouble.toString(alpha)+"\"";
			String[] outputFilePaths = new String[1];
			outputFilePaths[0] = outputFilePath;
			ShellScriptRunner scriptRunner;
			Random rng  = new Random(System.currentTimeMillis());
			String unique = MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
			String runningFilePath = directoryPath+ MesquiteFile.fileSeparator + "running" + MesquiteFile.massageStringToFilePathSafe(unique);
			StringBuffer shellScript = new StringBuffer(1000);
			shellScript.append(ShellScriptUtil.getChangeDirectoryCommand(MesquiteTrunk.isWindows(), directoryPath));
			shellScript.append("echo \"hello world\" > hello.txt "+StringUtil.lineEnding());
			shellScript.append("python3 -h > pythonHelp.txt "+StringUtil.lineEnding());
			shellScript.append(ShellScriptUtil.protectForShellScript(treeShrinkPath) + " "+treeShrinkOptions+" > treeShrinkLog.txt"+StringUtil.lineEnding());
			shellScript.append(ShellScriptUtil.getRemoveCommand(MesquiteTrunk.isWindows(), runningFilePath));

			String scriptPath = directoryPath +MesquiteFile.fileSeparator +"treeShrinkScript" + MesquiteFile.massageStringToFilePathSafe(unique) + ".bat";
			MesquiteFile.putFileContents(scriptPath, shellScript.toString(), false);
			//	public ShellScriptRunner(String scriptPath, String runningFilePath, String runningFileMessage, boolean appendRemoveCommand, String name, String[] outputFilePaths, OutputFileProcessor outputFileProcessor, ProcessWatcher watcher, boolean visibleTerminal){

			scriptRunner = new ShellScriptRunner(scriptPath, runningFilePath, null, true, getName(), outputFilePaths, this, this, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
			success = scriptRunner.executeInShell();
			if (success)
				success = scriptRunner.monitorAndCleanUpShell(progressIndicator);
		} else {
			String treeShrinkOptions = "-t "+ treeFileName + " -q " + MesquiteDouble.toString(alpha);

			ExternalProcessManager externalProcessManager = new ExternalProcessManager(this, directoryPath, treeShrinkPath, treeShrinkOptions, getName(), null, null, null, true, true, true, false);
			externalProcessManager.setStdOutFileName(ShellScriptRunner.stOutFileName);
			success = externalProcessManager.executeInShell();
			if (success) {
				success = externalProcessManager.monitorAndCleanUpShell(progressIndicator);
			} 
		}


		if (success) {
			String output = MesquiteFile.getFileContentsAsString(outputFilePath);
			if (progressIndicator.isAborted())
				logln("Stopped by user\n");
			progressIndicator.goAway();
			return output;
		}
		return null;

	}


	/*.................................................................................................................*/
	public boolean storeFlaggedTerminals (String output, int numTrees, Taxa taxa, int numTaxa) {
		if (StringUtil.blank(output))
			return false;
		flaggedTerminals = new Bits[numTrees];
		for (int i = 0; i<flaggedTerminals.length; i++) {
			flaggedTerminals[i]=new Bits(numTaxa);
		}
		processTreeShrinkOutputFile(output, taxa);
		return flaggedTerminals!=null;
	}
	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnTrees(TreeVector trees){
		if (trees == null)
			return false;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		String output = runTreeShrink(trees);
		if (StringUtil.blank(output))
			return false;
		if (!storeFlaggedTerminals(output, trees.getNumberOfTrees(), trees.getTaxa(), numTaxa))
			return false;

		/*		if (flaggedTerminals==null) {
			String filePath = MesquiteFile.openFileDialog("Choose TreeShrink output file", null, null);
			if (filePath == null)
				return false;
			else {
				String output = MesquiteFile.getFileContentsAsString(filePath);
				if (!storeFlaggedTerminals(output, trees.getNumberOfTrees(), trees.getTaxa(), numTaxa))
					return false;
			}
		}
		 */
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
		return "Mark Tips by External TreeShrink Output File";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Marks terminal taxa in trees if they would be removed according to the results in an output file from an external TreeShrink analysis.";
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





