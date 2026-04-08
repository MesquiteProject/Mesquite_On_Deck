/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DFOILRunner;
/*~~  */


import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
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
import mesquite.soga.lib.DFOILResult;
import mesquite.soga.lib.GhostParserResult;

/* ======================================================================== */
public class DFOILRunner extends MesquiteModule implements ActionListener {  
	String dfoilDirectory = "";
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		addMenuItem("D-FOIL Settings...", new MesquiteCommand("querySettings", this));
	/*	if (StringUtil.blank(pathAdditions) || StringUtil.blank(dfoilDirectory))
			if (querySettings())
				return false;
				*/
		return true;
	}
	/*.................................................................................................................*/
	SingleLineTextField dfoilDirF;
	boolean querySettings(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "D-FOIL settings",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		 dfoilDirF = dialog.addTextField ("Directory of D-FOIL", dfoilDirectory, 60, true);
			Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
			programBrowseButton.setActionCommand("programBrowse");

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			dfoilDirectory = dfoilDirF.getText();
			if (!dfoilDirectory.endsWith(MesquiteFile.fileSeparator))
				dfoilDirectory += MesquiteFile.fileSeparator;
			
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("programBrowse")) {
			String dfoilDirectoryTemp = MesquiteFile.chooseDirectory("Choose folder with DFOIL (e.g., with dfoil.py):", dfoilDirectory);
			if (!StringUtil.blank(dfoilDirectoryTemp)) {
				dfoilDirectory = dfoilDirectoryTemp;
				if (dfoilDirF != null)
					dfoilDirF.setText(dfoilDirectory);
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
		StringUtil.appendXMLTag(buffer, 2, "dfoilDirectory", StringUtil.tokenize(dfoilDirectory));  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("dfoilDirectory".equalsIgnoreCase(tag)){
			dfoilDirectory = parser.getFirstToken(content);
		}
}
	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		
		if (checker.compare(this.getClass(), "Queries DFOIL settings", null, commandName, "querySettings")) {
			if (querySettings()){
				parametersChanged();
				}
		}
		
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	public Class getDutyClass() {
		return DFOILRunner.class;
	}

	public String getName() {
		return "D-FOIL runner";
	}

	public String getExplanation() {
		return "Runs D-FOIL";
	}

	String getTreeString(MesquiteTree tree){
		return tree.writeTreeByT0Names(true);
	}
	ExternalProcessManager externalProcessManager;
	DFOILThread thread;
	MesquiteCommand returnedCommand;
//	String uniquePath;
	String rootDir;
	/* returns file path to results of D-FOIL */
	public boolean runDFOIL(String pathToCountsFile, MesquiteCommand returnedCommand){
		results = null;
		/*	if (!PythonUtil.python3Available())
			PythonUtil.pythonSettings(this);
		if (!PythonUtil.python3Available())
			return null;
		*/
		
		//Debugg.errln("@@@@ Starting DFOIL");
		this.returnedCommand = returnedCommand;
		rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  

	//	String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));
	//	uniquePath = rootDir + unique;
		
		String script = "";
		
		script += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//script += "echo $PATH > path.log\n";
		String pythonCommand = "python"; //PythonUtil.python3Path;
		if (!dfoilDirectory.endsWith(MesquiteFile.fileSeparator))
			dfoilDirectory += MesquiteFile.fileSeparator;
	String arguments = StringUtil.protectFilePathForCommandLine(dfoilDirectory + "dfoil.py");
		arguments += " --infile " + StringUtil.protectFilePathForCommandLine(pathToCountsFile);
		arguments += " --out " + "dfoilOut.txt";
		
		script += pythonCommand + " " + arguments + " 2> " +StringUtil.protectFilePathForCommandLine(rootDir + "DFOIL.log") + "\n";
		String scriptPath = rootDir + "DFOIL.bat";
		MesquiteFile.putFileContents(scriptPath, script, false);

		String scriptBash = "";
		//scriptBash += "export BASH_ENV=\"$HOME/.bashrc\"\n";
		scriptBash += ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//scriptBash += "PATH=$PATH:/usr/local/bin\n";

		//bash -c 'source ~/.bashrc && your_command'
		scriptBash += "chmod +x DFOIL.bat\n";
		scriptBash += "bash -c 'source ~/.bash_profile && ./DFOIL'.bat > batch.log 2> batcherror.log\n";
		String scriptBashPath = rootDir + "bash.bat";
		MesquiteFile.putFileContents(scriptBashPath, scriptBash, false);

		logln("Sending gene trees and species tree to DFOIL for analysis.");
		thread = new DFOILThread(this, scriptBashPath);
		thread.start(); 
		return true;
	}
	public DFOILResult[] getDFOILResults(){
		return results;
	}
	
	DFOILResult[] results;
	
	void resultsReturned(){
		if (thread.status == -1){
			logln("D-FOIL calculations failed.");
		}
		String outputFilePath = rootDir+"dfoilOut.txt";
		if (MesquiteFile.fileExists(outputFilePath)){
			logln("D-FOIL done; harvesting results.");
			String[][] gpResults = MesquiteFile.getTabDelimitedTextFile(outputFilePath, false);
			if (gpResults != null){
				if (false){
					for (int i = 0; i<gpResults.length; i++){
						for (int column = 0; column<gpResults[i].length; column++){
							System.err.print("\t" + gpResults[i][column]);
						}
						System.err.println("");
					}
				}

				results = new DFOILResult[gpResults.length];
				for (int i = 0; i<gpResults.length; i++){
					results[i] = new DFOILResult(gpResults[i]);
				}
			}
			returnedCommand.doItMainThread("success", null, this);
		}
		else {
			logln("D-FOIL problems.");
			showSupportDirectory();
			returnedCommand.doItMainThread("failure", null, this);
			}
	}
	
}

class DFOILThread extends Thread {
	DFOILRunner module; String scriptBashPath;
	int status = 1;
	public DFOILThread(DFOILRunner module, String scriptBashPath){
		this.module = module; this.scriptBashPath = scriptBashPath;
	}
	
	public void run(){
		int result = ShellScriptUtil.executeAndWaitForShell(scriptBashPath);
		//Debugg.errln("@@@@ RAN " + result);
		if (result == ShellScriptUtil.shellScriptNoError)
			status = 0;
		else
			status = -1;
		module.resultsReturned();
	}
}

