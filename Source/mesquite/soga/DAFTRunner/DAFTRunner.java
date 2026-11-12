/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DAFTRunner;
/*~~  */


import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.Vector;

import mesquite.lib.*;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.soga.lib.ArcQuartetRecord;
import mesquite.soga.lib.DAFTResult;
import mesquite.soga.lib.SogaLegend;

/* ======================================================================== */
public class DAFTRunner extends MesquiteModule implements ActionListener {  
	TreeSource treeSourceTask;
	//String pathAdditions = "/usr/local/bin:/opt/anaconda3/bin/";
	String daftPath = "";
	boolean DAFTinProgress = false;
	int numThreads = 1;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		treeSourceTask= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		if (treeSourceTask == null)
			return false;
		loadPreferences();

		addMenuItem("DAFT Location...", new MesquiteCommand("querySettings", this));
		if (StringUtil.blank(daftPath))
			if (!querySettings())
				return false;
		return true;
	}
	/*.................................................................................................................*/


	
	SingleLineTextField daftDirField;
	boolean querySettings(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "DAFT settings",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		daftDirField = dialog.addTextField ("Folder with DAFT", daftPath, 60, true);
		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		programBrowseButton.setActionCommand("programBrowse");

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			daftPath = daftDirField.getText();
			if (!daftPath.endsWith(MesquiteFile.fileSeparator))
				daftPath += MesquiteFile.fileSeparator;

			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("programBrowse")) {
			String daftDirectoryTemp = MesquiteFile.chooseDirectory("Choose folder with DAFT:", daftPath);
			if (!StringUtil.blank(daftDirectoryTemp)) {
				daftPath = daftDirectoryTemp;
				if (daftDirField != null)
					daftDirField.setText(daftPath);
			}
		} 
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getTreeSource", treeSourceTask);
		return temp;
	}	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "daftPath", StringUtil.tokenize(daftPath));  
		//StringUtil.appendXMLTag(buffer, 2, "pathAdditions", StringUtil.tokenize(pathAdditions));  
		//	StringUtil.appendXMLTag(buffer, 2, "numThreads ", numThreads);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		//	if ("pathAdditions".equalsIgnoreCase(tag))
		//		pathAdditions = parser.getFirstToken(content);
		if ("daftPath".equalsIgnoreCase(tag))
			daftPath = parser.getFirstToken(content);
		//	if ("numThreads".equalsIgnoreCase(tag))
		//		numThreads = MesquiteInteger.fromString(content);
	}
	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {

		if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "querySettings")) {
			if (querySettings()){
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Gets the tree source task", null, commandName, "getTreeSource")) {
			return treeSourceTask;
		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	public Class getDutyClass() {
		return DAFTRunner.class;
	}

	public String getName() {
		return "DAFT runner";
	}

	public String getExplanation() {
		return "Runs DAFT";
	}

	String getTreeString(MesquiteTree tree){
		return tree.writeTreeByT0Names(true);
	}


	ExternalProcessManager externalProcessManager;
	DAFTThread thread;
	MesquiteCommand returnedCommand;
	String rootDir;
	String visibleFolder = "";
	boolean showFolderAfter = false;
	MesquiteTree speciesTree;
	long startTime = 0;

	/* returns file path to results of DAFT */
	public boolean runDAFT(MesquiteTree speciesTree, MesquiteCommand returnedCommand, boolean moveToVisibleFolder, boolean showFolderAfter, ProgressIndicator progIndicator, SogaLegend legend){
		if (speciesTree == null)
			return false;
		this.speciesTree = speciesTree;
		if (speciesTree.hasPolytomies(speciesTree.getRoot())){
			logln("The species/concatenated tree must be dichotomously branching");
			return false;
		}
		if (StringUtil.blank(daftPath) || daftPath.length()<4 || !MesquiteFile.fileOrDirectoryExists(daftPath)){
			if (!querySettings())
				return false;
			if (StringUtil.blank(daftPath) || daftPath.length()<4){
				alert("The path to DAFT is not set. Please use the DAFT Location menu item.");
				return false;
			}
			else if ( !MesquiteFile.fileOrDirectoryExists(daftPath)){
				alert("The path to DAFT appears to be set incorrectly. Please use the DAFT Location menu item.");
			return false;
			}
		}
	
		results = null;
		this.showFolderAfter = showFolderAfter;
		/*	if (!PythonUtil.python3Available())
			PythonUtil.pythonSettings(this);
		if (!PythonUtil.python3Available())
			return null; */
		/*
python3 /Users/wmaddisn/git/DAFT/DAFT_Significance.py \
  --sp "(A,(((W,V),(B,U)),((((K,L),(M,N)),(J,((E,(D,H)),((C,I),(G,F))))),(T,(S,(O,((Q,R),P)))))));" \
  --gt "test_data.csv" \
  --output "output" \
  --sibling 1 \
  --excel 1 \
  --direction 1
		 */
		this.returnedCommand = returnedCommand;
		Taxa taxa = speciesTree.getTaxa();
		rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		if (moveToVisibleFolder)
			visibleFolder = MesquiteFileUtil.createDirectoryForFiles(this, MesquiteFileUtil.BESIDE_HOME_FILE, "DAFTAnalysis", "-");
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		/*/TEMP ======
		rootDir = daftPath;*/
		unique = "";
		//==============*/
		startTime = System.currentTimeMillis();

		MesquiteFile.clearDirectory(rootDir);

		if (progIndicator != null) progIndicator.setText("Writing gene trees");
		int useableTrees = 0;
		int unuseableTrees = 0;
		//Writing file of gene trees
		treeSourceTask.setPreferredTaxa(taxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(taxa);
		legend.setParamsText(treeSourceTask.getParameters());
		legend.repaint();
		if (progIndicator != null) progIndicator.toFront();
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		boolean useCSVtree = false;
		if (useCSVtree)
			outputBuffer.append("gt" + StringUtil.lineEnding());
		boolean unuseableFound = false;
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(taxa, itr);
			MesquiteTree geneTreeClone = geneTree.cloneTree();
			for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
				if (!speciesTree.taxonInTree(kt) && geneTreeClone.taxonInTree(kt)){
					geneTreeClone.deleteClade(geneTreeClone.nodeOfTaxonNumber(kt), false);
				}
			}
			geneTreeClone.deassignAllBranchLengths(false);
			//now see if rooting is consistent with species tree. 
			boolean useGeneTree = false;
			//get smaller daughter of species tree
			int firstDaughter = speciesTree.firstDaughterOfNode(speciesTree.getRoot());
			int secondDaughter = speciesTree.nextSisterOfNode(firstDaughter);
			int outgroup = firstDaughter;
			if (speciesTree.numberOfTerminalsInClade(firstDaughter)>speciesTree.numberOfTerminalsInClade(secondDaughter))
				outgroup = secondDaughter;
			Bits outgroupSpecies = speciesTree.getTerminalTaxaAsBits(outgroup);
			//reroot gene tree via those taxa

			int result = geneTreeClone.rerootWithOutgroups( outgroupSpecies, false);
			useGeneTree = outgroupSpecies != null && (result == 0 || result == 1);

			if (useGeneTree){
				useableTrees++;
				if (useCSVtree)
					outputBuffer.append("\"");
				outputBuffer.append(getTreeString(geneTreeClone)+ ";"); 
				if (useCSVtree)
					outputBuffer.append("\"");
				outputBuffer.append(StringUtil.lineEnding());
			}
			else {
				if (unuseableFound)
					log("Unuseable trees ");
				unuseableTrees++;
				log(" " + (itr+1));
				/*if (outgroupSpecies == null)
					logln("no outgroups found");
				else {
					logln("Gene tree " + itr + " " + outgroupSpecies.getListOfBitsOn(0));
					}
				 */
				//logln("Gene tree " + geneTree.getName() + " could not be used because it can't be rerooted in a way consistent enough with the species tree for DAFT's use.");
			}
		}
		if (unuseableFound)
			logln("");
		logln("\n" + useableTrees + " useable gene trees and " + unuseableTrees + " unuseable gene trees.");
		if (useableTrees == 0){
			logln("No useable gene trees were found.");
			return false;
		}
		MesquiteFile.putFileContents(rootDir+"genes.tre", outputBuffer,false);

		//Writing file with the species tree
		String spTree = "\"" + getTreeString(speciesTree) +  ";\"";

		//Writing file with the outgroup
		//	MesquiteFile.putFileContents(uniquePath+"Out.txt", "t" + outgroup,false);


		String script = "#!/bin/bash\n";

		MesquiteFile.deleteDirectory(MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite/"));
		MesquiteFile.deleteDirectory(MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite_corrected/"));
		MesquiteFile.deleteDirectory(MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite_direction/"));
		MesquiteFile.deleteDirectory(MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite_direction_corrected/"));


		// ##### COMMANDS ##################
		script += ShellScriptUtil.getChangeDirectoryCommand(daftPath) + "\n";
		String command = "daft-test ";
		String argumentFilePath = rootDir;
		command += " --sp " + spTree;
		command += " --gt " + StringUtil.protectFilePathForCommandLine(argumentFilePath+"genes.tre");
		command += " --verbose 1 ";
		command += " --sibling 1 ";
		command += " --excel 1 ";
		command += " --mesquite 1 ";
		// #### daft-test  --sp [species tree as newick string] --gt [file with gene trees] --verbose 1  --sibling 1  --excel 1  --mesquite 1  --output "fromMesquite" --direction 0  1> '/Users/wmaddisn/Mesquite_Support_Files/Mesquite_Prefs/temp/temp01a1d0f72fc7/DAFTRunner1943/DAFT.log' 2> '/Users/wmaddisn/Mesquite_Support_Files/Mesquite_Prefs/temp/temp01a1d0f72fc7/DAFTRunner1943/DAFT-error.log'
		script += command + " --output \"fromMesquite\" --direction 0 " + " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFT.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFT-error.log") + "\n";
		// #### daft-test  --sp [species tree as newick string] --gt [file with gene trees] --verbose 1  --sibling 1  --excel 1  --mesquite 1  --output "fromMesquite_corrected" --direction 0 --correct 1  1> '/Users/wmaddisn/Mesquite_Support_Files/Mesquite_Prefs/temp/temp01a1d0f72fc7/DAFTRunner1943/DAFTcorrected.log' 2> '/Users/wmaddisn/Mesquite_Support_Files/Mesquite_Prefs/temp/temp01a1d0f72fc7/DAFTRunner1943/DAFTcorrected-error.log'
		script += command + " --output \"fromMesquite_corrected\" --direction 0 --correct 1 " +  " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTcorrected.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTcorrected-error.log") + "\n";
		// #### daft-test  --sp [species tree as newick string] --gt [file with gene trees] --verbose 1  --sibling 1  --excel 1  --mesquite 1  --output "fromMesquite_direction" --direction 1 --correct 0 1> '/Users/wmaddisn/Mesquite_Support_Files/Mesquite_Prefs/temp/temp01a1d0f72fc7/DAFTRunner1943/DAFTdirection.log' 2> '/Users/wmaddisn/Mesquite_Support_Files/Mesquite_Prefs/temp/temp01a1d0f72fc7/DAFTRunner1943/DAFTdirection-error.log'
		script += command + " --output \"fromMesquite_direction\" --direction 1 --correct 0" +  " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection-error.log") + "\n";
		// ############################

		
		//script += command + " --output \"fromMesquite_direction_corrected\" --direction 1 --correct 1" +  " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection_corrected.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection_corrected-error.log") + "\n";
		boolean showScript = false;
		if (showScript){
			logln("Script used to run DAFT:\n-----------------------------------------------------");
		logln(script);
		logln("-----------------------------------------------------");
		}
		String scriptPath = rootDir + "DAFTScript" + unique + ".bat";
		MesquiteFile.putFileContents(scriptPath, script, false);

		if (progIndicator != null) progIndicator.toFront();
		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Starting DAFT");

		//showSupportDirectory();
		DAFTinProgress	= true;
		thread = new DAFTThread(this, scriptPath);
		thread.start();
		DAFTLogMonitorThread monitorThread = new DAFTLogMonitorThread(this, rootDir, progIndicator);
		monitorThread.start();

		//TEMP
		return true;
	}
	/* ============================================================= */
	DAFTResult[] results;  
	public DAFTResult[] getDAFTResults(){
		return results;
	}
	/* ============================================================= */

	NameReference labelNR = NameReference.getNameReference("label");
	int findNodeWithLabel(MesquiteTree tree, int node, long label){
		if (label == -1)
			return -1;
		long labelHere =  tree.getAssociatedLong(labelNR, node);
		if (labelHere == label)
			return node;

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			int nfound = findNodeWithLabel(tree, d, label);
			if (nfound>=0)
				return nfound;
		}
		return -1;
	}
	/* ============================================================= */
	DAFTResult findResult(int testLineage, int focalLineage, DAFTResult[] tempResults){
		DAFTResult result = null;
		for (int i = 0; i<tempResults.length && result == null; i++){
			DAFTResult iResult = tempResults[i];
			if ((iResult.focalLDAFT == focalLineage && iResult.testLDAFT == testLineage) || (iResult.focalLDAFT == testLineage && iResult.testLDAFT == focalLineage))
				result = iResult;
		}
		return result;
	}


	/* ============================================================= */
	void recordNNI(int testLineageDAFT, int focalLineageDAFT, DAFTResult[] tempResults, int numNNI){
		DAFTResult result = findResult(testLineageDAFT, focalLineageDAFT, tempResults);
		if (result == null){
			Debugg.errln("NOT FOUND recordNNI: test " + testLineageDAFT + " focal " + focalLineageDAFT + " (" + numNNI + ")");
			return;
		}
		result.numNNI = numNNI;

	}
	/* ============================================================= */
	boolean recordTreeAndDirections(MesquiteTree spT, MesquiteTree spTWL, int[] mapDAFTSpTreeToSpeciesTree, int sigPair1, int sigPair2, int receiverDAFT, int donorDAFT, int conclusion, DAFTResult[] tempResults, int numNNI){
		DAFTResult result = findResult(sigPair1, sigPair2, tempResults);
		if (result == null){
			Debugg.errln("NOT FOUND: sigPair1 " + sigPair1 + " sigPair2 " + sigPair2 + " (" + numNNI + ")");
			return false;
		}

		// NODE NUMBER TRANSLATION =======================
		//Here we are converting to Mesquite's node and taxon numbering
		int focalLineageSTWLNode = findNodeWithLabel(spTWL, spTWL.getRoot(), result.focalLDAFT);
		int testLineageSTWLNode = findNodeWithLabel(spTWL, spTWL.getRoot(), result.testLDAFT);
		int uncleLSTWLNode = findNodeWithLabel(spTWL, spTWL.getRoot(), result.uncleLDAFT);
		int siblingLSTWLNode = findNodeWithLabel(spTWL, spTWL.getRoot(), result.siblingLDAFT);
		int receiverSTWLNode = findNodeWithLabel(spTWL, spTWL.getRoot(), receiverDAFT);
		int donorSTWLNode = findNodeWithLabel(spTWL, spTWL.getRoot(), donorDAFT);
		result.focal = mapDAFTSpTreeToSpeciesTree[focalLineageSTWLNode]; //spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), focalLineage)));
		result.test = mapDAFTSpTreeToSpeciesTree[testLineageSTWLNode]; //spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), testLineage)));
		result.uncle = mapDAFTSpTreeToSpeciesTree[uncleLSTWLNode]; //spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), result.uncleL)));
		result.sibling = mapDAFTSpTreeToSpeciesTree[siblingLSTWLNode]; //spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), result.siblingL)));
		result.receiverNode = mapDAFTSpTreeToSpeciesTree[receiverSTWLNode]; //spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), receiver)));
		result.donorNode = mapDAFTSpTreeToSpeciesTree[donorSTWLNode]; //spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), donor)));
		/*Debugg.errln("############====NNI " + numNNI +"\n##DAFT nodes result.focalLDAFT " + result.focalLDAFT + " result.testLDAFT " + result.testLDAFT);
		Debugg.errln("##DAFT nodes receiverDAFT  " + receiverDAFT + " donorDAFT " + donorDAFT);
		Debugg.errln("##DAFT nodes uncleLDAFT  " + result.uncleLDAFT + " siblingLDAFT " + result.siblingLDAFT);

		Debugg.errln("##STWL nodes focalLineageSTWLNode  " + focalLineageSTWLNode + " testLineageSTWLNode " + testLineageSTWLNode);
		Debugg.errln("##STWL nodes receiverSTWLNode  " + receiverSTWLNode + " donorSTWLNode " + donorSTWLNode);
		Debugg.errln("##STWL nodes uncleLSTWLNode  " + uncleLSTWLNode + " siblingLSTWLNode " + siblingLSTWLNode);

		Debugg.errln("##Mesquite nodes  result.focal " + result.focal + " result.test " + result.test);
		Debugg.errln("##Mesquite nodes  result.receiverNode " + result.receiverNode + " result.donorNode " + result.donorNode);
		Debugg.errln("##Mesquite nodes  result.uncle " + result.uncle + " result.sibling " + result.sibling);
		 */
		//======================= NODE NUMBER TRANSLATION DONE

		if (numNNI>=0)
			result.numNNI = numNNI;
		result.conclusion = conclusion;
		result.confirmed = true;
		//Debugg.errln("====>>>CONF " + result.toString());
		return true;
	}

	/* ============================================================= */
	void resultsReturned(){
		if (speciesTree == null){
			logln("DAFT calculations done but species tree seems to have walked away.");
		}
		if (thread.status == -1){
			logln("DAFT calculations failed.");
		}
		String testResultsFilePath = MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite/DAFT_Test_fromMesquite.txt");
		String testResultsCorrectedFilePath = MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite_corrected/DAFT_Test_fromMesquite_corrected.txt");
		String directionFilePath = MesquiteFile.composePath(daftPath,"DAFT_results_fromMesquite_direction/DAFT_Direction_fromMesquite_direction.txt");
		//String directionCorrectedFilePath = MesquiteFile.composePath(daftPath,"DAFT_results_fromMesquite_direction_corrected/DAFT_Direction_fromMesquite_direction_corrected.txt");

		if (MesquiteFile.fileExists(testResultsFilePath) && MesquiteFile.fileExists(directionFilePath) && MesquiteFile.fileExists(testResultsCorrectedFilePath)/* && MesquiteFile.fileExists(directionCorrectedFilePath)*/){
			logln("DAFT done; harvesting results.");

			// BASIC TEST TABLE, UNCORRECTED ===============================
			String[][] daftSigResults = MesquiteFile.getTabDelimitedTextFile(testResultsFilePath, false);
			if (daftSigResults == null){
				logln("DAFT problems. Output file not found: " + testResultsFilePath);
				showSupportDirectory();
				returnedCommand.doItMainThread("failure", null, this);
				return;
			}
			String speciesTreeLine = daftSigResults[0][0];
			String spTDescr = speciesTreeLine.substring(speciesTreeLine.indexOf("=")+1, speciesTreeLine.length());
			Taxa taxa = speciesTree.getTaxa();
			MesquiteTree speciesTreeWithLabels = new MesquiteTree(taxa, spTDescr, true);
			Vector resultsVector = new Vector();


			//First, import of basic test is done entirely with DAFT's node numbering
			// BASIC TEST TABLE, UNCORRECTED ===============================
			int currentFocal = -1;
			for (int i = 1; i<daftSigResults.length; i++){
				int result = DAFTResult.checkLine(daftSigResults[i]);	//-3 blank -2 interstitial -1 result line; otherwise focal lineage line and return focal lineage label
				if (result == -1){// a result line!
					DAFTResult dR = new DAFTResult(daftSigResults[i], currentFocal);
					if (dR.hasSignalOKUnconfirmed()) {
						resultsVector.addElement(dR);
					}
				}
				else if (result >=0)// a focal lineage line!
					currentFocal = result;
			}
			DAFTResult[] tempResults = new DAFTResult[resultsVector.size()];   //Storing into matrix instead of vector for ease of use
			for (int i = 0; i<resultsVector.size(); i++)
				tempResults[i] = (DAFTResult)resultsVector.elementAt(i);
			//  =============================== Done BASIC TEST TABLE, UNCORRECTED

			// BASIC TEST TABLE, CORRECTED ===============================
			daftSigResults = MesquiteFile.getTabDelimitedTextFile(testResultsCorrectedFilePath, false);
			if (daftSigResults == null){
				logln("DAFT problems. Output file not found: " + testResultsFilePath);
				showSupportDirectory();
				returnedCommand.doItMainThread("failure", null, this);
				return;
			}
			speciesTreeLine = daftSigResults[0][0];
			spTDescr = speciesTreeLine.substring(speciesTreeLine.indexOf("=")+1, speciesTreeLine.length());
			speciesTreeWithLabels = new MesquiteTree(taxa, spTDescr, true);

			currentFocal = -1;
			for (int i = 1; i<daftSigResults.length; i++){
				int result = DAFTResult.checkLine(daftSigResults[i]);	//-3 blank -2 interstitial -1 result line; otherwise focal lineage line and return focal lineage label
				if (result == -1){// a result line!
					DAFTResult dR = new DAFTResult(daftSigResults[i], currentFocal);
					//Instead of adding this to a vector as done with the uncorrected, find the comparable result and add the Z score
					DAFTResult previousResult = findResult(dR.testLDAFT, dR.focalLDAFT, tempResults);
					if (previousResult != null){
						previousResult.zUncleCorrected = dR.zUncle;
						previousResult.zSiblingCorrected = dR.zSibling;
						previousResult.confirmedCorrected = previousResult.hasSignalOKUnconfirmed();
						//this will affect confirmation later
					}
				}
				else if (result >=0)// a focal lineage line!
					currentFocal = result;
			}
			//  =============================== Done BASIC TEST TABLE, CORRECTED


			int[] mapDAFTSpTreeToSpeciesTree = TreeUtil.getNodeCorrespondenceWithOther (speciesTreeWithLabels, speciesTree);

			// DIRECTION, UNCORRECTED ===============================
			String[] daftDirectionResults = MesquiteFile.getFileContentsAsStrings(directionFilePath, false);
			Parser parser = new Parser();
			int i = 0;
			boolean showOnlyDirectional = false;
			while (i<daftDirectionResults.length){
				String line = daftDirectionResults[i];
				if (line.indexOf("SIGNIFICANT PAIRS")>=0){//this gives the significant pairs regardless of NNI or directionality, but only NNI = 1 will be harvested
					i+=2; //skip ============
					line = daftDirectionResults[i];
					while (i<daftDirectionResults.length && !line.startsWith("******************")){
						parser.setString(line);
						parser.getFirstToken(); //BETWEEN
						int sigPair1 = MesquiteInteger.fromString(parser);
						parser.getNextToken();//AND
						int sigPair2 = MesquiteInteger.fromString(parser);
						int numNNI = MesquiteInteger.fromString(parser);
						if (MesquiteInteger.isCombinable(sigPair1) && MesquiteInteger.isCombinable(sigPair2)){ 
							if (numNNI == 1)//Here do only the NNI = 1; others done in Inferred relations
								recordTreeAndDirections(speciesTree, speciesTreeWithLabels, mapDAFTSpTreeToSpeciesTree, sigPair1, sigPair2, sigPair1, sigPair2, ArcQuartetRecord.introgressionUnpolarized, tempResults, numNNI);
							else
								recordNNI(sigPair1, sigPair2, tempResults, numNNI);
						}
						i++;
						if (i<daftDirectionResults.length)
							line = daftDirectionResults[i];
					}
				}
				else if (line.indexOf("INFERRED RELATIONS")>=0){  //this gives the NNI>1 indication of directions
					i+=2; //skip ============
					line = daftDirectionResults[i];
					while (i<daftDirectionResults.length && !line.startsWith("******************")){
						parser.setString(line);
						String[] tokens = parser.getTokens();
						int sigPair1 = MesquiteInteger.fromString(tokens[0]);
						int sigPair2 = MesquiteInteger.fromString(tokens[2]);
						int receiver = MesquiteInteger.fromString(tokens[5]);
						int donor = MesquiteInteger.fromString(tokens[9]);
						int conclusion = ArcQuartetRecord.introgressionPolarized;
						if (StringUtil.indexOfIgnoreCase(line, "bidirectional")>=0)
							conclusion = ArcQuartetRecord.introgressionBidirectional;
						if (MesquiteInteger.isCombinable(sigPair1) && MesquiteInteger.isCombinable(sigPair2))
							recordTreeAndDirections(speciesTree, speciesTreeWithLabels, mapDAFTSpTreeToSpeciesTree, sigPair1, sigPair2, receiver, donor, conclusion, tempResults, -1);
						i++;
						if (i<daftDirectionResults.length)
							line = daftDirectionResults[i];
					}
				}

				i++;
			}
			//  =============================== Done DIRECTION, UNCORRECTED


			// STORING THE CONFIRMED RESULTS ===============================
			int numConfirmed = 0;
			for (int k = 0; k< tempResults.length; k++){
				if (tempResults[k].confirmed && tempResults[k].hasSignalOKUnconfirmed())
					numConfirmed++;
			}
			results = new DAFTResult[numConfirmed];
			i = 0;
			for (int k = 0; k< tempResults.length; k++){
				if (tempResults[k].confirmed && tempResults[k].hasSignalOKUnconfirmed()){
					results[i++] = tempResults[k];
				}
			}
			//  =============================== Done STORING THE CONFIRMED RESULTS

			if (!StringUtil.blank(visibleFolder)){
				MesquiteFile.moveContentsOfDirectory(rootDir, visibleFolder);
				if (showFolderAfter)
					MesquiteFile.showDirectory(visibleFolder);
			}
			else if (showFolderAfter) 
				showSupportDirectory();
			returnedCommand.doItMainThread("success", null, this);

		}
		else	{
			logln("Some DAFT output files not found. Name of file, and then whether found: \n");
			logln(testResultsFilePath + "   Found? " + MesquiteFile.fileExists(testResultsFilePath));
			logln(testResultsCorrectedFilePath + "   Found? " + MesquiteFile.fileExists(testResultsCorrectedFilePath));
			logln(directionFilePath + "   Found? " + MesquiteFile.fileExists(directionFilePath));
			returnedCommand.doItMainThread("failure", null, this);

		}
		if (System.currentTimeMillis() - startTime > 60000)
			MesquiteMessage.beep();
	}
}
/* ============================================================= */
/* ============================================================= */

