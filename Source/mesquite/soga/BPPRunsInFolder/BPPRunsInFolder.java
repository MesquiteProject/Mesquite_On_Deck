package mesquite.soga.BPPRunsInFolder;

import java.awt.Checkbox;
import java.awt.Choice;
import java.io.File;
import java.util.Random;

import mesquite.bayesian.ExportForBPP.ExportForBPP;
import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.externalCommunication.lib.AppChooser;
import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.duties.MesquiteInit;
import mesquite.lib.duties.TreeSearcher;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.*;
import mesquite.soga.BPPRunner.BPPRunner;
import mesquite.soga.lib.*;

public class BPPRunsInFolder extends MesquiteInit {

	BPPRunner bppRunner;

	Tree tree;

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {

		addMenuItem(MesquiteTrunk.analysisMenu, "Run BPP on Folder...", makeCommand("runBPP",this));

		return true;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Runs bpp in folder", "", commandName, "runBPP")) {
			runBPP();
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/*.................................................................................................................*/
	public boolean runBPP () {
		bppRunner = (BPPRunner)hireEmployee(BPPRunner.class, "bpp runner");
		if (bppRunner == null)
			return sorry(getName() + " couldn't start because no bpp runner obtained.");
		loadPreferences();
		if (!MesquiteThread.isScripting()) {
			if (!queryOptions())
				return false;
		}

		String analysisFolderPath = MesquiteFile.chooseDirectory("Choose folder with bpp files");
		if (analysisFolderPath==null)
			return false;

		bppRunner.executeBPPInAllSubfolders(analysisFolderPath);
		return true;

	}
	/*.................................................................................................................*/

	public boolean queryOptions() {
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Options for bpp",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()

		bppRunner.addRunnerOptionsToQueryOptions(dialog);
		dialog.addHorizontalLine(1);


		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLargeOrSmallTextLabel("If you use this in a publication, please cite the version of bpp you used. See (?) help button for details.");

		String s = "This function in Mesquite requires that you have already installed bpp in your computer. Details on how to cite bpp are provided at <a href=\"https://github.com/bpp/bpp?tab=readme-ov-file#citing-bpp\">https://github.com/bpp/bpp?tab=readme-ov-file#citing-bpp</a>";
		dialog.appendToHelpString(s);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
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
		return "BPP Runs in Folder";
	}
	public String getNameForMenuItem() {
		return "BPP Runs in Folder...";
	}

	public boolean initialize(Taxa taxa) {
		return true;
	}

	public Class getCharacterClass() {
		return null;
	}

	public int fillTreeBlock(TreeVector treeList) {
		return 0;
	}

}
