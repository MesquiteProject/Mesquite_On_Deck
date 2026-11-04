/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.IQTREEConcordanceTEMP;
/*~~  */


import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Label;
import java.awt.Panel;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

import javax.swing.JLabel;

import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.DNAData;
import mesquite.externalCommunication.lib.AppChooser;
import mesquite.lib.*;
import mesquite.lib.duties.TreeWindowAssistantA;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.duties.TreesManager;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.soga.lib.IQTREEUtils;
import mesquite.zephyr.lib.ZephyrUtil;

/* ======================================================================== */
public class IQTREEConcordanceTEMP extends TreeWindowAssistantSGA implements ActionListener {  
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {

		return true;
	}

	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	/*.................................................................................................................*/
	public String getName() {
		return "(!) Attach IQ-TREE Concordance Factors";
	}
	public String getNameForMenuItem() {
		return "(!) Attach IQ-TREE Concordance Factors...";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Uses the current tree in the tree window, a block of gene trees, and a concatenated matrix to do an IQ-TREE concordance analysis";
	}
	/*.................................................................................................................*/
	TreeVector geneTrees = null;
	DNAData data = null;
	Taxa taxa = null;
	Tree speciesTree = null;
	boolean singleGeneTreeBlock = false;
	boolean singleMatrix = false;

	public void setTree(Tree tree) {
		speciesTree = tree;
		taxa = speciesTree.getTaxa();
		if (getProject().getNumberTreeVectors(taxa) == 0){
			alert("Sorry, there is no block of trees to use as gene trees.");
		}
		else if (getProject().getNumberCharMatricesVisible(taxa, DNAData.class) == 0){
			alert("Sorry, there is no concatenated matrix available.");
		}
		else {
			if (getProject().getNumberTreeVectors(taxa) == 1){
				geneTrees = getProject().getTreesByNumber(taxa, 0);
				singleGeneTreeBlock = true;
			}
			if (getProject().getNumberCharMatricesVisible(taxa, DNAData.class) == 1){
				data = (DNAData)getProject().getCharacterMatrixVisible(taxa, 0, DNAData.class);
				singleMatrix = true;
			}
			boolean success = queryOptions();
			if (success)
				doIQTCA(taxa, speciesTree, geneTrees, data, iqTreePath);
		}
		iQuit();
	}

