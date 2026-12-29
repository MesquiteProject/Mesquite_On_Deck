/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ASTRAL3ConcordanceRunner;
/*~~  */


import java.util.Random;

import mesquite.lib.Debugg;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteModuleInfo;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.NameReference;
import mesquite.lib.ShellScriptUtil;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.ASTRALDocs.ASTRALDocs;
import mesquite.soga.lib.ASTRAL3ConcordanceResult;
import mesquite.soga.lib.ASTRALFromGeneTrees;
import mesquite.soga.lib.ASTRALLiaison;
import mesquite.soga.lib.SpeciesTreeGeneTreeAnalysis;

/* ======================================================================== */
public class ASTRAL3ConcordanceRunner extends MesquiteModule {  
	ASTRALLiaison liaison;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		liaison = new ASTRALLiaison(this, "ASTRAL3", "ASTRAL-III", false);
		loadPreferences();
		if (!MesquiteThread.isScripting()) {
			if ((StringUtil.blank(liaison.getASTRALPath()) || !MesquiteFile.fileOrDirectoryExists(liaison.getASTRALPath())) && !liaison.queryOptions())
				return false;
			storePreferences();
		}


	//	addMenuItem("ASTRAL 3...", new MesquiteCommand("chooseASTRAL", this));
		return true;
	}
	public String getURLString(){
		return ASTRALLiaison.getDocsPath();
	}
	public void endJob(){
		storePreferences();
		super.endJob();
	}
	/*.................................................................................................................*/
	public String getName() {
		return "ASTRAL3 Concordance Runner";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Uses a tree and a block of gene trees to do an ASTRAL3 concordance analysis";
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if (liaison != null)
			liaison.processSingleXMLPreference(tag, content);


		super.processSingleXMLPreference(tag, content);
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		String lPref = super.preparePreferencesForXML();
		if (lPref == null)
			lPref = "";
		return lPref+liaison.preparePreferencesForXML();
	}
	/*.................................................................................................................*/
	public void queryLocalOptions () {
		if (liaison.queryOptions())
			storePreferences();
	}
	/*.................................................................................................................*/
	//	TreeVector geneTrees = null;
	//	DNAData data = null;
	//	Taxa taxa = null;
	//	Tree speciesTree = null;
	//	boolean singleGeneTreeBlock = false;
	//	boolean singleMatrix = false;



	/*boolean useBuiltInIfAvailable = true;
	String builtinVersion;
	String astralPath = ""; 
	String alternativeManualPath ="";
	JLabel gtLabel, cmLabel;
	public boolean queryOptions() {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Location of ASTRAL3",buttonPressed); 

		AppChooser appChooser = new AppChooser("ASTRAL-III", "ASTRAL-III", useBuiltInIfAvailable, alternativeManualPath);
		appChooser.addToDialog(dialog);
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			astralPath = StringUtil.protectFilePath(appChooser.getPathToUse());
			alternativeManualPath = appChooser.getManualPath(); //for preference writing
			useBuiltInIfAvailable = appChooser.useBuiltInExecutable(); //for preference writing
			builtinVersion = appChooser.getVersion(); //for informing user; only if built-in
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	/* ................................................................................................................. *
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getTreeSource", treeSourceTask);
		return temp;
	}	
	/* ................................................................................................................. *
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Choose the copy of IQ-TREE used", null, commandName, "chooseASTRALTree")) {
			queryOptions();
		}
		

		else
			return super.doCommand(commandName, arguments, checker);
	}
/**/

	boolean treeIsComplete(Tree speciesTree){
		Taxa taxa = speciesTree.getTaxa();
		for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
			if (!speciesTree.taxonInTree(kt))
				return false;
		}
		return true;
	}
	/*.................................................................................................................*
	protected String executionCommand(String ASTRALPath) {
		String command = "java -jar " +StringUtil.protectFilePath(ASTRALPath);
		return command;
	}
	protected String executionArguments(String geneTreesPath, String outputPath) {
		String command = "  -i " + geneTreesPath+ " -t 8 " + " -o " + outputPath;
		return command;
	}


	/*.................................................................................................................*/
	public ASTRAL3ConcordanceResult[] doASTRAL3(Tree speciesTree, TreeSource treeSourceTask, ProgressIndicator progIndicator){  //returns the annotated tree
		Taxa taxa = speciesTree.getTaxa();
		if (StringUtil.blank(liaison.getASTRALPath())){
			if (!liaison.queryOptions())
				return null;
		}

		treeSourceTask.setPreferredTaxa(taxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(taxa);
		if (numGTrees==0)
			return null;
		String rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		if (progIndicator != null) progIndicator.setText("Writing trees for ASTRAL=III");
		if (progIndicator != null) progIndicator.toFront();
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(taxa, itr);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>2){
				outputBuffer.append(geneTree.writeTreeByT0Names(true)); 
				outputBuffer.append(StringUtil.lineEnding());
			}
		}
		MesquiteFile.putFileContents(rootDir + unique+"genes.tre", outputBuffer,false);
		outputBuffer.setLength(0);
		outputBuffer.append(((MesquiteTree)speciesTree).writeTreeByT0Names(true));
		outputBuffer.append(StringUtil.lineEnding());
		MesquiteFile.putFileContents(rootDir + unique+"species.tre", outputBuffer,false);
		String scriptPath = rootDir + "astralScipt" + unique + ".bat";
		String outputTreFilePath = rootDir + unique + "output.tre";


		String script = ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		
		// ##### COMMANDS ##################
		// #### java -jar astral.jar -q [file with species tree] -i [file with gene trees] -t 2 -o [name of output file with annotated species tree]
		String command ="java -jar " +StringUtil.protectFilePath(liaison.getASTRALPath());
		command += " -q " + unique+"species.tre" + " -i " +  unique+"genes.tre" + " -t 2 -o " + unique + "output.tre ";
		// ############################

		script +=  command + " 2> " +unique + "Astral.log" + "\n";

		boolean showScript = false;
		if (showScript){
		logln("Script used to run ASTRAL-III:\n-----------------------------------------------------");
		logln(script);
		logln("-----------------------------------------------------");
		}

		MesquiteFile.putFileContents(scriptPath, script, false);
		logln("Sending gene trees to ASTRAL for analysis.");
		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Running ASTRAL=III");
		if (progIndicator != null) progIndicator.toFront();
		boolean success = ShellScriptUtil.shellScriptNoError ==ShellScriptUtil.executeAndWaitForShell(scriptPath);
		if (progIndicator != null) progIndicator.increment();
		if (success){
			if (progIndicator != null) progIndicator.setText("Harvesting results from ASTRAL-III");
			if (!MesquiteFile.fileExists(outputTreFilePath)) {
				logln("ASTRAL results not found.");
				if (!MesquiteTrunk.developmentMode)
					showSupportDirectory();
				return null;
			}
			logln("Harvesting results from ASTRAL-III.");
			MesquiteFile outputTreFile = new MesquiteFile();
			outputTreFile.setPath(outputTreFilePath);

			TreeVector treeVector = null;
			if (outputTreFile.openReading()) {
				/* ######### HARVESTING ############################## */
				if (progIndicator != null) progIndicator.increment();
				if (progIndicator != null) progIndicator.setText("Harvesting results from ASTRAL-III");
				treeVector = TreeUtil.readNewickTreeFile(outputTreFile, null, taxa, true, true, null, "@newickDialect.ASTRAL", "ASTRAL");
				if (treeVector == null){
					outputTreFile.closeReading();
					showSupportDirectory();
					logln("No ASTRAL results recovered from file " + outputTreFile);
					return null;
				}
				else if (treeVector.size()>1){
					outputTreFile.closeReading();
					showSupportDirectory();
					logln("ASTRAL returned multiple trees, whichit shouldn't have");
					return null;
				}
				outputTreFile.closeReading();
				MesquiteTree treeFromAstral = (MesquiteTree)treeVector.getTree(0);
				int[] nodeCorrespondences = TreeUtil.getNodeCorrespondenceWithOther(treeFromAstral, speciesTree);
				ASTRAL3ConcordanceResult[] results = new ASTRAL3ConcordanceResult[speciesTree.getNumNodeSpaces()];

				parseStats(treeFromAstral, treeFromAstral.getRoot(), nodeCorrespondences, results);

				/* ######################################### HARVESTED */

				logln("ASTRAL results harvested.");

				if (!MesquiteTrunk.developmentMode)
					deleteSupportDirectory(); 
				if (progIndicator != null) progIndicator.increment();

				return results;
			}
		}
		showSupportDirectory();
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
	NameReference q1NR = NameReference.getNameReference("q1");
	NameReference q2NR = NameReference.getNameReference("q2");
	NameReference q3NR = NameReference.getNameReference("q3");

	void parseStats(MesquiteTree importedTree, int node, int[] nodeCorrespondences, ASTRAL3ConcordanceResult[] results) {
		int correspondingNodeInSpeciesTree = nodeCorrespondences[node];
		if (correspondingNodeInSpeciesTree>0){
			ASTRAL3ConcordanceResult r = new ASTRAL3ConcordanceResult();
			r.q1 = importedTree.getAssociatedDouble(q1NR, node);
			r.q2 = importedTree.getAssociatedDouble(q2NR, node);
			r.q3 = importedTree.getAssociatedDouble(q3NR, node);
			results[correspondingNodeInSpeciesTree] = r;
		}


		for (int d = importedTree.firstDaughterOfNode(node); importedTree.nodeExists(d); d = importedTree.nextSisterOfNode(d))
			parseStats(importedTree, d, nodeCorrespondences, results);

	}
/*
	public void processSingleXMLPreference (String tag, String content) {
		if ("alternativeManualPath".equalsIgnoreCase(tag)) 
			alternativeManualPath = content;
		else if ("useBuiltInIfAvailable".equalsIgnoreCase(tag)) 
			useBuiltInIfAvailable = MesquiteBoolean.fromTrueFalseString(content);
		else if ("iqTreePath".equalsIgnoreCase(tag)) 
			astralPath = content;
	}
	/*.................................................................................................................*
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		if (!StringUtil.blank(alternativeManualPath))
			StringUtil.appendXMLTag(buffer, 2, "alternativeManualPath", alternativeManualPath);  
		StringUtil.appendXMLTag(buffer, 2, "useBuiltInIfAvailable", useBuiltInIfAvailable);  
		if (!StringUtil.blank(astralPath))
			StringUtil.appendXMLTag(buffer, 2, "iqtreePath", astralPath);  
		return buffer.toString();
	}
*/

	public Class getDutyClass() {
		return ASTRAL3ConcordanceRunner.class;
	}




}


