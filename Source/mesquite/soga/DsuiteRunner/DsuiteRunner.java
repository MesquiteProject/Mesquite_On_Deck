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

import mesquite.categ.lib.DNAData;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteFileUtil;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.NameReference;
import mesquite.lib.ShellScriptUtil;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.taxa.BasicTaxonNamer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.ui.ExtensibleDialog;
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
		addMenuItem("Dsuite Location...", new MesquiteCommand("querySettings", this));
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
		dsuiteDirF = dialog.addTextField ("Folder with Dsuite", dsuiteDirectory, 60, true);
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
			if (tree.getAssociatedBit(ArcUtils.excludeNR, node)){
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
		boolean simplifyNames = false;
		public DsuiteTaxonNamer(int outgroup, boolean useT0, boolean simplifyNames){
			this.outgroup = outgroup;
			this.useT0 = useT0;
			this.simplifyNames = simplifyNames;
		}
		public String getNameToUse(Taxon taxon){
			if (taxon.getIndex() == outgroup)
				return "Outgroup";
			if (useT0)
				return "t" + taxon.getIndex();
			if (simplifyNames)
				return StringUtil.simplifyCutBlanksUnderscores(taxon.getName());


			return taxon.getName(); 
		}
		public String getNameToUse(Taxa taxa, int it){
			if (it == outgroup)
				return "Outgroup";
			if (useT0)
				return "t" + it;
			if (simplifyNames)
				return StringUtil.simplifyCutBlanksUnderscores(taxa.getTaxonName(it));
			return taxa.getTaxonName(it);
		}

	}
	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/

	//	NameReference excludeNR = NameReference.getNameReference("IntrTestExcl");

	ExternalProcessManager externalProcessManager;
	DsuiteThread thread;
	MesquiteCommand returnedCommand;
	//	String uniquePath;
	String rootDir;
	boolean useT0Names = false;
	boolean showFolder = false;
	String visibleFolder = "";
	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public boolean runDsuite(DNAData data, MesquiteTree tree, int outgroupTaxon, String pathToFiles, boolean openFChart, boolean moveToVisibleFolder, boolean showFolderAfter, MesquiteCommand returnedCommand, ProgressIndicator progIndicator){
		results = null;
		if (StringUtil.blank(dsuiteDirectory) || dsuiteDirectory.length()<4 || !MesquiteFile.fileOrDirectoryExists(dsuiteDirectory)){
			if (!querySettings())
				return false;
		if (StringUtil.blank(dsuiteDirectory) || dsuiteDirectory.length()<4){
				alert("The path to Dsuite is not set. Please use the Dsuite Location menu item.");
				return false;
		}
			else if ( !MesquiteFile.fileOrDirectoryExists(dsuiteDirectory)) {
				alert("The path to Dsuite appears to be set incorrectly. Please use the Dsuite Location menu item.");
			
			}
		}
		/*	if (!PythonUtil.python3Available())
			PythonUtil.pythonSettings(this);
		if (!PythonUtil.python3Available())
			return null;
		 */
		taxa = tree.getTaxa();

		this.returnedCommand = returnedCommand;

		if (moveToVisibleFolder)
			visibleFolder = MesquiteFileUtil.createDirectoryForFiles(this, MesquiteFileUtil.BESIDE_HOME_FILE, "DsuiteAnalysis", "-");
		rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		showFolder = showFolderAfter;
		MesquiteFile.clearDirectory(rootDir);
		boolean[] includeTaxonOrNot = tree.getTerminalTaxaAsBooleans(tree.getRoot()); 
		MesquiteTree simpleTree = tree.cloneTree(); 
		takeOutExcluded(simpleTree, simpleTree.getRoot(), includeTaxonOrNot);
		int outgroupNode = ArcUtils.findOutgroupNode(simpleTree, simpleTree.getRoot());
		if (outgroupNode<0 || simpleTree.getAssociatedBit(ArcUtils.excludeNR, outgroupNode)){
			alert("You need to designated exactly one outgroup using the outgroup tool.");
			return false;
		}		

		outgroup = simpleTree.taxonNumberOfNode(outgroupNode);
		DsuiteTaxonNamer namer = new DsuiteTaxonNamer(outgroup, useT0Names, true);
		//Save tree file
		if (includeTaxonOrNot!= null)
			for (int it = 0; it<includeTaxonOrNot.length; it++)
				if (!includeTaxonOrNot[it])
					simpleTree.snipClade(simpleTree.nodeOfTaxonNumber(it), false);//trim taxa excluded!
		simpleTree.deassignAllBranchLengths(false);
		String sTDescription = simpleTree.writeTreeWithNamer(namer, true, false);
		MesquiteFile.putFileContents(rootDir+"tree.txt", sTDescription,false, false);


		if (progIndicator != null) progIndicator.setText("Exporting matrix to VCF format");
		//Save VCF file
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(data.getNumTaxa()*(20));
		int[] taxaToIncludeInVCF = simpleTree.getTerminalTaxa(simpleTree.getRoot());
		exporter.composeMatrix((DNAData)data, outputBuffer, taxaToIncludeInVCF, namer, true);  //Write only for taxa in tree and non-excluded!
		MesquiteFile.putFileContents(rootDir+"data.vcf", outputBuffer,false, false);

		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Exporting SETS file");
		//Save SETS file
		StringBuffer setsB = new StringBuffer(taxa.getNumTaxa());
		for (int it = 0; it<taxa.getNumTaxa(); it++){ 
			if (includeTaxonOrNot[it]){// trim taxa excluded or not in tree
				setsB.append(namer.getNameToUse(taxa, it) + "\t" + namer.getNameToUse(taxa, it) + "\n");
			}
		}
		MesquiteFile.putFileContents(rootDir+"sets.txt", setsB.toString(),false, false);

		String script = "";

		if (progIndicator != null) progIndicator.increment();
		if (progIndicator != null) progIndicator.setText("Running Dsuite");
		script += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		if (!dsuiteDirectory.endsWith(MesquiteFile.fileSeparator))
			dsuiteDirectory += MesquiteFile.fileSeparator;
		if (MesquiteFile.fileExists(dsuiteDirectory))
			Debugg.errln("NO DSUITE!");
		
		// ##### COMMANDS ##################
		// #### Dsuite Dtrios --tree=species.tre alignment.vcf sets.txt
		String arguments = StringUtil.protectFilePathForCommandLine(dsuiteDirectory + "Dsuite");
		arguments += " Dtrios --tree=tree.txt data.vcf sets.txt";
		script += arguments + " 1> " +StringUtil.protectFilePathForCommandLine(rootDir + "DtriosStdOut.txt") + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "Dtrios.log") + "\n";

		// #### Dsuite Fbranch tree.txt sets_tree.txt > Fbranch.txt
		script += StringUtil.protectFilePathForCommandLine(dsuiteDirectory + "Dsuite") + " Fbranch tree.txt sets_tree.txt > Fbranch.txt"  
				+ " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "Fbranch.log") + "\n";

		script += "which python3 > whichPythonIsBeingUsed.txt\n";  //for diagnosis, in case something goes wrong, to learn which python is being used

		// #### python3 ../utils/dtools.py Fbranch.txt tree.txt		
		script += "python3 " + StringUtil.protectFilePathForCommandLine(dsuiteDirectory + "utils/dtools.py") + " Fbranch.txt tree.txt "
				+ " 1> " +StringUtil.protectFilePathForCommandLine(rootDir + "Plot.log") + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "PlotERROR.log") + "\n";

		// #### open fbranch.png		
		if (openFChart)
			script += "open " + StringUtil.protectFilePathForCommandLine(rootDir + "fbranch.png");
		// ############################


		boolean showScript = false;
		if (showScript){
		logln("Script used to run Dsuite:\n-----------------------------------------------------");
		logln(script);
		logln("-----------------------------------------------------");
		}
		String scriptPath = rootDir + "script.txt";
		MesquiteFile.putFileContents(scriptPath, script, false);

		if (progIndicator != null) progIndicator.setText("Running Dsuite", true, true);

		logln("Sending VCF file and species tree to Dsuite for analysis.");
		thread = new DsuiteThread(this, scriptPath, progIndicator);
		thread.start(); 
		return true;
	}
	public DsuiteResult[] getDsuiteResults(){
		return results;
	}

	DsuiteResult[] results;

	void resultsReturned(ProgressIndicator progIndicator){
		if (progIndicator != null) progIndicator.increment();
		if (thread.status == -1){
			logln("Dsuite calculations failed; thread result:" + thread.result);
			if (progIndicator != null) progIndicator.setText("Dsuite calculations failed");
			if (progIndicator != null) progIndicator.goAway();
		}
		else if (progIndicator != null) progIndicator.setText("Dsuite calculations finished; harvesting results");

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
			progIndicator.goAway();
			if (!StringUtil.blank(visibleFolder)){
				MesquiteFile.moveContentsOfDirectory(rootDir, visibleFolder);
				if (showFolder)
					MesquiteFile.showDirectory(visibleFolder);
			}
			else if (showFolder) 
				showSupportDirectory();
			returnedCommand.doItMainThread("success", null, this);
		}
		else {
			logln("Dsuite problems.");
			MesquiteFile.showDirectory(rootDir);
			returnedCommand.doItMainThread("failure", null, this);
		}
	}

}

class DsuiteThread extends Thread {
	DsuiteRunner module; String scriptPath;
	ProgressIndicator progIndicator;
	int status = 1;
	int result = 1;
	public DsuiteThread(DsuiteRunner module, String scriptPath, ProgressIndicator progIndicator){
		this.module = module; this.scriptPath = scriptPath; this.progIndicator = progIndicator;
	}

	public void run(){
		if (progIndicator != null) progIndicator.toFront();
		result = ShellScriptUtil.executeAndWaitForScriptInExplicitDefaultShell(scriptPath);
		if (result == ShellScriptUtil.shellScriptNoError)
			status = 0;
		else
			status = -1;
		module.resultsReturned(progIndicator);
	}
}

