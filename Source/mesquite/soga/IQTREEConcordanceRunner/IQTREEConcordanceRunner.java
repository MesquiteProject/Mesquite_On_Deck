/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.IQTREEConcordanceRunner;
/*~~  */


import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Label;
import java.awt.Panel;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

import javax.swing.JLabel;

import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.externalCommunication.lib.AppChooser;
import mesquite.lib.*;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.duties.MatrixSourceCoord;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.duties.TreeWindowAssistantA;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.duties.TreesManager;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.lib.IQTConcordanceResult;
import mesquite.soga.lib.IQTREEUtils;
import mesquite.zephyr.lib.ZephyrUtil;

/* ======================================================================== */
public class IQTREEConcordanceRunner extends MesquiteModule {  
	MatrixSourceCoord characterSourceTask;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		characterSourceTask = (MatrixSourceCoord) hireNamedEmployee(MatrixSourceCoord.class, "#CharMatrixCoordIndep", DNAState.class);
		if (characterSourceTask == null)
			return sorry(getName() + " couldn't start because no source of matrix was obtained.");
		if (StringUtil.blank(iqTreePath) || !MesquiteFile.fileOrDirectoryExists(iqTreePath)){
			if (!queryOptions())
				return false;
		}
		addMenuItem("IQ-TREE Location...", new MesquiteCommand("chooseIQTree", this));
		return true;
	}


	/*.................................................................................................................*/
	public String getName() {
		return "IQ-TREE Concordance Runner";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Uses a tree, a block of gene trees, and a concatenated matrix to do an IQ-TREE concordance analysis";
	}
	/*.................................................................................................................*/
	//	TreeVector geneTrees = null;
	//	DNAData data = null;
	//	Taxa taxa = null;
	//	Tree speciesTree = null;
	//	boolean singleGeneTreeBlock = false;
	//	boolean singleMatrix = false;



	boolean useBuiltInIfAvailable = true;
	String builtinVersion;
	String iqTreePath = ""; 
	String alternativeManualPath ="";
	JLabel gtLabel, cmLabel;
	public boolean queryOptions() {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Location of IQ-TREE",buttonPressed); 

		AppChooser appChooser = new AppChooser("IQ-TREE", "IQ-TREE", useBuiltInIfAvailable, alternativeManualPath);
		appChooser.addToDialog(dialog);
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			iqTreePath = appChooser.getPathToUse();
			
			alternativeManualPath = appChooser.getManualPath(); //for preference writing
			useBuiltInIfAvailable = appChooser.useBuiltInExecutable(); //for preference writing
			builtinVersion = appChooser.getVersion(); //for informing user; only if built-in
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getMatrixSource", characterSourceTask);
		return temp;
	}	
	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Choose the copy of IQ-TREE used", null, commandName, "chooseIQTree")) {
			queryOptions();
		}
		else if (checker.compare(this.getClass(), "Gets the matrix source task", null, commandName, "getMatrixSource")) {
			return characterSourceTask;
		}

		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}


	boolean treeIsComplete(Tree speciesTree){
		Taxa taxa = speciesTree.getTaxa();
		for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
			if (!speciesTree.taxonInTree(kt))
				return false;
		}
		return true;
	}

	/*.................................................................................................................*/
	public String getParametersText(){
		return "Using --scf option (parsimony) in IQ-TREE";
	}

	/*.................................................................................................................*/
	public IQTConcordanceResult[] doIQTCA(Tree speciesTree, TreeSource treeSourceTask, ProgressIndicator progIndicator){
		Taxa taxa = speciesTree.getTaxa();
		String rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		treeSourceTask.setPreferredTaxa(taxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(taxa);
		MCharactersDistribution matrix = characterSourceTask.getCurrentMatrix(taxa);
		if (matrix == null)
			return null;
		DNAData data = (DNAData)matrix.getParentData();
		if (progIndicator != null) progIndicator.setText("Writing trees for IQ-TREE");
		if (progIndicator != null) progIndicator.toFront();
		//getting gene trees
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		MesquiteTree clone = new MesquiteTree(taxa);
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(taxa, itr);
			clone.setToClone(geneTree);
			clone.pruneTaxaNotInCommon((MesquiteTree)speciesTree, false);
			if (clone.numberOfTerminalsInClade(clone.getRoot())>3){
				outputBuffer.append(clone.writeTreeByT0Names(true));
				outputBuffer.append(";");
				outputBuffer.append(StringUtil.lineEnding());
			}
		}
		//write gene trees to file
		String geneTreeFileName = unique+"genes.tre";
		MesquiteFile.putFileContents(rootDir + geneTreeFileName, outputBuffer,false);
		//write species tree to file
		outputBuffer.setLength(0);
		String speciesTreeFileName = unique+"species.tre";
		outputBuffer.append(speciesTree.writeTreeByT0Names(true));
		outputBuffer.append(";");
		MesquiteFile.putFileContents(rootDir + speciesTreeFileName, outputBuffer,false);

		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Cloning matrix for IQ-TREE");
		//write matrix to file
		CategoricalData useData = data;
		boolean dataIsCloned = false;
		if (!treeIsComplete(speciesTree)){
			useData = (CategoricalData)data.cloneData();
			dataIsCloned = true;
			for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
				if (!speciesTree.taxonInTree(kt)){
					useData.setToInapplicable(kt);
				}
			}
		}
		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Writing matrix for IQ-TREE");
		if (progIndicator != null) progIndicator.toFront();
		String matrixFileName = unique+"matrix.nex";
		NEXUSFileUtil.writeNEXUSFile(taxa, rootDir,matrixFileName, rootDir, useData, true, true, false, false, false, false, false);

		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Running IQ-TREE");
		if (progIndicator != null) progIndicator.toFront();
		//building script
		String scriptPath = rootDir + "iqtreeScript" + unique + ".bat";

		// ##### COMMANDS ##################
		// #### iqtree3 -t [file with species tree] --gcf [file with gene trees] -s [file with concatenated matrix] --scf 100 --prefix [output file prefix]
		String script = ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		script +=StringUtil.protectFilePath( iqTreePath) + " -t " + rootDir + speciesTreeFileName +" --gcf " + geneTreeFileName + " -s " + matrixFileName +" --scf 100 --prefix out"+ unique;
		script +=  " 2> " +unique + "IQTree.log" + "\n";
		// ############################

		boolean showScript = false;
		if (showScript){
			logln("Script used to run IQ-TREE:\n-----------------------------------------------------");
			logln(script);
			logln("-----------------------------------------------------");
		}


		MesquiteFile.putFileContents(scriptPath, script, false);
		//running script
		log("Sending information to IQ-TREE for concordance analysis");
		boolean success = ShellScriptUtil.shellScriptNoError ==ShellScriptUtil.executeAndWaitForScriptInExplicitDefaultShell(scriptPath);
		logln(".");
		boolean success2 = false;
		if (progIndicator != null) 	progIndicator.increment();
		if (success){
			/* ######### HARVESTING ############################## */
			if (progIndicator != null) progIndicator.setText("Harvesting results from IQ-TREE");
			IQTConcordanceResult[] results = new IQTConcordanceResult[speciesTree.getNumNodeSpaces()];
			logln("IQ-TREE finished; harvesting results.");
			String outputBranchFilePath = rootDir + "out" + unique + ".cf.branch";
			if (!MesquiteFile.fileExists(outputBranchFilePath) && !MesquiteTrunk.developmentMode) {
				deleteSupportDirectory();
			}
			MesquiteFile outputBranchFile = new MesquiteFile();
			outputBranchFile.setPath(outputBranchFilePath);
			success2 = false;
			if (outputBranchFile.openReading()) {
				SimpleNamesTaxonNamer taxonNamer = new SimpleNamesTaxonNamer();
				TreeVector trees = TreeUtil.readNewickTreeFile(outputBranchFile, null, taxa, true, true, taxonNamer, "@newickDialect.IQTREE", "IQTREE");
				outputBranchFile.closeReading();
				if (trees != null) {
					//MesquiteFile file = getProject().getHomeFile();
					//trees.addToFile(file,getProject(),(TreesManager)findElementManager(TreeVector.class));
					String statsFileName = "out" + unique + ".cf.stat";
					if (MesquiteFile.fileExists(rootDir + statsFileName)) {
						MesquiteTree tree = (MesquiteTree)trees.getTree(0);
						String[][] table = MesquiteFile.getTabDelimitedTextFile(rootDir + statsFileName, false, true);
						if (table != null && table.length > 0){
							int[] nodeCorrespondences = TreeUtil.getNodeCorrespondenceWithOther(tree, speciesTree);

							parseStats(tree, tree.getRoot(), nodeCorrespondences, table, results);

							success2 = true;
						}
					}
					if (!success2)
						alert("The .stat file was not found. In order to read the IQ-TREE concordance analysis output properly, please read in the .branch file, and make sure the corresponding .stat file is in the same directory with it.");
				}
			}
			/* ######################################### HARVESTED */
			if (progIndicator != null) progIndicator.increment();
			if (success2){
				logln("IQ-TREE results harvested.");
				if (progIndicator != null) progIndicator.setText("IQ-Tree finished and results harvested.");
				if (!MesquiteTrunk.developmentMode)
					deleteSupportDirectory(); 
				if (dataIsCloned)
					useData.dispose();
				return results;
			}
			else {
				alert("Something went wrong with running IQ-TREE");
				showSupportDirectory();
			}
			if (progIndicator != null) progIndicator.increment();
		}
		else {
			alert("Something went wrong with running IQ-TREE");
			showSupportDirectory();
		}
		if (dataIsCloned)
			useData.dispose();

		return null;
	}
	private static int findRow(String nodeLabel, String[][] table){
		if (nodeLabel != null)
			for (int r = 1; r< table.length; r++){
				if (table[r] != null && table[r].length>0){
					String rowLabel = table[r][0];
					if (nodeLabel.equals(rowLabel))
						return r;
				}
			}
		return -1;
	}
	/*-----------------------------------------*/
	void parseStats(MesquiteTree importedTree, int node, int[] nodeCorrespondences, String[][] table, IQTConcordanceResult[] results) {
		String nodeLabel = importedTree.getNodeLabel(node);
		int row = findRow(nodeLabel, table);
		if (row>=0){
			int correspondingNodeInSpeciesTree = nodeCorrespondences[node];
			results[correspondingNodeInSpeciesTree] = new IQTConcordanceResult(table[row], table[0]);

		}
		for (int d = importedTree.firstDaughterOfNode(node); importedTree.nodeExists(d); d = importedTree.nextSisterOfNode(d))
			parseStats(importedTree, d, nodeCorrespondences, table, results);

	}

	public void processSingleXMLPreference (String tag, String content) {
		if ("alternativeManualPath".equalsIgnoreCase(tag)) 
			alternativeManualPath = content;
		else if ("useBuiltInIfAvailable".equalsIgnoreCase(tag)) 
			useBuiltInIfAvailable = MesquiteBoolean.fromTrueFalseString(content);
		else if ("iqTreePath".equalsIgnoreCase(tag)) 
			iqTreePath = content;
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		if (!StringUtil.blank(alternativeManualPath))
			StringUtil.appendXMLTag(buffer, 2, "alternativeManualPath", alternativeManualPath);  
		StringUtil.appendXMLTag(buffer, 2, "useBuiltInIfAvailable", useBuiltInIfAvailable);  
		if (!StringUtil.blank(iqTreePath))
			StringUtil.appendXMLTag(buffer, 2, "iqtreePath", iqTreePath);  
		return buffer.toString();
	}


	public Class getDutyClass() {
		return null;
	}




}


