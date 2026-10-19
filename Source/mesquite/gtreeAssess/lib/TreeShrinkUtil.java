package mesquite.gtreeAssess.lib;

import java.util.Random;

import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.Parser;
import mesquite.lib.ProcessWatcher;
import mesquite.lib.ShellScriptRunner;
import mesquite.lib.ShellScriptUtil;
import mesquite.lib.StringUtil;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ProgressIndicator;

public class TreeShrinkUtil {


	/*.................................................................................................................*/
	static Bits[] processTreeShrinkOutputFile(String output, Taxa taxa, Bits[] flaggedTerminals) {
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
	protected static String getPHYLIPTreeFileToExport(TreeVector treeVector) { 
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
	public static String runTreeShrink(MesquiteModule ownerModule,TreeVector trees, String treeShrinkPath, double alpha, int kValue, String kScaling, MesquiteBoolean userAborted) {

		String directoryPath = ownerModule.createSupportDirectory();
		String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
		String contents = getPHYLIPTreeFileToExport(trees);
		MesquiteFile.putFileContents(treeFilePath, contents, true);
		Random rng  = new Random(System.currentTimeMillis());
//		String outputFilePrefix = "output";
		String outputFilePrefix = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFilePath = directoryPath + MesquiteFile.fileSeparator + "trees_treeshrink" + MesquiteFile.fileSeparator + outputFilePrefix+".txt";

		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(ownerModule.getProject(), "Python script in progress");
		progressIndicator.start();
		//			String treeShrinkOptions = "-t "+ treeFileName + " -q \"" + MesquiteDouble.toString(alpha)+"\"";
		String treeShrinkOptions = "-t "+ treeFileName + " -O \"" + outputFilePrefix +  "\" -q \"" + MesquiteDouble.toString(alpha)+"\"";
		if (kValue>0)
			treeShrinkOptions +=  " -k  \"" + kValue+"\"";
		if (StringUtil.notEmpty(kScaling))
			treeShrinkOptions +=  " -s  \"" + kScaling+"\"";
		ownerModule.logln("Running TreeShrink with the following command:  run_treeshrink.py " + treeShrinkOptions);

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
		if (ownerModule instanceof ProcessWatcher)
			pw=(ProcessWatcher)ownerModule;
		scriptRunner = new ShellScriptRunner(scriptPath, runningFilePath, null, true, "Tree Shrink", outputFilePaths, null, pw, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
		success = scriptRunner.executeInShell(true);
		if (success)
			success = scriptRunner.monitorAndCleanUpShell(progressIndicator);

		if (progressIndicator.isAborted())
			userAborted.setValue(true);

		if (success) {
			String output = MesquiteFile.getFileContentsAsString(outputFilePath);
			if (progressIndicator.isAborted())
				ownerModule.logln("TreeShrink analysis stopped by user\n");
			else 
				ownerModule.logln("TreeShrink analysis completed");
			progressIndicator.goAway();
			return output;
		}
		return null;

	}


	/*.................................................................................................................*/
	public static Bits[] storeFlaggedTerminals (String output, int numTrees, Taxa taxa, int numTaxa) {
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
	public static Bits[] getSequencesToRemoveFromTreeShrinkRun(MesquiteModule ownerModule, TreeVector trees, String treeShrinkPath, double alpha, int kValue, String kScaling, MesquiteBoolean userAborted){
		if (trees == null)
			return null;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		

		String output = runTreeShrink(ownerModule, trees, treeShrinkPath, alpha, kValue, kScaling, userAborted);
		if (output==null)
			return null;
		return storeFlaggedTerminals(output, trees.getNumberOfTrees(), trees.getTaxa(), numTaxa);
	}
	
	
	/*.................................................................................................................*/
	public static boolean checkViabilityOfTreeShrink(MesquiteModule ownerModule, String treeShrinkPath){

		String directoryPath = ownerModule.createSupportDirectory();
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
		if (ownerModule instanceof ProcessWatcher)
			pw=(ProcessWatcher)ownerModule;
		scriptRunner = new ShellScriptRunner(scriptPath, null, null, true, "Tree Shrink", outputFilePaths, null, pw, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
		success = scriptRunner.executeInShell(true);
		if (success) {
			String output = MesquiteFile.getFileContentsAsString(outputFilePath);
			if (StringUtil.notEmpty(output)) {
				Parser parser = new Parser(output);
				ownerModule.logln("TreeShrink version " + parser.getRawNextDarkLine() + " ready to be run");
				return true;
			}
		}
		return false;

	}


}
