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


import java.util.Random;
import java.util.Vector;

import mesquite.lib.*;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.soga.lib.DAFTResult;

/* ======================================================================== */
public class DAFTRunner extends MesquiteModule {  
	TreeSource treeSourceTask;
	//String pathAdditions = "/usr/local/bin:/opt/anaconda3/bin/";
	String daftPath = "";
	int numThreads = 1;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		treeSourceTask= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		if (treeSourceTask == null)
			return false;
		loadPreferences();
		addMenuItem("DAFT Options...", new MesquiteCommand("queryCalculations", this));
		if (StringUtil.blank(daftPath))
			if (queryCalculations())
				return false;
		return true;
	}
	/*.................................................................................................................*/

	boolean queryCalculations(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "DAFT settings",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		// SingleLineTextField pathAddF = dialog.addTextField ("Additions to PATH", pathAdditions, 30, true);
		// SingleLineTextField ghostDirF = dialog.addTextField ("Directory of DAFT", ghostDirectory, 30, true);
		SingleLineTextField daftPathF = dialog.addTextField ("DAFT Path", daftPath, 30, true);
		//		IntegerField thrF = dialog.addIntegerField("Number of threads:", numThreads, 3);

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			//	pathAdditions = pathAddF.getText();
			daftPath = daftPathF.getText();
			//int temp = thrF.getValue();
			//	if (temp >0 && temp < 100)
			//		numThreads  = temp;
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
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

		if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "queryCalculations")) {
			if (queryCalculations()){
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
	String supportPath;
	MesquiteTree speciesTree;


	/* returns file path to results of DAFT */
	public boolean runDAFT(MesquiteTree speciesTree, MesquiteCommand returnedCommand){
		if (speciesTree == null)
			return false;
		this.speciesTree = speciesTree;
		results = null;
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
		String rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
	String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		/*/TEMP ======
		rootDir = daftPath;*/
		unique = "";
		//==============*/

		supportPath = rootDir;// + unique;
		//Writing file of gene trees
		treeSourceTask.setPreferredTaxa(taxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(taxa);
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		boolean useCSVtree = false;
		if (useCSVtree)
			outputBuffer.append("gt" + StringUtil.lineEnding());
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(taxa, itr);
			MesquiteTree geneTreeClone = null;
			for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
				if (!speciesTree.taxonInTree(kt) && geneTree.taxonInTree(kt)){
					if (geneTreeClone == null) {
						geneTreeClone = geneTree.cloneTree();
						geneTree = geneTreeClone;
					}
					geneTree.deleteClade(geneTree.nodeOfTaxonNumber(kt), false);
				}
			}
			if (useCSVtree)
				outputBuffer.append("\"");
			outputBuffer.append(getTreeString(geneTree)+ ";"); 
			if (useCSVtree)
				outputBuffer.append("\"");
			outputBuffer.append(StringUtil.lineEnding());
		}
		MesquiteFile.putFileContents(supportPath+"genes.tre", outputBuffer,false);

		//Writing file with the species tree
		String spTree = "\"" + getTreeString(speciesTree) +  ";\"";

		//Writing file with the outgroup
		//	MesquiteFile.putFileContents(uniquePath+"Out.txt", "t" + outgroup,false);


		String script = "";

		//	String pathAdditions = "/usr/local/bin:/opt/anaconda3/bin/";
		//	if (!StringUtil.blank(pathAdditions))

		script += ShellScriptUtil.getChangeDirectoryCommand(daftPath) + "\n";
		//script += "echo $PATH > path.log\n";
		//String pythonCommand = "python"; //PythonUtil.python3Path;
		String command = "daft-test ";
		String argumentFilePath = supportPath;
		command += " --sp " + spTree;
		command += " --gt " + StringUtil.protectFilePathForCommandLine(argumentFilePath+"genes.tre");
		command += " --verbose 1 ";
		command += " --sibling 1 ";
		command += " --excel 1 ";
		command += " --mesquite 1 ";
		script += command + " --output \"fromMesquite\" --direction 0 " + " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFT.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFT-error.log") + "\n";
		script += command + " --output \"fromMesquite_correct\" --direction 0 --correct 1 " +  " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTcorrect.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTcorrect-error.log") + "\n";
		script += command + " --output \"fromMesquite_direction\" --direction 1 --correct 0" +  " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection-error.log") + "\n";
		script += command + " --output \"fromMesquite_direction_correction\" --direction 1 --correct 1" +  " 1> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection_correction.log") + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "DAFTdirection_correction-error.log") + "\n";
		script += "tput bel;\n";
		String scriptPath = rootDir + "DAFTScript" + unique + ".bat";
		MesquiteFile.putFileContents(scriptPath, script, false);

		String scriptBash = "#!/bin/bash\n";
		scriptBash += "export BASH_ENV=\"$HOME/.bashrc\"\n";
		scriptBash += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//scriptBash += "PATH=$PATH:/usr/local/bin\n";

		//bash -c 'source ~/.bashrc && your_command'
		scriptBash += "chmod +x DAFTScript" + unique + ".bat\n";
		scriptBash += "bash -c 'source ~/.bash_profile && ./DAFTScript'" + unique + ".bat > batch.log 2> batcherror.log\n";
		String scriptBashPath = rootDir + "bash" + unique + ".bat";
		MesquiteFile.putFileContents(scriptBashPath, scriptBash, false);
		logln("Sending gene trees and species tree to DAFT for analysis.");
		thread = new DAFTThread(this, scriptBashPath);

		//ProgressIndicator progIndicator = new ProgressIndicator(getProject(),"DAFT calculating", "", 0, true);
		//	progIndicator.toFront();

		//progIndicator.start();
		//progIndicator.setText("DAFT examining " + tripletStringPI);
		thread.start();

		//TEMP
		//MesquiteFile.showDirectory(rootDir);
		showSupportDirectory();
		return true;
	}
	public DAFTResult[] getDAFTResults(){
		return results;
	}

	DAFTResult[] results;  
	NameReference labelNR = NameReference.getNameReference("label");
	int findNodeWithLabel(MesquiteTree tree, int node, long label){
		long labelHere = 	tree.getAssociatedLong(labelNR, node);
		if (labelHere == label)
			return node;

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			int nfound = findNodeWithLabel(tree, d, label);
			if (nfound>=0)
				return nfound;
		}
		return -1;
	}
	boolean recordTreeAndDirections(MesquiteTree spT, MesquiteTree spTWL, int testLineage, int focalLineage, int receiver, int donor, boolean directional, DAFTResult[] tempResults){
		DAFTResult result = null;
		for (int i = 0; i<tempResults.length && result == null; i++){
			DAFTResult iResult = tempResults[i];
			if (!directional){
				if ((iResult.focalL == focalLineage && iResult.testL == testLineage) || (iResult.focalL == testLineage && iResult.testL == focalLineage))
					result = iResult;
			}
			if (iResult.focalL == focalLineage && iResult.testL == testLineage)
				result = iResult;
		}
		if (result == null){
			Debugg.errln("NOT FOUND");
			return false;
		}
		result.focal = spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), focalLineage)));
		result.test = spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), testLineage)));
		result.uncle = spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), result.uncleL)));
		result.sibling = spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), result.siblingL)));
		result.receiverNode = spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), receiver)));
		result.donorNode = spT.findCladeWithTaxa(spT.getRoot(), spTWL.getTerminalTaxa(findNodeWithLabel(spTWL, spTWL.getRoot(), donor)));
		result.directional = directional;
		result.confirmed = true;
		//Debugg.errln("====>>>CONF " + result.toString());
		return true;
	}

	void resultsReturned(){
		if (speciesTree == null){
			logln("DAFT calculations done but species tree seems to have walked away.");
		}
		if (thread.status == -1){
			logln("DAFT calculations failed.");
		}
		String testResultsFilePath = MesquiteFile.composePath(daftPath, "DAFT_results_fromMesquite/DAFT_Test_fromMesquite.txt");
		String directionFilePath = MesquiteFile.composePath(daftPath,"DAFT_results_fromMesquite_direction_correction/DAFT_Direction_fromMesquite_direction_correction.txt");

		//	significanceFilePath = "/Users/wmaddisn/Dropbox/Mine/Mesquite Wayne Dropbox/Soga methods/DAFT/TESTDAFT_results/DAFT_Significance_output.txt";
		//	directionFilePath = "/Users/wmaddisn/Dropbox/Mine/Mesquite Wayne Dropbox/Soga methods/DAFT/TESTDAFT_results/DAFT_Direction_output.txt";
		//    /Users/wmaddisn/Dropbox/Mine/Mesquite Wayne Dropbox/Soga methods/DAFT/TESTDAFT_results/DAFT_Direction_output.txt 
		//showSupportDirectory();
		
		if (MesquiteFile.fileExists(testResultsFilePath) && MesquiteFile.fileExists(directionFilePath)){
			logln("DAFT done; harvesting results.");
			String[][] daftSigResults = MesquiteFile.getTabDelimitedTextFile(testResultsFilePath, false);
			if (daftSigResults != null){
				String speciesTreeLine = daftSigResults[0][0];
				String spTDescr = speciesTreeLine.substring(speciesTreeLine.indexOf("=")+1, speciesTreeLine.length());
				Taxa taxa = speciesTree.getTaxa();
				MesquiteTree speciesTreeWithLabels = new MesquiteTree(taxa, spTDescr, true);
				Debugg.errln("@@@@ speciesTree " + speciesTree.writeTree());
				Debugg.errln("@@@@ speciesTreeWithLabels " + speciesTreeWithLabels.writeTree());
				Vector resultsVector = new Vector();
				int currentFocal = -1;

				for (int i = 1; i<daftSigResults.length; i++){
					int result = DAFTResult.checkLine(daftSigResults[i]);	//-3 blank -2 interstitial -1 result line; otherwise focal lineage line and return focal lineage label

					if (result == -1){// a result line!
						//Debugg.errln("  [result lines*] " + StringArray.toString(daftSigResults[i]));
						DAFTResult dR = new DAFTResult(daftSigResults[i], currentFocal);
						if (dR.hasSignalOKUnconfirmed()) {
							Debugg.errln(">>>>>>SIG " + dR.toString());
							resultsVector.addElement(dR);
						}
						//else Debugg.errln(">>>>>INSIG " + dR.toString());
					}
					else if (result >=0){// a focal lineage line!
						currentFocal = result;
					}
				}
				DAFTResult[] tempResults = new DAFTResult[resultsVector.size()]; 
				for (int i = 0; i<resultsVector.size(); i++)
					tempResults[i] = (DAFTResult)resultsVector.elementAt(i);
				/**/
				String[] daftDirectionResults = MesquiteFile.getFileContentsAsStrings(directionFilePath, false);
				boolean relationsSection = false;
				MesquiteInteger pos = new MesquiteInteger();
				Parser parser = new Parser();
				int i = 0;
				int numConfirmed = 0;
				boolean showOnlyDirectional = false;
				while (i<daftDirectionResults.length){
					String line = daftDirectionResults[i];
					if (line.indexOf("INFERRED RELATIONS")>=0){
						i++; //skip ============
						line = daftDirectionResults[i];
						while (i<daftDirectionResults.length && !line.startsWith("******************")){
							parser.setString(line);
							int testLineage = MesquiteInteger.fromString(parser);
							parser.getNextToken();//AND
							int focalLineage = MesquiteInteger.fromString(parser);
							parser.getNextToken();//RECIPIENT
							parser.getNextToken();//:
							int receiver = MesquiteInteger.fromString(parser);
							parser.getNextToken();//AND
							parser.getNextToken();//Donor
							parser.getNextToken();//:
							int donor = MesquiteInteger.fromString(parser);
							String token = parser.getNextToken();//:
							boolean directional = !(!StringUtil.blank(token) && token.startsWith("("));

							Debugg.errln("###reading Direction testLineage " + testLineage + " focalLineage " + focalLineage + " receiver " + receiver + " donor " + donor + " directional " + directional);
							if (recordTreeAndDirections(speciesTree, speciesTreeWithLabels, testLineage, focalLineage, receiver, donor, directional, tempResults))
								numConfirmed++;
							i++;
							if (i<daftDirectionResults.length)
								line = daftDirectionResults[i];
						}

					}
					else if (line.indexOf("SIGNIFICANT PAIRS")>=0){
						i++; //skip ============
						line = daftDirectionResults[i];
						while (i<daftDirectionResults.length && !line.startsWith("******************")){
							parser.setString(line);
							parser.getFirstToken(); //BETWEEN
							int testLineage = MesquiteInteger.fromString(parser);
							parser.getNextToken();//AND
							int focalLineage = MesquiteInteger.fromString(parser);
							int receiver = testLineage;
							int donor = focalLineage;
							int numNNI = MesquiteInteger.fromString(parser);
							if (numNNI == 1){
								boolean directional = false;
								Debugg.errln("###reading nondirection testLineage " + testLineage + " focalLineage " + focalLineage + " receiver " + receiver + " donor " + donor + " directional " + directional);
								if (!showOnlyDirectional && recordTreeAndDirections(speciesTree, speciesTreeWithLabels, testLineage, focalLineage, receiver, donor, directional, tempResults))
									numConfirmed++;
							}
							i++;
							if (i<daftDirectionResults.length)
								line = daftDirectionResults[i];
						}

					}

					i++;
				}/**/

				results = new DAFTResult[numConfirmed];
				i = 0;
				for (int k = 0; k< tempResults.length; k++){
					if (tempResults[k].confirmed){
						results[i++] = tempResults[k];
						//Debugg.errln("=====>stored in results " + tempResults[k]);
					}
				}
				//	showSupportDirectory();
				returnedCommand.doItMainThread("success", null, this);
			}
			else {
				logln("DAFT problems. Output file not found: " + testResultsFilePath);
				showSupportDirectory();
				returnedCommand.doItMainThread("failure", null, this);
			}
		}
		else	logln("[DAFT] not found \n"+ testResultsFilePath + "\n OR \n" + directionFilePath);
	}
}

class DAFTThread extends Thread {
	DAFTRunner module; String scriptBashPath;
	int status = 1;
	public DAFTThread(DAFTRunner module, String scriptBashPath){
		this.module = module; this.scriptBashPath = scriptBashPath;
	}

	public void run(){
		if (true){
			long timeStarted = System.currentTimeMillis();
			int result = ShellScriptUtil.executeAndWaitForShell(scriptBashPath);
			if (result == ShellScriptUtil.shellScriptNoError)
				status = 0;
			else
				status = -1;
			module.logln("Result " + result + " status " + status);
			module.logln("DAFT calculations took " + MesquiteDouble.toStringDigitsSpecified(((System.currentTimeMillis()-timeStarted)/1000.0), 1));
		}
		module.resultsReturned();
	}
}

