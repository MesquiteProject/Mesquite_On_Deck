/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.MapDiscordantGenePreferences;
/*~~  */

import java.util.*;

import org.apache.commons.math3.stat.inference.ChiSquareTest;

import java.awt.*;
import java.awt.event.KeyEvent;

import mesquite.categ.lib.DNAState;
import mesquite.categ.lib.MolecularData;
import mesquite.lib.*;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.CharacterPartition;
import mesquite.lib.characters.CharactersGroup;
import mesquite.lib.duties.*;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ListDialog;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquiteMenuItem;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenu;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.RadioButtons;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.ArcLegend;
import mesquite.soga.lib.ArcOperator;
import mesquite.soga.lib.ArcRecord;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.GeneScoreOfTree;
import mesquite.soga.lib.MatrixAndBits;


/* ======================================================================== */
public class MapDiscordantGenePreferences extends TreeWindowAssistantISGA {  //SHOULD BE ONE TREE DISPLAY ONLY
	TreeSource geneTreeSource;
	MatrixSourceCoord matrixGroupSource;

	GeneScoreOfTree scoreTask;
	GenePrefBranchMoveMapExtra qSExtra;
	boolean ready = true;

	//calculationsOptions
	int numThreads = 2;
	boolean chosenDonates = false;
	boolean prohibitMoveToAncestor = true;
	boolean prohibitMoveToFromAunt = true;
	int mrcaProximityForbidden = 0;

	MesquiteCommand ctC = null;
	MesquiteString scoreTaskName = new MesquiteString();

	// OPTIONS OF WHAT TO SHOW
	static int SHOW_CHI2 = 0;
	static int SHOW_GENECOUNT = 1;
	int signalStrengthMeasure = 0;