class DAFTThread extends Thread {
	DAFTRunner module; String scriptBashPath;
	int status = 1;
	public DAFTThread(DAFTRunner module, String scriptBashPath){
		this.module = module; this.scriptBashPath = scriptBashPath;
	}

	public void run(){
		if (true){
			long timeStarted = System.currentTimeMillis();

			int result = ShellScriptUtil.executeAndWaitForScriptInExplicitDefaultShell(scriptBashPath);
			if (result == ShellScriptUtil.shellScriptNoError)
				status = 0;
			else
				status = -1;
			module.logln("Result " + result + " status " + status);
			module.logln("DAFT calculations took " + MesquiteDouble.toStringDigitsSpecified(((System.currentTimeMillis()-timeStarted)/1000.0), 1));
			module.DAFTinProgress	= false;
		}
		module.resultsReturned();
	}

}

/* ============================================================= */

class DAFTLogMonitorThread extends Thread {
	DAFTRunner module; String supportPath;
	int status = 1;
	boolean testReported = false;
	boolean testCorrectedReported = false;
	boolean directionReported = false;
	long recordedDirectionLogSize = 0;
	boolean directionCorrectedReported = false;
	long recordedDirectionCorrectedLogSize = 0;
	ProgressIndicator progIndicator;
	public DAFTLogMonitorThread(DAFTRunner module, String supportPath, ProgressIndicator progIndicator){
		this.module = module; this.supportPath = supportPath; this.progIndicator = progIndicator;
	}

