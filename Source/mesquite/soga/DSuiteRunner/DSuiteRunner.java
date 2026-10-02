/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DSuiteRunner;
/*~~  */


import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

import mesquite.categ.lib.DNAData;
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
import mesquite.molec.ExportVCF.ExportVCF;
import mesquite.soga.lib.DSuiteResult;

/* ======================================================================== */
public class DSuiteRunner extends MesquiteModule implements ActionListener {  
	String dsuiteDirectory = "";
	Taxa taxa;
	int outgroup = -1;
	ExportVCF exporter;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		addMenuItem("DSuite Settings...", new MesquiteCommand("querySettings", this));
		if (exporter == null)
			exporter = (ExportVCF)hireNamedEmployee(ExportVCF.class, "#ExportVCF");
		if (exporter == null) {
			return sorry(getName() + " couldn't start because ExportVCF not successfully started.");
		}
		/*	if (StringUtil.blank(pathAdditions) || StringUtil.blank(dsuiteDirectory))
			if (querySettings())
				return false;
		 */
		return true;
	}
	/*.................................................................................................................*/
	SingleLineTextField dsuiteDirF;
	boolean querySettings(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "DSuite settings",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		dsuiteDirF = dialog.addTextField ("Directory of DSuite", dsuiteDirectory, 60, true);
		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		programBrowseButton.setActionCommand("programBrowse");

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			dsuiteDirectory = dsuiteDirF.getText();
			if (!dsuiteDirectory.endsWith(MesquiteFile.fileSeparator))
				dsuiteDirectory += MesquiteFile.fileSeparator;

			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("programBrowse")) {
			String dsuiteDirectoryTemp = MesquiteFile.chooseDirectory("Choose folder with DSuite:", dsuiteDirectory);
			if (!StringUtil.blank(dsuiteDirectoryTemp)) {
				dsuiteDirectory = dsuiteDirectoryTemp;
				if (dsuiteDirF != null)
					dsuiteDirF.setText(dsuiteDirectory);
			}
		} 
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		//		temp.addLine("getTreeSource", treeSourceTask);
		return temp;
	}	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "dsuiteDirectory", StringUtil.tokenize(dsuiteDirectory));  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("dsuiteDirectory".equalsIgnoreCase(tag)){
			dsuiteDirectory = parser.getFirstToken(content);
		}
	}
	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {

		if (checker.compare(this.getClass(), "Queries DSuit settings", null, commandName, "querySettings")) {
			if (querySettings()){
				parametersChanged();
			}
		}

		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	public Class getDutyClass() {
		return DSuiteRunner.class;
	}

	public String getName() {
		return "DSuite runner";
	}

	public String getExplanation() {
		return "Runs DSuite";
	}

	String getTreeString(MesquiteTree tree){
		return tree.writeTreeByT0Names(true);
	}

	/*-----------------------------------------*/
	void takeOutExcluded(MesquiteTree tree,  int node, boolean[] includeTaxaOrNot) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			takeOutExcluded(tree, d, includeTaxaOrNot);
		}
		if (tree.nodeIsTerminal(node)){
			if (tree.getAssociatedBit(excludeNR, node)){
				includeTaxaOrNot[tree.taxonNumberOfNode(node)] = false;
			}

		}
	}
	NameReference excludeNR = NameReference.getNameReference("IntrTestExcl");

	ExternalProcessManager externalProcessManager;
	DSuiteThread thread;
	MesquiteCommand returnedCommand;
	//	String uniquePath;
	String rootDir;
	/* returns file path to results of DSuite */
	public boolean runDSuite(DNAData data, MesquiteTree tree, int outgroupTaxon, String pathToFiles, MesquiteCommand returnedCommand){
		results = null;
		/*	if (!PythonUtil.python3Available())
			PythonUtil.pythonSettings(this);
		if (!PythonUtil.python3Available())
			return null;
		 */
		taxa = tree.getTaxa();

		//Debugg.errln("@@@@ Starting DSuite");
		this.returnedCommand = returnedCommand;

		rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		boolean[] includeTaxonOrNot = tree.getTerminalTaxaAsBooleans(tree.getRoot()); 
		takeOutExcluded(tree, tree.getRoot(), includeTaxonOrNot);

		//Save tree file
		MesquiteTree simpleTree = tree.cloneTree(); 
		if (includeTaxonOrNot!= null)
			for (int it = 0; it<includeTaxonOrNot.length; it++)
				if (!includeTaxonOrNot[it])
					simpleTree.snipClade(simpleTree.nodeOfTaxonNumber(it), false);//trim taxa excluded!
		simpleTree.deassignAllBranchLengths(false);
		String sTDescription = simpleTree.writeTreeByT0Names(false) + ";";
		MesquiteFile.putFileContents(rootDir+"tree.txt", sTDescription,false, false);
		//Save VCF file
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(data.getNumTaxa()*(20));
		int[] taxaToIncludeInVCF = simpleTree.getTerminalTaxa(simpleTree.getRoot());
		exporter.composeMatrix((DNAData)data, outputBuffer, taxaToIncludeInVCF, true, true);  //Write only for taxa in tree and non-excluded!
		MesquiteFile.putFileContents(rootDir+"data.vcf", outputBuffer,false, false);
		//Save SETS file
		StringBuffer setsB = new StringBuffer(taxa.getNumTaxa());
		for (int it = 0; it<taxa.getNumTaxa(); it++){ 
			if (includeTaxonOrNot[it]){// trim taxa excluded or not in tree
				String tName = "t" + it;
				if (it == outgroupTaxon)
					setsB.append(tName + "\tOutgroup\n");
				else
					setsB.append(tName + "\t" + tName + "\n");
			}
		}
		MesquiteFile.putFileContents(rootDir+"sets.txt", setsB.toString(),false, false);


		//	String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));
		//	uniquePath = rootDir + unique;

		String script = "";

		script += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//script += "echo $PATH > path.log\n";
		if (!dsuiteDirectory.endsWith(MesquiteFile.fileSeparator))
			dsuiteDirectory += MesquiteFile.fileSeparator;
		String arguments = StringUtil.protectFilePathForCommandLine(dsuiteDirectory + "Dsuite");
		arguments += " Dtrios --tree=tree.txt data.vcf sets.txt";

		script += arguments + " 1> " +StringUtil.protectFilePathForCommandLine(rootDir + "DSuite.log") + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "DSuiteERROR.log") + "\n";

		String scriptPath = rootDir + "script.bat";
		MesquiteFile.putFileContents(scriptPath, script, false);

		logln("Sending gene trees and species tree to DFOIL for analysis.");
		showSupportDirectory();
		thread = new DSuiteThread(this, scriptPath);
		thread.start(); 
		return true;
	}
	public DSuiteResult[] getDSuiteResults(){
		return results;
	}

	DSuiteResult[] results;

	void resultsReturned(){
		if (thread.status == -1){
			logln("DSuite calculations failed.");
		}
		String outputFilePath = rootDir+"sets_tree.txt";
		if (MesquiteFile.fileExists(outputFilePath)){
			logln("DSuite done; harvesting results.");
			String[][] dsResults = MesquiteFile.getTabDelimitedTextFile(outputFilePath, false);
			if (dsResults != null){
				if (false){
					for (int i = 0; i<dsResults.length; i++){
						for (int column = 0; column<dsResults[i].length; column++){
							System.err.print("\t" + dsResults[i][column]);
						}
						System.err.println("");
					}
				}

				results = new DSuiteResult[dsResults.length-1];
				for (int i = 1; i<dsResults.length; i++){ //0 is header
					results[i-1] = new DSuiteResult(dsResults[i], taxa, outgroup);
				}
			}
			returnedCommand.doItMainThread("success", null, this);
		}
		else {
			logln("DSuite problems.");
			showSupportDirectory();
			returnedCommand.doItMainThread("failure", null, this);
		}
	}

}

class DSuiteThread extends Thread {
	DSuiteRunner module; String scriptPath;
	int status = 1;
	public DSuiteThread(DSuiteRunner module, String scriptPath){
		this.module = module; this.scriptPath = scriptPath;
	}

	public void run(){
		int result = ShellScriptUtil.executeAndWaitForShell(scriptPath);
		//Debugg.errln("@@@@ RAN " + result);
		if (result == ShellScriptUtil.shellScriptNoError)
			status = 0;
		else
			status = -1;
		module.resultsReturned();
	}
}

