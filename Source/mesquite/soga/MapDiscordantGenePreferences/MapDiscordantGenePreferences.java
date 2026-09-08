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


import java.awt.*;
import java.awt.image.*;

import mesquite.categ.lib.MolecularData;
import mesquite.lib.*;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.TaxaGroup;
import mesquite.lib.taxa.TaxaGroupVector;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegendSimpleText;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.QueryDialogs;
import mesquite.lib.ui.RadioButtons;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.ABBABABACalculator;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.GeneScoreOfTree;

/* To do: 
-- use other tool rather than selection, so doesn't dull colour, and so selection can be used for other things, e.g. to restrict branches surveyed.
-- unexpected, or an error: With Pellenattus, selecting CYPRE shows interest from MRCA of limatus group, but the attracted gene trees don't seem to reflect that. 
			BUT that may because the move allows townsendii & longimanus to form a clade!!!
			
			name MapGeneRather, Preference, Wish, instead, desires  MapAltGenePref
 */
/* ======================================================================== */
public class MapDiscordantGenePreferences extends TreeWindowAssistantISGA {  //SHOULD BE ONE TREE DISPLAY ONLY
	TreeSource geneTreeSource;
	GeneScoreOfTree scoreTask;
	GenePrefBranchMoveMapExtra qSExtra;
	boolean ready = true;

	//calculationsOptions
	int numThreads = 1;
	boolean chosenDonates = true;
	boolean prohibitMoveToAncestor = true;
	boolean prohibitMoveToFromAunt = true;
	int mrcaProximityForbidden = 0;