	public void run(){
		while(!module.isDoomed() && module.DAFTinProgress){
			try {
				Thread.sleep(200);
				if (!testReported){
					if (MesquiteFile.fileExists(supportPath + "DAFT.log")){
						module.logln("Basic DAFT test starting");
						if (progIndicator!= null) progIndicator.increment();
						if (progIndicator!= null) progIndicator.setText("Basic DAFT test in progress");
						testReported = true;
					}
				}
				else if ( !testCorrectedReported){
					if (MesquiteFile.fileExists(supportPath + "DAFTcorrected.log")){
						module.logln("...corrected DAFT test starting");
						if (progIndicator!= null) progIndicator.increment();
						if (progIndicator!= null) progIndicator.setText("Corrected DAFT test in progress");
						testCorrectedReported = true;
					}
				}
				else {
					long currentDirectionLogSize = MesquiteFile.fileSize(supportPath + "DAFTdirection.log");
					long currentDirectionCorrectedLogSize = MesquiteFile.fileSize(supportPath + "DAFTdirection_corrected.log");

					if (MesquiteFile.fileExists(supportPath + "DAFTdirection.log") && (!directionReported || currentDirectionLogSize>recordedDirectionLogSize)){
						if (!directionReported){
							module.logln("DAFT direction starting");
							if (progIndicator!= null) progIndicator.increment();
							if (progIndicator!= null) progIndicator.setText("DAFT direction in progress");
							directionReported = true;
						}
						else module.log(".");

						recordedDirectionLogSize = MesquiteFile.fileSize(supportPath + "DAFTdirection.log");
					}
					else if (MesquiteFile.fileExists(supportPath + "DAFTdirection_corrected.log") && (!directionCorrectedReported || currentDirectionCorrectedLogSize>recordedDirectionCorrectedLogSize)){
						if (!directionCorrectedReported){
							module.logln("\n...corrected DAFT direction starting");
							if (progIndicator!= null) progIndicator.increment();
							if (progIndicator!= null) progIndicator.setText("Corrected DAFT direction in progress");
							directionCorrectedReported = true;
						}
						else module.log(".");
						recordedDirectionCorrectedLogSize = MesquiteFile.fileSize(supportPath + "DAFTdirection_corrected.log");
					}
				}
			}
			catch (Exception e){
				if (progIndicator!= null) progIndicator.goAway();

			}
		}
		if (progIndicator!= null) progIndicator.goAway();

	}
}

