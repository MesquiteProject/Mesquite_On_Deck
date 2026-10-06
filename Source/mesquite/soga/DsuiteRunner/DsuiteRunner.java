/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DsuiteRunner;
/*~~  */


import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

import mesquite.categ.lib.DNAData;
import mesquite.externalCommunication.lib.PythonUtil;
import mesquite.lib.*;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.taxa.BasicTaxonNamer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.taxa.TaxonNamer;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TranslationTable;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.molec.ExportVCF.ExportVCF;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.DsuiteResult;

/* ======================================================================== */
public class DsuiteRunner extends MesquiteModule implements ActionListener {  
	String dsuiteDirectory = "";
	Taxa taxa;
	int outgroup = -1;
	ExportVCF exporter;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		addMenuItem("Dsuite Settings...", new MesquiteCommand("querySettings", this));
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
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Dsuite settings",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		dsuiteDirF = dialog.addTextField ("Directory of Dsuite", dsuiteDirectory, 60, true);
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
			String dsuiteDirectoryTemp = MesquiteFile.chooseDirectory("Choose folder with Dsuite:", dsuiteDirectory);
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
		return DsuiteRunner.class;
	}

	public String getName() {
		return "Dsuite runner";
	}

	public String getExplanation() {
		return "Runs Dsuite";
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
	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
//	public void writeTreeByTaxonNamer(int node, StringBuffer treeDescription, boolean associatedUseComments, TaxonNamer taxonNamer) {
//	public boolean readTree(String TreeDescription, TaxonNamer namer) {
class DsuiteTaxonNamer extends BasicTaxonNamer {
	int outgroup=-1;
	boolean useT0 = false;
	public DsuiteTaxonNamer(int outgroup, boolean useT0){
		this.outgroup = outgroup;
		this.useT0 = useT0;
	}
	public String getNameToUse(Taxon taxon){
		if (taxon.getIndex() == outgroup)
			return "Outgroup";
		if (useT0)
			return "t" + taxon.getIndex();
			
		return taxon.getName(); 
	}
	public String getNameToUse(Taxa taxa, int it){
		if (it == outgroup)
			return "Outgroup";
		if (useT0)
			return "t" + it;
		return taxa.getTaxonName(it);
	}

}
/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/

	NameReference excludeNR = NameReference.getNameReference("IntrTestExcl");

	ExternalProcessManager externalProcessManager;
	DsuiteThread thread;
	MesquiteCommand returnedCommand;
	//	String uniquePath;
	String rootDir;
	boolean useT0Names = false;
	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public boolean runDsuite(DNAData data, MesquiteTree tree, int outgroupTaxon, String pathToFiles, MesquiteCommand returnedCommand){
		results = null;
		/*	if (!PythonUtil.python3Available())
			PythonUtil.pythonSettings(this);
		if (!PythonUtil.python3Available())
			return null;
		 */
		taxa = tree.getTaxa();

		//Debugg.errln("@@@@ Starting Dsuite");
		this.returnedCommand = returnedCommand;
		

		rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		MesquiteFile.clearDirectory(rootDir);
		boolean[] includeTaxonOrNot = tree.getTerminalTaxaAsBooleans(tree.getRoot()); 
		MesquiteTree simpleTree = tree.cloneTree(); 
		takeOutExcluded(simpleTree, simpleTree.getRoot(), includeTaxonOrNot);
		int outgroupNode = ArcUtils.findOutgroupNode(simpleTree, simpleTree.getRoot());
		if (outgroupNode<0){
			System.err.println("Outgroup not designated ");
			logln("Outgroup not designated ");
			return false;
		}		
		
		outgroup = simpleTree.taxonNumberOfNode(outgroupNode);
		DsuiteTaxonNamer namer = new DsuiteTaxonNamer(outgroup, useT0Names);
		//Save tree file
		if (includeTaxonOrNot!= null)
			for (int it = 0; it<includeTaxonOrNot.length; it++)
				if (!includeTaxonOrNot[it])
					simpleTree.snipClade(simpleTree.nodeOfTaxonNumber(it), false);//trim taxa excluded!
		simpleTree.deassignAllBranchLengths(false);
		String sTDescription = simpleTree.writeTreeWithNamer(namer, true, false);
		MesquiteFile.putFileContents(rootDir+"tree.txt", sTDescription,false, false);
			
		//Save VCF file
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(data.getNumTaxa()*(20));
		int[] taxaToIncludeInVCF = simpleTree.getTerminalTaxa(simpleTree.getRoot());
		exporter.composeMatrix((DNAData)data, outputBuffer, taxaToIncludeInVCF, useT0Names, true, true);  //Write only for taxa in tree and non-excluded!
		MesquiteFile.putFileContents(rootDir+"data.vcf", outputBuffer,false, false);
		
		//Save SETS file
		StringBuffer setsB = new StringBuffer(taxa.getNumTaxa());
		for (int it = 0; it<taxa.getNumTaxa(); it++){ 
			if (includeTaxonOrNot[it]){// trim taxa excluded or not in tree
				String tName = "t" + it;
				if (!useT0Names)
					tName = ParseUtil.tokenize(taxa.getTaxonName(it));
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

		script += arguments + " 1> " +StringUtil.protectFilePathForCommandLine(rootDir + "Dtrios.log") + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "DtriosERROR.log") + "\n";
		script += StringUtil.protectFilePathForCommandLine(dsuiteDirectory + "Dsuite") + " Fbranch tree.txt sets_tree.txt > Fbranch.txt"  
				+ " 1> " +StringUtil.protectFilePathForCommandLine(rootDir + "Fbranch.log") + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "FbranchERROR.log") + "\n";
		script += "/opt/anaconda3/bin/python3 " + StringUtil.protectFilePathForCommandLine(dsuiteDirectory + "utils/dtools.py") + " Fbranch.txt tree.txt "
				+ " 1> " +StringUtil.protectFilePathForCommandLine(rootDir + "Plot.log") + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "PlotERROR.log") + "\n";
		String scriptPath = rootDir + "script.bat";
		MesquiteFile.putFileContents(scriptPath, script, false);

	/*	String scriptBash = "#!/bin/bash\n";
		scriptBash += "export BASH_ENV=\"$HOME/.bashrc\"\n";
		scriptBash += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		scriptBash += "chmod +x script.bat\n";
		scriptBash += "bash -c 'source ~/.bash_profile && ./script.bat' > batch.log 2> batcherror.log\n";
		String scriptBashPath = rootDir + "bash.bat";
		MesquiteFile.putFileContents(scriptBashPath, scriptBash, false);
		logln("Sending gene trees and species tree to DAFT for analysis.");
*/
		logln("Sending gene trees and species tree to Dsuite for analysis.");
		showSupportDirectory();
		thread = new DsuiteThread(this, scriptPath);
		thread.start(); 
		return true;
	}
	public DsuiteResult[] getDsuiteResults(){
		return results;
	}

	DsuiteResult[] results;

	void resultsReturned(){
		if (thread.status == -1){
			logln("Dsuite calculations failed.");
		}
		String outputFilePath = rootDir+"sets_tree.txt";
		if (MesquiteFile.fileExists(outputFilePath)){
			logln("Dsuite done; harvesting results.");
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

				results = new DsuiteResult[dsResults.length-1];
				for (int i = 1; i<dsResults.length; i++){ //0 is header
					results[i-1] = new DsuiteResult(dsResults[i], taxa, outgroup, useT0Names);
				}
			}
			returnedCommand.doItMainThread("success", null, this);
		}
		else {
			logln("Dsuite problems.");
			showSupportDirectory();
			returnedCommand.doItMainThread("failure", null, this);
		}
	}

}

class DsuiteThread extends Thread {
	DsuiteRunner module; String scriptPath;
	int status = 1;
	public DsuiteThread(DsuiteRunner module, String scriptPath){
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

