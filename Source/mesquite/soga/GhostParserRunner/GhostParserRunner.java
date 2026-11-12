/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.GhostParserRunner;
/*~~  */


import java.awt.Checkbox;
import java.util.Random;

import mesquite.externalCommunication.lib.PythonUtil;
import mesquite.lib.*;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.soga.lib.GhostParserResult;
import mesquite.soga.lib.SogaLegend;

/* ======================================================================== */
public class GhostParserRunner extends MesquiteModule {  
	TreeSource treeSourceTask;
	//String pathAdditions = "/usr/local/bin:/opt/anaconda3/bin/";
	String ghostCommand = "python -m ghostparser.orchestrator";
	int numThreads = 1;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		treeSourceTask= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		if (treeSourceTask == null)
			return false;
		loadPreferences();
		addMenuItem("GhostParser Settings...", new MesquiteCommand("querySettings", this));
		if (StringUtil.blank(ghostCommand))
			if (querySettings())
				return false;
		return true;
	}
	/*.................................................................................................................*/

	boolean querySettings(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "GhostParser settings",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		SingleLineTextField ghostCommandF = dialog.addTextField ("Ghostparser command", ghostCommand, 30, true);
		IntegerField thrF = dialog.addIntegerField("Number of threads:", numThreads, 3);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			ghostCommand = ghostCommandF.getText();
			int temp = thrF.getValue();
			if (temp >0 && temp < 100)
				numThreads  = temp;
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
		StringUtil.appendXMLTag(buffer, 2, "ghostCommand", StringUtil.tokenize(ghostCommand));  
		//StringUtil.appendXMLTag(buffer, 2, "pathAdditions", StringUtil.tokenize(pathAdditions));  
		StringUtil.appendXMLTag(buffer, 2, "numThreads ", numThreads);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		//	if ("pathAdditions".equalsIgnoreCase(tag))
		//		pathAdditions = parser.getFirstToken(content);
		if ("ghostCommand".equalsIgnoreCase(tag))
			ghostCommand = parser.getFirstToken(content);
		if ("numThreads".equalsIgnoreCase(tag))
			numThreads = MesquiteInteger.fromString(content);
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
		return GhostParserRunner.class;
	}

	public String getName() {
		return "GhostParser runner";
	}

	public String getExplanation() {
		return "Runs GhostParser";
	}

	String getTreeString(MesquiteTree tree){
		return tree.writeTreeByT0Names(true);
	}
	ExternalProcessManager externalProcessManager;
	GhostThread thread;
	MesquiteCommand returnedCommand;
	String rootDir;
	String visibleFolder = "";
	boolean showFolderAfter = false;
	int outgroup = -1;
	/* returns file path to results of GhostParser */
	public boolean runGhostParser(MesquiteTree speciesTree, int[][] triplets, int outgroup, MesquiteCommand returnedCommand, boolean moveToVisibleFolder, boolean showFolderAfter, ProgressIndicator progIndicator, SogaLegend legend){
		if (speciesTree == null)
			return false;
		results = null;
		/*	if (!PythonUtil.python3Available())
			PythonUtil.pythonSettings(this);
		if (!PythonUtil.python3Available())
			return null;
		 */
		this.outgroup = outgroup;
		if (StringUtil.blank(ghostCommand)){
			alert("The command to run GhostParser is not set. Please use the GhostParser Settings menu item.");
			return false;
		}
		this.showFolderAfter = showFolderAfter;

		this.returnedCommand = returnedCommand;
		Taxa taxa = speciesTree.getTaxa();
		if (moveToVisibleFolder)
			visibleFolder = MesquiteFileUtil.createDirectoryForFiles(this, MesquiteFileUtil.BESIDE_HOME_FILE, "GhostParserAnalysis", "-");
		rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));
		unique = "";
		//showSupportDirectory();
		//Writing file of gene trees
		treeSourceTask.setPreferredTaxa(taxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(taxa);
		if (progIndicator != null) progIndicator.setText("Writing gene trees");
		if (legend != null) legend.setParamsText(treeSourceTask.getParameters());
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(taxa, itr);
			MesquiteTree geneTreeClone = geneTree.cloneTree();
			for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
				if (!speciesTree.taxonInTree(kt) && geneTreeClone.taxonInTree(kt)){
					geneTreeClone.deleteClade(geneTreeClone.nodeOfTaxonNumber(kt), false);
				}
			}
			outputBuffer.append(getTreeString(geneTree)+ ";"); 
			outputBuffer.append(StringUtil.lineEnding());
		}
		MesquiteFile.putFileContents(rootDir+"genes.tre", outputBuffer,false);
		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("GhostParser in progress", true, true);

		//Writing file with the species tree
		String spTree = getTreeString(speciesTree) +  ";";
		MesquiteFile.putFileContents(rootDir+"species.tre", spTree,false);


		//Writing file with the triplets
		if (triplets != null){
			outputBuffer.setLength(0);
			for (int i = 0; i<triplets.length; i++){
				outputBuffer.append("t" + triplets[i][0] + "," + "t" + triplets[i][1] + "," + "t" + triplets[i][2] + "\n");
			}
			MesquiteFile.putFileContents(rootDir + unique+"triplets.txt", outputBuffer,false);
		}

		String script = "#!/bin/bash\n";
		//"conda activate ghostparser_env\n";
		//	if (!StringUtil.blank(pathAdditions))
		//		script += "PATH=$PATH:" + pathAdditions + "\n";
		script += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//script += "echo $PATH > path.log\n";
		//String pythonCommand = "python"; //PythonUtil.python3Path;
		
		// ##### COMMANDS ##################
		// #### python -m ghostparser.orchestrator -gt [file with gene trees] -st [file with species tree] -og [single outgroup taxon name] --processes 8
		String command = ghostCommand;
		String argumentFilePath = rootDir;
		MesquiteFile.deleteDirectory(argumentFilePath+"results");
		command += " -gt " + StringUtil.protectFilePathForCommandLine(argumentFilePath+"genes.tre");
		command += " -st " + StringUtil.protectFilePathForCommandLine(argumentFilePath+"species.tre");
		command += " -og " + "t" + outgroup;
		command += " --processes " + numThreads;
		script += command + " 2> " +StringUtil.protectFilePathForCommandLine(argumentFilePath + "GhostParser.log") + "\n";
		// ############################

		boolean showScript = false;
		if (showScript){
		logln("Script used to run GhostParser:\n-----------------------------------------------------");
		logln(script);
		logln("-----------------------------------------------------");
		}
		String scriptPath = rootDir + "GhostParserScript" + unique + ".bat";
		MesquiteFile.putFileContents(scriptPath, script, false);

		/*String scriptBash = "#!/bin/bash\n";
		scriptBash += "export BASH_ENV=\"$HOME/.bashrc\"\n";
		scriptBash += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//scriptBash += "PATH=$PATH:/usr/local/bin\n";

		//bash -c 'source ~/.bashrc && your_command'
		scriptBash += "chmod +x GhostParserScript" + unique + ".bat\n";
		scriptBash += "bash -c 'source ~/.bash_profile && ./GhostParserScript'" + unique + ".bat > batch.log 2> batcherror.log\n";
		String scriptBashPath = rootDir + "bash" + unique + ".bat";
		MesquiteFile.putFileContents(scriptBashPath, scriptBash, false);
		 */
		logln("Sending gene trees and species tree to GhostParser for analysis.");
		thread = new GhostThread(this, scriptPath, progIndicator);
		thread.start();


		return true;
	}
	public GhostParserResult[] getGhostParserResults(){
		return results;
	}

	GhostParserResult[] results;
	void resultsReturned(){
		if (thread.status == -1){
			logln("GhostParser calculations failed.");
		}
		String outputFilePath = rootDir+"results/orchestrator_triplet_results.tsv";
		if (thread.status >=0 && MesquiteFile.fileExists(outputFilePath)){
			logln("GhostParser done; harvesting results.");
			String[][] gpResults = MesquiteFile.getTabDelimitedTextFile(outputFilePath, false);
			if (gpResults != null){
				/* */if (true){
					for (int i = 1; i<gpResults.length; i++){
						for (int column = 0; column<gpResults[i].length; column++){
							System.err.print("\t" + gpResults[i][column]);
						}
						System.err.println("");
					}
				} /**/
				results = new GhostParserResult[gpResults.length-1];
				for (int i = 1; i<gpResults.length; i++){
					results[i-1] = new GhostParserResult(gpResults[i]);
					results[i-1].Taxon_out = outgroup;
				}

				if (!StringUtil.blank(visibleFolder)){
					MesquiteFile.moveContentsOfDirectory(rootDir, visibleFolder);
					if (showFolderAfter)
						MesquiteFile.showDirectory(visibleFolder);
				}
				else if (showFolderAfter) 
					showSupportDirectory();
				else
					deleteSupportDirectory();
				returnedCommand.doItMainThread("success", null, this);
			}
			else {
				logln("GhostParser results not harvested successfully.");
				returnedCommand.doItMainThread("failure", null, this);
				showSupportDirectory();
			}
		}
		else {
			logln("GhostParser problems. Output file not found: " + outputFilePath);
			showSupportDirectory();
			returnedCommand.doItMainThread("failure", null, this);
		}
	}

}

class GhostThread extends Thread {
	GhostParserRunner module; String scriptBashPath;
	int status = 1;
	ProgressIndicator progIndicator;
	public GhostThread(GhostParserRunner module, String scriptBashPath, ProgressIndicator progIndicator){
		this.module = module; this.scriptBashPath = scriptBashPath; this.progIndicator = progIndicator;
	}

	public void run(){
		if (progIndicator != null) progIndicator.toFront();
		int result = ShellScriptUtil.executeAndWaitForScriptInExplicitDefaultShell(scriptBashPath);
		if (result == ShellScriptUtil.shellScriptNoError)
			status = 0;
		else
			status = -1;
		if (progIndicator != null) progIndicator.goAway();
		module.resultsReturned();
	}
}

