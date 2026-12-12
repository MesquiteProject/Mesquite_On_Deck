package mesquite.soga.BPPRunner;

import java.io.File;

import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.externalCommunication.lib.AppChooser;
import mesquite.lib.CompatibilityTest;
import mesquite.lib.ExternalProcessManager;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteModule;
import mesquite.lib.StringUtil;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;

public class BPPRunner extends MesquiteModule {
	boolean useBuiltInIfAvailable = false;
	String builtinVersion;
	String alternativeManualPath ="";
	String bppPath;



	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}

	public Class getDutyClass() {
		return null;
	}

	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyMolecularData();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("alternativeManualPath".equalsIgnoreCase(tag)) {
			alternativeManualPath = content;
		}
		else if ("useBuiltInIfAvailable".equalsIgnoreCase(tag)) {
			useBuiltInIfAvailable = MesquiteBoolean.fromTrueFalseString(content);
		}
		super.processSingleXMLPreference(tag, content);
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		if (!StringUtil.blank(alternativeManualPath))
			StringUtil.appendXMLTag(buffer, 2, "alternativeManualPath", alternativeManualPath);  
		StringUtil.appendXMLTag(buffer, 2, "useBuiltInIfAvailable", useBuiltInIfAvailable);  
		String s = super.preparePreferencesForXML();
		if (StringUtil.notEmpty(s))
			return s+buffer.toString();
		else 
			return buffer.toString();

	}
	AppChooser appChooser;
	/*.................................................................................................................*/

	public void addRunnerOptionsToQueryOptions(ExtensibleDialog dialog) {

		appChooser = new AppChooser("bpp", "bpp", useBuiltInIfAvailable, alternativeManualPath);
		appChooser.addToDialog(dialog);
	}


	/*.................................................................................................................*/

	public void processRunnerOptions() {

		if (appChooser!=null) {
			bppPath = appChooser.getPathToUse();
			alternativeManualPath = appChooser.getManualPath(); //for preference writing
			useBuiltInIfAvailable = appChooser.useBuiltInExecutable(); //for preference writing
			builtinVersion = appChooser.getVersion(); //for informing user; only if built-in
		}
	}


	/*======================================================*/
	public boolean executeBPPInAllSubfolders(String analysisPath) {

		BPPThread thread = new BPPThread(this, analysisPath);
		thread.start();

		try {
				Thread.sleep(1000);
		}
		catch (InterruptedException e){
			MesquiteMessage.notifyProgrammer("InterruptedException in bpp monitoring");
			return false;
		}
		
		return true;
		
	}
	
	/*======================================================*/
	public boolean executeBPPInAllSubfoldersInternal(String analysisPath) {

		if (StringUtil.blank(analysisPath))
			return false;
		File directory = new File(analysisPath);
		if (directory.exists() && directory.isDirectory()) {
			ProgressIndicator progIndicator = new ProgressIndicator(getProject(),"bpp");
			progIndicator.setStopButtonName("Stop");
			progIndicator.start();
			boolean abort = false;
			String[] files = directory.list();

			for (int i=0; i<files.length; i++) {  
				progIndicator.spin();
				if (progIndicator.isAborted())
					abort = true;
				if (abort)
					break;
				if (files[i]==null )
					;
				else {
					String subDirectoryPath = analysisPath + MesquiteFile.fileSeparator + files[i];
					File subDirectory = new File(subDirectoryPath);
					if (subDirectory.exists() && subDirectory.isDirectory()) {
						String[] bppFiles = subDirectory.list();
						for (int j=0; j<bppFiles.length;j++) { 
							if (StringUtil.endsWithIgnoreCase(bppFiles[j], ".ctl")) {
								String fileToExecute = subDirectoryPath + MesquiteFile.fileSeparator + bppFiles[j];
								logln("Running bpp analysis on: " + fileToExecute);  //bpp --cfile bpprun.input.ctl
								boolean success = ExternalProcessManager.executeProgram(this, bppPath, "bpp", "--cfile "+bppFiles[j], subDirectoryPath, null, true, progIndicator);
							}
						}

					}
				}
			}
			progIndicator.goAway();
		}

		return true;

	}

	public String getName() {
		return "bpp runner";
	}


}


class BPPThread extends Thread {
	BPPRunner bppRunner;
	String analysisPath;
	boolean done=false;
	public BPPThread(BPPRunner bppRunner, String analysisPath) {
		this.bppRunner = bppRunner;
		this.analysisPath = analysisPath;
	}
	
	public void run() {
		bppRunner.executeBPPInAllSubfoldersInternal(analysisPath);
		done=true;
	}
	public boolean isDone() {
		return done;
	}
}
