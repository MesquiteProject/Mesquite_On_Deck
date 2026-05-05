package mesquite.genomic.lib;

import java.util.Random;

import mesquite.categ.lib.*;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.Parser;
import mesquite.lib.ShellScriptRunner;
import mesquite.lib.ShellScriptUtil;
import mesquite.lib.StringUtil;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.characters.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.FileInterpreterI;

public class PhyloPyPrunerUtil {


	/*.................................................................................................................*/
	static Bits[] processOutputFile(String output, Taxa taxa, Bits[] flaggedTerminals) {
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
	

	protected static boolean saveFastaFile(FileInterpreterI exporter, CharacterData data, String path, String fileName){
			exporter.doCommand("includeGaps","true", CommandChecker.defaultChecker);
			exporter.doCommand("convertPolyToUnc","true", CommandChecker.defaultChecker);
			exporter.doCommand("simplifyTaxonName","true", CommandChecker.defaultChecker);
			exporter.doCommand("writeExcludedCharacters","false", CommandChecker.defaultChecker);
			boolean success = false;
			if (exporter!=null) {
				success = exporter.writeMatrixToFile(data, path + fileName ); 
			}
			exporter.doCommand("exportT0T1TaxonNames","false", CommandChecker.defaultChecker);
			exporter.doCommand("convertPolyToUnc","false", CommandChecker.defaultChecker);
			return success;
	}


	/*.................................................................................................................*/
	protected static boolean exportInputFiles(MesquiteModule ownerModule, String directoryPath, TreeVector treeVector) { 
		
		Tree tree;
		String matrixFileName = null;
		String treeFileName = null;
		StringBuffer outputBuffer = new StringBuffer();
		FileInterpreterI exporter=null;	

		
		if (treeVector !=null && treeVector.size()>0) {
			for (int iTree = 0; iTree < treeVector.size(); iTree++) {
				tree = (Tree)treeVector.elementAt(iTree);
				if (!(tree instanceof MesquiteTree))
					return false;
				MesquiteTree mTree = (MesquiteTree)tree;
				CharacterData cData = mTree.findLinkedMatrix(ownerModule.getProject());
				if (cData== null || !(cData instanceof MolecularData))
					return false;
				MolecularData mData = (MolecularData)cData;
				matrixFileName = StringUtil.simplifyIfNeededForOutput(mData.getName(), true, true)+".fas";
				treeFileName = StringUtil.simplifyIfNeededForOutput(mData.getName(), true, true)+".tre";
				String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
				String treeDescription = mTree.writeTreeSimpleByNames()+ StringUtil.lineEnding();
				MesquiteFile.putFileContents(treeFilePath, treeDescription, true);
				if (exporter == null)
					if (mData instanceof DNAData)
						exporter = (FileInterpreterI)ownerModule.hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaDNA");
					else
						exporter = (FileInterpreterI)ownerModule.hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaProtein");
				saveFastaFile(exporter, mData, directoryPath + MesquiteFile.fileSeparator, matrixFileName); 
			}
		}
		return true;
	}
	static boolean scriptBased = true;
	/*.................................................................................................................*/
	public static String runPhyloPyPruner(MesquiteModule ownerModule,TreeVector trees, String treeShrinkPath, double alpha, int kValue, String kScaling) {

		String directoryPath = ownerModule.createSupportDirectory();
		if (!exportInputFiles(ownerModule, directoryPath, trees))
			return null;
		
		
		
		
		Random rng  = new Random(System.currentTimeMillis());
//		String outputFilePrefix = "output";
		String outputFilePrefix = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFilePath = directoryPath + MesquiteFile.fileSeparator + "trees_treeshrink" + MesquiteFile.fileSeparator + outputFilePrefix+".txt";

		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(ownerModule.getProject(), "Python script in progress");
		progressIndicator.start();
		if (scriptBased) {
			//			String treeShrinkOptions = "-t "+ treeFileName + " -q \"" + MesquiteDouble.toString(alpha)+"\"";
			String treeShrinkOptions = "-t " + " -O \"" + outputFilePrefix +  "\" -q \"" + MesquiteDouble.toString(alpha)+"\"";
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
			shellScript.append(ShellScriptUtil.protectForShellScript(treeShrinkPath) + " "+treeShrinkOptions+" > treeShrinkLog.txt"+StringUtil.lineEnding());
			shellScript.append(ShellScriptUtil.getRemoveCommand(MesquiteTrunk.isWindows(), runningFilePath));

			String scriptPath = directoryPath +MesquiteFile.fileSeparator +"treeShrinkScript" + MesquiteFile.massageStringToFilePathSafe(unique) + ".bat";
			MesquiteFile.putFileContents(scriptPath, shellScript.toString(), false);
			//	public ShellScriptRunner(String scriptPath, String runningFilePath, String runningFileMessage, boolean appendRemoveCommand, String name, String[] outputFilePaths, OutputFileProcessor outputFileProcessor, ProcessWatcher watcher, boolean visibleTerminal){

			scriptRunner = new ShellScriptRunner(scriptPath, runningFilePath, null, true, "Tree Shrink", outputFilePaths, null, null, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
			success = scriptRunner.executeInShell();
			if (success)
				success = scriptRunner.monitorAndCleanUpShell(progressIndicator);
		} else {
			String treeShrinkOptions = "-t " + " -O " + outputFilePrefix + " -q " + MesquiteDouble.toString(alpha);
			if (kValue>0)
				treeShrinkOptions +=  " -k  " + kValue;
			if (StringUtil.notEmpty(kScaling))
				treeShrinkOptions +=  " -s  \'" + kScaling+"\'";

			ExternalProcessManager externalProcessManager = new ExternalProcessManager(ownerModule, directoryPath, treeShrinkPath, treeShrinkOptions,"Tree Shrink", null, null, null, true, true, true, false);
			externalProcessManager.setStdOutFileName(ShellScriptRunner.stOutFileName);
			success = externalProcessManager.executeInShell();
			if (success) {
				success = externalProcessManager.monitorAndCleanUpShell(progressIndicator);
			} 
		}


		if (success) {
			String output = MesquiteFile.getFileContentsAsString(outputFilePath);
			if (progressIndicator.isAborted())
				ownerModule.logln("Stopped by user\n");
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
		return processOutputFile(output, taxa, flaggedTerminals);
	}

	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public static Bits[] getSequencesToRemoveFromRun(MesquiteModule ownerModule, TreeVector trees, String treeShrinkPath, double alpha, int kValue, String kScaling){
		if (trees == null)
			return null;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		

		String output = runPhyloPyPruner(ownerModule, trees, treeShrinkPath, alpha, kValue, kScaling);
		if (output==null)
			return null;
		return storeFlaggedTerminals(output, trees.getNumberOfTrees(), trees.getTaxa(), numTaxa);
	}

}