	MesquiteCommand ctC = null;
	MesquiteString scoreTaskName = new MesquiteString();
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		loadPreferences();
		Debugg.errln(" MGP1");
		makeMenu("MapDiscordantGenePrefs");
		addMenuItem("Calculate", new MesquiteCommand("recalculate", this));  //Debugg.println
		addMenuSeparator();
		addMenuItem( "Close MapDiscordantGenePrefs", makeCommand("closeAttracted",  this));
		addMenuSeparator();
		ctC = makeCommand("setDistance",  this);
		Debugg.errln(" MGP2");
		if (!MesquiteThread.isScripting()){
			geneTreeSource = (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
			scoreTask = (GeneScoreOfTree)hireEmployee(GeneScoreOfTree.class, "Concatenated and alternative trees' score according to the gene");
			if (scoreTask == null)
				return sorry("Sorry, no score module was found");
			((MesquiteModule)scoreTask).setUseMenubar(false);
			if (scoreTask.getObjectUsed() != GeneScoreOfTree.TREE)
				((MesquiteModule)geneTreeSource).setUseMenubar(false);
			((MesquiteModule)scoreTask).setHiringCommand(ctC);
			scoreTaskName.setValue(scoreTask.getName());
			Debugg.errln(" MGP3");
			if (!queryCalculations())
				return false;
		}
		else
			ready = false;
		Debugg.errln(" MGP4");
		if (numModulesAvailable(GeneScoreOfTree.class)>1) {
			MesquiteSubmenuSpec mss = addSubmenu(null, "Calculator for Scoring Alternative trees", ctC, GeneScoreOfTree.class);
			mss.setSelected(scoreTaskName);
		}

		Debugg.errln(" MGP5");
		addMenuItem("Calculation Options...", new MesquiteCommand("queryCalculations", this));
		addMenuItem("Display Options...", new MesquiteCommand("queryDisplay", this));
		if (MesquiteTrunk.developmentMode){
			addMenuSeparator();
			addMenuItem("Dump current happiness", new MesquiteCommand("dumpCurrent", this));  //Debugg.println
			addMenuItem("Dump branch move preferences", new MesquiteCommand("dumpAttractions", this));  //Debugg.println
			addMenuSeparator();
		}
		Debugg.errln(" MGP6");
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

	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (MesquiteThread.isScripting() || qSExtra == null)
			return;
		if (employee == geneTreeSource && scoreTask.getObjectUsed() == GeneScoreOfTree.TREE){
			qSExtra.calculationsStale = true;
			qSExtra.resetForTree();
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

	boolean queryCalculations(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Options for MapDiscordantGenePrefs",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		IntegerField prohibitDistanceF = dialog.addIntegerField("Prohibit moves this close (0 = no prohibition)", mrcaProximityForbidden, 4);
		Checkbox prohibitAuntCB = dialog.addCheckBox("Prohibit moves to/from aunt node to avoid signal from ILS", prohibitMoveToFromAunt);
		//	dialog.addLabel("(Such a move preference can come from ILS and not introgression)");
		Checkbox prohibitAncCB = dialog.addCheckBox("Prohibit moves to ancestor", prohibitMoveToAncestor);
		dialog.addHorizontalLine(1);
		dialog.addLabel("If a branch is chosen with the Sun (MapDiscordantGenePrefs) tool, ", Label.LEFT);
		dialog.addLabel("highlight other branches with signs of having", Label.LEFT);

		int rdChoice = 1;
		if (chosenDonates)
			rdChoice = 0;
		RadioButtons rb = dialog.addRadioButtons(new String[]{"received genes from chosen branch", "donated genes to chosen branch"},rdChoice);
		dialog.addHorizontalLine(1);


		IntegerField threadsField = dialog.addIntegerField("Number of parallel calculations (threads)", numThreads, 4, 1, 256);
		int choice = -1;
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			if (qSExtra != null && (chosenDonates != (rb.getValue()==0)|| mrcaProximityForbidden != prohibitDistanceF.getValue() || prohibitMoveToFromAunt != prohibitAuntCB.getState() || prohibitMoveToAncestor != prohibitAncCB.getState()))
				qSExtra.calculationsStale = true;
			chosenDonates =  rb.getValue() == 0;
			mrcaProximityForbidden = prohibitDistanceF.getValue();
			prohibitMoveToFromAunt = prohibitAuntCB.getState();
			prohibitMoveToAncestor = prohibitAncCB.getState();
			numThreads = threadsField.getValue();
			if (qSExtra != null)
				qSExtra.setNumThreads(numThreads);
			storePreferences();
		}
		dialog.dispose();
		return buttonPressed.getValue()==0;
	}
	/* ................................................................................................................. */

	/*.................................................................................................................*/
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
		temp.addLine("setDistance ", (MesquiteModule)scoreTask); 
		temp.addLine("chosenDonates " + chosenDonates); 
		temp.addLine("prohibitMoveToAunt " + prohibitMoveToFromAunt); 
		temp.addLine("prohibitMoveToAncestor " + prohibitMoveToAncestor); 
		temp.addLine("mrcaProximityForbidden " + mrcaProximityForbidden); 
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

		else if (checker.compare(this.getClass(), "Query calculation options", "[]", commandName, "queryCalculations")) {
			if (queryCalculations()){
				qSExtra.resetForTree();
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Query display options", "[]", commandName, "queryDisplay")) {
			if (qSExtra != null && qSExtra.queryDisplay()){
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

		else if (checker.compare(this.getClass(), "Sets tree distance calculator", "[module]", commandName, "setDistance")) {
			GeneScoreOfTree temp = (GeneScoreOfTree)replaceEmployee(GeneScoreOfTree.class, arguments, "Gene score of tree", (MesquiteModule)scoreTask);

			if (temp !=null){
				scoreTask = temp;
				((MesquiteModule)scoreTask).setHiringCommand(ctC);
				((MesquiteModule)scoreTask).setUseMenubar(false);
				((MesquiteModule)geneTreeSource).setUseMenubar(scoreTask.getObjectUsed() == GeneScoreOfTree.TREE);

				scoreTaskName.setValue(scoreTask.getName());
				if (!MesquiteThread.isScripting()){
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
class GenePrefBranchMoveMapExtra extends TreeDisplayExtra implements TreeDisplayBkgdExtra, Parallelizable, Commandable, ArcToolsClient   {
	MapDiscordantGenePreferences module;
	//Quartet quartet;
	ColorDistribution colorSelected = new ColorDistribution(Color.orange);
	ColorDistribution colorChecking = new ColorDistribution(Color.pink);
	ColorDistribution colorDone = new ColorDistribution(Color.black);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	TreeDisplayLegendSimpleText legend;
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
	int widthContrast = 4;
	int colorContrast = 3;
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	Parallelizer parallelizer;
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	public TreeTool focusBranchTool;
	boolean calculationsStale = true;
	int chosenBranch = -1;
	NumberArray geneHappinessWithCurrent; 
	int[][] branchPreferenceForMoved;
	int[][] branchPreferenceAgainstMoved;
	boolean[][][] genesPreferringBranchMoved; // from node, to node, which gene
	protected double longestArc = 0; //in pixels, to estimate the extra room needed for the arc on in the tree window
	Bits myRecordOfCalculations; 
	int numGenes = 0;
	ArcToolManager atManager;
	NameReference focalBranchNR = NameReference.getNameReference("BranchAttractionFocusNode");
	Image sunIn, sunOut;
	MesquiteTree myTree;
	public GenePrefBranchMoveMapExtra (MapDiscordantGenePreferences ownerModule, TreeDisplay treeDisplay, int numThreads) {
		super(ownerModule, treeDisplay);
		focusBranchTool = new TreeTool(this, "Focus branch selected for MapDiscordantGenePrefs", ownerModule.getPath(), "attraction.gif", 6,6,"Sun (MapDiscordantGenePrefs)", "This tool sets the focal branch of the survey of gene preferences for branch moves (GPBM Map).");
		focusBranchTool.setTouchedCommand(new MesquiteCommand("toggleFocusBranch",  this));
		focusBranchTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffBranch",  this));
		((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusBranchTool);
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);
		this.numThreads = numThreads;
		parallelizer = new Parallelizer(this, numThreads);
		parallelizer.setPingbackInterval(500);
		module = ownerModule;
		legend = new TreeDisplayLegendSimpleText(treeDisplay);
		legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);
		sunIn = MesquiteImage.getImage(ownerModule.getPath() + "sunIn.gif", true);
		sunOut = MesquiteImage.getImage(ownerModule.getPath() + "sunOut.gif", true);
	}

	void setNumThreads(int n){
		numThreads =n;
		if (parallelizer != null){
			parallelizer.setNumThreads(numThreads);
		}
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
	public boolean queryDisplay(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(),  "Display of MapDiscordantGenePrefs",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()

		dialog.addLabel("Emphasis of stronger versus weaker signals:");
		Choice widthChoice = dialog.addPopUpMenu("Width contrast", new String[]{"None", "Low (Proportional)", "Medium", "High", "Very high","Extremely High", "11"},widthContrast);
		Choice colorChoice = dialog.addPopUpMenu("Color contrast", new String[]{"None", "Low", "Medium", "High", "Very High", "Extremely High", "11"},colorContrast);

		dialog.addHorizontalLine(1);

		DoubleField scaleF = dialog.addDoubleField("For/Against Threshold:", forAgainstThreshold, 5);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			widthContrast = widthChoice.getSelectedIndex();
			colorContrast = colorChoice.getSelectedIndex();
			forAgainstThreshold = scaleF.getValue();
			ownerModule.storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*-----------------------*/
	String getHeader(){ //SOGATODO
		String s = null;
		s = "Survey of MapDiscordantGenePrefs: Mapping how many genes prefer branch moves";
		if (module.scoreTask != null)
			s += " (Criterion: " + module.scoreTask.getName() + ")";
		s += "\nCounts how many genes fit the tree better if a branch were moved.\nIntrogression";
		if (module.chosenDonates)
			s += " from";
		else
			s += " to";
		s += " the chosen branch may be suggested if many genes prefer a branch move. See Options in menu.\n";
		s += "If branches are marked as excluded with the X tool, they are not available for branch moves, but they remain in the tree for the assessment.";
		if (chosenBranch<=0)
			s += "\nNOTE: a chosen branch can be designated using the Sun (Attraction) tool.";
		return s;
	}
	/* ................................................................................................................. */
	void resetLegend(){
		String s = getHeader();

		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		s += "\n\n";
		legend.setText(s);
		legend.checkSize();
	}
	/* ................................................................................................................. */
	void resetLegend(String sm){
		legendMessage = sm;
		String s = getHeader();

		if (!StringUtil.blank(legendMessage))
			s += "\n---\n" + legendMessage;
		legend.setText(s);
		legend.checkSize();
		legend.repaint();
	}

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
		else  {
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
					if (chosenBranch>=0){
						int numGenesPreferring = branchPreferenceForMoved[chosenBranch][node];
						int numGenesAgainst = branchPreferenceAgainstMoved[chosenBranch][node];
						if (numGenesPreferring > 0 && numGenesPreferring>numGenesAgainst*forAgainstThreshold){
							int maxValue = IntegerArray.maximum(branchPreferenceForMoved[chosenBranch]);
							double darkness =  numGenesPreferring/(maxValue*1.0);
							darkness = Math.pow(darkness, colorContrast*colorContrast);
							double width = Math.pow(numGenesPreferring/(maxValue*1.0), widthContrast*widthContrast);
							g.setColor(Color.red);
							ArcUtils.drawArcNodeToNode( g, treeDisplay,chosenBranch, node, (edgeWidth*4*(width)), (float)(0.6*(darkness)));
							ArcUtils.triangleAtNode(treeDisplay, node, Color.red, 2*(width), g, module.chosenDonates);

						}
					}
					else {
						int maxValue = Integer2DArray.maximum(branchPreferenceForMoved);
						treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
						for (int targetBranch = 0; targetBranch< tree.getNumNodeSpaces(); targetBranch++){
							if (availableBranch(tree, targetBranch)){
								int numGenesPreferring = branchPreferenceForMoved[targetBranch][node];
								int numGenesAgainst = branchPreferenceAgainstMoved[targetBranch][node];
								if (numGenesPreferring > 0 && numGenesPreferring>numGenesAgainst*forAgainstThreshold){
									double darkness =  numGenesPreferring/(maxValue*1.0);
									darkness = Math.pow(darkness, colorContrast*colorContrast);
									double width = Math.pow(numGenesPreferring/(maxValue*1.0), widthContrast*widthContrast);
									g.setColor(Color.red);
									ArcUtils.drawArcNodeToNode( g, treeDisplay,targetBranch, node, (edgeWidth*4*(width)), (float)(0.6*(darkness)));
								}
								//	else 
								//		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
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
		}
	}
	int focalNode = 0;
	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		focalNode = ArcUtils.findDesignatedNode((MesquiteTree)tree, focalCladeNR);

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
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusBranchTool);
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
		if (!module.ready){
			rememberedTree = tree;
			return;
		}
		if (myTree == tree && lastTopologyVersion == ((MesquiteTree)tree).getTopologyVersion() && lastBranchLengthsVersion == ((MesquiteTree)tree).getBranchLengthsVersion() &&  chosenBranch == ArcUtils.findDesignatedNode((MesquiteTree)tree, focalBranchNR))
			return;
		myTree = (MesquiteTree)tree;
		chosenBranch = ArcUtils.findDesignatedNode(myTree, focalBranchNR);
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
		if (calculationsStale)
			resetLegend("The calculations need to be done. After choosing a branch, select \"Calculate\" from the menu.");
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
		if (!okToDoFullSearch){
			chosenBranch = ArcUtils.findDesignatedNode(myTree, focalBranchNR);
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
	/* ................................................................................................................. */

	/* ................................................................................................................. */
	boolean calculationsPending = true;
	int totalAlternatives;
	int myCountOfCalculated;

	void doCalcs(){
		if (!ready())
			return;
		if (myRecordOfCalculations == null)
			myRecordOfCalculations = new Bits(myTree.getNumNodeSpaces());
		else {
			myRecordOfCalculations.resetSize(myTree.getNumNodeSpaces());
			myRecordOfCalculations.clearAllBits();
		}
		treeDisplay.repaint();

		parallelizer.setPingbackInterval(400);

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
		calculationsPending = true;
		calculationsStale = false;
		myCountOfCalculated = 0;
		long startTime = System.currentTimeMillis();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		parallelizer.go();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		calculationsPending = false;
		module.logln("Survey of MapDiscordantGenePrefs completed in "  + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		//areAllAttractableDone(myTree, myTree.getRoot(), chosenBranch);
		s = "Done " + parallelizer.getTotalCalculated();
		if (totalAlternatives != 0)
			s += " of " + totalAlternatives;
		resetLegend(s);
		treeDisplay.repaint();
		if (System.currentTimeMillis()- startTime>30000)
			MesquiteMessage.beep();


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
				//	resetLegend("Calculating for gene tree " + ((Listable)gene).getName());
				if (verbose)
					System.err.println(" genetree " + ((MesquiteTree)gene).writeTreeSimpleByNames( ((MesquiteTree)gene).getRoot(), false));
			}
			else if (scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT){
				gene= module.getMatrix(taxa, iG);
				//	resetLegend("Calculating for gene matrix " + ((Listable)gene).getName());
				//	if (gene instanceof MCharactersDistribution)
				//		gene = ((MCharactersDistribution)gene).getParentData();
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


	boolean legalBranchMove(int N, int selectedBranch){

		if (justRootReroot(N, selectedBranch))
			return false;
		if (ArcUtils.isDesignatedNode(myTree, N, excludeNR))
			return false;
		if (ArcUtils.isDesignatedNode(myTree, selectedBranch, excludeNR))
			return false;
		int donor = (module.chosenDonates) ? selectedBranch : N;
		int receiver = (module.chosenDonates) ? N : selectedBranch;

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
		chosenBranch = ArcUtils.findDesignatedNode(myTree, focalBranchNR);
		if (!ready()){
			return null;
		}
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE)
			numGenes = module.geneTreeSource.getNumberOfTrees(myTree.getTaxa());		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT)
			numGenes = module.getNumberOfMatrices(myTree.getTaxa());		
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
		//now calculating happiness with first alternative tree
		parallelizer.setItemStatus(firstItem, Parallelizer.BEINGCALCULATED);  //prob not necessary
		int result = doItemCalculation_Parallel(firstItem, pp, parallelizer);
		resultCode.setValue(result);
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

	public boolean pleaseReuseParallelThreads(){
		return true;
	}

	boolean verbose = false;
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public int doItemCalculation_Parallel(int item, ParallelParams params, Parallelizer parallelizer){ //returns success result when finished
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
		return ResultCodes.NO_ERROR;
	}

	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/**to inform TreeDisplayExtra that cursor has just exited branch N*/
	public void cursorExitBranch(Tree tree, int N, Graphics g){
		if (branchPreferenceForMoved == null)
			return;
		//	resetLegend("Among all branches, maximum value of number of gene trees preferring a move: " + branchPreferenceForMoved.maximum());
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	String getReportFT(String toFromString, int nodeA, int nodeB, boolean receiving){
		String detailsPref = "";
		String detailsRatio = "";
		int maxPrefFor = 0;
		double maxRatio = 0;
		int minAgainst = 0;
		int maxAgainst = 0;
		int minPrefForRatio = 0;
		int maxPrefForRatio = 0;
		int prefAtMaxRatio = 0;
		String queryNodeString = " this node ";
		String s = "\n";
		if (receiving) {
			toFromString = " received genes from ";
			queryNodeString += nodeA;
		}
		else {
			toFromString = " donated genes to ";
			queryNodeString += nodeB;
		}

		for (int i = 0; i< branchPreferenceForMoved.length; i++){
			if (receiving)
				nodeB = i;
			else
				nodeA = i;

			int bpfm = branchPreferenceForMoved[nodeB][nodeA];
			int bpam = branchPreferenceAgainstMoved[nodeB][nodeA];
			if (bpfm > maxPrefFor){
				maxPrefFor = bpfm;
				if (receiving)
					detailsPref = "node " + nodeB;
				else
					detailsPref = "node " + nodeA;
				minAgainst = bpam;
				maxAgainst = bpam;
			}
			else if (bpfm == maxPrefFor && bpfm>0){
				if (receiving)
					detailsPref += ", node " + nodeB;
				else
					detailsPref += ", node " + nodeA;
				if (bpam<minAgainst)
					minAgainst = bpam;
				else if (bpam> maxAgainst)
					maxAgainst = bpam;
			}

			double far = 0;
			if (bpam > 0)
				far = bpfm*1.0/bpam;

			if (far>maxRatio && far>0){
				maxRatio = far;
				detailsRatio = " node " + nodeA + toFromString + "node " + nodeB;
				minPrefForRatio = bpfm;
				maxPrefForRatio = bpfm;
			}
			else if (far == maxRatio){
				detailsRatio += "; node " + nodeA + toFromString + "node " + nodeB;
				if (bpfm<minPrefForRatio)
					minPrefForRatio = bpfm;
				else if (bpfm> maxPrefForRatio)
					maxPrefForRatio = bpfm;
			}
		}
		if (maxPrefFor==0)
			return "";
		//HIGHEST PREFERENCES
		s += maxPrefFor + " genes [";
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
		s += " against] hint that " + queryNodeString + toFromString + detailsPref + ".";

		//RATIOS
		s += "\n   " + ratios + " ratio of preferred vs. against.";
		if (maxRatio>maxRatioForPref){
			s += "\n   Higher ratios: " +  MesquiteDouble.toString4(maxRatio)  + " for number of genes preferring";
			if (minPrefForRatio == maxPrefForRatio)
				s += " = " + minPrefForRatio + ". Details: " + detailsRatio + ".";
			else s += " from " + minPrefForRatio + " to " + maxPrefForRatio + ". Details: " + detailsRatio + ".";
		}
		return s;
	}

	String getReportOnBranch(Tree tree, int targetNode, int node){
		//if no chosenNode, then will give 
		if (targetNode <=0){
			//this node with respect to possible targets
			String toFromString = " donated genes to ";

			int nodeA = 0;
			int nodeB = node;
			if (module.chosenDonates){
				nodeA = node;
				nodeB = 0;
			}

			String s = getReportFT(toFromString, nodeA, nodeB, true);
			nodeA = node;
			nodeB = 0;
			if (module.chosenDonates){
				nodeA = 0;
				nodeB = node;
			}
			s += getReportFT(toFromString, nodeA, nodeB, false);
			/*String detailsPref = "";
			String detailsRatio = "";
			int maxPrefFor = 0;
			int minPrefAgainstAtMax = 0;
			double maxPrefVsAgainst = 0;
			int numHighest = 0;
			String s = "";

			for (int i = 0; i< branchPreferenceForMoved.length; i++){
				if (module.chosenDonates)
					toNode = i;
				else
					fromNode = i;
				int bpfm = branchPreferenceForMoved[fromNode][toNode];
				int bpam = branchPreferenceAgainstMoved[fromNode][toNode];
				if (bpfm > maxPrefFor){
					maxPrefFor = bpfm;
					detailsPref = " node " + fromNode + toFromString + toNode + " [against: " + bpam + "]";
					minPrefAgainstAtMax = bpam;
					numHighest = 1;
				}
				else if (bpfm == maxPrefFor){
					detailsPref += "; node " + fromNode + toFromString + toNode + " [against: " + bpam + "]";
					if (bpam<minPrefAgainstAtMax)
						minPrefAgainstAtMax = bpam;
					numHighest++;
				}
				double far = 0;
				if (bpfm+bpam > 0)
					far = bpfm*1.0/(bpfm+bpam);
				if (far>maxPrefVsAgainst){
					maxPrefVsAgainst = far;
					detailsRatio = " node " + fromNode + toFromString + toNode + " [preference: " + bpfm + "]";
				}
				else if (far == maxPrefVsAgainst){
					detailsRatio += "; node " + fromNode + toFromString + toNode + " [preference: " + bpfm + "]";
				}
			}

			s += "\nHighest preference move (number of genes preferring): " + maxPrefFor + ". Details: " + detailsPref + ".\n";
			if (numHighest>1)
				s += "Among the highest preference moves, lowest number of genes against: " + minPrefAgainstAtMax + ".\n";
			s += "Highest preferred vs. against ratio: " + MesquiteDouble.toString4(maxPrefVsAgainst)  + ". Details: " + detailsRatio + ".";
			//s += "\nChosen branch: " + chosenBranch;
			 * */

			/*
			detailsPref = "";
			detailsRatio = "";
			maxPrefFor = 0;
			minPrefAgainstAtMax = 0;
			maxPrefVsAgainst = 0;
			numHighest = 0;
			toFromString = " donated genes to ";
			if (!module.chosenDonates)
				toFromString = " received genes from ";
			for (int i = 0; i< branchPreferenceForMoved.length; i++){
				int bpfm = branchPreferenceForMoved[node][i];
				int bpam = branchPreferenceAgainstMoved[node][i];
				if (bpfm > maxPrefFor){
					maxPrefFor = bpfm;
					detailsPref = " node " + i + toFromString + node + " [against: " + bpam + "]";
					minPrefAgainstAtMax = bpam;
					numHighest = 1;
				}
				else if (bpfm == maxPrefFor){
					detailsPref += "; node " + i + toFromString + node + " [against: " + bpam + "]";
					if (bpam<minPrefAgainstAtMax)
						minPrefAgainstAtMax = bpam;
					numHighest++;
				}
				double far = 0;
				if (bpfm+bpam > 0)
					far = bpfm*1.0/(bpfm+bpam);
				if (far>maxPrefVsAgainst){
					maxPrefVsAgainst = far;
					detailsRatio = " node " + i + toFromString + node + " [preference: " + bpfm + "]";
				}
				else if (far == maxPrefVsAgainst){
					detailsRatio += "; node " + i + toFromString + node + " [preference: " + bpfm + "]";
				}
			}
			s += "\n\nHighest preference move (number of genes preferring): " + maxPrefFor + ". Details: " + detailsPref + ".\n";
			if (numHighest>1)
				s += "Among the highest preference moves, lowest number of genes against: " + minPrefAgainstAtMax + ".\n";
			s += "Highest preferred vs. against ratio: " + MesquiteDouble.toString4(maxPrefVsAgainst)  + ". Details: " + detailsRatio + ".";
			 */
			return s;
		}
		else {
			String toFromString = " donated genes to ";
			if (module.chosenDonates)
				toFromString = " received genes from ";
			String s = "\n" + branchPreferenceForMoved[targetNode][node] + " genes hint that branch " + node + toFromString + "chosen branch " + targetNode + "; against " + branchPreferenceAgainstMoved[targetNode][node] +".";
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
		module.logln(getReportOnBranch(tree, chosenBranch, N));

	}

	/*  ====================*/
	/**Add any desired menu items to the right click popup*/
	public void addToRightClickPopup(MesquitePopup popup, MesquiteTree tree, int branch){
		String name = "genes";
		if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE)
			name = "gene trees";		
		else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT)
			name = "gene matrices";		
		popup.addItem("List " + name + " suggesting introgression", ownerModule, new MesquiteCommand("showGenesAttracted", this), Integer.toString(branch));
		popup.addItem("Select " + name + " suggesting introgression", ownerModule, new MesquiteCommand("selectGenesAttracted", this), Integer.toString(branch));
	}

	/*  ====================*/
	protected int getFocalClade(){
		return ArcUtils.findDesignatedNode(myTree, focalBranchNR);
	}
	/*.................................................................................................................*/
	Parser parser = new Parser();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Shows which genes want the node to move to or from the chosen branch", "[node]", commandName, "showGenesAttracted")) {
			parser.setString(arguments);
			int node = MesquiteInteger.fromString(parser);
			Debugg.printStackTrace("temporarily not working");
			/*
			if (node >= 0 && genesPreferringBranchMoved != null && node< genesPreferringBranchMoved.length){
				String s = "";
				for (int i = 0; i<genesPreferringBranchMoved[node].length; i++){

					if (genesPreferringBranchMoved[node][i])
						s += " " + i;
				}
				if (StringUtil.notEmpty(s)) ownerModule.logln("Genes preferring branch to move:\n" + s);
			}*/
		}
		else if (checker.compare(this.getClass(), "Selects genes want the node to move to or from the chosen branch", "[node]", commandName, "selectGenesAttracted")) {
			parser.setString(arguments);
			int node = MesquiteInteger.fromString(parser);
			Debugg.printStackTrace("not quite yet");
			/*
			if (node >= 0 && genesPreferringBranchMoved != null && node< genesPreferringBranchMoved.length){
				Selectionable selectionable = null;
				if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.TREE)
					selectionable = module.geneTreeSource.getSelectionable();		
				else if (module.scoreTask.getObjectUsed() == GeneScoreOfTree.ALIGNMENT)
					selectionable = module.getProject().getCharacterMatrices();		
				if (selectionable != null)
					for (int i = 0; i<genesPreferringBranchMoved[node].length; i++){
						if (genesPreferringBranchMoved[node][i]){
							selectionable.setSelected(i, true);
						}
					}
				selectionable.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
			}
			 */
		}
		else if (checker.compare(this.getClass(), "Focus for survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusBranch")) {
			int cladeFocusNode =getFocalClade();
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (nodeFound == cladeFocusNode) //find cladeFocusNode myself
				ArcUtils.deDesignateAll(myTree, focalBranchNR);
			else {
				ArcUtils.deDesignateAll(myTree, focalBranchNR);
				ArcUtils.designateNode(myTree, nodeFound, true, focalBranchNR);
			}
			notifyDesignationChange();

			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffBranch")) {
			ArcUtils.deDesignateAll(myTree, focalBranchNR);
			notifyDesignationChange();
		}
		return null;
	}

	public void notifyDesignationChange(){
		myTree.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		chosenBranch = ArcUtils.findDesignatedNode(myTree, focalBranchNR);
		calculationsStale = true;
		refresh();
	}


	public void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
		drawUnderTree(tree, drawnRoot, g);

	}
	NameReference excludeNR = NameReference.getNameReference("IntrTestExcl");
	NameReference focalCladeNR = NameReference.getNameReference("IntrTestFocClade");

	public void changed(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR))
			calculationsStale = true;
		treeDisplay.repaint();
	}

	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return true; }
	public boolean usesFocalTip(){ return false; }
	public boolean usesFocalClade(){ return true; }
	public boolean permitFocalCladeAsTip(){ return true; }
	public boolean usesHidden(){ return false; }



}