	/* REPORT chi2 in mouseover
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		loadPreferences();
		makeMenu("MapDiscordantGenePrefs");
		MesquiteMenuItemSpec mmis = addMenuItem("Calculate", new MesquiteCommand("recalculate", this)); 
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));
		addMenuSeparator();
		addMenuItem( "Close MapDiscordantGenePrefs", makeCommand("closeAttracted",  this));
		addMenuSeparator();
		ctC = makeCommand("setDistance",  this);
		if (!MesquiteThread.isScripting()){
			geneTreeSource = (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
			matrixGroupSource = (MatrixSourceCoord)hireNamedEmployee(MatrixSourceCoord.class, "#CharMatrixCoordIndep", DNAState.class);
			scoreTask = (GeneScoreOfTree)hireEmployee(GeneScoreOfTree.class, "Score of each gene's fit to species tree");
			if (scoreTask == null)
				return sorry("Sorry, no score module was found");
			((MesquiteModule)scoreTask).setUseMenubar(false);
			if (scoreTask.getObjectUsed() != GeneScoreOfTree.TREE)
				((MesquiteModule)geneTreeSource).setUseMenubar(false);
			if (scoreTask.getObjectUsed() != GeneScoreOfTree.SITEPARTITION)
				((MesquiteModule)matrixGroupSource).setUseMenubar(false);
			((MesquiteModule)scoreTask).setHiringCommand(ctC);
			scoreTaskName.setValue(scoreTask.getName());
		}
		else
			ready = false;
		if (numModulesAvailable(GeneScoreOfTree.class)>1) {
			MesquiteSubmenuSpec mss = addSubmenu(null, "Score for Gene's fit to Species Tree", ctC, GeneScoreOfTree.class);
			mss.setSelected(scoreTaskName);
		}

		addMenuItem("Introgression Distance Restrictions...", new MesquiteCommand("queryBranchMovesAllowed", this));
		addMenuItem("Donate or Receive When Chosen Branch Designated...", new MesquiteCommand("querySunMode", this));
		addMenuItem("Gene Counting Style...", new MesquiteCommand("queryCountStyle", this));
		addMenuSeparator();
		addMenuItem("Contrast of Width and Color...", new MesquiteCommand("queryContrast", this));
		addMenuItem("Number of Calculation Threads...", new MesquiteCommand("queryThreads", this));
		addMenuSeparator();
		/*if (MesquiteTrunk.developmentMode){
			addMenuSeparator();
			addMenuItem("Dump current happiness", new MesquiteCommand("dumpCurrent", this));  //Debugg.println
			addMenuItem("Dump branch move preferences", new MesquiteCommand("dumpAttractions", this));  //Debugg.println
			addMenuSeparator();
		}*/
		return true;
	} 

	MCharactersDistribution getMatrix(Taxa taxa, int im){
		if (im < getNumberOfMatrices(taxa)) {
			CharacterData data = getProject().getCharacterMatrixVisible(taxa, im, MolecularData.class);
			return data.getMCharactersDistribution();
		}
		return null;
	}
	int getNumberOfMatrices(Taxa taxa){
		return getProject().getNumberCharMatrices(null, taxa, MolecularData.class, true);

	}
	int getNumberOfMatricesAndGroups(Taxa taxa){
		resetIfNeeded(taxa);

		return groupBits.size();

	}

	CharacterData dataForSites = null;
	Vector groupBits = new Vector();

	CharacterData resetIfNeeded(Taxa taxa){
		MCharactersDistribution matrix = matrixGroupSource.getCurrentMatrix(taxa);
		mesquite.lib.characters.CharacterData data = matrix.getParentData();
		if (data != dataForSites){
			if (dataForSites != null)
				dataForSites.removeListener(this);
			data.addListener(this);
			dataForSites = data;
			groupBits.removeAllElements();
		}
		if (groupBits.size() == 0){  //if reset was needed, all elements would have been removed
			//Record Bits for each group in partition
			//set listener to update as needed
			Debugg.errln("resetting partition bits in MDGP");
			Vector groupsFound = new Vector();
			CharacterPartition cPart = (CharacterPartition)data.getCurrentSpecsSet(CharacterPartition.class);
			for (int ic = 0; ic<data.getNumChars(); ic++){
				CharactersGroup icG = (CharactersGroup)cPart.getProperty(ic);
				int whichGroup = groupsFound.indexOf(icG);
				if (whichGroup<0){
					groupsFound.addElement(icG);
					Bits gBits = new Bits(data.getNumChars());
					gBits.setName(icG.getName());
					gBits.setBit(ic, true);
					groupBits.addElement(gBits);
				}
				else {
					Bits gBits = (Bits)groupBits.elementAt(whichGroup);
					gBits.setBit(ic, true);
				}
			}
			for (int ig = 0; ig<groupBits.size(); ig++){

				Bits gBits = (Bits)groupBits.elementAt(ig);
				gBits.recordStartAndEnd();
			}
			Debugg.errln(" partition bits reset");
		}
		return data;
	}

	MatrixAndBits getMatrixAndBits(Taxa taxa, int im){
		MCharactersDistribution matrix = matrixGroupSource.getCurrentMatrix(taxa);
		mesquite.lib.characters.CharacterData data = resetIfNeeded(taxa);

		return new MatrixAndBits(data, (Bits)groupBits.elementAt(im));
	}
	/** passes which object changed, along with optional Notification object with details (e.g., code number (type of change) and integers (e.g. which character))*/
	public void changed(Object caller, Object obj, Notification notification){
		if (obj == dataForSites && !Notification.appearsCosmeticOrSelection(notification)){
			groupBits.removeAllElements();
		}
	}
	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (MesquiteThread.isScripting() || qSExtra == null)
			return;
		if (employee == geneTreeSource && scoreTask.getObjectUsed() == GeneScoreOfTree.TREE){
			if (!Notification.appearsCosmeticOrSelection(notification)){
				qSExtra.calculationsStale = true;
				qSExtra.resetForTree();
			}
		}
		else if (employee == matrixGroupSource && scoreTask.getObjectUsed() == GeneScoreOfTree.SITEPARTITION){
			if (!Notification.appearsCosmeticOrSelection(notification)){
				groupBits.removeAllElements();
				qSExtra.calculationsStale = true;
				qSExtra.resetForTree();
			}
		}
	}


	/*.................................................................................................................*/
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		qSExtra = new GenePrefBranchMoveMapExtra(this, treeDisplay, numThreads);
		return qSExtra;
	}
	/*.................................................................................................................*
	void chooseNumThreads(){
		MesquiteInteger mi = new MesquiteInteger(4);
		boolean ok = QueryDialogs.queryInteger(containerOfModule(), "Number of threads", "Number of parallel calculations (threads)", false, mi);
		if (ok && mi.isCombinable() && mi.getValue()<128 && mi.getValue()>0)
			numThreads = mi.getValue();
		else
			numThreads = 1;
		storePreferences();
	}
	/*.................................................................................................................*/

	boolean queryBranchMovesAllowed(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Introgression distance restrictions",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		dialog.addLargeOrSmallTextLabel("To focus on introgression to/from different distances, some branch moves in the species tree can be prohibited. "
				+ "\n\nAn MRCA closeness setting of C prohibits moves if either the donor or recipient node is within C nodes of their most recent common ancestor (MRCA).\n\n[Defaults: Yes for aunt, yes for ancestor, 0 for MRCA]");
		Checkbox prohibitAuntCB = dialog.addCheckBox("Prohibit moves to/from aunt node to avoid signal from ILS", prohibitMoveToFromAunt);
		//	dialog.addLabel("(Such a move preference can come from ILS and not introgression)");
		Checkbox prohibitAncCB = dialog.addCheckBox("Prohibit moves to ancestor", prohibitMoveToAncestor);
		IntegerField prohibitDistanceF = dialog.addIntegerField("Prohibit moves whose MRCA is this close (0 = no prohibition)", mrcaProximityForbidden, 4);
		//	dialog.addLargeOrSmallTextLabel("\n[Defaults: Yes for aunt, yes for ancestor, 0 for MRCA]");
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		dialog.setHelpURL(null, getPath() + "index.html");
		dialog.addLabel("NOTE: The calculate will not start automatically. You will need to choose Calculate from the menu.", Label.LEFT);
		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLabel("For explanation touch on link below", Label.LEFT);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			if (qSExtra != null && (mrcaProximityForbidden != prohibitDistanceF.getValue() || prohibitMoveToFromAunt != prohibitAuntCB.getState() || prohibitMoveToAncestor != prohibitAncCB.getState()))
				qSExtra.calculationsStale = true;
			mrcaProximityForbidden = prohibitDistanceF.getValue();
			prohibitMoveToFromAunt = prohibitAuntCB.getState();
			prohibitMoveToAncestor = prohibitAncCB.getState();
			storePreferences();
		}
		dialog.dispose();
		return buttonPressed.getValue()==0;
	}
	/* ................................................................................................................. */
	boolean querySunMode(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Donate or Receive in Chosen Branch Mode (Sun)",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		/*dialog.addLargeOrSmallTextLabel("The Sun tool marks a branch as the Chosen branch. The calculations then concentrate on genes that might have "
				+"been received by that branch from other branches of the species tree, or donated by that branch to other branches. "
				+"The results of designating a Chosen branch are similar to using the Focus on Clade tool, "
				+"but more details are given, and the calculations are faster."
				+" Whether to focus on receiving or donating is determined by the option chosen below. If this option is changed, the calculations need to be redone.");*/
		dialog.addLabel("If a branch is chosen with the Sun (MapDiscordantGenePrefs) tool, ", Label.LEFT);
		dialog.addLabel("show signals of the chosen branch", Label.LEFT);
		int rdChoice = 1;
		if (chosenDonates)
			rdChoice = 0;
		RadioButtons rb = dialog.addRadioButtons(new String[]{"donating genes to other branches", "receiving genes from other branches"},rdChoice);
		dialog.addHorizontalLine(2);
		dialog.addBlankLine();
		dialog.addLabel("NOTE: The calculate will not start automatically. You will need to choose Calculate from the menu.", Label.LEFT);
		dialog.setHelpURL(null, getPath() + "index.html");


		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLabel("For explanation touch on link below", Label.LEFT);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			if (qSExtra != null && (chosenDonates != (rb.getValue()==0)))
				qSExtra.calculationsStale = true;
			chosenDonates =  rb.getValue() == 0;
			storePreferences();
		}
		dialog.dispose();
		return buttonPressed.getValue()==0;
	}
	/* ................................................................................................................. */
	/* ................................................................................................................. */
	boolean queryThreads(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Number of calculation threads",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		IntegerField threadsField = dialog.addIntegerField("Number of parallel calculations (threads)", numThreads, 4, 1, 256);
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			numThreads = threadsField.getValue();
			if (qSExtra != null)
				qSExtra.setNumThreads(numThreads);
			storePreferences();
		}
		dialog.dispose();
		return buttonPressed.getValue()==0;
	}
	/*-----------------------*
	public boolean queryContrast(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(),  "Contrast of signal strength display",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()

		dialog.addLabel("Emphasis of stronger versus weaker signals:");
		Choice widthChoice = dialog.addPopUpMenu("Width contrast", new String[]{"None", "Low (Proportional)", "Medium", "High", "Very high","Extremely High", "11"},qSExtra.widthContrast);
		Choice colorChoice = dialog.addPopUpMenu("Color contrast", new String[]{"None", "Low", "Medium", "High", "Very High", "Extremely High", "11"},qSExtra.colorContrast);


		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			qSExtra.widthContrast = widthChoice.getSelectedIndex();
			qSExtra.colorContrast = colorChoice.getSelectedIndex();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*-----------------------*/
	public boolean queryCountStyle(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(),  "Gene Counting",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()

		dialog.addLabel("Style of counting gene preference:", Label.LEFT);
		RadioButtons rb = dialog.addRadioButtons(new String[]{ "Log10 Chi2 of Alternative vs. Current", "Number of Genes Preferring Alternative"},signalStrengthMeasure);

		dialog.addHorizontalLine(1);
		dialog.addLabel("If gene counting style is Number of genes:", Label.LEFT);
		DoubleField scaleF = dialog.addDoubleField("For/Against Threshold:", qSExtra.forAgainstThreshold, 5, 0, 1.0);
		dialog.setHelpURL(null, getPath() + "index.html");

		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLabel("For explanation touch on link below", Label.LEFT);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			qSExtra.forAgainstThreshold = scaleF.getValue();
			signalStrengthMeasure = rb.getValue();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "numThreads", numThreads);  
		StringUtil.appendXMLTag(buffer, 2, "chosenDonates", chosenDonates);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("numThreads".equalsIgnoreCase(tag))
			numThreads = MesquiteInteger.fromString(content);
		if ("chosenDonates".equalsIgnoreCase(tag))
			chosenDonates = MesquiteBoolean.fromTrueFalseString(content);
	}
	/* ................................................................................................................. */
	public void endJob(){
		if (qSExtra != null)
			qSExtra.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	/** Returns the purpose for which the employee was hired (e.g., "to reconstruct ancestral states" or "for X axis"). */
	public String purposeOfEmployee(MesquiteModule employee) {
		return "to supply gene trees for comparison with concatenated tree"; // to be overridden
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("setGeneTreeSource ", geneTreeSource); 
		temp.addLine("setMatrixAndGroupsSource ", matrixGroupSource); 
		temp.addLine("setDistance ", (MesquiteModule)scoreTask); 
		temp.addLine("chosenDonates " + chosenDonates); 
		temp.addLine("prohibitMoveToAunt " + prohibitMoveToFromAunt); 
		temp.addLine("prohibitMoveToAncestor " + prohibitMoveToAncestor); 
		temp.addLine("mrcaProximityForbidden " + mrcaProximityForbidden); 
		temp.addLine("setCountStyle " + signalStrengthMeasure);
		if (qSExtra != null)
			temp.addLine("setDisplayOptions " + qSExtra.getSnapArgs()); 
		temp.addLine("ready"); 
		return temp;
	}
	MesquiteInteger pos = new MesquiteInteger();
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of branch attraction with chosen branch", "[on or off]", commandName, "closeAttracted")) {
			iQuit();
		}

		else if (checker.compare(this.getClass(), "Query branch moves allowed", "[]", commandName, "queryBranchMovesAllowed")) {
			if (queryBranchMovesAllowed()){
				qSExtra.resetForTree();
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Query whether chosen branch donates or receives", "[]", commandName, "querySunMode")) {
			if (querySunMode()){
				qSExtra.resetForTree();
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Query number of threads", "[]", commandName, "queryThreads")) {
			if (queryThreads()){
			}
		}
		else if (checker.compare(this.getClass(), "Sets option of what to show", "[item number]", commandName, "setCountStyle")) {
			int which = MesquiteInteger.fromString(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(which)){
				signalStrengthMeasure = which;
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Query contrast options", "[]", commandName, "queryContrast")) {
			if (qSExtra != null && qSExtra.queryContrast()){
				qSExtra.refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Query counting style options", "[]", commandName, "queryCountStyle")) {
			if (qSExtra != null && queryCountStyle()){
				qSExtra.refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Set display options", "[]", commandName, "setDisplayOptions")) {
			if (qSExtra != null){
				qSExtra.setSnapArgs(arguments);
			}
		}
		else if (checker.compare(this.getClass(), "Ready", "[]", commandName, "ready")) {
			ready = true;
			qSExtra.resetForTree();
			parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "recalculate")) {
			qSExtra.doCalcs();
			qSExtra.refresh();
		}
		else if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getPath() + "index.html", false);
		}
		else if (checker.compare(this.getClass(), "Dump attractions to log", "[]", commandName, "dumpAttractions")) {
			logln("Attractions of branches:");
			logln(Integer2DArray.toString(qSExtra.branchPreferenceForMoved));
			qSExtra.dumpAttractions();
		}
		else if (checker.compare(this.getClass(), "Dump attractions to log", "[]", commandName, "dumpCurrent")) {
			logln("Happiness of current tree with gene trees:");
			logln(qSExtra.geneHappinessWithCurrent.toString("\t", false));
		}
		else if (checker.compare(this.getClass(), "Show attracted to versus attracting to", "[true or false]", commandName, "chosenDonates")) {
			chosenDonates = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (qSExtra != null)
				qSExtra.resetForTree();
		}
		else if (checker.compare(this.getClass(), "MRCA proximity prohibited", "[integer]", commandName, "mrcaProximityForbidden")) {
			mrcaProximityForbidden = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (qSExtra != null)
				qSExtra.resetForTree();
		}
		else if (checker.compare(this.getClass(), "Prohibit moves to ancestor node", "[true or false]", commandName, "prohibitMoveToAncestor")) {
			prohibitMoveToAncestor = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (qSExtra != null)
				qSExtra.resetForTree();
		}
		else if (checker.compare(this.getClass(), "Prohibit moves to aunt node", "[true or false]", commandName, "prohibitMoveToAunt")) {
			prohibitMoveToFromAunt = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (qSExtra != null)
				qSExtra.resetForTree();
		}
		else if (checker.compare(this.getClass(), "Sets gene tree source", "[module]", commandName, "setGeneTreeSource")) {
			TreeSource temp = (TreeSource)replaceEmployee(TreeSource.class, arguments, "Source of gene trees", geneTreeSource);
			if (temp !=null){
				geneTreeSource = temp;
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return geneTreeSource;
			}
		}

		else if (checker.compare(this.getClass(), "Sets source of a matrix and its partition", "[module]", commandName, "setMatrixAndGroupsSource")) {
			MatrixSourceCoord temp = (MatrixSourceCoord)replaceEmployee(MatrixSourceCoord.class, arguments, "Source of matrices", matrixGroupSource);
			if (temp !=null){
				matrixGroupSource = temp;
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return matrixGroupSource;
			}
		}
		else if (checker.compare(this.getClass(), "Sets tree distance calculator", "[module]", commandName, "setDistance")) {
			GeneScoreOfTree temp = (GeneScoreOfTree)replaceEmployee(GeneScoreOfTree.class, arguments, "Gene score of tree", (MesquiteModule)scoreTask);

			if (temp !=null){
				scoreTask = temp;
				((MesquiteModule)scoreTask).setHiringCommand(ctC);
				((MesquiteModule)scoreTask).setUseMenubar(false);
				((MesquiteModule)geneTreeSource).setUseMenubar(scoreTask.getObjectUsed() == GeneScoreOfTree.TREE);
				((MesquiteModule)matrixGroupSource).setUseMenubar(scoreTask.getObjectUsed() == GeneScoreOfTree.SITEPARTITION);
				scoreTaskName.setValue(scoreTask.getName());
				if (!MesquiteThread.isScripting()){
					qSExtra.refreshThreads = true;
					qSExtra.parallelizer.reset();
					qSExtra.calculationsStale = true;
					qSExtra.resetForTree();
					parametersChanged();
				}
				return scoreTask;
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Map Discordant Gene Preferences";
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows how many genes would prefer a different tree, namely that a branch be moved onto chosen branch, or chosen branch to be moved onto the branch. This suggests that the gene might have followed a different history, i.e. introgressed." ;
	}
	public boolean isSubstantive(){
		return true;
	}   	 
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}


	public void setTree(Tree tree) {
		if (qSExtra!= null)
			qSExtra.setTree(tree);
	}


}

/* ======================================================================== */
/* ======================================================================== */
/* ======================================================================== */
/* ======================================================================== */
class GenePrefBranchMoveMapExtra extends ArcOperator implements Parallelizable, Commandable { //, ArcToolsClient   {
	MapDiscordantGenePreferences module;
	//Quartet quartet;
	ColorDistribution colorSelected = new ColorDistribution(Color.orange);
	ColorDistribution colorChecking = new ColorDistribution(Color.pink);
	ColorDistribution colorDone = new ColorDistribution(Color.black);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	//	ArcLegend legend;
	String legendMessage = "";

	//===== OPTIONS -- calculations =====
	int numThreads = 8;
	/* stored in module
	 boolean chosenDonates;
	boolean allowMoveToAncestor = false;
	boolean allowMoveToAunt = false;
	int mrcaProximityForbidden = 0;
	 */
	//===== OPTIONS -- display =====
	double forAgainstThreshold = 0.2;
	//int widthContrast = 2;
	//int colorContrast = 3;
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	Parallelizer parallelizer;
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	public TreeTool sunBranchTool;
	int chosenBranch = -1;
	NumberArray geneHappinessWithCurrent; 
	int[][] branchPreferenceForMoved;
	int[][] branchPreferenceAgainstMoved;
	boolean[][][] genesPreferringBranchMoved; // from node, to node, which gene
	//	protected double longestArc = 0; //in pixels, to estimate the extra room needed for the arc on in the tree window
	Bits myRecordOfCalculations; 
	int numGenes = 0;
	ArcToolManager atManager;
	NameReference sunBranchNR = NameReference.getNameReference("BranchAttractionFocusNode");
	Image sunIn, sunOut;
	//MesquiteTree myTree;
	public GenePrefBranchMoveMapExtra (MapDiscordantGenePreferences ownerModule, TreeDisplay treeDisplay, int numThreads) {
		super(ownerModule, treeDisplay);
		sunBranchTool = new TreeTool(this, "Focus branch selected for MapDiscordantGenePrefs", ownerModule.getPath(), "attraction.gif", 6,6,"Sun (MapDiscordantGenePrefs)", "This tool sets the focal branch of the survey of gene preferences for branch moves (MapDiscordantGenePrefs).");
		sunBranchTool.setTouchedCommand(new MesquiteCommand("toggleSunBranch",  this));
		sunBranchTool.setTouchedFieldCommand(new MesquiteCommand("toggleSunOffBranch",  this));
		((MesquiteWindow)ownerModule.containerOfModule()).addTool(sunBranchTool);
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);
		this.numThreads = numThreads;
		parallelizer = new Parallelizer(this, numThreads);
		parallelizer.setPingbackInterval(500);
		module = ownerModule;
		//	legend = new ArcLegend(treeDisplay);
		//	legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		//	legend.setScrollHeight(150);
		//	legend.setVisible(true);
		sunIn = MesquiteImage.getImage(ownerModule.getPath() + "sunIn.gif", true);
		sunOut = MesquiteImage.getImage(ownerModule.getPath() + "sunOut.gif", true);
	}

	void setNumThreads(int n){
		numThreads =n;
		if (parallelizer != null){
			parallelizer.setNumThreads(numThreads);
		}
	}
	//public TreeDisplayExtra getOperator(){ return this;}

	public String getNameForCommands() {
		// TODO Auto-generated method stub
		return null;
	}

	public String getLegendHeading() {
		return getHeader();
	}

	public String getSignalExplanation() {
		// TODO Auto-generated method stub
		return null;
	}
	public boolean canDistinguishBidirectional() {
		return false;
	}
	public boolean canDistinguishPolarized() {
		return false;
	}
	public boolean canDistinguishGhost() {
		return false;
	}
	public boolean requestTraceMode(){
		return true;
	}
	String getSnapArgs(){
		return " " + widthContrast + " " + colorContrast + " " + forAgainstThreshold;
	}
	void setSnapArgs(String args){
		MesquiteInteger pos = new MesquiteInteger();
		int wC = MesquiteInteger.fromFirstToken(args, pos);
		int cC = MesquiteInteger.fromString(args, pos);
		double fAT = MesquiteDouble.fromString(args, pos);
		if (MesquiteInteger.isCombinable(wC))
			widthContrast = wC;
		if (MesquiteInteger.isCombinable(cC))
			colorContrast = cC;
		if (MesquiteDouble.isCombinable(fAT))
			forAgainstThreshold = fAT;
	}


	/*-----------------------*/
	String getHeader(){ //SOGATODO
		String s = null;
		s = "MapDiscordantGenePrefs: Mapping how many genes prefer branch moves in the species tree.";
		if (module == null)
		return s;
		if (module.scoreTask != null)
			s += " Criterion to assess branch move: " + module.scoreTask.getName() + ".";
		s += " Signal strength measured by ";
		if (module.signalStrengthMeasure == module.SHOW_GENECOUNT){
			s += " the number of genes that prefer a branch move.";
		}
		else if (module.signalStrengthMeasure == module.SHOW_CHI2){
			s += " the log of the Chi squared statistic (for/against).";
		}
		s += "\nFor interpretation, choose Documentation menu item.";
		
		return s;
	}
	/* ................................................................................................................. */
	void resetLegend(){
			resetLegend(null, true, false);
		/*String s = getHeader();

		if (!StringUtil.blank(legendMessage)){
			s += "\n" + legendMessage;
			legend.setBackground(ColorDistribution.veryVeryLightGray);
		}
		else
			legend.setBackground(Color.white);
		s += "\n\n";
		legend.setIntroText(s);
		legend.checkSize();*/
	}
	/* ................................................................................................................. */
	void resetLegend(String sm){
		resetLegend(sm, true, false);
		/*{
		legendMessage = sm;
		String s = getHeader();

		if (!StringUtil.blank(legendMessage)){
			s += "\n---\n" + legendMessage;
			legend.setBackground(ColorDistribution.veryVeryLightGray);
		}
		else
			legend.setBackground(Color.white);
		legend.setIntroText(s);
		legend.checkSize();
		legend.repaint();*/
	}
	/* ................................................................................................................. */

	void dumpAttractions(){
		Debugg.printStackTrace("oops not working");
		/*
		for (int node = 2; node<myTree.getNumNodeSpaces(); node++){
			if (node >= 0 && genesPreferringBranchMoved != null && node< genesPreferringBranchMoved.length){
				String s = "";
				for (int i = 0; i<genesPreferringBranchMoved[node].length; i++){

					if (genesPreferringBranchMoved[node][i])
						s += " " + i;
				}
				if (StringUtil.notEmpty(s)) ownerModule.logln("Node " + node + " donating/receiving:\n" + s);
			}
		}
		 */

	}
	void repaintTree(){
		treeDisplay.repaint();
		/*
		Graphics g = treeDisplay.getGraphics();
		if (g == null)
			return;
		try {
			drawOnTree(myTree, myTree.getRoot(), g);
		}
		catch (Exception e){
			treeDisplay.repaint();
		}
		g.dispose();
		 */
	}
	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		longestArc = 0;
		if (!calculationsStale && branchPreferenceForMoved!= null && myTree != null){
			double[]xPos = treeDisplay.getTreeDrawing().x;
			double[]yPos = treeDisplay.getTreeDrawing().y;
			for (int nodeFrom=0; nodeFrom<myTree.getNumNodeSpaces();nodeFrom ++) {
				for (int nodeTo=0; nodeTo<myTree.getNumNodeSpaces();nodeTo ++) {
					if (branchPreferenceForMoved[nodeFrom][nodeTo]>0 && branchPreferenceForMoved[nodeFrom][nodeTo]>branchPreferenceAgainstMoved[nodeFrom][nodeTo]*forAgainstThreshold){
						if (treeDisplay.isUp() || treeDisplay.isDown())
							longestArc = MesquiteDouble.maximum(longestArc, Math.abs(xPos[nodeFrom]- xPos[nodeTo]));
						else
							longestArc = MesquiteDouble.maximum(longestArc, Math.abs(yPos[nodeFrom]- yPos[nodeTo]));

					}
				}
			}
		}
		borders.minimalHeightFromTips = (int)(longestArc/2);
		return borders;
	}

	/*.................................................................................................................*/
	double getMaxChi2(int node){
		if (node>=branchPreferenceForMoved.length)
			return 0;
		double maxLog = 0;
		for (int i = 0; i<branchPreferenceForMoved[node].length; i++){
			if (branchPreferenceForMoved[node][i]>0){
				double logChi2 = logChiSqAllConcord(branchPreferenceForMoved[node][i], branchPreferenceAgainstMoved[node][i]);
				if (logChi2> maxLog)
					maxLog = logChi2;
			}
		}
		return maxLog;
	}
	double getMaxChi2(){
		double maxLog = 0;
		for (int node = 0; node<branchPreferenceForMoved.length; node++){
			for (int i = 0; i<branchPreferenceForMoved[node].length; i++){
				if (branchPreferenceForMoved[node][i]>0){
					double logChi2 = logChiSqAllConcord(branchPreferenceForMoved[node][i], branchPreferenceAgainstMoved[node][i]);
					if (logChi2> maxLog)
						maxLog = logChi2;
				}
			}
		}
		return maxLog;
	}
	double getMinNonZeroChi2(int node){
		if (node>=branchPreferenceForMoved.length)
			return 0;
		double minLog = MesquiteDouble.unassigned;
		for (int i = 0; i<branchPreferenceForMoved[node].length; i++){
			if (branchPreferenceForMoved[node][i]>0){
				double logChi2 = logChiSqAllConcord(branchPreferenceForMoved[node][i], branchPreferenceAgainstMoved[node][i]);
				if (logChi2> 0 && (logChi2<minLog || minLog == MesquiteDouble.unassigned))
					minLog = logChi2;
			}
		}
		return minLog;
	}
	double getMinNonZeroChi2(){
		double minLog = MesquiteDouble.unassigned;
		for (int node = 0; node<branchPreferenceForMoved.length; node++){
			for (int i = 0; i<branchPreferenceForMoved[node].length; i++){
				if (branchPreferenceForMoved[node][i]>0){
					double logChi2 = logChiSqAllConcord(branchPreferenceForMoved[node][i], branchPreferenceAgainstMoved[node][i]);
					if (logChi2> 0 && (logChi2<minLog || minLog == MesquiteDouble.unassigned))
						minLog = logChi2;
				}
			}
		}
		return minLog;
	}


	/*.................................................................................................................*
	public void drawUnderTree(Tree tree, int node, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawUnderTree(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;

	}
	/*.................................................................................................................*/
	public void drawOnTreeRec(Tree tree, int node, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTreeRec(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;

		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();
		if (node == chosenBranch) {
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorSelected, g);
			double spotSize = treeDisplay.getTaxonSpacing()*1.5; 
			if (spotSize>32)
				spotSize = 32;
			else if (spotSize<24 && spotSize<edgeWidth*3)
				spotSize = edgeWidth*3;
			if (!module.chosenDonates)
				spotSize *= 0.9;

			int xN = (int) (treeDisplay.getTreeDrawing().x[node]  + edgeWidth/2.0 - spotSize/2.0);			
			int yN = (int)(treeDisplay.getTreeDrawing().y[node]  + edgeWidth/2.0 - spotSize/2.0);			
			if (module.chosenDonates){
				//if (!g.drawImage(sunOut, xN-edgeWidth, yN-edgeWidth, edgeWidth*2, edgeWidth*2, treeDisplay)){
				if (!g.drawImage(sunOut, xN, yN, (int)spotSize, (int)spotSize, treeDisplay)){
					ArcUtils.spotAtNode(treeDisplay, node, Color.yellow, g, 1.0, 0.8);
					ArcUtils.spotAtNode(treeDisplay, node, Color.orange, g, 0.6, 0);
					ArcUtils.spotAtNode(treeDisplay, node, Color.red, g, 0.35, 0);
					ArcUtils.spotAtNode(treeDisplay, node, Color.red, g, 0.1, 0);
				}
			}
			else {
				if (!g.drawImage(sunIn, xN, yN, (int)spotSize, (int)spotSize, treeDisplay)){
					//	if (!g.drawImage(sunIn, xN-edgeWidth, yN-edgeWidth, edgeWidth*2, edgeWidth*2, treeDisplay)){
					ArcUtils.spotAtNode(treeDisplay, node, Color.red, g, 1.0, 0.8);
					ArcUtils.spotAtNode(treeDisplay, node, Color.orange, g, 0.8, 0.6);
					ArcUtils.spotAtNode(treeDisplay, node, Color.yellow, g, 0.6, 0.3);
				}
			}
		}
		/*else  {
			//if (focalNode <=0 || focalNode == node)
			boolean nodeIsCurrentTargetBranch = false;
			boolean nodeIsCurrentMoveBranch = false;
			try {
				ParallelParams[] ps = parallelizer.getThreadParams();
				for (int i= 0; i<ps.length; i++){
					if (ps[i] != null) {
						if (node == ((MesquiteInteger)ps[i].threadObjects[2]).getValue()) {
							nodeIsCurrentTargetBranch = true;
							break;
						}
						else	if (node == ((MesquiteInteger)ps[i].threadObjects[3]).getValue()) {
							nodeIsCurrentMoveBranch = true;
							break;
						}
					}
				}
			}
			catch (Throwable t){
				nodeIsCurrentMoveBranch = true;
			}
			if (nodeIsCurrentMoveBranch) //errln("@ NO! use other storage to indicate what is being done
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorChecking, g);			
			else if (nodeIsCurrentTargetBranch)
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorSelected, g);			

			else {
				if (calculationsStale || ArcUtils.isDesignatedNode((MesquiteTree)tree, node, excludeNR))
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			
				else if (!calculationsPending && branchPreferenceForMoved != null) {
					if (module.signalStrengthMeasure == module.SHOW_GENECOUNT){ //showing arcs by number of genes preferring move
						if (chosenBranch>=0){
							int numGenesPreferring = branchPreferenceForMoved[chosenBranch][node];
							int numGenesAgainst = branchPreferenceAgainstMoved[chosenBranch][node];
							if (numGenesPreferring > 0 && numGenesPreferring>numGenesAgainst*forAgainstThreshold){
								int maxValue = IntegerArray.maximum(branchPreferenceForMoved[chosenBranch]);
								double darkness =  numGenesPreferring/(maxValue*1.0);
								darkness = Math.pow(darkness, colorContrast*colorContrast);
								double width = Math.pow(numGenesPreferring/(maxValue*1.0), widthContrast*widthContrast);
								g.setColor(ColorDistribution.aquamarine);
								ArcUtils.drawArcNodeToNode( g, treeDisplay,chosenBranch, node, (edgeWidth*4*(width)), (float)(0.6*(darkness)));
								ArcUtils.triangleAtNode(treeDisplay, node, ColorDistribution.aquamarine, 2*(width), g, module.chosenDonates);

							}
						}
						else {
							treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);	

							int maxValue = Integer2DArray.maximum(branchPreferenceForMoved);
							for (int targetBranch = 0; targetBranch< tree.getNumNodeSpaces(); targetBranch++){
								if (availableBranch(tree, targetBranch)){
									int numGenesPreferring = branchPreferenceForMoved[targetBranch][node];
									int numGenesAgainst = branchPreferenceAgainstMoved[targetBranch][node];
									if (numGenesPreferring > 0 && numGenesPreferring>numGenesAgainst*forAgainstThreshold){
										double darkness =  numGenesPreferring/(maxValue*1.0);
										darkness = Math.pow(darkness, colorContrast*colorContrast);
										double width = Math.pow(numGenesPreferring/(maxValue*1.0), widthContrast*widthContrast);
										g.setColor(ColorDistribution.aquamarine);
										ArcUtils.drawArcNodeToNode( g, treeDisplay,targetBranch, node, (edgeWidth*4*(width)), (float)(0.6*(darkness)));
									}
									//	else 
									//		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
								}
							}
						}
					}
					else if (module.signalStrengthMeasure == module.SHOW_CHI2) {//showing arcs by number of genes preferring move
						if (chosenBranch>=0){
							int numGenesPreferring = branchPreferenceForMoved[chosenBranch][node];
							int numGenesAgainst = branchPreferenceAgainstMoved[chosenBranch][node];
							double logChi2 = logChiSqAllConcord(numGenesPreferring, numGenesAgainst);

							double chi2PValue = chiSqPolarity(numGenesPreferring, numGenesAgainst, branchPreferenceForMoved[node][chosenBranch], branchPreferenceAgainstMoved[node][chosenBranch]);

							if (logChi2 > 0){
								double maxValue = getMaxChi2(chosenBranch);
								double minNonZero = getMinNonZeroChi2(chosenBranch);
								double darkness =  (logChi2-minNonZero)/((maxValue-minNonZero)*1.0);
								darkness = Math.pow(darkness, colorContrast*colorContrast);
								double width = Math.pow((logChi2-minNonZero)/((maxValue-minNonZero)*1.0), widthContrast*widthContrast);

								g.setColor(getArcColor(chi2PValue));
								ArcUtils.drawArcNodeToNode( g, treeDisplay,chosenBranch, node, (edgeWidth*4*(width)), (float)(0.6*(darkness)));
								ArcUtils.triangleAtNode(treeDisplay, node, ColorDistribution.aquamarine, 2*(width), g, module.chosenDonates);

							}
						}
						else {
							treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);	

							double maxValue = getMaxChi2();
							double minNonZero = getMinNonZeroChi2();

							for (int targetBranch = 0; targetBranch< tree.getNumNodeSpaces(); targetBranch++){
								if (availableBranch(tree, targetBranch)){
									int numGenesPreferring = branchPreferenceForMoved[targetBranch][node];
									int numGenesAgainst = branchPreferenceAgainstMoved[targetBranch][node];
									double logChi2 = logChiSqAllConcord(numGenesPreferring, numGenesAgainst);
									double chi2PValue = chiSqPolarity(numGenesPreferring, numGenesAgainst, branchPreferenceForMoved[node][targetBranch], branchPreferenceAgainstMoved[node][targetBranch]);
									if (logChi2>0){
										double darkness =  (logChi2-minNonZero)/((maxValue-minNonZero)*1.0);
										darkness = Math.pow(darkness, colorContrast*colorContrast);
										double width = Math.pow((logChi2-minNonZero)/((maxValue-minNonZero)*1.0), widthContrast*widthContrast);
										g.setColor(getArcColor(chi2PValue));
										ArcUtils.drawArcNodeToNode( g, treeDisplay,targetBranch, node, (edgeWidth*4*(width)), (float)(0.6*(darkness)));
									}
									//	else 
									//		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
								}
							}
						}
					}
				}
				else if (!parallelizer.itemUncalculated(node)){
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorDone, g);
				}			
				else {
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);
				}			
			}
		}*/
	}
	Color getArcColor(double chi2PValue){
		//42 seems like a good number. This isn't a statistical inference, just a visualization.
		//	double distanceFromHalf = 42*Math.abs(0.5 - (Math.abs(logChi2Forward)/(Math.abs(logChi2Forward)+Math.abs(logChi2Reverse))));
		//	if (distanceFromHalf>1)
		//	distanceFromHalf = 1;
		int multiplier = 1;
		int power = 8;
		double slider = 0.2;

		double mP = chi2PValue * multiplier;
		if(mP>1)
			mP = 1;
		double unslid = 1.0 - Math.pow((1-mP), power);

		double adjusted = unslid+slider;
		if (adjusted>1)
			adjusted = 1;
		return new Color((int)((1-adjusted)*255), 0, (int)((adjusted)*255));
	}

	int sunNode = 0;
	double showThreshold = 0.0;
	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
	super.drawOnTree(tree, drawnRoot, g);
		sunNode = ArcUtils.findDesignatedNode((MesquiteTree)tree, sunBranchNR);

		if (sunNode>0)
			drawOnTreeRec(tree, drawnRoot, g);
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		drawOnTree(tree, node, g);
	}

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		return null;
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}

	public void turnOff() {
		if (atManager != null)
			atManager.deregisterToListen(this);
		parallelizer.shutDown();
		try {
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(sunBranchTool);
		}
		catch (Exception e){
		}
		legend.setVisible(false);	
		removePanelPlease(legend);
		super.turnOff();
	}
	/*.................................................................................................................*/
	long lastTopologyVersion = -1;
	long lastBranchLengthsVersion = -1;
	long lastVersion = -1;
	Tree rememberedTree = null;
	public void setTree(Tree tree) {
		if (ignoreSetTree)
			return;
		if (!module.ready){
			rememberedTree = tree;
			return;
		}
		if (myTree == tree && lastTopologyVersion == ((MesquiteTree)tree).getTopologyVersion() && lastBranchLengthsVersion == ((MesquiteTree)tree).getBranchLengthsVersion() &&  chosenBranch == ArcUtils.findDesignatedNode((MesquiteTree)tree, sunBranchNR))
			return;
		myTree = (MesquiteTree)tree;
		chosenBranch = ArcUtils.findDesignatedNode(myTree, sunBranchNR);
		lastVersion = myTree.getVersionNumber();
		lastTopologyVersion = myTree.getTopologyVersion();
		lastBranchLengthsVersion = myTree.getBranchLengthsVersion();
		calculationsStale = true;
		refresh();
	}
	public void resetForTree() {
		if (!module.ready)
			return;
		if (rememberedTree != null){
			if (myTree == null)
				myTree = (MesquiteTree)rememberedTree;
			rememberedTree = null;
		}
		if (myTree == null)
			return;
		lastVersion = myTree.getVersionNumber();
		lastTopologyVersion = myTree.getTopologyVersion();
		lastBranchLengthsVersion = myTree.getBranchLengthsVersion();
		refresh();
	}
	/* ................................................................................................................. */

	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return true;
	}

	/* ................................................................................................................. */
	public void refresh() {
		if (calculationsStale){
			resetLegend("The calculations need to be done. After using the Sun and Set Excluded tools if desired, select \"Calculate\" from the menu.");
		}
		treeDisplay.redoCalculations(88129);
		treeDisplay.repaint();
	}
	boolean okToDoFullSearch = true;
	boolean ready(){
		if (myTree == null){
			resetLegend("There is no tree");
			return false;
		}
		if (module.scoreTask == null){
			resetLegend("Not ready -- no score task");
			return false;
		}
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE && module.geneTreeSource == null){
			resetLegend("Not ready --  no gene tree source");
			return false;
		}
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT && module.getNumberOfMatrices(myTree.getTaxa()) == 0){
			resetLegend("Not ready -- no source of matrices");
			return false;
		}
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.SITEPARTITION && module.getNumberOfMatricesAndGroups(myTree.getTaxa()) == 0){
			resetLegend("Not ready -- no source of matrices");
			return false;
		}
		if (!okToDoFullSearch){
			chosenBranch = ArcUtils.findDesignatedNode(myTree, sunBranchNR);
			if (chosenBranch <0){
				resetLegend("You must select exactly one branch using the branch attraction tool (sunshine).");
				return false;
			}
		}
		if (!module.ready){
			resetLegend("The module says it's not ready");
			return false;
		}
		return true;
	}
	class PrefRecord extends ArcRecord {
		double signal = MesquiteDouble.unassigned;
		Color color = null;

		public PrefRecord(int mrcaCD, boolean tipRecord, int storedAtNode) {
			super(mrcaCD, tipRecord, storedAtNode);
			conclusion = introgressionUnpolarized;
		}

		public Color getColor(){
			if (color == null)
				return arcUnpolarizedColor;
			return color;
		}

		public ArcRecord getClone() {
			PrefRecord pR = new PrefRecord(forkNode, tipRecord, storedAtNode);
			pR.color = color;
			pR.signal = signal;
			pR.receivingNode = receivingNode;
			pR.donatingNode = donatingNode;
			return pR;
		}

		public boolean showable() {
			return signal>showThreshold;
		}

		public double getSignalLevel() {
			if (MesquiteDouble.isCombinable(signal))
				return signal;
			return 0;
		}

		public String toString() {
			return "PrefRecord " + signal + " donatingNode " + donatingNode + " receivingNode " + receivingNode;
		}

		public String getOrdinalMessage(int ordinalShown) {
			// TODO Auto-generated method stub
			return null;
		}
	}
	/* ................................................................................................................. */
	public void gatherSignals(Tree tree, int node) {
		if (calculationsStale || calculationsPending || branchPreferenceForMoved==null)
			return;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			gatherSignals(tree, d);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		if (node != chosenBranch && ! ArcUtils.isDesignatedNode((MesquiteTree)tree, node, excludeNR)){
			Vector signalsHere = (Vector)signalArcs.getValue(node);
			if (module.signalStrengthMeasure == module.SHOW_GENECOUNT){ //showing arcs by number of genes preferring move
				if (chosenBranch>=0){
					int numGenesPreferring = branchPreferenceForMoved[chosenBranch][node];
					int numGenesAgainst = branchPreferenceAgainstMoved[chosenBranch][node];
					if (numGenesPreferring > 0 && numGenesPreferring>numGenesAgainst*forAgainstThreshold){
						int maxValue = IntegerArray.maximum(branchPreferenceForMoved[chosenBranch]);
						double signal =  numGenesPreferring/(maxValue*1.0);
						PrefRecord prefR = new PrefRecord(tree.mrca(chosenBranch, node), false, node);
						prefR.signal = signal;
						if (module.chosenDonates){
							prefR.receivingNode = node;
							prefR.donatingNode = chosenBranch;
						}
						else {
							prefR.receivingNode = chosenBranch;
							prefR.donatingNode = node;
						}
						signalsHere.addElement(prefR);
					}
				}
				else {

					int maxValue = Integer2DArray.maximum(branchPreferenceForMoved);
					for (int targetBranch = 0; targetBranch< tree.getNumNodeSpaces(); targetBranch++){
						if (availableBranch(tree, targetBranch)){
							int numGenesPreferring = branchPreferenceForMoved[targetBranch][node];
							int numGenesAgainst = branchPreferenceAgainstMoved[targetBranch][node];
							if (numGenesPreferring > 0 && numGenesPreferring>numGenesAgainst*forAgainstThreshold){
								double signal =  numGenesPreferring/(maxValue*1.0);
								PrefRecord prefR = new PrefRecord(tree.mrca(targetBranch, node), false, node);
								prefR.signal = signal;
								prefR.receivingNode = targetBranch;
								prefR.donatingNode = node;
								signalsHere.addElement(prefR);

							}
						}
					}
				}
			}
			else if (module.signalStrengthMeasure == module.SHOW_CHI2) {//showing arcs by number of genes preferring move
				if (chosenBranch>=0){
					int numGenesPreferring = branchPreferenceForMoved[chosenBranch][node];
					int numGenesAgainst = branchPreferenceAgainstMoved[chosenBranch][node];
					double logChi2 = logChiSqAllConcord(numGenesPreferring, numGenesAgainst);

					double chi2PValue = chiSqPolarity(numGenesPreferring, numGenesAgainst, branchPreferenceForMoved[node][chosenBranch], branchPreferenceAgainstMoved[node][chosenBranch]);

					if (logChi2 > 0){
						double maxValue = getMaxChi2(chosenBranch);
						double minNonZero = getMinNonZeroChi2(chosenBranch);
						double signal =  (logChi2-minNonZero)/((maxValue-minNonZero)*1.0);
						PrefRecord prefR = new PrefRecord(tree.mrca(chosenBranch, node), false, node);
						prefR.signal = signal;
						prefR.color = getArcColor(chi2PValue);
						if (module.chosenDonates){
							prefR.receivingNode = node;
							prefR.donatingNode = chosenBranch;
						}
						else {
							prefR.receivingNode = chosenBranch;
							prefR.donatingNode = node;
						}
						signalsHere.addElement(prefR);

					}
				}
				else {
					double maxValue = getMaxChi2();
					double minNonZero = getMinNonZeroChi2();

					for (int targetBranch = 0; targetBranch< tree.getNumNodeSpaces(); targetBranch++){
						if (availableBranch(tree, targetBranch)){
							int numGenesPreferring = branchPreferenceForMoved[targetBranch][node];
							int numGenesAgainst = branchPreferenceAgainstMoved[targetBranch][node];
							double logChi2 = logChiSqAllConcord(numGenesPreferring, numGenesAgainst);
							double chi2PValue = chiSqPolarity(numGenesPreferring, numGenesAgainst, branchPreferenceForMoved[node][targetBranch], branchPreferenceAgainstMoved[node][targetBranch]);
							if (logChi2>0){
								double signal =  (logChi2-minNonZero)/((maxValue-minNonZero)*1.0);
								PrefRecord prefR = new PrefRecord(tree.mrca(targetBranch, node), false, node);
								prefR.receivingNode = targetBranch;
								prefR.donatingNode = node;
								prefR.signal = signal;
								prefR.color = getArcColor(chi2PValue);
								signalsHere.addElement(prefR);
							}	
						}
					}
				}
			}
		}


	}
	/* ................................................................................................................. */
	boolean calculationsPending = true;
	int totalAlternatives;
	int myCountOfCalculated;
	ProgressIndicator progIndicator;
	public void doCalcs(){
		if (!ready())
			return;
		if (myRecordOfCalculations == null)
			myRecordOfCalculations = new Bits(myTree.getNumNodeSpaces());
		else {
			myRecordOfCalculations.resetSize(myTree.getNumNodeSpaces());
			myRecordOfCalculations.clearAllBits();
		}
		calculationsPending = true;
		treeDisplay.repaint();

		parallelizer.setPingbackInterval(400);

		prepareSignalArcs(myTree);
		ArcUtils.designateInternals(myTree, myTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		module.logln("MapDiscordantGenePrefs counting permitted branch moves");
		totalAlternatives = countTotalAlternatives(); //totalAttractableBranches(myTree, myTree.getRoot(), chosenBranch);
		module.logln("" + totalAlternatives + " permitted branch moves found; now to be assessed.");
		String s = "Calculations underway";
		if (totalAlternatives != 0)
			s += " " + totalAlternatives;
		s += " branch moves";
		resetLegend(s);
		long pInt = totalAlternatives*2;
		if (pInt < 500)
			pInt = 500;
		if (pInt>5000)
			pInt = 5000;

		parallelizer.setPingbackInterval(pInt);
		myCountOfCalculated = 0;
		long startTime = System.currentTimeMillis();
		progIndicator = new ProgressIndicator(ownerModule.getProject(),"Assessing gene support for " + totalAlternatives + " alternative branch moves", "", totalAlternatives, true);
		progIndicator.toFront();

		progIndicator.start();
		progIndicator.setText("Examining " + totalAlternatives + " branch moves", true, true);
		parallelizer.setProgressIndicator(progIndicator);
		calculationsStale = false;

		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		parallelizer.go();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		calculationsPending = false;
		calculationsStale = false;
		if (progIndicator.isAborted()){
			calculationsStale = true;
			refreshThreads = true;  //this is reset to true whenever critical options change
		}
		else
			refreshThreads = false;  //this is reset to true whenever critical options change
		if (progIndicator.isAborted())
			module.logln("Survey of MapDiscordantGenePrefs stopped before completion");
		else 
			module.logln("Survey of MapDiscordantGenePrefs completed in "  + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		s = "Done " + parallelizer.getTotalCalculated();
		if (totalAlternatives != 0)
			s += " of " + totalAlternatives;
		resetLegend("");

		gatherSignals(myTree, myTree.getRoot()); //uses signalArcs

		processSignalArcs(myTree);		



		treeDisplay.repaint();
		if (System.currentTimeMillis()- startTime>30000)
			MesquiteMessage.beep();

		progIndicator.goAway();
		progIndicator = null;
	}

	/* ................................................................................................................. */
	void calculateHappinessWithTreeP(Tree concatTree, GeneScoreOfTree scoreTask, int focalNode, NumberArray geneHappiness, boolean verbose){
		Taxa taxa = concatTree.getTaxa();
		if (verbose) System.err.println(" concattree " + ((MesquiteTree)concatTree).writeTreeSimpleByNames(concatTree.getRoot(), false));

		geneHappiness.resetSize(numGenes);
		geneHappiness.deassignArray();
		MesquiteNumber result = new MesquiteNumber();
		for (int iG = 0; iG < numGenes; iG++){
			result.setToUnassigned();
			Object gene = null;
			if (scoreTask.getObjectUsed() == GeneScoreOfTree.TREE){
				gene = module.geneTreeSource.getTree(taxa, iG);
				if (verbose)
					System.err.println(" genetree " + ((MesquiteTree)gene).writeTreeSimpleByNames( ((MesquiteTree)gene).getRoot(), false));
			}
			else if (scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT){
				gene= module.getMatrix(taxa, iG);
			}
			else if (scoreTask.getObjectUsed() == GeneScoreOfTree.SITEPARTITION){

				gene= module.getMatrixAndBits(taxa, iG);
			}
			scoreTask.calculateNumberForGene(concatTree, gene, focalNode, result, null);
			if (verbose)
				System.err.println(" result " + result);
			if (!scoreTask.largerIsBetter())
				result.changeSign();
			if (verbose)
				System.err.println(" result2 " + result);

			geneHappiness.setValue(iG, result);
		}
	}
	boolean availableBranch(Tree tree, int node){
		return tree.nodeInTree(node) && !ArcUtils.isDesignatedNode((MesquiteTree)tree, node, excludeNR);
	}
	/*-------------------------------------------------------------------------*/
	int totalAttractableBranches(Tree tree, int node, int targetBranch){
		if (!availableBranch(tree, targetBranch))
			return 0;
		int totalInClade = 0;
		if (availableBranch(tree, node) && legalBranchMove(node, targetBranch))
			totalInClade = 1;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			totalInClade += totalAttractableBranches(tree, d, targetBranch);
		return totalInClade;
	}
	/*-------------------------------------------------------------------------*/
	void areAllAttractableDone(Tree tree, int node, int targetBranch){
		if (availableBranch(tree, node) && legalBranchMove(node, targetBranch)){
			if (!myRecordOfCalculations.isBitOn(node))
				System.err.println("@ node missing " + node);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			areAllAttractableDone(tree, d, targetBranch);
	}


	boolean legalBranchMove(int node, int targetBranch){

		if (justRootReroot(node, targetBranch))
			return false;
		if (ArcUtils.isDesignatedNode(myTree, node, excludeNR))
			return false;
		if (ArcUtils.isDesignatedNode(myTree, targetBranch, excludeNR))
			return false;
		int donor = (module.chosenDonates) ? targetBranch : node;
		int receiver = (module.chosenDonates) ? node : targetBranch;

		if (module.prohibitMoveToAncestor && myTree.isAncestor(donor, receiver)) 
			return false;
		if (module.prohibitMoveToFromAunt){
			if (myTree.motherOfNode(donor) == myTree.motherOfNode(myTree.motherOfNode(receiver)))
				return false;
			if (myTree.motherOfNode(receiver) == myTree.motherOfNode(myTree.motherOfNode(donor)))
				return false;
		}
		if (module.mrcaProximityForbidden>0){
			int mrca = myTree.mrca(donor, receiver);
			int donorToMRCA = myTree.branchesToAncestor(mrca, donor);
			int receiverToMRCA = myTree.branchesToAncestor(mrca, receiver);
			if (donorToMRCA<= module.mrcaProximityForbidden && receiverToMRCA<= module.mrcaProximityForbidden)
				return false;
		}
		return myTree.legalBranchMove(receiver, donor);

	}
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	//Following to satisfy Parallelizable interface
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	StringArray progressRecord;
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public synchronized int getTotalPossibleParallelItemCount(){
		int nns = myTree.getNumNodeSpaces();
		return nns*nns;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public synchronized void findTargetAndNode(int itemTarget, MesquiteInteger tB, MesquiteInteger node){ //return -1 if none more
		int targetBranch = 0;
		int item = 0;
		//if chosenBranch is a real branch, then it's the only focus. Otherwise, it goes through all target branches
		while (targetBranch< myTree.getNumNodeSpaces()){
			if ((chosenBranch<0 || chosenBranch == targetBranch) && availableBranch(myTree, targetBranch)) {
				int iN = 0;
				while (iN< myTree.getNumNodeSpaces()){
					if (availableBranch(myTree, iN) && legalBranchMove(iN, targetBranch)) {
						if (item == itemTarget){
							tB.setValue(targetBranch);
							node.setValue(iN);
						}
						return;
					}
					iN++;
					item++;
				}
			}
			else { //this targetBranch can't work or isn't the chosen branch; skip all of its items
				item += myTree.getNumNodeSpaces();
			}
			targetBranch++;
		}
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	int countTotalAlternatives(){
		int targetBranch = 0;
		int item = 0;
		int count = 0;
		//if chosenBranch is a real branch, then it's the only focus. Otherwise, it goes through all target branches
		while (targetBranch< myTree.getNumNodeSpaces()){
			if ((chosenBranch<0 || chosenBranch == targetBranch) && availableBranch(myTree, targetBranch)) {
				int iN = 0;
				while (iN< myTree.getNumNodeSpaces()){
					if (availableBranch(myTree, iN) && legalBranchMove(iN, targetBranch)) 
						count++;
					iN++;
					item++;
				}
			}
			else { //this targetBranch can't work or isn't the chosen branch; skip all of its items
				item += myTree.getNumNodeSpaces();
			}
			targetBranch++;
		}
		return count;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public synchronized int getNextParallelItemAndReserve(ParallelParams pp, Parallelizer parallelizer){ //return -1 if none more
		int targetBranch = 0;
		int item = 0;
		//if chosenBranch is a real branch, then it's the only focus. Otherwise, it goes through all target branches
		while (targetBranch< myTree.getNumNodeSpaces()){
			if ((chosenBranch<0 || chosenBranch == targetBranch) && availableBranch(myTree, targetBranch)) {
				int iN = 0;
				while (iN< myTree.getNumNodeSpaces()){
					if (availableBranch(myTree, iN) && legalBranchMove(iN, targetBranch) && parallelizer.itemUncalculated(item)) {
						parallelizer.setItemStatus(item, Parallelizer.BEINGCALCULATED);
						if (pp != null){
							MesquiteInteger targetBranchPP = (MesquiteInteger)pp.threadObjects[2];
							targetBranchPP.setValue(targetBranch);
							MesquiteInteger itemBranchPP = (MesquiteInteger)pp.threadObjects[3];
							itemBranchPP.setValue(iN);
						}
						return item;
					}
					iN++;
					item++;
				}
			}
			else { //this targetBranch can't work or isn't the chosen branch; skip all of its items
				item += myTree.getNumNodeSpaces();
			}
			targetBranch++;
		}
		//	}
		return -1;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public void markInappropriateItems(Parallelizer parallelizer){ 
		if (progressRecord == null)
			progressRecord = new StringArray(getTotalPossibleParallelItemCount());
		else
			progressRecord.resetSize(getTotalPossibleParallelItemCount());
		progressRecord.deassignArray();
		//if chosenBranch is a real branch, then it's the only focus. Otherwise, it goes through all target branches
		int targetBranch = 0;
		int item = 0;
		int totalFoundApplicable = 0;
		while (targetBranch< myTree.getNumNodeSpaces()){
			if ((chosenBranch<0 || chosenBranch == targetBranch) && availableBranch(myTree, targetBranch)) {
				int iN = 0;
				while (iN< myTree.getNumNodeSpaces()){
					if (!availableBranch(myTree, iN) || !legalBranchMove(iN, targetBranch)) 
						parallelizer.setItemStatus(item, Parallelizer.INAPPLICABLE);
					else
						totalFoundApplicable++;
					iN++;
					item++;
				}
			}
			else { //this targetBranch can't work or isn't the chosen branch; make all of its items inapplicable
				int iN = 0;
				while (iN< myTree.getNumNodeSpaces()){
					parallelizer.setItemStatus(item, Parallelizer.INAPPLICABLE);
					iN++;
					item++;
				}
			}
			targetBranch++;
		}
	}
	boolean justRootReroot(int node1, int node2){
		int root = myTree.getRoot();
		if (myTree.numberOfDaughtersOfNode(root) != 2)
			return false;
		int mother1 = myTree.motherOfNode(node1);
		int mother2 = myTree.motherOfNode(node2);
		if (mother1 == root){
			if (myTree.motherOfNode(mother2) == root && myTree.numberOfDaughtersOfNode(mother2) == 2)
				return true;
		}
		else if (mother2== root){
			if (myTree.motherOfNode(mother1) == root && myTree.numberOfDaughtersOfNode(mother1) == 2)
				return true;
		}
		return false;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public ParallelParams doFirstCalculation_Parallel(int firstItem, Parallelizer parallelizer, MesquiteInteger resultCode){
		if (verbose) System.err.println("@ doFirstParallelCalculation 1 ");
		resetLegend("Calculations underway.");

		calculationsPending = true;
		chosenBranch = ArcUtils.findDesignatedNode(myTree, sunBranchNR);
		if (!ready()){
			return null;
		}
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE)
			numGenes = module.geneTreeSource.getNumberOfTrees(myTree.getTaxa());		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT)
			numGenes = module.getNumberOfMatrices(myTree.getTaxa());		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.SITEPARTITION)
			numGenes = module.getNumberOfMatricesAndGroups(myTree.getTaxa());		
		else
			numGenes = 0;
		if (geneHappinessWithCurrent == null)
			geneHappinessWithCurrent = new NumberArray(numGenes);
		else {
			geneHappinessWithCurrent.resetSize(numGenes);
			geneHappinessWithCurrent.deassignArray();
		}
		int numNodeSpaces = myTree.getNumNodeSpaces();
		if (branchPreferenceForMoved == null || branchPreferenceForMoved.length != numNodeSpaces) { 		//FULLSEARCH have 2D, so it's moved from and to
			branchPreferenceForMoved = new int[numNodeSpaces][numNodeSpaces];
			branchPreferenceAgainstMoved = new int[numNodeSpaces][numNodeSpaces];
		}
		Integer2DArray.zeroArray(branchPreferenceForMoved);
		Integer2DArray.zeroArray(branchPreferenceAgainstMoved);

		//FULLSEARCH have 3D, so it's moved from and to
		if (genesPreferringBranchMoved == null || genesPreferringBranchMoved.length != numNodeSpaces || (genesPreferringBranchMoved[0][0].length !=numGenes) )
			genesPreferringBranchMoved = new boolean[numNodeSpaces][numNodeSpaces][numGenes];
		for (int m = 0; m<numNodeSpaces; m++)
			for (int i = 0; i<numNodeSpaces; i++)
				for (int k = 0; k< numGenes; k++)
					genesPreferringBranchMoved[m][i][k] = false;

		module.logln("Setting up calculations");
		//	repaintTree();
		if (verbose) System.err.println("@ doFirstParallelCalculation 2");
		//calculating happiness with current tree
		if (module.scoreTask.usesFocalNode())
			geneHappinessWithCurrent.zeroArray();
		else
			calculateHappinessWithTreeP(myTree, module.scoreTask, 0, geneHappinessWithCurrent, false);

		ParallelParams pp = parallelizer.getFirstParams();
		if (pp == null){
			pp = new ParallelParams();
			pp.responsibleEmployer = module; 
			pp.employees = new MesquiteModule[]{(MesquiteModule)module.scoreTask};
			pp.threadObjects = new Object[]{ myTree.cloneTree(), new NumberArray(numGenes), new MesquiteInteger(0), new MesquiteInteger(0)}; //FULLSEARCH have MesquiteInteger with targetBranch; Number 2D array?
		}
		pp.threadObjects[0] = myTree.cloneTree();
		findTargetAndNode(firstItem, (MesquiteInteger)pp.threadObjects[2], (MesquiteInteger)pp.threadObjects[3]);

		if (verbose) System.err.println("@ doFirstParallelCalculation 3");
		module.logln("Starting first assessment of a possible branch move.");
		//now calculating happiness with first alternative tree
		parallelizer.setItemStatus(firstItem, Parallelizer.BEINGCALCULATED);  //prob not necessary
		int result = doItemCalculation_Parallel(firstItem, pp, parallelizer);
		resultCode.setValue(result);
		module.logln("About to do parallel assessments of alternative branch moves.");
		repaintTree();
		if (verbose) System.err.println("@ doFirstParallelCalculation 4");

		return pp;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public synchronized ParallelParams cloneForParallel(ParallelParams params, Parallelizer parallelizer){
		if (params == null)
			return null;
		ParallelParams pp = new ParallelParams();
		pp.responsibleEmployer = module;
		MesquiteModule mb = parallelizer.cloneEmployee(module, (MesquiteModule)module.scoreTask, GeneScoreOfTree.class);
		mb.setUseMenubar(false); 
		pp.employees = new MesquiteModule[]{mb};
		pp.threadObjects = new Object[]{ myTree.cloneTree(), new NumberArray(numGenes), new MesquiteInteger(0), new MesquiteInteger(0)}; //FULLSEARCH have MesquiteInteger with targetBranch? Number2D array?
		return pp; //not parallel yet!
	}
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public void threadCompletedAssignedTasks(ParallelParams params, Parallelizer parallelizer){
		try {
			((MesquiteInteger)params.threadObjects[2]).setValue(0);
			((MesquiteInteger)params.threadObjects[3]).setValue(0);
		}
		catch (Throwable t){
		}
	}
	public void ping(Parallelizer parallelizer){
		repaintTree();
	}
	boolean refreshThreads = false;
	public boolean pleaseReuseParallelThreads(){

		return !refreshThreads;
	}

	boolean verbose = false;
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public int doItemCalculation_Parallel(int item, ParallelParams params, Parallelizer parallelizer){ //returns success result when finished
		if (progIndicator != null && progIndicator.isAborted()){
			return ResultCodes.USER_STOPPED;
		}
		if (verbose) System.err.println("doParallelCalculation 1 ITEM " + item);
		//	repaintTree();
		MesquiteTree alternativeTree = (MesquiteTree)params.threadObjects[0];
		NumberArray geneHappinessWithMoved = (NumberArray)params.threadObjects[1];
		MesquiteInteger targetBranch = (MesquiteInteger)params.threadObjects[2];
		MesquiteInteger itemBranch = (MesquiteInteger)params.threadObjects[3];
		int itemNode = itemBranch.getValue();
		geneHappinessWithMoved.zeroArray();
		GeneScoreOfTree scoreTask = (GeneScoreOfTree)params.employees[0];
		alternativeTree.setToClone(myTree);
		boolean moveSuccessful = false;
		parallelizer.setPingbackInterval(5000);

		//FULLSEARCH get targetBranch from params
		if (module.chosenDonates)
			moveSuccessful = alternativeTree.moveBranch(itemNode, targetBranch.getValue(), false);
		else 
			moveSuccessful = alternativeTree.moveBranch(targetBranch.getValue(), itemNode, false);
		if (!moveSuccessful) Debugg.printStackTrace("@@@@@@@@ unsuccessful move from " + itemNode + " to " + targetBranch.getValue());
		CommandRecord.tick("Calculating matches of genes to alternative tree (branch " + itemNode + " moved)"); 

		if (verbose) System.err.println("Calculating matches of gene trees to alternative tree (branch " + itemNode + " moved)");
		//repaintTree();
		int focalBranchOfMove;
		if (module.chosenDonates)
			focalBranchOfMove = itemNode;
		else 
			focalBranchOfMove = targetBranch.getValue();

		if (module.scoreTask.usesFocalNode())
			calculateHappinessWithTreeP(myTree, module.scoreTask, focalBranchOfMove, geneHappinessWithCurrent, false);

		calculateHappinessWithTreeP(alternativeTree, scoreTask, focalBranchOfMove, geneHappinessWithMoved, false);
		CommandRecord.tick("Recording matches of genes to alternative tree (for branch " + itemNode + ")"); 
		myCountOfCalculated++;
		myRecordOfCalculations.setBit(item);

		//now count how many gene trees are happier with alternative
		MesquiteNumber happinessC = new MesquiteNumber();
		MesquiteNumber happinessM = new MesquiteNumber();
		int numGenesPreferringAlternative = 0;
		if (verbose) System.err.println("doParallelCalculation 2 ");
		for (int iG = 0; iG < numGenes; iG++){
			geneHappinessWithCurrent.placeValue(iG, happinessC);
			geneHappinessWithMoved.placeValue(iG, happinessM);
			if (verbose) System.err.println("doParallelCalculation 3 " + iG + " current " + happinessC + " moved " + happinessM);
			if (happinessM.greaterThan(happinessC)) {
				branchPreferenceForMoved[targetBranch.getValue()][itemNode]++;
				genesPreferringBranchMoved[targetBranch.getValue()][itemNode][iG] = true;
				numGenesPreferringAlternative++;
			}
			else if(happinessC.greaterThan(happinessM)){
				branchPreferenceAgainstMoved[targetBranch.getValue()][itemNode]++;
			}

		}
		int soFar = parallelizer.getTotalCalculated();
		String s = "Branch moves examined: " + parallelizer.getTotalCalculated();
		if (totalAlternatives != 0)
			s += " of " + totalAlternatives;
		resetLegend(s);
		if (progIndicator != null){
			progIndicator.setCurrentValue(soFar);
			if (soFar != totalAlternatives)
				progIndicator.setText(MesquiteDouble.toStringDigitsSpecified(100.0*soFar/totalAlternatives, 1) + "% of " + totalAlternatives + " branch moves examined");

		}		return ResultCodes.NO_ERROR;
	}

	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	double[] exp = new double[]{0.00001, 0.99999};
	long[] obs = new long[2];
	ChiSquareTest chi2 = new ChiSquareTest();

	double chiSqPolarity(long genesFor, long genesAgainst, long genesForReverse, long genesAgainstReverse){
		try {
			obs[0] = genesFor; obs[1] = genesAgainst;
			double propFor = (genesFor + genesForReverse)*1.0/(genesFor + genesForReverse + genesAgainst + genesAgainstReverse);
			exp[0] = propFor; exp[1] = 1-propFor;
			return chi2.chiSquareTest(exp, obs);
		}
		catch (Throwable t){
			return 1;
		}
	}
	double pValueChiSquare(long genesFor, long genesAgainst, long genesForReverse, long genesAgainstReverse){
		double chi2 = chiSqPolarity(genesFor, genesAgainst, genesForReverse, genesAgainstReverse);
		double logChi2 = 0;
		if (chi2>0)
			logChi2 = Math.log10(chi2);
		return logChi2;
	}
	double chiSqAllConcord(long genesFor, long genesAgainst){
		try {
			obs[0] = genesFor; obs[1] = genesAgainst;
			exp[0] = 0.00001; exp[1] = 0.99999;
			return chi2.chiSquare(exp, obs);
		}
		catch (Throwable t){
			return 0;
		}
	}
	double logChiSqAllConcord(long genesFor, long genesAgainst){
		double chi2VsConcordant = chiSqAllConcord(genesFor, genesAgainst);
		double logChi2 = 0;
		if (chi2VsConcordant>0)
			logChi2 = Math.log10(chi2VsConcordant);
		return logChi2;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	String getReportFT(int focalNode, boolean focalNodeDonating){
		String detailsPref = "";
		String detailsRatio = "";
		String detailsChi2 = "";
		int maxPrefFor = 0;
		double maxRatio = 0;
		int minAgainst = 0;
		int maxAgainst = 0;
		int minPrefForRatio = 0;
		int maxPrefForRatio = 0;
		double maxChiSq = 0;
		int maxPrefForRatioAgainst = 0;
		String focalNodeString = " this node " + focalNode;
		String toFromString;
		String s = "\n";
		if (focalNodeDonating)
			toFromString = " donated genes to ";
		else 
			toFromString = " received genes from ";


		for (int i = 0; i< branchPreferenceForMoved.length; i++){  //examining all other nodes from/to which it might receive/donate
			int donatingNode, receivingNode;
			if (focalNodeDonating){
				donatingNode = focalNode;
				receivingNode = i;
			}
			else {
				donatingNode = i;
				receivingNode = focalNode;
			}
			int brPrefForMove = branchPreferenceForMoved[receivingNode][donatingNode];
			int brPrefAgainstMove = branchPreferenceAgainstMoved[receivingNode][donatingNode];

			//====   among all moves, find the most preferred by count  ====
			if (brPrefForMove > maxPrefFor){ 
				maxPrefFor = brPrefForMove;
				if (focalNodeDonating)
					detailsPref = "node " + receivingNode;
				else
					detailsPref = "node " + donatingNode;
				minAgainst = brPrefAgainstMove;
				maxAgainst = brPrefAgainstMove;
			}
			else if (brPrefForMove == maxPrefFor && brPrefForMove>0){ //equally well preferred
				if (focalNodeDonating)
					detailsPref += ", node " + receivingNode;
				else
					detailsPref += ", node " + donatingNode;
				if (brPrefAgainstMove<minAgainst)
					minAgainst = brPrefAgainstMove;
				else if (brPrefAgainstMove> maxAgainst)
					maxAgainst = brPrefAgainstMove;
			}
			//=======  =======

			//====   among all moves, find the most preferred by ratio  ====
			double far = 0;
			if (brPrefAgainstMove > 0)
				far = brPrefForMove*1.0/brPrefAgainstMove;

			if (far>maxRatio && far>0){
				maxRatio = far;
				if (focalNodeDonating)
					detailsRatio = " this node " + focalNode + " donated genes to node " + receivingNode;
				else
					detailsRatio = " this node " + focalNode + " received genes from node " + donatingNode;
				minPrefForRatio = brPrefForMove;
				maxPrefForRatio = brPrefForMove;
				maxPrefForRatioAgainst = brPrefAgainstMove;
			}
			else if (far == maxRatio){
				if (focalNodeDonating)
					detailsRatio += "; this node " + focalNode + " donated genes to node " + receivingNode;
				else
					detailsRatio += "; this node " + focalNode + " received genes from node " + donatingNode;
				if (brPrefForMove<minPrefForRatio)
					minPrefForRatio = brPrefForMove;
				else if (brPrefForMove> maxPrefForRatio) {
					maxPrefForRatio = brPrefForMove;
					maxPrefForRatioAgainst = brPrefAgainstMove;
				}
			}
			//=======  =======

			//====   among all moves, find the strongest signal by chi2 against all concordant  ====

			double logChi2 = logChiSqAllConcord(brPrefForMove, brPrefAgainstMove);

			if (logChi2 > maxChiSq){ 
				maxChiSq = logChi2;
				if (focalNodeDonating)
					detailsChi2 = " this node " + focalNode + " donated genes to node " + receivingNode;
				else
					detailsChi2 = " this node " + focalNode + " received genes from node " + donatingNode;
			}
			else if (logChi2 == maxChiSq && logChi2>0){ //equally well preferred
				if (focalNodeDonating)
					detailsChi2 += "; this node " + focalNode + " donated genes to node " + receivingNode;
				else
					detailsChi2 += "; this node " + focalNode + " received genes from node " + donatingNode;
			}

			//=======  =======

		}
		if (maxPrefFor==0)
			return "";

		//HIGHEST PREFERENCES
		s += "Strongest signal by number of genes: " + maxPrefFor + " genes [";
		String ratios = "";
		double maxRatioForPref = 0;
		if (minAgainst == maxAgainst){
			s += minAgainst;
			if (minAgainst > 0){
				maxRatioForPref = maxPrefFor*1.0/minAgainst;
				ratios = "" + MesquiteDouble.toString4(maxRatioForPref);
			}
			else 
				ratios = "undefined";
		}
		else {
			s += minAgainst + "–" + maxAgainst;
			maxRatioForPref = maxPrefFor*1.0/minAgainst;
			ratios = "" + MesquiteDouble.toString4(maxPrefFor*1.0/maxAgainst) + "–" +  MesquiteDouble.toString4(maxRatioForPref);
		}
		s += " against; ratio for vs. against = " + ratios + "] hint that" + focalNodeString + toFromString + detailsPref + ".";
		if (maxChiSq>0){
			s += "\n\nStrongest signal by log chi square " +  MesquiteDouble.toString4(maxChiSq) +  " hints that" + detailsChi2 + "\n";
		}
		if (maxRatio>maxRatioForPref){
			s += "\nStrongest signal by ratio of for vs. against: " +  maxPrefForRatio +  " genes ["+ maxPrefForRatioAgainst + " against; ratio = " + MesquiteDouble.toString4(maxRatio)  + "]";
			if (minPrefForRatio == maxPrefForRatio)
				s += " hint that " + detailsRatio + ".";
			else s += " from " + minPrefForRatio + " to " + maxPrefForRatio + " hint that " + detailsRatio + ".";
			s += "\n";
		}
		return s;
	}

	String getReportOnBranch(Tree tree, int targetNode, int node){
		if (targetNode <=0){ //No chosenNode, therefore this node with respect to possible targets
			String toFromString = " donated genes to ";

			String s = getReportFT(node, false);
			if (!StringUtil.blank(s))
				s = "To this node:" + s;
			String s2 = getReportFT(node, true);
			if (!StringUtil.blank(s2))
				s += "\nFrom this node:" + s2;

			return s;
		}
		else {
			String toFromString = " donated genes to ";
			if (module.chosenDonates)
				toFromString = " received genes from ";
			double logChi2 = logChiSqAllConcord(branchPreferenceForMoved[targetNode][node], branchPreferenceAgainstMoved[targetNode][node]);

			String s = "\n" + branchPreferenceForMoved[targetNode][node] + " genes hint that branch " + node + toFromString + "chosen branch " + targetNode + "; against " + branchPreferenceAgainstMoved[targetNode][node] +
					" (neg. log10 Chi-square " + MesquiteDouble.toString4(logChi2) + ").";
			return s;
		}
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/**to inform TreeDisplayExtra that cursor has just entered branch N*/
	public void cursorEnterBranch(Tree tree, int N, Graphics g){
		if (calculationsStale){
			resetLegend("Details cannot be given, because calculations need to be done. After choosing a branch, select Calculate from menu.");
			return;
		}
		if (branchPreferenceForMoved == null || N >= branchPreferenceForMoved.length)
			return;
		if (N == chosenBranch)
			return;
		String report = getReportOnBranch(tree, chosenBranch, N);
		if (!StringUtil.blank(report)){
			module.logln(report);
			legend.setDetail(report);
		}

	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/**to inform TreeDisplayExtra that cursor has just exited branch N*/
	public void cursorExitBranch(Tree tree, int N, Graphics g){
		legend.setDetail("");
		//	resetLegend("Among all branches, maximum value of number of gene trees preferring a move: " + branchPreferenceForMoved.maximum());

	}

	/*  ====================*/
	/**Add any desired menu items to the right click popup*/
	public void addToRightClickPopup(MesquitePopup popup, MesquiteTree tree, int branch){
		String name = "genes";
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE)
			name = "gene trees";		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT)
			name = "gene matrices";		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.SITEPARTITION)
			name = "gene partitions";		//WAYNECHECK make this work
		popup.addItem("MapDiscordantGenePrefs", ownerModule, null);
		MesquiteSubmenu ms = popup.addSubmenu("List " + name + " hinting introgression", ownerModule);
		MesquiteMenuItem m = new MesquiteMenuItem("INTO this, from other node", ownerModule, new MesquiteCommand("listGenesReceived", this), Integer.toString(branch));
		ms.add(m);
		m = new MesquiteMenuItem("FROM this, into other node", ownerModule, new MesquiteCommand("listGenesDonated", this), Integer.toString(branch));
		ms.add(m);
		ms = popup.addSubmenu("Select " + name + " hinting introgression", ownerModule);
		m = new MesquiteMenuItem("INTO this, from other node", ownerModule, new MesquiteCommand("selectGenesReceived", this), Integer.toString(branch));
		ms.add(m);
		m = new MesquiteMenuItem("FROM this, into other node", ownerModule, new MesquiteCommand("selectGenesDonated", this), Integer.toString(branch));
		ms.add(m);
	}

	/*  ====================*/
	int getSunClade(){
		return ArcUtils.findDesignatedNode(myTree, sunBranchNR);
	}

	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*  ====================*/
	int choosePartnerBranchForChosen(int focalNode){
		int countLegal = 0;
		for (int node = 0; node< myTree.getNumNodeSpaces(); node++){
			if (legalBranchMove(node, focalNode))
				countLegal++;

		}
		Listable[] list = new Listable[countLegal];
		countLegal = 0;
		for (int node = 0; node< myTree.getNumNodeSpaces(); node++){
			if (legalBranchMove(node, focalNode)){
				list[countLegal++] = new MesquiteInteger("node " + node, node);
			}
		}
		Listable choice = ListDialog.queryList(module.containerOfModule(), "Which other node?", "Choose other node. To see node numbers on tree, choose menu item Form>Show Node Numbers", null, list, -1);
		if (choice != null){
			return ((MesquiteInteger)choice).getValue();
		}
		return MesquiteInteger.unassigned;
	}
	/*  ====================*/
	int choosePartnerBranchForNonChosen(int focalNode, boolean focalDonating){
		int countLegal = 0;
		for (int node = 0; node< myTree.getNumNodeSpaces(); node++){
			if ((focalDonating && legalBranchMove(node, focalNode)) || (!focalDonating && legalBranchMove(focalNode, node)))
				countLegal++;

		}
		Listable[] list = new Listable[countLegal];
		countLegal = 0;
		for (int node = 0; node< myTree.getNumNodeSpaces(); node++){
			if ((focalDonating && legalBranchMove(node, focalNode)) || (!focalDonating && legalBranchMove(focalNode, node)))
				list[countLegal++] = new MesquiteInteger("node " + node, node);
		}
		Listable choice = ListDialog.queryList(module.containerOfModule(), "Which other node?", "Choose other node. To see node numbers on tree, choose menu item Form>Show Node Numbers", null, list, -1);
		if (choice != null){
			return ((MesquiteInteger)choice).getValue();
		}
		return MesquiteInteger.unassigned;
	}
	/*  ====================*/

	boolean[] getGenesPreferringMove(int touchedNode, boolean touchedDonating, MesquiteString report){
		boolean[] preferring = new boolean[numGenes];
		if (chosenBranch >=0){ //there is a branch chosen with the Sun tool
			int toNode = MesquiteInteger.unassigned;
			String oops1 = "No results, because calculations were done only for the Sun-highlighed branch ";
			String oops2 = " possible introgressed genes (see Calculations Options)";

			if (touchedNode == chosenBranch) {
				//The touched node is chosen, so the request can be fulfilled only if touchedDonating == module.chosenDonating
				if (touchedDonating == module.chosenDonates)
					toNode = choosePartnerBranchForChosen(chosenBranch);
				else {
					if (module.chosenDonates)
						report.setValue(oops1 + "donating (not receiving)" + oops2);
					else
						report.setValue(oops1 + "receiving (not donating)" + oops2);
					return null;
				}
			}
			else {
				//The non-touched node is chosen, so the request can be fulfilled only if touchedDonating != module.chosenDonating
				if (touchedDonating != module.chosenDonates)
					toNode = touchedNode;
				else {
					if (module.chosenDonates)
						report.setValue(oops1 + "donating (not receiving)" + oops2);
					else
						report.setValue(oops1 + "receiving (not donating)" + oops2);
					return null;
				}
			}
			// since there is a chosenBranch, we'll look only at 
			if (MesquiteInteger.isCombinable(toNode)){
				String s="";
				int count = 0;
				for (int i = 0; i<genesPreferringBranchMoved[chosenBranch][toNode].length; i++){
					if (genesPreferringBranchMoved[chosenBranch][toNode][i]){
						preferring[i] = true;
						s += " " + i;
						count++;
					}
				}
				if (StringUtil.notEmpty(s)) {
					String reportString = "";
					if (module.chosenDonates)
						reportString = "" + count + " genes hint that node " + chosenBranch + " donated genes to node " + toNode + ". List of genes: " + s + "\n";
					else 
						reportString = "" + count + " genes hint that node " + chosenBranch + " received genes from node " + toNode + ". List of genes: " + s + "\n";
					report.setValue(reportString);
				}
			}
		}
		else {
			int otherNode = choosePartnerBranchForNonChosen(touchedNode, touchedDonating);
			if (MesquiteInteger.isCombinable(otherNode)){
				String reportString = "";
				String s="";
				int count = 0; 
				if (!touchedDonating){ //touched is receiving
					for (int i = 0; i<genesPreferringBranchMoved[touchedNode][otherNode].length; i++){
						if (genesPreferringBranchMoved[touchedNode][otherNode][i]){
							preferring[i] = true;
							s += " " + i;
							count++;
						}
					}
					if (count>0)
						reportString = "\n" + count + " genes hint that node " + touchedNode + " received genes from node " + otherNode + ". List of genes: " + s + "\n";
					count = 0; 
				}
				else {
					s = "";
					for (int i = 0; i<genesPreferringBranchMoved[otherNode][touchedNode].length; i++){
						if (genesPreferringBranchMoved[otherNode][touchedNode][i]){
							preferring[i] = true;
							s += " " + i;
							count++;
						}
					}
					if (count>0)
						reportString += "\n" + count + " genes hint that node " + touchedNode + " donated genes to node " + otherNode + ". List of genes: " + s + "\n";
				}
				if (StringUtil.notEmpty(reportString)) report.setValue(reportString);
			}
		}
		return preferring;
	}

	/*  ====================*/
	void select(boolean[] genesPreferred){
		Selectionable selectionable = null;
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE)
			selectionable = module.geneTreeSource.getSelectionable();		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT)
			selectionable = module.getProject().getCharacterMatrices();		
		if (selectionable != null){
			for (int i = 0; i<genesPreferred.length; i++){
				if (genesPreferred[i]){
					selectionable.setSelected(i, true);
				}
			}
			selectionable.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
		}
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	Parser parser = new Parser();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "List genes suggesting introgression into touched node", "[node]", commandName, "listGenesReceived")) {
			parser.setString(arguments);
			int touchedNode = MesquiteInteger.fromString(parser);

			if (MesquiteInteger.isCombinable(touchedNode) && touchedNode >= 0 && genesPreferringBranchMoved != null && touchedNode< genesPreferringBranchMoved.length){
				boolean touchedDonating = false; //asking only for genes donated by touched node
				MesquiteString report = new MesquiteString();
				boolean[] preferring = getGenesPreferringMove(touchedNode, touchedDonating, report);
				module.logln(report.toString());
			}
		}
		else if (checker.compare(this.getClass(), "List genes suggesting introgression from touched node", "[node]", commandName, "listGenesDonated")) {
			parser.setString(arguments);
			int touchedNode = MesquiteInteger.fromString(parser);

			if (MesquiteInteger.isCombinable(touchedNode) && touchedNode >= 0 && genesPreferringBranchMoved != null && touchedNode< genesPreferringBranchMoved.length){
				boolean touchedDonating = true; //asking only for genes donated by touched node
				MesquiteString report = new MesquiteString();
				boolean[] preferring = getGenesPreferringMove(touchedNode, touchedDonating, report);
				module.logln(report.toString());
			}
		}
		else if (checker.compare(this.getClass(), "Select genes or gene trees suggesting introgression into touched node", "[node]", commandName, "selectGenesReceived")) {
			parser.setString(arguments);
			int touchedNode = MesquiteInteger.fromString(parser);

			if (MesquiteInteger.isCombinable(touchedNode) && touchedNode >= 0 && genesPreferringBranchMoved != null && touchedNode< genesPreferringBranchMoved.length){
				boolean touchedDonating = false; //asking only for genes donated by touched node
				MesquiteString report = new MesquiteString();
				boolean[] preferring = getGenesPreferringMove(touchedNode, touchedDonating, report);
				if (preferring == null)
					ownerModule.discreetAlert(report.toString());
				else
					select(preferring);
			}
		}
		else if (checker.compare(this.getClass(), "Select genes or gene trees suggesting introgression from touched node", "[node]", commandName, "selectGenesDonated")) {
			parser.setString(arguments);
			int touchedNode = MesquiteInteger.fromString(parser);

			if (MesquiteInteger.isCombinable(touchedNode) && touchedNode >= 0 && genesPreferringBranchMoved != null && touchedNode< genesPreferringBranchMoved.length){
				boolean touchedDonating = true; //asking only for genes donated by touched node
				MesquiteString report = new MesquiteString();
				boolean[] preferring = getGenesPreferringMove(touchedNode, touchedDonating, report);
				if (preferring == null)
					ownerModule.discreetAlert(report.toString());
				else
					select(preferring);
			}
		}
		else if (checker.compare(this.getClass(), "Focus for survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleSunBranch")) {
			int sunNode =getSunClade();
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (nodeFound == sunNode) //find cladeFocusNode myself
				ArcUtils.deDesignateAll(myTree, sunBranchNR);
			else {
				ArcUtils.deDesignateAll(myTree, sunBranchNR);
				ArcUtils.designateNode(myTree, nodeFound, true, sunBranchNR);
			}
			notifyDesignationChange();

			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleSunOffBranch")) {
			ArcUtils.deDesignateAll(myTree, sunBranchNR);
			notifyDesignationChange();
		}
		return null;
	}

	public void notifyDesignationChange(){
		myTree.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		chosenBranch = ArcUtils.findDesignatedNode(myTree, sunBranchNR);
		calculationsStale = true;
		refresh();
	}


	/*public void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
		//drawUnderTree(tree, drawnRoot, g);

	}*/

	public void changed(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR))
			calculationsStale = true;
		treeDisplay.repaint();
		ignoreSetTree = false;
	}
	boolean ignoreSetTree = false;
	public void aboutToChange(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR))
			return;
		ignoreSetTree = true;

	}

	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return true; }
	public boolean usesFocalNode(){ return true; }
	public boolean usesFocalClade(){ return true; }
	public boolean permitFocalCladeAsTip(){ return true; }
	public boolean usesHidden(){ return true; }
	public boolean permitFocalNodeAsInternal(){return true;}




}


