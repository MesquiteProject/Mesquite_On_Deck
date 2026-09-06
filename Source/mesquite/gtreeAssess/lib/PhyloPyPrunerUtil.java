package mesquite.gtreeAssess.lib;

import java.io.File;
import java.util.Random;

import mesquite.categ.lib.*;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteProject;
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
import mesquite.lib.characters.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.FileInterpreterI;

public class PhyloPyPrunerUtil {



	protected static boolean saveFastaFile(FileInterpreterI exporter, CharacterData data, String path, String fileName){
			exporter.doCommand("includeGaps","true", CommandChecker.defaultChecker);
			exporter.doCommand("convertPolyToUnc","true", CommandChecker.defaultChecker);
			exporter.doCommand("exportTaxonNamesWithUniqueMatrixTaxonNumberCode","true", CommandChecker.defaultChecker);
			exporter.doCommand("writeExcludedCharacters","false", CommandChecker.defaultChecker);
			boolean success = false;
			if (exporter!=null) {
				success = exporter.writeMatrixToFile(data, path + fileName ); 
			}
			exporter.doCommand("exportTaxonNamesWithUniqueMatrixTaxonNumberCode","false", CommandChecker.defaultChecker);
			exporter.doCommand("convertPolyToUnc","false", CommandChecker.defaultChecker);
			return success;
	}

	/*-----------------------------------------*/
	/** Writes a tree description into the StringBuffer using taxon names */
	private static void writeTreeByPhyloPyPrunerNames(MesquiteTree tree, Taxa taxa, int node, StringBuffer treeDescription, boolean includeBranchLengths, String matrixName) {
		if (tree.nodeIsInternal(node)) {
			treeDescription.append('(');
			int thisSister = tree.firstDaughterOfNode(node);
			writeTreeByPhyloPyPrunerNames(tree, taxa, thisSister, treeDescription, true, matrixName);
			while (tree.nodeExists(thisSister = tree.nextSisterOfNode(thisSister))) {
				treeDescription.append(',');
				writeTreeByPhyloPyPrunerNames(tree, taxa, thisSister, treeDescription,true,matrixName);
			}
			treeDescription.append(')');
			if (tree.nodeHasLabel(node))
				treeDescription.append(StringUtil.tokenize(tree.getNodeLabel(node)));
		}
		else {
			int it = tree.taxonNumberOfNode(node);
			String taxonName = StringUtil.cleanseStringOfFancyChars(taxa.getTaxonName(it),false,true)+"|"+StringUtil.cleanseStringOfFancyChars(matrixName,false,true)+"_"+it;
			treeDescription.append(taxonName);
		}
		if ( includeBranchLengths && !tree.branchLengthUnassigned(node)) {
			treeDescription.append(':');
			treeDescription.append(MesquiteDouble.toStringDigitsSpecified(tree.getBranchLength(node), -1)); //add -1 to signal full accuracy 17 Dec 01
		}
	}

