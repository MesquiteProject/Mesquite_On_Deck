package mesquite.stgt.BPPRunsFromGuideTree;

import java.awt.Checkbox;
import java.awt.Choice;
import java.io.File;
import java.util.Random;

import mesquite.bayesian.ExportForBPP.ExportForBPP;
import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.externalCommunication.lib.AppChooser;
import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.tree.Tree;
import mesquite.lib.ui.*;
import mesquite.stgt.BPPRunner.BPPRunner;
import mesquite.stgt.lib.*;

public class BPPRunsFromGuideTree extends TreeWindowAssistantSGA {

	boolean runBPP = true;
	BPPRunner bppRunner;
	ExportForBPP bppExporter;

	Tree tree;

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		bppRunner = (BPPRunner)hireEmployee(BPPRunner.class, "bpp runner");
		if (bppRunner == null)
			return sorry(getName() + " couldn't start because no bpp runner obtained.");
		bppExporter = (ExportForBPP)hireEmployee(ExportForBPP.class, "Export for BPP");
		if (bppExporter == null)
			return sorry(getName() + " couldn't start because no bpp exporter obtained.");
		loadPreferences();
		if (!MesquiteThread.isScripting()) {
			if (!queryOptions())
				return false;
		}
		
		String analysisFolderPath = MesquiteFile.chooseDirectory("Choose folder to house bpp files");
		if (analysisFolderPath==null)
			return false;
		
		bppExporter.setExportDirectory(analysisFolderPath);
		bppExporter.exportFile(null, null);

		if (runBPP) {
			//bppRunner.executeBPPInAllSubfolders(analysisFolderPath);
		}
		
		iQuit();
		return true;
	}

	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyMolecularData();
	}

	/*.................................................................................................................*/
	/*.................................................................................................................*/

	public boolean queryOptions() {
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Options for bpp",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()

		bppRunner.addRunnerOptionsToQueryOptions(dialog);
		dialog.addHorizontalLine(1);
		
		Checkbox runBPPField = dialog.addCheckBox("run bpp after files are created", runBPP);

		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLargeOrSmallTextLabel("If you use this in a publication, please cite the version of bpp you used. See (?) help button for details.");

		String s = "This function in Mesquite requires that you have already installed bpp in your computer. Details on how to cite bpp are provided at <a href=\"https://github.com/bpp/bpp?tab=readme-ov-file#citing-bpp\">https://github.com/bpp/bpp?tab=readme-ov-file#citing-bpp</a>";
		dialog.appendToHelpString(s);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			runBPP = runBPPField.getState();
			bppRunner.processRunnerOptions();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	public void setTree(Tree tree) {
		this.tree = tree;
	}

	public boolean loadModule() {
		return true;
	}


	public String getName() {
		return "BPP Runs from Guide Tree";
	}
	public String getNameForMenuItem() {
		return "BPP Runs from Guide Tree...";
	}

}