	boolean useBuiltInIfAvailable = true;
	String builtinVersion;
	String iqTreePath = ""; 
	String alternativeManualPath ="";
	JLabel gtLabel, cmLabel;
	public boolean queryOptions() {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Options for IQ-TREE Concordance Analysis",buttonPressed); 
		dialog.addLargeOrSmallTextLabel("This calls IQ-TREE to do a concordance analysis of gene trees with the current concatenated (\"species\") tree in the tree window.\n\n"
				+"Gene trees and the concatenated matrix are indicated or can be chosen below.");

		AppChooser appChooser = new AppChooser("IQ-TREE", "IQ-TREE", useBuiltInIfAvailable, alternativeManualPath);
		appChooser.addToDialog(dialog);
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		dialog.addLabel("Concatenated tree: Current tree in the tree window", Label.LEFT);
		dialog.addBlankLine();
		String gtS = "Please hit button to select";
		if (geneTrees != null)
			gtS = "From tree block \"" + geneTrees.getName() +"\"";
		gtLabel = dialog.addLabel("Gene Trees: " + gtS, Label.LEFT);
		dialog.addBlankLine();

		String cmS = "Please hit button to select";
		if (data != null)
			cmS = data.getName();
		cmLabel = dialog.addLabel("Concatenated matrix: " + cmS, Label.LEFT);
		dialog.addBlankLine();
		if (!singleGeneTreeBlock && !singleMatrix){
			Button[] stylesButtons;
			stylesButtons = dialog.addButtonRow("Gene Trees...", "Concat. Matrix...", null, this);
			stylesButtons[0].addActionListener(this);
			stylesButtons[0].setActionCommand("geneTrees");
			stylesButtons[1].addActionListener(this);
			stylesButtons[1].setActionCommand("matrix");
		}
		else if (!singleGeneTreeBlock){
			Button styleButton = dialog.addButton("Gene Trees...");
			styleButton.addActionListener(this);
			styleButton.setActionCommand("geneTrees");
		}
		else if (!singleMatrix){
			Button styleButton = dialog.addButton("Concat. Matrix...");
			styleButton.addActionListener(this);
			styleButton.setActionCommand("matrix");
		}

		dialog.addBlankLine();

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			iqTreePath = StringUtil.protectFilePath(appChooser.getPathToUse());
			alternativeManualPath = appChooser.getManualPath(); //for preference writing
			useBuiltInIfAvailable = appChooser.useBuiltInExecutable(); //for preference writing
			builtinVersion = appChooser.getVersion(); //for informing user; only if built-in
			storePreferences();
		}
		dialog.dispose();
		if (buttonPressed.getValue() == 0 && (geneTrees == null || data == null)) {
			alert("You must select the block of gene trees and the matrix to be used");
			return false;
		}
		return (buttonPressed.getValue()==0);
	}

	void resetLabels(){
		String gtS = "Please hit button to select";
		if (geneTrees != null)
			gtS = "From tree block \"" + geneTrees.getName() +"\"";
		gtLabel.setText("Gene Trees: " + gtS);

		String cmS = "Please hit button to select";
		if (data != null)
			cmS = data.getName();
		cmLabel.setText("Concatenated matrix: " + cmS);
	}

	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("geneTrees"))
			geneTrees = getProject().chooseTrees(containerOfModule(), taxa,"Choose gene trees for IQ-TREE concordance analysis");
		else if (e.getActionCommand().equalsIgnoreCase("matrix"))
			data = (DNAData)getProject().chooseData(containerOfModule(), taxa, DNAData.class, "Choose concatenated matrix for IQ-TREE concordance analysis");
		resetLabels();
	}
	boolean treeIsComplete(Tree speciesTree){
		Taxa taxa = speciesTree.getTaxa();
		for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
			if (!speciesTree.taxonInTree(kt))
				return false;
		}
		return true;
	}
	/*.................................................................................................................*/
	public void doIQTCA(Taxa taxa, Tree speciesTree, TreeVector geneTrees, DNAData data, String iqTreePath){
		String rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		Debugg.errln("################ doIQTCA #############");
		//getting gene trees
		int numGTrees = geneTrees.size();
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		MesquiteTree clone = new MesquiteTree(taxa);
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)geneTrees.getTree(itr);
			clone.setToClone(geneTree);
			clone.pruneTaxaNotInCommon((MesquiteTree)speciesTree, false);
			if (clone.numberOfTerminalsInClade(clone.getRoot())>3){
			outputBuffer.append(clone.writeTreeByT0Names(true));
			outputBuffer.append(";");
			outputBuffer.append(StringUtil.lineEnding());
			}
		}
		//write gene trees to file
		String geneTreeFileName = unique+"genes.tre";
		MesquiteFile.putFileContents(rootDir + geneTreeFileName, outputBuffer,false);

		//write species tree to file
		outputBuffer.setLength(0);
		String speciesTreeFileName = unique+"species.tre";
		outputBuffer.append(speciesTree.writeTreeByT0Names(true));
		outputBuffer.append(";");
		MesquiteFile.putFileContents(rootDir + speciesTreeFileName, outputBuffer,false);

		//write matrix to file
		CategoricalData useData = data;
		if (!treeIsComplete(speciesTree)){
			Debugg.errln("tree is incomplete ");
			useData = (CategoricalData)data.cloneData();
			for (int kt = 0; kt < taxa.getNumTaxa(); kt++){
				if (!speciesTree.taxonInTree(kt)){
					useData.setToInapplicable(kt);
					Debugg.errln("set to inapplicable " + kt);
				}
			}
		}
		else
		Debugg.errln("tree is complete");

		String matrixFileName = unique+"matrix.nex";
		ZephyrUtil.writeNEXUSFile(taxa, rootDir,matrixFileName, rootDir, useData, true, true, false, false, false, false, false);

		//building script
		String scriptPath = rootDir + "iqtreeScript" + unique + ".bat";
		String script = ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		script += iqTreePath + " -t " + rootDir + speciesTreeFileName +" --gcf " + geneTreeFileName + " -s " + matrixFileName +" --scf 100 --prefix out"+ unique;
		script +=  " 2> " +unique + "IQTree.log" + "\n";
		MesquiteFile.putFileContents(scriptPath, script, false);
		//running script
		logln("Sending information to IQ-TREE for concordance analysis.");
		boolean success = ShellScriptUtil.shellScriptNoError ==ShellScriptUtil.executeAndWaitForScriptInExplicitDefaultShell(scriptPath);
		boolean success2 = false;
		if (success){
			logln("IQ-Tree finished; harvesting results.");
			String outputPath = rootDir + "out" + unique + ".cf.branch";
			if (!MesquiteFile.fileExists(outputPath) && !MesquiteTrunk.developmentMode) {
				deleteSupportDirectory();
			}
			MesquiteFile outputFile = new MesquiteFile();
			outputFile.setPath(outputPath);
			success2 = false;
			if (outputFile.openReading()) {
				SimpleNamesTaxonNamer taxonNamer = new SimpleNamesTaxonNamer();
				TreeVector trees = TreeUtil.readNewickTreeFile(outputFile, null, taxa, true, true, taxonNamer, "@newickDialect.IQTREE", "IQTREE");
				outputFile.closeReading();
				if (trees != null) {
					MesquiteFile file = getProject().getHomeFile();
					trees.addToFile(file,getProject(),(TreesManager)findElementManager(TreeVector.class));
					String statsFileName = "out" + unique + ".cf.stat";
					if (MesquiteFile.fileExists(rootDir + statsFileName)) {
						MesquiteTree tree = (MesquiteTree)trees.getTree(0);
						String[][] table = MesquiteFile.getTabDelimitedTextFile(rootDir + statsFileName, false, true);
						if (table != null && table.length > 0){

							IQTREEUtils.applyStats(tree, tree.getRoot(), table);

							success2 = true;
						}
					}
					if (!success2)
						alert("The .stat file was not found. In order to read the IQ-TREE concordance analysis output properly, please read in the .branch file, and make sure the corresponding .stat file is in the same directory with it.");
				}
			}
			logln("IQ-TREE results harvested.");
			if (success2){
				MesquiteModule mbb = (MesquiteModule)findElementManager(TreeVector.class);
				if (mbb != null) {
					Object obj = mbb.doCommand("showTreesInWindow", "" + (getProject().getNumberTreeVectors()-1) + " \'autoShowPropertiesList;\'", CommandChecker.defaultChecker);
					if (obj != null && obj instanceof MesquiteModule)
						((MesquiteModule)obj).doCommand("newWindowAssistant", "#ShowConcordanceFactorsIQTREE", CommandChecker.defaultChecker);
				}
			}
			else 
				MesquiteFile.showDirectory(rootDir);
		}
		if (success2 && !MesquiteTrunk.developmentMode)
			deleteSupportDirectory(); 
		//MesquiteFile.showDirectory(rootDir);

	}

	public void processSingleXMLPreference (String tag, String content) {
		if ("alternativeManualPath".equalsIgnoreCase(tag)) 
			alternativeManualPath = content;
		else if ("useBuiltInIfAvailable".equalsIgnoreCase(tag)) 
			useBuiltInIfAvailable = MesquiteBoolean.fromTrueFalseString(content);
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		if (!StringUtil.blank(alternativeManualPath))
			StringUtil.appendXMLTag(buffer, 2, "alternativeManualPath", alternativeManualPath);  
		StringUtil.appendXMLTag(buffer, 2, "useBuiltInIfAvailable", useBuiltInIfAvailable);  
		return buffer.toString();
	}




}