	/*.................................................................................................................*/
	protected static boolean exportInputFiles(MesquiteModule ownerModule, String directoryPath, TreeVector treeVector, MesquiteBoolean userAborted) { 
		
		Tree tree;
		String matrixFileName = null;
		String treeFileName = null;
		StringBuffer outputBuffer = new StringBuffer();
		FileInterpreterI exporter=null;	
		boolean exportedSome = false;
		
		ProgressIndicator progIndicator = new ProgressIndicator(ownerModule.getProject(),ownerModule.getName(), "Exporting data and trees", treeVector.size(), true);
		if (progIndicator!=null){
			progIndicator.start();
		}
//			return StringUtil.cleanseStringOfFancyChars(taxa.getTaxonName(it),false,true)+"|"+StringUtil.cleanseStringOfFancyChars(data.getName(),false,true)+"_"+it;

		
		if (treeVector !=null && treeVector.size()>0) {
			for (int iTree = 0; iTree < treeVector.size(); iTree++) {
				tree = (Tree)treeVector.elementAt(iTree);
				if (!(tree instanceof MesquiteTree)) {
					continue;
				}
				MesquiteTree mTree = (MesquiteTree)tree;
				CharacterData cData = mTree.findLinkedMatrix(ownerModule.getProject());
				if (cData== null || !(cData instanceof MolecularData)) {
					continue;
				}
				MolecularData mData = (MolecularData)cData;
				Taxa taxa = mData.getTaxa();
				matrixFileName = StringUtil.simplifyIfNeededForOutput(mData.getName(), true, true)+".fas";
				treeFileName = StringUtil.simplifyIfNeededForOutput(mData.getName(), true, true)+".tre";
				String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
//				private static void writeTreeByPhyloPyPrunerNames(MesquiteTree tree, Taxa taxa, int node, StringBuffer treeDescription, boolean includeBranchLengths, boolean includeAssociated, boolean associatedUseComments) {
				StringBuffer treeDescription = new StringBuffer();
				writeTreeByPhyloPyPrunerNames(mTree, taxa, tree.getRoot(), treeDescription, true, mData.getName());
				MesquiteFile.putFileContents(treeFilePath, treeDescription.toString()+";"+StringUtil.lineEnding(), true);
				if (exporter == null)
					if (mData instanceof DNAData)
						exporter = (FileInterpreterI)ownerModule.hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaDNA");
					else
						exporter = (FileInterpreterI)ownerModule.hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaProtein");
				saveFastaFile(exporter, mData, directoryPath + MesquiteFile.fileSeparator, matrixFileName); 
				exportedSome=true;
				progIndicator.setCurrentValue(iTree);
				if (progIndicator.isAborted()) {
					if (userAborted !=null)
						userAborted.setValue(true);
					return false;
				}
			}
		}
		if (progIndicator!=null) progIndicator.goAway();
		return exportedSome;
	}
	static boolean scriptBased = true;
	/*.................................................................................................................*/
	public static String getSelectedTaxaList(TreeVector treeVector) {
		if (treeVector !=null && treeVector.size()>0) {
			Tree tree = (Tree)treeVector.elementAt(0);
			Taxa taxa = tree.getTaxa();
			StringBuffer sb = new StringBuffer();
			for (int it=0; it<taxa.getNumTaxa(); it++) {
				if (taxa.isSelected(it))
					sb.append(StringUtil.cleanseStringOfFancyChars(taxa.getTaxonName(it),false,true)+" ");
			}
			return sb.toString();
		}
	
		return null;
	}
	/*.................................................................................................................*/
	public static String runPhyloPyPruner(MesquiteModule ownerModule,TreeVector trees, String phyloPyPrunerPath, boolean useSelectedTaxaAsOutgroups, String arguments, MesquiteBoolean userAborted) {
		Random rng  = new Random(System.currentTimeMillis());

		String directoryPath = ownerModule.createSupportDirectory();
		String analysisFolderName = "files" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFolderName = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String filesToAnalyzeDirectoryPath = directoryPath+MesquiteFile.fileSeparator+analysisFolderName;
		String outputDirectoryPath = directoryPath+MesquiteFile.fileSeparator+outputFolderName;
		if (!MesquiteFile.createDirectory(filesToAnalyzeDirectoryPath))
			return null;
		if (!MesquiteFile.createDirectory(outputDirectoryPath))
			return null;
		if (!exportInputFiles(ownerModule, filesToAnalyzeDirectoryPath, trees, userAborted))
			return null;
		
		String outgroupList = "";
		if (useSelectedTaxaAsOutgroups)
			outgroupList = getSelectedTaxaList(trees);
		
		
//		String outputFilePrefix = "output";
//		String outputFilePrefix = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFilePath = null;

		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(ownerModule.getProject(), "PhyloPyPruner in progress");
		progressIndicator.start();
		if (scriptBased) {
			//			String treeShrinkOptions = "-t "+ treeFileName + " -q \"" + MesquiteDouble.toString(alpha)+"\"";
			String phyloPyPrunerOptions = "--dir "+analysisFolderName + " --output " + outputFolderName  ;
			if (StringUtil.notEmpty(outgroupList))
				phyloPyPrunerOptions += " --outgroup " + outgroupList;
			phyloPyPrunerOptions += " " + arguments;

/*			if (kValue>0)
				phyloPyPrunerOptions +=  " -k  \"" + kValue+"\"";
			if (StringUtil.notEmpty(kScaling))
				phyloPyPrunerOptions +=  " -s  \"" + kScaling+"\"";
				*/
			ownerModule.logln("Running PhyloPyPruner with the following command:  phylopypruner " + phyloPyPrunerOptions);

			String[] outputFilePaths = new String[1];
			outputFilePaths[0] = outputFilePath;
			ShellScriptRunner scriptRunner;
			String unique = MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
			String runningFilePath = directoryPath+ MesquiteFile.fileSeparator + "running" + MesquiteFile.massageStringToFilePathSafe(unique);
			StringBuffer shellScript = new StringBuffer(1000);
			shellScript.append(ShellScriptUtil.getChangeDirectoryCommand(MesquiteTrunk.isWindows(), directoryPath));
			shellScript.append("set -e"+StringUtil.lineEnding());

			//			shellScript.append("echo \"hello world\" > hello.txt "+StringUtil.lineEnding());
			shellScript.append(ShellScriptUtil.protectForShellScript(phyloPyPrunerPath) + " "+phyloPyPrunerOptions+StringUtil.lineEnding());
			shellScript.append("echo \"after PhyloPyPruner\" > afterPhyloPyPruner.txt "+StringUtil.lineEnding());
			shellScript.append(ShellScriptUtil.getRemoveCommand(MesquiteTrunk.isWindows(), runningFilePath));
			shellScript.append("echo \"after Remove Command\" > afterRemove.txt "+StringUtil.lineEnding());

			String scriptPath = directoryPath +MesquiteFile.fileSeparator +"phyloPyPrunerScript" + MesquiteFile.massageStringToFilePathSafe(unique) + ".bat";
			MesquiteFile.putFileContents(scriptPath, shellScript.toString(), false);
			//	public ShellScriptRunner(String scriptPath, String runningFilePath, String runningFileMessage, boolean appendRemoveCommand, String name, String[] outputFilePaths, OutputFileProcessor outputFileProcessor, ProcessWatcher watcher, boolean visibleTerminal){

			ProcessWatcher pw= null;
			if (ownerModule instanceof ProcessWatcher)
				pw=(ProcessWatcher)ownerModule;
			scriptRunner = new ShellScriptRunner(scriptPath, runningFilePath, null, true, "PhyloPyPruner", null, null, pw, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
			success = scriptRunner.executeInShell();
			if (success)
				success = scriptRunner.monitorAndCleanUpShell(progressIndicator);
		} else {
			String phyloPyPrunerOptions = "--dir "+analysisFolderName + " --output " + outputFolderName  ;
			if (StringUtil.notEmpty(outgroupList))
				phyloPyPrunerOptions += " --outgroup " + outgroupList;
/*			if (kValue>0)
				phyloPyPrunerOptions +=  " -k  " + kValue;
			if (StringUtil.notEmpty(kScaling))
				phyloPyPrunerOptions +=  " -s  \'" + kScaling+"\'";
*/
			ExternalProcessManager externalProcessManager = new ExternalProcessManager(ownerModule, directoryPath, phyloPyPrunerPath, phyloPyPrunerOptions,"PhyloPyPruner", null, null, null, true, true, true, false);
			externalProcessManager.setStdOutFileName(ShellScriptRunner.stOutFileName);
			success = externalProcessManager.executeInShell();
			if (success) {
				success = externalProcessManager.monitorAndCleanUpShell(progressIndicator);
			} 
		}


		if (success) {
			if (progressIndicator.isAborted()) {
				ownerModule.logln("Stopped by user\n");
				return null;
			}
			progressIndicator.goAway();
			return outputDirectoryPath;
		}
		return null;

	}

	/*.................................................................................................................*/
	static Bits[] processOutputFiles(MesquiteProject project, String outputDirectoryPath,TreeVector trees, Taxa taxa, Bits[] flaggedTerminals) {
		if (flaggedTerminals==null || project==null)
			return null;
		String alignmentDirectoryPath = outputDirectoryPath+MesquiteFile.fileSeparator+ "output_alignments";

		File directory = new File(alignmentDirectoryPath);
		boolean foundFiles = false;
		if (directory.exists() && directory.isDirectory()) {
			String[] files = directory.list();
			for (int i=0; i<files.length; i++) { // going through the folders and finding the ace files
				if (files[i]!=null ) {
					String locusName = StringUtil.getFirstItem(files[i], "_pruned");
					CharacterData data = project.getCharacterMatrixByReference(null, locusName);
					int treeNumber = data.getNumberOfFirstLinkedTree(project);
					if (data!=null){ // we've found the matrix corresponding to this alignment
						String filePath = alignmentDirectoryPath + MesquiteFile.fileSeparator + files[i];
						String outputMatrix = MesquiteFile.getFileContentsAsString(filePath);
						Parser parser = new Parser(outputMatrix);
						Parser subParser = new Parser();
						subParser.setWhitespaceString("|");
						subParser.setPunctuationString(">");
						while (!parser.atEnd()) {
							String line = parser.getRawNextLine();
							if (StringUtil.notEmpty(line)) {
								subParser.setString(line);
								String token = subParser.getFirstToken();
								if (StringUtil.notEmpty(token) && token.equals(">")) {  // a header line
									foundFiles=true;
									token = subParser.getNextToken();  // this should be the taxon name
									int taxonNumber = taxa.getTaxonNumberFromName(token);
									if (treeNumber<flaggedTerminals.length && taxonNumber>=0 && taxonNumber<flaggedTerminals[treeNumber].getSize()) {
										flaggedTerminals[treeNumber].setBit(taxonNumber, false);
									}

								}
							}
						}
					}
					

				}
			}
		}
		if (!foundFiles)
			return null;
		return flaggedTerminals;
	}
	

	/*.................................................................................................................*/
	public static Bits[] storeFlaggedTerminals (MesquiteProject project, String outputDirectoryPath, TreeVector trees, Taxa taxa, int numTaxa) {
		int numTrees = trees.getNumberOfTrees();
		if (StringUtil.blank(outputDirectoryPath))
			return null;
		Bits[] flaggedTerminals = new Bits[numTrees];
		for (int i = 0; i<flaggedTerminals.length; i++) {
			flaggedTerminals[i]=new Bits(numTaxa);
			flaggedTerminals[i].setAllBits();   // have to set them then unset them if we find the sequence in the output alignment
		}
		return processOutputFiles(project, outputDirectoryPath, trees, taxa, flaggedTerminals);
	}

	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public static Bits[] getSequencesToRemoveFromRun(MesquiteModule ownerModule, TreeVector trees, String treeShrinkPath, boolean useSelectedTaxaAsOutgroups, String arguments, MesquiteBoolean userAborted){
		if (trees == null)
			return null;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		

		String outputFolderPath = runPhyloPyPruner(ownerModule, trees, treeShrinkPath, useSelectedTaxaAsOutgroups, arguments, userAborted);
		if (userAborted.getValue())
			return null;
		if (StringUtil.blank(outputFolderPath))
			return null;
		
		return storeFlaggedTerminals(ownerModule.getProject(), outputFolderPath+MesquiteFile.fileSeparator+"phylopypruner_output", trees, trees.getTaxa(), numTaxa);
		
	}

}
