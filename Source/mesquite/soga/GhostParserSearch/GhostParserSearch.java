/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.GhostParserSearch;
/*~~  */

import java.applet.*;


import java.util.*;



import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;

import mesquite.categ.lib.CategoricalState;
import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegend;
import mesquite.lib.tree.TreeDisplayLegendSimpleText;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MQTextArea;
import mesquite.lib.ui.MesquiteFrame;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.QueryDialogs;
import mesquite.lib.ui.RadioButtons;
import mesquite.lib.ui.StringInABox;
import mesquite.soga.GhostParserRunner.GhostParserRunner;
import mesquite.soga.lib.ABBABABACalculator;
import mesquite.soga.lib.ArcQuartetRecord;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.GhostParserResult;

/*======================================================================== */
/* TODO:

 * */
public class GhostParserSearch extends TreeWindowAssistantSGA {

	GhostParserOperator operator = null;
	GhostParserRunner ghostRunner;
	boolean suppressed = true;  //until script is done, or options answered
	int lastTouched = 0;
	//OPTIONS
	int numThreads = 1;

	int widthContrast = 2;
	int colorContrast = 0;
	boolean rescaleWidthsWithinClade = false;
	boolean restrictArcsWithinFocalClade = false;
	boolean scaleToSpecified = false;
	double specifiedScale = 100;
	MesquiteMenuItemSpec mmSelectSignal, mmSelectConcordant, nextLowerMmis;
	/* ................................................................................................................. */
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		makeMenu("GhostParser_Search");
		if (ghostRunner == null)
			ghostRunner = (GhostParserRunner)hireNamedEmployee(GhostParserRunner.class, "#GhostParserRunner");
		if (ghostRunner == null) {
			return sorry(getName() + " couldn't start.");
		}
		/*if (!MesquiteThread.isScripting()) {
			if (!queryCalculations())
				return false;
		}

		 */

		MesquiteMenuItemSpec mmis = addMenuItem( "Calculate", makeCommand("recalculate", this));
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
	//	addMenuItem("Calculation Options...", new MesquiteCommand("queryCalculations", this));
		addMenuItem("Display Options...", new MesquiteCommand("queryDisplay", this));
		addMenuItem( "-", null);
		nextLowerMmis = addMenuItem("Show Quartet of Highest Signal", new MesquiteCommand("nextLower", this));
		nextLowerMmis.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		MesquiteMenuItemSpec nextHigherMmis = addMenuItem("Next Higher Signal", new MesquiteCommand("nextHigher", this));
		nextHigherMmis.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		mmis = addMenuItem("Show All Signals", new MesquiteCommand("showAll", this));
		addMenuItem( "-", null);
		MesquiteSubmenuSpec mss = addSubmenu(null, "Select/Deselect Gene Trees");
		mmSelectSignal = addItemToSubmenu(null, mss, "Select/Deselect Discordant Signal", makeCommand("selectDiscordant", this));
		mmSelectConcordant = addItemToSubmenu(null, mss, "Select/Deselect Concordant", makeCommand("selectConcordant", this));
		mmSelectSignal.setEnabled(false);
		mmSelectConcordant.setEnabled(false);
		mmis.setShortcut(KeyEvent.VK_A); // all
		mmis.setShortcutNeedsShift(true);

		addMenuItem( "-", null);
		addMenuItem("Save Signals to File...", new MesquiteCommand("saveSignals", this));
		addMenuItem( "Close GhostParser Search", makeCommand("close", this));
		addMenuItem( "-", null);

		return true;
	}

	/* ................................................................................................................. */
	/** Generated by an employee who quit. The MesquiteModule should act accordingly. */
	public void employeeQuit(MesquiteModule employee) {
		if (employee == ghostRunner)
			iQuit();
	}



	/* ................................................................................................................. */
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {  //ONE ONLY
		if (numThreads <0)
			queryCalculations();
		operator = new GhostParserOperator(this, treeDisplay, numThreads);
		return operator;
	}
	/*.................................................................................................................*/

	boolean queryCalculations(){
		return true; 
		/*MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Search for discordant gene signals",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		dialog.addLabel("Highlight discordance signalled by:");
		RadioButtons rb = dialog.addRadioButtons(new String[]{"P-value for ABBA-BABA discordance asymmetry","Discordant signal outweighs concordant"},alarmToCalculate);
		dialog.addHorizontalLine(1);
		DoubleField thresholdField = dialog.addDoubleField("If P-value, threshold to trigger alarm (alpha)", binomialThreshold, 10, 0, 0.5);
		Checkbox bonferroniCB = dialog.addCheckBox("If P-value, use Bonferroni correction", showOnlyBonferroni);
		dialog.addHorizontalLine(1);

		IntegerField threadsField = dialog.addIntegerField("Number of parallel calculations (threads)", numThreads, 4, 1, 256);

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			numThreads = threadsField.getValue();
			binomialThreshold = thresholdField.getValue();
			alarmToCalculate = rb.getValue();
			showOnlyBonferroni = bonferroniCB.getState();
			storePreferences();
			suppressed = false;
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);*/
	}
	/*.................................................................................................................*/

	boolean queryDisplay(){

		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Display of discordant gene signals",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		dialog.addLabel("Emphasis of stronger versus weaker signals:");
		Choice widthChoice = dialog.addPopUpMenu("Width contrast", new String[]{"None", "Low (Proportional)", "Medium", "High", "Very high"},widthContrast);
		Choice colorChoice = dialog.addPopUpMenu("Color contrast", new String[]{"None", "Low", "Medium", "High", "Very High"},colorContrast);

		//dialog.addLabel("Show arcs for high p-value signals if they exceed");
		dialog.addHorizontalLine(1);

		Checkbox scaleToSpecifiedCB = dialog.addCheckBox("Scale signal width and colour to specified", scaleToSpecified);
		DoubleField scaleF = dialog.addDoubleField("Specified scale:", specifiedScale, 5);

		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLabel("When a clade is in focus:");
		Checkbox restrictArcsCB = dialog.addCheckBox("Show signal only when contained within focal clade", restrictArcsWithinFocalClade);
		Checkbox rescaleWidthsCB = dialog.addCheckBox("Rescale arc widths to maximum within clade", rescaleWidthsWithinClade);
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			widthContrast = widthChoice.getSelectedIndex();
			colorContrast = colorChoice.getSelectedIndex();
			restrictArcsWithinFocalClade = restrictArcsCB.getState();
			rescaleWidthsWithinClade = rescaleWidthsCB.getState();
			scaleToSpecified = scaleToSpecifiedCB.getState();
			specifiedScale = scaleF.getValue();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);

	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "numThreads", numThreads);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("numThreads".equalsIgnoreCase(tag))
			numThreads = MesquiteInteger.fromString(content);
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getRunner", ghostRunner);
		return temp;
	}

	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "desuppress")) {
			suppressed = false;
		}
		else if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "recalculate")) {
			if (!operator.isReady()){
				alert("You need to designate an outgroup using the outgroup tool.");
				return null;

			}

			suppressed = false;
			operator.calculationsStale = true;
			operator.treeDisplay.repaint();
			operator.doCalcs();
			operator.refresh();
		}

		else if (checker.compare(this.getClass(), "Returns the GhostParser runner module", null, commandName, "getRunner")) {
			return ghostRunner;
		}
		else if (checker.compare(this.getClass(), "Here just to eat up commands to thread employees", null, commandName, "getEmployee")) {
			return null;
		}

		else if (checker.compare(this.getClass(), "Sets focus tip tool as window's current tool", null, commandName, "setFocusTipToolAsCurrent")) {
			if (operator != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(operator.focusTipTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets hide tool as window's current tool", null, commandName, "setHideToolAsCurrent")) {
			if (operator != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(operator.hideTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets focus clade tool as window's current tool", null, commandName, "setFocusToolAsCurrent")) {
			if (operator != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(operator.focusCladeTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets outgroup tool as window's current tool", null, commandName, "setOutgroupToolAsCurrent")) {
			if (operator != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(operator.outgroupTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets exclude tool as window's current tool", null, commandName, "setExcludeToolAsCurrent")) {
			if (operator != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(operator.excludeTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "queryCalculations")) {
			/*
			if (queryCalculations()){
				operator.setNumThreads(numThreads);
				if (!MesquiteThread.isScripting()){
					operator.doCalcs();
					operator.refresh();
				}
			}*/
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryDisplay")) {
			if (queryDisplay()){
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows next higher alarm", null, commandName, "nextHigher")) {
			operator.nextHigher();
		}
		else if (checker.compare(this.getClass(), "Saves signals to file", null, commandName, "saveSignals")) {
			String signals = operator.getListOfSignals();
			if (StringUtil.blank(signals))
				alert("Sorry, there are no signals to save.");
			else MesquiteFile.putFileContentsQuery("Save signals to file", signals, false);
		}
		else if (checker.compare(this.getClass(), "Shows next lower alarm", null, commandName, "nextLower")) {
			operator.nextLower();
		}
		else if (checker.compare(this.getClass(), "Show all alarms", null, commandName, "showAll")) {
			operator.showAll();
		}
		else if (checker.compare(this.getClass(), "Selects/deselects discordant loci/sites/gene trees.", "[]", commandName, "selectDiscordant")) {
			operator.togglePattern(true);
		}
		else if (checker.compare(this.getClass(), "Selects/deselects concordant loci/sites/gene trees.", "[]", commandName, "selectConcordant")) {
			operator.togglePattern(false);
		}

		else if (checker.compare(this.getClass(), "Sets whether to rescale widths within focal clade.", "[true or false]", commandName, "rescaleWidthsWithinClade")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != rescaleWidthsWithinClade){
				rescaleWidthsWithinClade = temp; 
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to restrict arcs to focal clade.", "[true or false]", commandName, "restrictArcsWithinFocalClade")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != restrictArcsWithinFocalClade){
				restrictArcsWithinFocalClade = temp; 
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets contrast gradient for width.", "[integer]", commandName, "widthContrast")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				widthContrast = s; 
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets contrast gradient for color.", "[integer]", commandName, "colorContrast")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				colorContrast = s; 
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}

		else if (checker.compare(this.getClass(), "Turns off the ABBA-BABA search", null, commandName, "close")) {
			iQuit();
			resetContainingMenuBar();
		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}

	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (!suppressed && employee == ghostRunner) {
			operator.calculationsStale = true;
			operator.refresh();
		}
	}

	/* ................................................................................................................. */
	public void endJob() {
		if (operator != null) operator.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	public String getName() {
		return "GhostParser Signals";
	}

	/* ................................................................................................................. */
	public boolean isPrerelease() {
		return true;
	}
	/* ................................................................................................................. */
	/* ................................................................................................................. */
	public String getExplanation() {
		return "Searches for GhostParser signal.";
	}

	public void setTree(Tree tree) {
		//let this happen via tree display extra
		//if (operator != null)
		//	operator.setTree(tree);

	}
}

/* ======================================================================== */
class GhostParserOperator extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, Commandable   {
	MesquiteTree myTree;
	//TreeTool focusTool;

	GhostParserSearch module;
	boolean verbose = false;
	boolean turnedOff = false;
	ABLegend legend;
	int numThreads = 4;
	TreeTool focusCladeTool, focusTipTool, outgroupTool, excludeTool, hideTool;
	boolean firstShow = true;
	boolean resultsShown = false;
	NameReference outgroupNR;
	NameReference excludeNR;
	NameReference hiddenNR;
	boolean calculationsStale = true;
	Vector arcsHighestToLowest = new Vector();
	double longestArc = 0; //in pixels, to estimate the extra room needed for the arc on in the tree window
	int ordinalShown = -1;
	int highestOrdinal = -1;
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	Parallelizer parallelizer;
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/

	public GhostParserOperator(GhostParserSearch ownerModule, TreeDisplay treeDisplay, int numThreads) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		legend = new ABLegend(treeDisplay);
		legend.setSize(600, 400);
		legend.setLocation(50, 50);
		resetLegend(null);
		addPanelPlease(legend);
		legend.setVisible(true);	
		this.numThreads = numThreads;
		if (numThreads < 0)
			this.numThreads = 1;
		outgroupNR = NameReference.getNameReference("GPOutgroup");
		excludeNR = NameReference.getNameReference("GPExclude");
		hiddenNR = NameReference.getNameReference("GPHidden");

		focusCladeTool = new TreeTool(this, "Focus on Clade", ownerModule.getPath(), "GPfocalClade.gif", 1,1,"Focus on clade in GhostParser search", "This tool sets the focal clade of GhostParser search.");
		focusCladeTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocus",  this));
		focusTipTool = new TreeTool(this, "Focus on Tip", ownerModule.getPath(), "GPfocalTip.gif", 1,1,"Focus on tip in GhostParser search", "This tool sets the focal tip of GhostParser search.");
		focusTipTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocusTip",  this));
		outgroupTool = new TreeTool(this, "Designate outgroup", ownerModule.getPath(), "GPoutgroup.gif", 1,1,"Designate outgroup for GhostParser search", "This tool designates the outgroup for GhostParser. ");
		outgroupTool.setTouchedTaxonCommand(new MesquiteCommand("touchOutgroupTaxon",  this));
		outgroupTool.setTouchedCommand(new MesquiteCommand("touchOutgroupNode",  this));
		excludeTool = new TreeTool(this, "Designate excluded", ownerModule.getPath(), "GPexclude.gif", 1,1,"Set excluded taxa for GhostParser search", "This tool designates taxa available as excluded for GhostParser search. ");
		excludeTool.setTouchedTaxonCommand(new MesquiteCommand("touchExcludeTaxon",  this));
		excludeTool.setTouchedCommand(new MesquiteCommand("touchExcludeNode",  this));
		hideTool = new TreeTool(this, "Designate hidden", ownerModule.getPath(), "GPhide.gif", 1,1,"Hide taxon's signals for GhostParser search", "This tool hides the display of GhostParser signals. ");
		hideTool.setTouchedTaxonCommand(new MesquiteCommand("touchHideTaxon",  this));
		hideTool.setTouchedCommand(new MesquiteCommand("touchHideNode",  this));
		if (ownerModule.containerOfModule() instanceof MesquiteWindow) {
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusCladeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusTipTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(outgroupTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(excludeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(hideTool);
			if (!MesquiteThread.isScripting())
				((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusCladeTool);
		}

	}
	void setNumThreads(int n){
		numThreads =n;
	}
	GPQuartetRecord ordinalQuartetShown(){
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null){
			return null;
		}
		if (ordinalShown<arcsHighestToLowest.size()){
			GPQuartetRecord qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(ordinalShown);
			return qR;
		}
		return null;
	}
	boolean selectMenuItemsActive = false;
	void resetSelectSubmenu(){
		GPQuartetRecord shownQuartet = ordinalQuartetShown();
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null || shownQuartet == null){
			module.nextLowerMmis.setName("Show Triplet of Highest Signal");
			//	abbababaModule.mmSelectSignal.setName("Select/Deselect Discordant Signal");
			//	abbababaModule.mmSelectConcordant.setName( "Select/Deselect Concordant");
			module.mmSelectSignal.setEnabled(false);
			module.mmSelectConcordant.setEnabled(false);
			selectMenuItemsActive = false;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else {  //ordinal being shown
			//	abbababaModule.mmSelectSignal.setName("Select/Deselect Discordant Signal");
			//	abbababaModule.mmSelectConcordant.setName( "Select/Deselect Concordant");
			module.nextLowerMmis.setName("Next Lower Signal");
			module.mmSelectSignal.setEnabled(true);
			module.mmSelectConcordant.setEnabled(true);
			selectMenuItemsActive = true;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}
	String getListOfSignals(){
		int contextCladeForDrawing = myTree.getRoot();
		if (cladeFocussedDisplay) 
			contextCladeForDrawing = cladeFocusNode;
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return "No signals";
		StringBuffer msb = new StringBuffer();
		for (int k = 0; k< arcsHighestToLowest.size(); k++){  //listing all quartets in sequence
			GPQuartetRecord qRecord = (GPQuartetRecord)arcsHighestToLowest.elementAt(k);
			//Show only the introgressed node's record to make sure each quartet is represented once each
			if ((qRecord.storedAtNode == qRecord.receivingNode) && showableQuartetArc(qRecord, false, false) && myTree.isAncestor(contextCladeForDrawing, qRecord.forkNode)) {
				msb.append(qRecord.toString() + "\n");
			}
		}
		return msb.toString();
	}

	int getHighestOrdinal(){
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return -1;
		int countShowable = 0;
		int countTotal = 0;
		GPQuartetRecord qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!

		while (qR != null){
			if (showableQuartetArc(qR, false, false, true))
				countShowable++;
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				qR = null;
		}
		return countShowable-1;
	}
	GPQuartetRecord getOrdinalQuartet(Vector alarms, int ordinal){
		if (alarms == null || alarms.size() == 0)
			return null;
		int countShowable = 0;
		int countTotal = 0;
		GPQuartetRecord qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!

		while (qR != null){
			if (showableQuartetArc(qR, false, false, true)){
				if (countShowable == ordinal)
					return qR;
				countShowable++;
			}
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				qR = null;
		}
		return null;
	}

	void showAll(){
		ordinalShown = -1;
		if (selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();
	}
	void nextHigher(){
		if (ordinalShown <= 0)
			return;
		ordinalShown--;
		if (!selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();
	}
	void nextLower(){
		//	if (cladeFocussedDisplay)//this will be removed when ordinals allowed for a focused node
		//		return;

		if (ordinalShown >=getHighestOrdinal())
			return;
		ordinalShown++;
		if (!selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();

	}
	void togglePattern(boolean discordant){
		GPQuartetRecord qR = ordinalQuartetShown();
		if (qR == null)
			return;
		/*	if (discordant)
			module.calculatorTask.selectSupporting(myTree.getTaxa(),  qR.focalTaxa[0], qR.focalTaxa[1], qR.focalTaxa[2], qR.focalTaxa[3], 0, 0);
		else
			module.calculatorTask.selectSupporting(myTree.getTaxa(),  qR.focalTaxa[0], qR.focalTaxa[1], qR.focalTaxa[2], qR.focalTaxa[3], 2, 0);
		 */

	}
	/*.................................................................................................................*/

	/*.................................................................................................................*/
	public int findOutgroupNode(Tree tree, int node) {
		if (tree.nodeIsTerminal(node) && isDesignatedNode(node, outgroupNR))
			return node;
		int onlyOne = -1;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			int thisOne = findOutgroupNode(tree, d);
			if (thisOne>0){
				if (onlyOne==-1)
					onlyOne = thisOne;
				else
					return -2;
			}
		}
		return onlyOne;
	}
	/* ................................................................................................................. */
	/** Gets the next set of 3 focal tips besides the outgrroup. 
	 * They are first proposed just as the next combination of three tips, then assessed as to whether they make a valid triplet for GhostParser, i.e. with one among the outgroups, and otherwise a ladder */
	synchronized int[] getNextFocalTipNodes(int[] pFocals, PTT ptt, boolean countTriplets){

		int num = numTerminals();
		for (int i = 0; i<4; i++)
			ptt.focalTips[i] = -1;

		if (pFocals == null){
			pFocals = new int[4];
			pFocals[0] = 0; pFocals[1] = 1; pFocals[2] = 1; 
			for (int focal0 = 0; focal0< num; focal0++){  //yes, this is rather silly
				for (int focal1 = focal0+1; focal1< num; focal1++){
					for (int focal2 = focal1+1; focal2< num; focal2++){
						//make sure they are not excluded
						if (outgroupTaxonTip != focal0 && outgroupTaxonTip != focal1 && outgroupTaxonTip != focal2
								&& !isDesignatedNode(terminalNodes[focal1], excludeNR) && !isDesignatedNode(terminalNodes[focal2], excludeNR) &&!isDesignatedNode(terminalNodes[focal0], excludeNR)){
							if (countTriplets)
								allTripletsOfIncluded++;
							ptt.focalTips[3]=outgroupTaxonTip;
							ptt.focalTips[0] = focal0; ptt.focalTips[1] = focal1; ptt.focalTips[2] = focal2; 
							if (assessAndPrepareCandidateSubtree(ptt)){ //assessSubtree not only checks whether acceptable triplet, but also assigns focalA, B, C, D
								pFocals[0] = focal0; pFocals[1] = focal1; pFocals[2] = focal2;
								if (countTriplets){
									numQuartetsAsA_or_B[nodeOfTaxon(ptt.focalATaxon)]++;
									numQuartetsAsA_or_B[nodeOfTaxon(ptt.focalBTaxon)]++;
									numQuartetsAsCinsideOutgroup[nodeOfTaxon(ptt.c_insideOutgroupTaxon)]++;
									numQuartetsAsFork[ptt.pairNode]++;
								}
								return pFocals;
							}
						}

					}
				}
			}
			return null;
		}
		int focal0 = pFocals[0];
		int focal1 = pFocals[1];
		int focal2 = pFocals[2];
		while (true){
			if (focal2 < num -1){
				focal2++;
			}
			else if (focal1 < num -2){
				focal1++;
				focal2 = focal1+1;
			}
			else if (focal0 < num -3){
				focal0++;
				focal1 = focal0+1;
				focal2 = focal1+1;
			}
			else
				return null;
			if (outgroupTaxonTip != focal0 && outgroupTaxonTip != focal1 && outgroupTaxonTip != focal2
					&& !isDesignatedNode(terminalNodes[focal1], excludeNR) && !isDesignatedNode(terminalNodes[focal2], excludeNR) &&!isDesignatedNode(terminalNodes[focal0], excludeNR)){
				if (countTriplets)
					allTripletsOfIncluded++;
				ptt.focalTips[3]=outgroupTaxonTip;
				ptt.focalTips[0] = focal0; ptt.focalTips[1] = focal1; ptt.focalTips[2] = focal2; 

				if (assessAndPrepareCandidateSubtree(ptt)){ //assessSubtree not only checks whether acceptable quartet, but also assigns focalA, B, C, D
					pFocals[0] = focal0; pFocals[1] = focal1; pFocals[2] = focal2;
					if (countTriplets){
						numQuartetsAsA_or_B[nodeOfTaxon(ptt.focalATaxon)]++;
						numQuartetsAsA_or_B[nodeOfTaxon(ptt.focalBTaxon)]++;
						numQuartetsAsCinsideOutgroup[nodeOfTaxon(ptt.c_insideOutgroupTaxon)]++;
						numQuartetsAsFork[ptt.pairNode]++;
					}
					return pFocals;
				}
			}
		}
	}
	/* ................................................................................................................. */

	/* ................................................................................................................. */
	class GPQuartetRecord extends ArcQuartetRecord {
		GhostParserResult result;
		public GPQuartetRecord(GhostParserResult result, int mrcaCD, boolean tipRecord, int storedAtNode){
			super(mrcaCD, tipRecord, storedAtNode);
			this.alarmLevel = -result.DCT_p_value.getLog10();
			this.result = result;
			focalTaxa[0] = result.Taxon_out; focalTaxa[1] = result.Taxon_C; focalTaxa[2]=result.Taxon_B; focalTaxa[3]=result.Taxon_A;
			receivingNode = nodeOfTaxon(result.Taxon_B);
			donatingNode = nodeOfTaxon(result.Taxon_C);
			sittingNode = nodeOfTaxon(result.Taxon_A);
			outgroupNode = nodeOfTaxon(result.Taxon_out);
			donatingNode = nodeOfTaxon(result.Taxon_C);
		}
		public String summary(){
			String s = "";
			s += " " + metricExplanationVeryShort() + ": " + metricValueToString(alarmLevel);
			//	if (factors != null)
			//		s += " Discordance imbalance: " + factors[0] +" vs " + factors[1] + " (vs. " + factors[2] + ")";
			return s;
		}
		public String introgressedName(){
			return myTree.getTaxa().getTaxonName(taxonOfNode(receivingNode));
		}
		public String donatingName(){
			return myTree.getTaxa().getTaxonName(taxonOfNode(donatingNode));
		}
		public String toString(){
			String s =result.toString();
			if (focalTaxa != null) {
				String sC = Integer.toString(focalTaxa[2]);
				String sD = Integer.toString(focalTaxa[3]);
				if (receivingNode == nodeOfTaxon(focalTaxa[2])) sC += "*";
				if (receivingNode == nodeOfTaxon(focalTaxa[3])) sD += "*";
				s += " (" + (focalTaxa[0]) + ",(" + (focalTaxa[1]) + "(" + sC + "," + sD + ")))";
			}
			//s += " [from node " + donatingNode + " to " +introgressedNode + ", sitting " + sittingNode + " outgroup " + outgroupNode + "] [tip record: " + tipRecord + "] [stored at node: " + storedAtNode + "]";
			return s;
		}
	}
	//  information for a proposed triplet
	class PTT {
		int ID = 0;
		int pairNode = -1;
		//	int[] focalTaxa = new int[4];
		int outgroupTaxon, c_insideOutgroupTaxon, focalATaxon, focalBTaxon;
		int BBAA = 0;
		int ABBA = 0;
		int BABA = 0;
		ABBABABACalculator calculatorTask;
		int whichItemBeingCalculated = -2;
		MesquiteInteger[] factors;
		//long setSpacesOccupied = 0L;
		int[] focalTips = new int[4];
		public PTT(){
			reset();
		}
		void reset(){
			pairNode = -1;
			outgroupTaxon = c_insideOutgroupTaxon = focalATaxon = focalBTaxon =-1;
			BBAA = 0;
			ABBA = 0;
			BABA = 0;
			whichItemBeingCalculated = -2;
		}
		public String toString(){
			String s = "PQT " + ID + " focal taxa " + outgroupTaxon+ " " + c_insideOutgroupTaxon+ " " + focalATaxon+ " " + focalBTaxon;
			return s;
		}
	}
	int[] numQuartetsAsCinsideOutgroup;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	int[] numQuartetsAsA_or_B;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	int[] numQuartetsAsFork;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	/*_________________________________________________*/
	/* two conditions must be met:
	 * -- must be 4 focal taxa
	 * -- they must form a ladder subtree, i.e. there must exist a clade with three taxa
	 * */
	/* the set returned has bits set for focal0, 1, and 2 and outgroupTip. If at any point the daughters are outgroup plus anything other than all three, it's failed */
	static long setfocal012 = 7;
	static long setfocalOutgroup = 8;
	private long findFocalTips(MesquiteTree tree, int node, PTT pqt) {  //returns bits of focal taxa in clade
		if (tree.withinCollapsedClade(node))
			return 0;
		if (isDesignatedNode(node, excludeNR))
			return 0;
		if (tree.nodeIsTerminal(node)) {
			int tipInSequence = IntegerArray.indexOf(terminalNodes, node);
			int tipAmongProposed = IntegerArray.indexOf(pqt.focalTips, tipInSequence);
			if (tipInSequence >=0  && tipAmongProposed>=0)
				return CategoricalState.makeSet(tipAmongProposed);
			return 0;
		}
		else {
			long setFound = 0;
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
				long foundInClade = findFocalTips(tree,  d, pqt);
				if (foundInClade == -1)  // problem above
					return -1;
				int numFoundPreviously = CategoricalState.cardinality(setFound);
				setFound = setFound | foundInClade;
				//problem case would be if the union now includes the outgroup and focals012 but not all of focals012
				if ((setFound & setfocal012) != 0 && (setFound & setfocalOutgroup) != 0 && (setFound & setfocal012) != setfocal012)
					return -1;
				if (numFoundPreviously == 1 && CategoricalState.cardinality(setFound)>0)
					pqt.pairNode = node;
			}

			return setFound;
		}
	}
	/* ................................................................................................................. */
	public synchronized boolean assessAndPrepareCandidateSubtree(PTT pqt){
		pqt.reset();
		ready = false;
		long tipsFound = findFocalTips(myTree, myTree.getRoot(), pqt);
		if (tipsFound == -1){  // too many
			return false;
		}
		else {
			pqt.focalATaxon = taxonOfNode(terminalNodes[pqt.focalTips[0]]);
			pqt.focalBTaxon = taxonOfNode(terminalNodes[pqt.focalTips[1]]);
			pqt.c_insideOutgroupTaxon =taxonOfNode(terminalNodes[pqt.focalTips[2]]);
			pqt.outgroupTaxon = taxonOfNode(terminalNodes[pqt.focalTips[3]]);
			return true;
		}
	}
	/* ................................................................................................................. */
	String metricExplanation(){
		return "GhostParser";
	}
	/* ................................................................................................................. */
	String metricExplanationVeryShort(){
		return "GhostParser";
	}
	String metricValueToString(double value){
		return MesquiteDouble.toStringDigitsSpecified(value, 4);
	}
	int taxonOfNode(int node){
		return myTree.taxonNumberOfNode(node);
	}
	int nodeOfTaxon(int taxon){
		return myTree.nodeOfTaxonNumber(taxon);
	}
	int numTerminals(){
		if (terminalNodes == null)
			return 0;
		return terminalNodes.length;
	}
	/*-------------ListableVector----------------*/
	//This assumes v is already sorted into descending order!
	public void insertElementInDescendingOrder(Vector v, GPQuartetRecord hd) {
		if (hd==null) {
			MesquiteMessage.warnProgrammer("null object added to Vector " + v);
			MesquiteMessage.printStackTrace();
			return;
		}
		for (int i = 0; i<v.size(); i++){
			Object obj = v.elementAt(i);
			if (obj instanceof GPQuartetRecord){
				GPQuartetRecord hoi = (GPQuartetRecord)obj;
				if (hd.getDouble()>hoi.getDouble()) {
					v.insertElementAt(hd, i);
					return;
				}
			}
		}
		v.addElement(hd);
	}
	/*-------------ListableVector----------------*
	//This assumes vBase and v are already sorted into descending order!
	public void insertElementsInDescendingOrder(Vector vBase, Vector v) {
		if (vBase.size() == 0){
			for (int iV = 0; iV<v.size(); iV++)
				vBase.addElement(v.elementAt(iV));
			return;
		}
		int iBase = 0;
		int iV = 0;
		while (iV < v.size()){  //go though incoming elements, and try to fit into next place in base vector
			Object oV = v.elementAt(iV);  
			boolean foundPlace = false;
			if (oV instanceof QuartetRecord){ 
				QuartetRecord dV = (QuartetRecord)oV;
				while (iBase < vBase.size() && !foundPlace){
					Object oBase = vBase.elementAt(iBase);  
					if (oBase instanceof QuartetRecord && dV.getDouble() > ((QuartetRecord)oBase).getDouble()){
						foundPlace = true;
						vBase.insertElementAt(dV, iBase);
					}
					iBase++; // go to next regardless
				}
				if (!foundPlace){
					vBase.addElement(oV);
					foundPlace = true;
				}

			}
			else { //not numbered
				vBase.addElement(oV);
			}
			iV++; //get next one to place!
		}
	}/* ##################################################################################################################. */
	/* ................................................................................................................. */
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);
	Color colorViolet = ColorDistribution.colorFromHex("#a540ff");  //"#8d02f9"
	ObjectArray alarmQuartets = new ObjectArray(8);
	DoubleArray highestToOtherNode = new DoubleArray(8);
	IntegerArray highestToOtherPolarity = new IntegerArray(8);
	boolean ready = false;
	//String legendMessage = "";
	PTT first_pqt = new PTT();
	/* ................................................................................................................. */
	int[] terminalNodes;
	boolean calculationPending = false;
	int totalValidQuartets = 0;
	int totalQuartetsPassingGlobalBonferroni = 0;
	int allTripletsOfIncluded = 0;
	int[] currentFocals = null;
	double highestAlarmRegardlessWhetherPasses = 0;

	int outgroupTaxon = -1;
	int outgroupTaxonTip = -1;
	/* ................................................................................................................. */
	public void registerAlarm(GhostParserResult result){  
		if (result.hasSignal()){
			double alarm = -result.DCT_p_value.getLog10();
			System.err.println("@registering " + alarm);
			int focalCTaxonInsideOutgroup = result.Taxon_C;
			int focalATaxon = result.Taxon_A;
			int focalBTaxon = result.Taxon_B;
			int focalCNodeInsideOutgroup = nodeOfTaxon(focalCTaxonInsideOutgroup);
			int focalANode = nodeOfTaxon(focalATaxon);
			int focalBNode = nodeOfTaxon(focalBTaxon);
			int mrcaCD = myTree.mrca(focalANode, focalBNode);
			GPQuartetRecord forkRecord = new GPQuartetRecord(result, mrcaCD, false, mrcaCD);

			GPQuartetRecord  tipRecordDonor = new GPQuartetRecord(result, mrcaCD, true, focalCNodeInsideOutgroup);

			GPQuartetRecord  tipRecordRecip = new GPQuartetRecord(result, mrcaCD, true, focalBNode);

			insertElementInDescendingOrder((Vector)alarmQuartets.getValue(mrcaCD), forkRecord);
			insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalCNodeInsideOutgroup), tipRecordDonor);
			insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalBNode), tipRecordRecip);  //recipient

			/*	if (pqt.factors[0].greaterThan(pqt.factors[1])){ //abba
					forkRecord.favoursWhich = TripletRecord.favourABBA;
					tipRecordDonor.favoursWhich = TripletRecord.favourABBA;
					tipRecordRecip.favoursWhich = TripletRecord.favourABBA;
					forkRecord.introgressedNode = focalCNode;  
					tipRecordDonor.introgressedNode = focalCNode;
					tipRecordRecip.introgressedNode = focalCNode;
					forkRecord.sittingNode = focalDNode;
					tipRecordDonor.sittingNode = focalDNode;
					tipRecordRecip.sittingNode = focalDNode;
					tipRecordRecip.storedAtNode = focalCNode;
					insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalCNode), tipRecordRecip);  //recipient
				}
				else if (pqt.factors[1].greaterThan(pqt.factors[0])){ //baba
					forkRecord.favoursWhich = TripletRecord.favourBABA;
					tipRecordDonor.favoursWhich = TripletRecord.favourBABA;
					tipRecordRecip.favoursWhich = TripletRecord.favourBABA;
					forkRecord.introgressedNode = focalDNode;
					tipRecordDonor.introgressedNode = focalDNode;
					tipRecordRecip.introgressedNode = focalDNode;
					forkRecord.sittingNode = focalCNode;
					tipRecordDonor.sittingNode = focalCNode;
					tipRecordRecip.sittingNode = focalCNode;
					tipRecordRecip.storedAtNode = focalDNode;
					insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalDNode), tipRecordRecip);  //recipient
				}
				else {
					//((Vector)alarmQuartets.getValue(mrcaCD)).addElement(new int[]{pqt.focalA, pqt.focalB, pqt.focalC, pqt.focalD});
					//((Vector)alarmQuartets.getValue(mrcaCD)).addElement(new int[]{pqt.focalA, pqt.focalB, pqt.focalD, pqt.focalC});
				}
			}
			 */
		}	}

	public boolean isReady(){
		int outgroupNode = findOutgroupNode(myTree, myTree.getRoot());
		return (outgroupNode>=0);
	}
	/* ##################################################################################################################. */
	void OOOOOOOOOOOOOOO___CALC___OOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find doCalcs in Outline view in Eclipse
	}

	/* ##################################################################################################################. */
	boolean stopped = false;
	public void doCalcs(){
		if (module.suppressed)
			return;
		if (firstShow){
			legend.setLocation(50, 20);
			firstShow = false;
		}
		System.err.println("@doCalcs ");
		highestAlarmRegardlessWhetherPasses = 0;
		ordinalShown = -1;
		//First, get terminal nodes in sequence, and initialize first set of 4
		terminalNodes = myTree.getTerminalNodes(myTree.getRoot());
		if (numTerminals()<4)
			return;
		int num = numTerminals();
		int outgroupNode = findOutgroupNode(myTree, myTree.getRoot());
		if (outgroupNode<0){
			System.err.println("@ outgroup not designated ");
			return;
		}
		
		outgroupTaxonTip = IntegerArray.indexOf(terminalNodes, outgroupNode);
		outgroupTaxon = taxonOfNode(outgroupNode);

		alarmQuartets.resetSize(myTree.getNumNodeSpaces());
		highestToOtherNode.resetSize(myTree.getNumNodeSpaces());
		highestToOtherPolarity.resetSize(myTree.getNumNodeSpaces());
		for (int i= 0; i<alarmQuartets.getSize();i++){
			Object v = alarmQuartets.getValue(i);
			if (v == null)
				alarmQuartets.setValue(i, new Vector());
			else
				((Vector)v).removeAllElements();
		}
		designateInternals(myTree, myTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion


		if (numQuartetsAsA_or_B == null || numQuartetsAsA_or_B.length != myTree.getNumNodeSpaces()){
			numQuartetsAsA_or_B =new int[myTree.getNumNodeSpaces()];
			numQuartetsAsCinsideOutgroup =new int[myTree.getNumNodeSpaces()];
			numQuartetsAsFork =new int[myTree.getNumNodeSpaces()];
		}
		else for (int i = 0; i< myTree.getNumNodeSpaces(); i++){
			numQuartetsAsA_or_B[i] = 0;
			numQuartetsAsCinsideOutgroup[i] = 0;
			numQuartetsAsFork[i] = 0;
		}
		PTT pqt = new PTT();  //to receive details of triplet


		totalValidQuartets = 0;
		allTripletsOfIncluded = 0;

		int[] focals = null;
		Vector tripletsV = new Vector();
		while ((focals = getNextFocalTipNodes(focals, pqt, true)) != null) {
			int[] triplet = new int[3];
			triplet[0] = pqt.c_insideOutgroupTaxon;
			triplet[1] = pqt.focalATaxon;
			triplet[2] = pqt.focalBTaxon;
			tripletsV.addElement(triplet);
			totalValidQuartets++;
		}

		ownerModule.logln("Total number of valid triplets: " + totalValidQuartets + "; total number of triplets among included taxa: " + allTripletsOfIncluded);


		long startTime = System.currentTimeMillis();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		MesquiteTree speciesTree = myTree;
		int[][] triplets = new int[totalValidQuartets][];
		for (int i = 0; i<tripletsV.size(); i++)
			triplets[i] = (int[])tripletsV.elementAt(i);

		/*+##################################################+*/
		GhostParserResult[] grr = module.ghostRunner.runGhostParser(speciesTree, triplets, outgroupTaxon);
		/*+##################################################+*/
		module.logln("Time used for GhostParser search " + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		module.logln("Processing results");
		if (grr == null || grr.length<2){
		}
		else {
			for (int i = 1; i< grr.length; i++){
				GhostParserResult result = grr[i];
				if (result.hasSignal()) {
					System.err.println("Signal " + result);
					registerAlarm(result);
				}
			}
		}
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/


		arcsHighestToLowest.removeAllElements();
		for (int i = 0; i< numTerminals(); i++){  //find all highest arcs between terminal nodes
			Vector alarms = (Vector)alarmQuartets.getValue(terminalNodes[i]); 
			if (alarms != null) {
				for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
					GPQuartetRecord qRecord = (GPQuartetRecord)alarms.elementAt(k);
					if (qRecord.receivingNode == terminalNodes[i]){
						insertElementInDescendingOrder(arcsHighestToLowest, qRecord);
					}
				}
			}
		}

		double[]xPos = treeDisplay.getTreeDrawing().x;
		double[]yPos = treeDisplay.getTreeDrawing().y;

		longestArc = 0;
		highestOrdinal = 0;
		for (int i=0; i<arcsHighestToLowest.size(); i++) {
			GPQuartetRecord qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(i);
			if (qR != null && qR.alarmLevel>0){
				highestOrdinal++;
				if (qR.result.conclusion != GhostParserResult.unsampledIntrConclusion){
					if (treeDisplay.isUp() || treeDisplay.isDown())
						longestArc = MesquiteDouble.maximum(longestArc, Math.abs(xPos[qR.receivingNode]- xPos[qR.donatingNode]));
					else
						longestArc = MesquiteDouble.maximum(longestArc, Math.abs(yPos[qR.receivingNode]- yPos[qR.donatingNode]));
				}
			}
		}
		calculationPending = false;
		calculationsStale = false;

		//========== PREPARING GENERAL LEGEND MESSAGE REPORTING CALCULATIONS ==========
		String cSLM = "";

		/*if (module.alarmToCalculate == module.P_ALARM)
			cSLM += " (The signal in " + totalQuartetsPassingGlobalBonferroni + " of these quartets is strong enough to be still significant under a Bonferroni correction for the total number of quartet comparisons, given the alpha chosen in Calculations Options.)";
		if (arcsHighestToLowest.size()>0){
			TripletRecord qR = (TripletRecord)arcsHighestToLowest.elementAt(0);
			cSLM += "\nHighest signal overall: " + qR.summary();
		}
		if (module.alarmToCalculate == module.P_ALARM) {
			cSLM +="\nBonferroni correction: ";
			if (!module.showOnlyBonferroni)
				cSLM += "OFF (all individually significant signals shown)";
			else 
				cSLM += "ON (only signals passing corrected alpha shown)";
		}
		cSLM += "\n---\n";
		if (!anyDesignatedNodes(outgroupNR))
			cSLM += "\nSelect taxa in order to indicate the quartets' potential outgroup taxon"; 
		cSLM += "\nBlue terminal branches show relative strength of signal for introgression to or from taxon."
				+ "\nOrange internal branches show relative strength of signal for introgression in a quartet"
				+" involving a descendant taxon of the branch, and some taxon outside the clade.";
		if (anyDesignatedNodes(outgroupNR))
			cSLM += "\nViolet spots show taxa designated as outgroups.";
		if (anyDesignatedNodes(excludeNR))
			cSLM += "\nX's show taxa excluded from the calculations.";
		if (anyDesignatedNodes(excludeNR))
			cSLM += "\nSmall grey spots show taxa hidden from the display, though they are included in the calculations.";
		calculationsSummaryLegendMessage = cSLM;
		 */
		refresh();
		//summarizeQuartets((Vector)alarmQuartets.getValue(12), "In CSLM"); 
		//============================================================

		if (System.currentTimeMillis() - startTime > 60000)
			MesquiteMessage.beep();

	}

	void summarizeQuartets(Vector alarms, String title){
		System.err.println(title);
		for (int i = 0; i<alarms.size(); i++)
			System.err.println(" alarm " + i + " " + alarms.elementAt(i));
	}

	double alarmInVector(Vector v, int i){
		if (v == null || i>= v.size())
			return 0;
		GPQuartetRecord qR = (GPQuartetRecord)v.elementAt(i);
		return qR.alarmLevel;
	}
	/* ##################################################################################################################. */
	/* ##################################################################################################################. */
	/* ................................................................................................................. */
	public void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
		if (turnedOff)
			return;
		terminalNodes = myTree.getTerminalNodes(myTree.getRoot());
		calculationsStale = true;
		refresh();
	}

	/* ##################################################################################################################. */
	void OOOOOO___DRAWING___OOOOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}
	Vector maxAlarmQsHighlighted = new Vector();
	static int BOTH_DIRECTIONS = 0;
	static int INCOMING = 1;
	static int OUTGOING = 2;
	//	int whichLoopsShown = 0;

	boolean cladeFocussedDisplay = false;
	int cladeFocusNode = -1;
	boolean tipFocussedDisplay = false;
	int tipFocusNode = -1;

	double colorContrast(double strength){
		if (module.colorContrast == 0)
			return 1.0;
		if (module.colorContrast == 1)
			return Math.sqrt(strength);
		if (module.colorContrast == 2)
			return strength;
		if (module.colorContrast == 3)
			return strength*strength;
		return strength*strength*strength;
	}
	double widthContrast(double strength){
		if (module.widthContrast == 0)
			return 1.0;
		double s = strength;
		for (int i=0; i<module.widthContrast; i++) 
			s *= strength;
		return s;
	}
	int basicArcOffset = 6;
	/*.................................................................................................................*/
	public   void assessMinMaxAlarm(Tree tree, int node, MesquiteNumber min, MesquiteNumber max, boolean global) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			assessMinMaxAlarm(tree, d, min, max, global);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		updateLowestAlarm(node, min, global);
		updateHighestAlarm(node, max, global);
	}


	MesquiteBigDecimal tempMBD = new MesquiteBigDecimal(0, 0); 


	boolean showableQuartetArc(GPQuartetRecord qRecord, boolean global, boolean countCladeContext){
		return showableQuartetArc(qRecord,global, countCladeContext, false);
	}
	boolean showableQuartetArc(GPQuartetRecord qRecord, boolean global, boolean countCladeContext, boolean pureDisplayContext){
		//pureDisplayContext disables global and countClade context
		if (pureDisplayContext){
			if (isDesignatedNode(qRecord.receivingNode, hiddenNR) || isDesignatedNode(qRecord.donatingNode, hiddenNR))
				return false;
			global= false;
			countCladeContext = false;
		}
		//If global count, then all 
		if (global)
			return true;

		if (tipFocussedDisplay && !countCladeContext){  //if countCladeContext, we don't focus only on quartets involved the focal tip regardless
			if (qRecord.receivingNode != tipFocusNode && qRecord.donatingNode != tipFocusNode)
				return false;
		}
		if (cladeFocussedDisplay) {
			boolean introgressedInClade = myTree.isAncestor(cladeFocusNode, qRecord.receivingNode);
			boolean donatingInClade = myTree.isAncestor(cladeFocusNode, qRecord.donatingNode);
			if (!introgressedInClade && !donatingInClade)
				return false;
			if (module.restrictArcsWithinFocalClade){
				if (!introgressedInClade || !donatingInClade)
					return false;
			}
		}
		//Debugg.println("@YES showable arc " + global + " " + (tipFocussedDisplay && !countCladeContext) + " " + cladeFocussedDisplay + " " + qRecord);
		return true;
	}

	void updateLowestAlarm(int node, MesquiteNumber value, boolean global){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)alarmQuartets.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			GPQuartetRecord qRecord = (GPQuartetRecord)alarms.elementAt(k);
			if (showableQuartetArc(qRecord, global, false))
				value.setMeIfIAmMoreThan(qRecord.alarmLevel);  //find highestAlarm at node
		}
	}
	void updateHighestAlarm(int node, MesquiteNumber value, boolean global){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)alarmQuartets.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			GPQuartetRecord qRecord = (GPQuartetRecord)alarms.elementAt(k);
			if (showableQuartetArc(qRecord, global, false))
				value.setMeIfIAmLessThan(qRecord.alarmLevel);  //find highestAlarm at node
		}
	}
	MesquiteNumber tempMN = new MesquiteNumber(); 
	double getHighestAlarmAtNode(int node, boolean global){
		//find highest alarm among quartets at this node
		tempMN.setValue(0);
		updateHighestAlarm(node, tempMN, global);
		return tempMN.getDoubleValue();
	}


	public boolean requestTraceMode(){
		return true;
	}

	/* ................................................................................................................. */
	public void refresh() {
		if (turnedOff)
			return;
		resetLegend(null);
		treeDisplay.redoCalculations(88129);
		treeDisplay.repaint();
	}
	/*.................................................................................................................*/
	public   void drawOnTreeAlarm(Tree tree, int node, Graphics g, MesquiteNumber minAlarm, MesquiteNumber maxAlarm) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTreeAlarm(tree, d, g, minAlarm, maxAlarm);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		//for strength of color, use alarm as proportion of highest alarm among similar nodes
		ColorDistribution c = null;
		double alarm = getHighestAlarmAtNode(node, false);
		if (alarm == 0 || !MesquiteDouble.isCombinable(alarm))
			c = colorWhite;
		else {
			if (tree.nodeIsTerminal(node)) {
				double strength = 0;
				if (maxAlarm.getDoubleValue()==minAlarm.getDoubleValue())
					strength = 1.0;
				else
					strength = (alarm-minAlarm.getDoubleValue())/(maxAlarm.getDoubleValue()-minAlarm.getDoubleValue());
				double paleness = 1.0 - colorContrast(strength);
				if (paleness<0.4)
					paleness = 0.4;
				paleness = (double)ColorDistribution.brighten(paleness, 0.5);
				c = new ColorDistribution(new Color((float)paleness, (float)paleness, 1.0F));  //blue for terminal
			}
			else {
				double strength = 0;
				if (maxAlarm.getDoubleValue()==minAlarm.getDoubleValue())
					strength = 1.0;
				else
					strength =   (alarm-minAlarm.getDoubleValue())/(maxAlarm.getDoubleValue()-minAlarm.getDoubleValue());
				Color or = ColorDistribution.brighter(Color.orange, strength);
				c = new ColorDistribution(or);  
			}
			resultsShown = true;
		}
		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, c, g);			
	}
	/*.................................................................................................................*/
	public   void fillBranchesWhenHighlightedTip(Tree tree, int node, int layerHighlightNode, boolean withinHighlight, MesquiteNumber minAlarmWithin, MesquiteNumber maxAlarmWithin, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			fillBranchesWhenHighlightedTip(tree, d, layerHighlightNode, withinHighlight || node == layerHighlightNode,minAlarmWithin, maxAlarmWithin, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		//DRAWING TERMINAL NODE
		if (tree.nodeIsTerminal(node)){
			if (maxAlarmWithin.isUnassigned() ||  maxAlarmWithin.getDoubleValue()== 0){
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
			}
			else {
				Vector alarms = (Vector)alarmQuartets.getValue(layerHighlightNode); //look only at alarming quartets of highlighted node
				if (alarms == null) {
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
					return;
				}
				MesquiteNumber maxAtNode = new MesquiteNumber();
				for (int k = 0; k<alarms.size(); k++){
					GPQuartetRecord qRecord = (GPQuartetRecord)alarms.elementAt(k);
					//determine if this quartet includes this terminal node as a participant
					if (qRecord.receivingNode == node && withinHighlight) 
						maxAtNode.setMeIfIAmLessThan(qRecord.alarmLevel);
					else if (nodeOfTaxon(qRecord.focalTaxa[1])== node && !withinHighlight) 
						maxAtNode.setMeIfIAmLessThan(qRecord.alarmLevel);
				}

				ColorDistribution c; 
				//for strength of color, use alarm as proportion of highest alarm among similar nodes
				double alarm = maxAtNode.getDoubleValue();
				if (!MesquiteDouble.isCombinable(alarm))
					c = colorWhite;
				else {
					double strength = 0;
					if (maxAlarmWithin.getDoubleValue()==minAlarmWithin.getDoubleValue())
						strength = 1.0;
					else
						strength = (alarm-minAlarmWithin.getDoubleValue())/(maxAlarmWithin.getDoubleValue()-minAlarmWithin.getDoubleValue());
					double paleness = 1.0 - colorContrast(strength);
					if (paleness<0.4)
						paleness = 0.4;
					paleness = (double)ColorDistribution.brighten(paleness, 0.5);
					c = new ColorDistribution(new Color((float)paleness, (float)paleness, 1.0F));  //blue for terminal
				}
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, c, g);	
			}
		}
		else
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			

	}	

	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		if (!MesquiteTree.OK(tree)) 
			return;
		resultsShown = false;
		ordinalMessage = "";
		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();
		boolean colourBranches = !calculationPending && !calculationsStale && alarmQuartets != null;
		colourBranches  = colourBranches && (!cladeFocussedDisplay || (!isDesignatedNode(cladeFocusNode, outgroupNR) && !allDesignated((MesquiteTree)tree, cladeFocusNode, outgroupNR)));
		colourBranches  = colourBranches && (!tipFocussedDisplay || (!isDesignatedNode(tipFocusNode, outgroupNR)));
		if (colourBranches){
			MesquiteNumber minAlarmGlobal = new MesquiteNumber();  //Over the whole 
			MesquiteNumber maxAlarmGlobal = new MesquiteNumber();
			assessMinMaxAlarm(tree, tree.getRoot(), minAlarmGlobal, maxAlarmGlobal, !module.rescaleWidthsWithinClade);
			MesquiteNumber minAlarmContextClade = null;
			MesquiteNumber maxAlarmContextClade = null;
			int contextCladeForDrawing = drawnRoot;
			if (cladeFocussedDisplay) {
				//if the cladeFocusNode is not contained inside the drawn clade, the drawnRoot must stay the same
				if (tree.isAncestor(drawnRoot, cladeFocusNode))
					contextCladeForDrawing = cladeFocusNode;
				minAlarmContextClade = new MesquiteNumber();
				maxAlarmContextClade = new MesquiteNumber();
				assessMinMaxAlarm(tree, cladeFocusNode, minAlarmContextClade, maxAlarmContextClade, false);
			}
			else {
				minAlarmContextClade = minAlarmGlobal;
				maxAlarmContextClade = maxAlarmGlobal;
			}
			drawOnTreeAlarm(tree, contextCladeForDrawing, g, minAlarmGlobal, maxAlarmGlobal);

			if (ordinalShown>=0){
				GPQuartetRecord qR = getOrdinalQuartet(arcsHighestToLowest, ordinalShown);
				if (qR != null) {
					double alarm = qR.alarmLevel;
					double aD = alarm/maxAlarmGlobal.getDoubleValue();
					if (module.scaleToSpecified)
						aD= alarm/module.specifiedScale;
					Color cc = g.getColor();
					ArcUtils.spotAtNode(treeDisplay, qR.sittingNode, Color.gray, g, 0.7);
					ArcUtils.spotAtNode(treeDisplay, qR.outgroupNode, colorViolet, g, 0.7);
					if (qR.result.conclusion == GhostParserResult.unsampledIntrConclusion) {
						ArcUtils.spotAtNode(treeDisplay, qR.receivingNode, Color.red, g, widthContrast(aD));
						ArcUtils.triangleAtNode(treeDisplay, qR.receivingNode, Color.red, 1.4*widthContrast(aD), g, true);
					}
					else {
						System.err.println("@ " + qR.result);
						if (qR.result.conclusion == GhostParserResult.inflowConclusion) {
							ArcUtils.triangleAtNode(treeDisplay, qR.receivingNode, ColorDistribution.aquamarine, 1.8*widthContrast(aD), g, true);
							ArcUtils.triangleAtNode(treeDisplay, qR.donatingNode, ColorDistribution.aquamarine, 1.8*widthContrast(aD), g, false);
						}
						if (aD>1) {
							g.setColor(Color.blue);
							aD = 1.0;
						}
						else
							g.setColor(ColorDistribution.aquamarine);
						ArcUtils.drawArcNodeToNode( g, treeDisplay,qR.donatingNode, qR.receivingNode, edgeWidth*2*widthContrast(aD), 0.3F);
					}
					ordinalMessage = "Quartet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(qR.alarmLevel, 4) +", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown+1, true) + " highest. Discordance imbalance: "
							+ ""; //qR.factors[0] +" vs " + qR.factors[1] + ".";
					ordinalMessage += "\nSignal of introgression is between " + qR.introgressedName()  + " and " + qR.donatingName() + "\n";
					ordinalMessage += "\nGhostParser conclusion and details " + qR + "\n";
					g.setColor(cc);
					resetLegend(null);
				}
			}
			else {
				Color cc = g.getColor();
				for (int i = 0; i< numTerminals(); i++){  //show all highest arcs
					if (tree.isAncestor(contextCladeForDrawing, terminalNodes[i])) {
						Vector alarms = (Vector)alarmQuartets.getValue(terminalNodes[i]); //look only at alarming quartets of terminal node i
						if (alarms != null) {
							g.setColor(ColorDistribution.aquamarine);
							highestToOtherNode.zeroArray();
							highestToOtherPolarity.zeroArray(); // 0 no polarity; -1 incoming; 1 outgoing; 2 both
							for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
								GPQuartetRecord qRecord = (GPQuartetRecord)alarms.elementAt(k);
								if (showableQuartetArc(qRecord, false, false, true)){
									boolean inflow = (qRecord.result.conclusion == GhostParserResult.inflowConclusion);
									if (qRecord.result.conclusion == GhostParserResult.unsampledIntrConclusion) {
										double aDWidth;
										if (module.rescaleWidthsWithinClade)
											aDWidth = qRecord.alarmLevel/maxAlarmContextClade.getDoubleValue();
										else
											aDWidth = qRecord.alarmLevel/maxAlarmGlobal.getDoubleValue();
										ArcUtils.spotAtNode(treeDisplay, qRecord.receivingNode, Color.red, g, widthContrast(aDWidth));
										ArcUtils.triangleAtNode(treeDisplay, qRecord.receivingNode, Color.red, 1.4*widthContrast(aDWidth), g, true);
									}
									else if (qRecord.receivingNode == terminalNodes[i]){
										double currentHigh = highestToOtherNode.getValue(qRecord.donatingNode);
										if (currentHigh < qRecord.alarmLevel){

											highestToOtherNode.setValue(qRecord.donatingNode, qRecord.alarmLevel);
											if (inflow) highestToOtherPolarity.setValue(qRecord.donatingNode, -1);  //wrt donating node, it's treated as incoming

										} 
										else if (currentHigh == qRecord.alarmLevel){
											int currentPolarity = highestToOtherPolarity.getValue(qRecord.donatingNode);
											if (currentPolarity == 1 && inflow)
												highestToOtherPolarity.setValue(qRecord.donatingNode, 2);  //wrt donating node, it's treated as incoming
										}
									}
									else if (qRecord.donatingNode == terminalNodes[i]){
										double currentHigh = highestToOtherNode.getValue(qRecord.receivingNode);
										if (currentHigh < qRecord.alarmLevel){
											highestToOtherNode.setValue(qRecord.receivingNode, qRecord.alarmLevel);
											if (inflow) highestToOtherPolarity.setValue(qRecord.receivingNode, 1);  //wrt introgressed node, it's treated as outgoing
										}
										else if (currentHigh == qRecord.alarmLevel){
											int currentPolarity = highestToOtherPolarity.getValue(qRecord.receivingNode);
											if (currentPolarity == 1 && inflow)
												highestToOtherPolarity.setValue(qRecord.receivingNode, 2);  //wrt donating node, it's treated as incoming
										}
									}
								}
							}
							//System.err.println("@ num from node " +  terminalNodes[i] + ": " + highestToOtherNode);
							for (int k = 0; k < highestToOtherNode.getSize(); k++){
								double alarm = highestToOtherNode.getValue(k);
								int polarity = highestToOtherPolarity.getValue(k);
								if (alarm > 0.0) {
									double aDWidth = 0;
									if (module.scaleToSpecified){
										aDWidth= alarm/module.specifiedScale;
										if (aDWidth >1)
											aDWidth = 1;
									}
									else
										if (module.rescaleWidthsWithinClade)
											aDWidth = alarm/maxAlarmContextClade.getDoubleValue();
										else
											aDWidth = alarm/maxAlarmGlobal.getDoubleValue();
									double aDColor = alarm/maxAlarmContextClade.getDoubleValue();
									Color colorTriangle = ColorDistribution.strongGreen;
									if (module.scaleToSpecified){
										aDColor= alarm/module.specifiedScale;
										if (aDColor>1)
											aDColor = 1;
										g.setColor(Color.blue);
									}
									ArcUtils.drawArcNodeToNode( g, treeDisplay, terminalNodes[i], k, edgeWidth*2*widthContrast(aDWidth), (float)(colorContrast(aDColor)*0.3));
									if (polarity == -1 || polarity == 2) 
										ArcUtils.triangleAtNode(treeDisplay,  terminalNodes[i], colorTriangle, 1.6*widthContrast(aDWidth), g, true);
									if (polarity ==1 || polarity == 2) 
										ArcUtils.triangleAtNode(treeDisplay,terminalNodes[i], colorTriangle, 1.6*widthContrast(aDWidth), g, false);
									

									if (module.scaleToSpecified)
										g.setColor(ColorDistribution.aquamarine);
								}
							}
						}
					}
				}
				g.setColor(cc);
			}
		}
	}
	/*.................................................................................................................*/
	public   void drawUnderTree(Tree tree, int node, Graphics g) {
		if (tree.withinCollapsedClade(node))
			return;
		if (cladeFocussedDisplay){
			if (node == cladeFocusNode)
				ArcUtils.spotAtNode(treeDisplay, cladeFocusNode, Color.orange, g, 0.7);
		}
		if (tipFocussedDisplay){
			if (node == tipFocusNode)
				ArcUtils.spotAtNode(treeDisplay, tipFocusNode, Color.cyan, g, 0.7);
		}
		if (tree.nodeIsTerminal(node)){
			if (isDesignatedNode(node, outgroupNR) && ordinalShown<0) {
				ArcUtils.spotAtNode(treeDisplay, node, colorViolet, g, 0.9, 0.67);
			}
			if (isDesignatedNode(node, excludeNR) && ordinalShown<0) 
				ArcUtils.XAtNode(treeDisplay, node, Color.black, g);
			if (isDesignatedNode(node, hiddenNR) && ordinalShown<0) {
				ArcUtils.spotAtNode(treeDisplay, node, Color.black, g, 0.6, 0.5);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			drawUnderTree(tree, d, g);

	}
	/*.................................................................................................................*/
	public   void printUnderTree(Tree tree, int node, Graphics g) {
		drawUnderTree(tree, node, g);
	}
	/* ##################################################################################################################. */
	void OOOOOOOO___END__DRAWTREE___OOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}
	/* ##################################################################################################################. */
	void OOOOOOOO___LEGEND_AND_CURSOR___OOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}



	/* ................................................................................................................. */
	String calculationsSummaryLegendMessage;
	String ordinalMessage;
	String previousLegendText = "";
	/*We know ordinal is on because ordinal < 0
	// we know calculations are pending or stale becuase of calculationPending or calculationsState
	// basicLegendMessage tells us what is the calculations.
	 * */
	void resetLegend(String specialMessage){
		String introString = "";
		String scrollString = "";
		introString = "GhostParser Search for Introgression Signal";
		if (calculationPending)
			introString += "\n---\nCalculations in progress.";
		else if (calculationsStale){
			introString += "\n---\nCalculations need to be done. ";
			boolean outgroupsDesig = anyDesignatedNodes(outgroupNR);
			boolean exDesig = anyDesignatedNodes(excludeNR);
			if (outgroupsDesig)
				scrollString += "The violet spots indicate taxa designated as outgroups. If desired, change this using the Outgroup tool.\n";
			if (exDesig)
				scrollString += "The X's indicate taxa excluded from the calculations. If desired, change this using the Exclude tool.\n";
			if (!outgroupsDesig && !exDesig)
				scrollString += "Designate taxa as outgroups if desired using the Outgroup tool or exclude taxa using the Exclude tool.\n";
			scrollString += " Then, choose Calculate from the menu.\n";
		}
		else {
			introString += "\nSignal measured by " + metricExplanation();
			if (!StringUtil.blank(specialMessage)) {
				scrollString += specialMessage;
			}
			if (ordinalShown>=0 && !StringUtil.blank(ordinalMessage))
				scrollString += ordinalMessage;
			if (!StringUtil.blank(calculationsSummaryLegendMessage)) {
				if (!StringUtil.blank(scrollString))
					scrollString += "\n---\n";

				scrollString += calculationsSummaryLegendMessage;
			}
		}
		if (previousLegendText.equals(scrollString))
			return;
		previousLegendText = scrollString;
		legend.setIntroText(introString);
		legend.setDetail(scrollString);
		legend.checkSize();
		legend.adjustLocation();
		legend.repaint();
		treeDisplay.repaint();
	}

	boolean respondToOutgroup(Tree tree, int node){
		if (isDesignatedNode(node, outgroupNR)){
			resetLegend("\n- - -\nNo signal can be inferred at this branch because it is designated as an outgroup.");
			return true;
		}
		else if (allDesignated((MesquiteTree)tree, node, outgroupNR)){
			resetLegend("\n- - -\nThere are no quartets in this region because all are designated as outgroups.");
			return true;
		}
		return false;
	}
	void detailsToLegend(){
		String legendMessage = "";

		if (cladeFocusNode>=0) {
			int countTotalInContext = 0;
			double maxAlarmContext = 0;
			for (int i = 0; i< arcsHighestToLowest.size(); i++){ //this has only one copy of each quartet record
				GPQuartetRecord qR = (GPQuartetRecord)arcsHighestToLowest.elementAt(i);
				if (showableQuartetArc(qR, false, true)){
					countTotalInContext++;
					if (qR.alarmLevel > maxAlarmContext) 
						maxAlarmContext = qR.alarmLevel;
				}
			}
			if (module.restrictArcsWithinFocalClade){
				legendMessage += "Only signals shown are those whose suggested introgression partners are both within the focal clade. (See Display Options, \"Show signal only when contained within focal clade.)\"\n";
				legendMessage += "\n" + countTotalInContext + " quartets show a signal of introgression involving two taxa within the focal clade\n";
			}
			else
				legendMessage += "\n" + countTotalInContext + " quartets show a signal of introgression involving a taxon within the focal clade\n";
		}

		if (tipFocusNode>=0) {
			Object obj = alarmQuartets.getValue(tipFocusNode);
			int countVisible = 0;
			if (obj != null){
				Vector alarmQsAtHighlightNode = (Vector)obj;
				if (alarmQsAtHighlightNode.size()>0){
					double maxAlarm = 0;

					for (int i = 0; i< alarmQsAtHighlightNode.size(); i++){
						GPQuartetRecord qR = (GPQuartetRecord)alarmQsAtHighlightNode.elementAt(i);
						if ((qR.receivingNode == tipFocusNode || qR.donatingNode == tipFocusNode) && showableQuartetArc(qR, false, false)){ 
							countVisible++;
							if (qR.alarmLevel > maxAlarm) 
								maxAlarm = qR.alarmLevel;
						}
					}		
				}
			}
			if (cladeFocusNode>=0)
				legendMessage += "\nIn " + (countVisible) + " quartets within the focal clade involving this focal taxon (cyan spot), there is signal of introgression with another.";
			else
				legendMessage += "\nIn " + (countVisible) + " quartets out of " + (numQuartetsAsCinsideOutgroup[tipFocusNode] + numQuartetsAsA_or_B[tipFocusNode]) +" involving this focal taxon (cyan spot), there is signal of introgression with another.";
		}

		resetLegend(legendMessage);
		//treeDisplay.repaint();
	}
	public boolean cursorTouchField(Tree tree, Graphics g, int x, int y, int modifiers, int clickID, MesquiteTool tool){
		if (calculationPending || calculationsStale)
			return false;
		if (tool == focusCladeTool){
			if (cladeFocussedDisplay)
				ordinalShown = -1;
			cladeFocusNode = -1;
			boolean wasCladeFocussed = cladeFocussedDisplay;
			cladeFocussedDisplay = false;
			if (wasCladeFocussed)
				resetSelectSubmenu();
			resetLegend(null);
			treeDisplay.repaint();
			return true;
		}
		else if (tool == focusTipTool) {
			if (tipFocussedDisplay)
				ordinalShown = -1;
			tipFocusNode = -1;
			boolean wasTipFocussed = tipFocussedDisplay;
			tipFocussedDisplay = false;
			if (wasTipFocussed)
				resetSelectSubmenu();
			resetLegend(null);
			treeDisplay.repaint();
			return true;
		}
		return false;
	}
	public boolean cursorTouchBranch(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){ //$%$%$%
		if (calculationPending || calculationsStale)
			return false;
		if (tool == outgroupTool || tool == excludeTool){
			return true;
		}
		if ((tool == focusCladeTool || tool == focusTipTool) && respondToOutgroup(tree, N))
			return true;
		if (tool == focusCladeTool){
			if (tree.nodeIsTerminal(N))
				return false;
			if (cladeFocussedDisplay && N == cladeFocusNode){
				cladeFocussedDisplay = false;
				ordinalShown = -1;
				cladeFocusNode = -1;
				resetSelectSubmenu();
				treeDisplay.repaint();
			}
			else {
				if (cladeFocussedDisplay && cladeFocusNode != N)
					ordinalShown = -1;

				cladeFocussedDisplay = true;
				cladeFocusNode = N;
				detailsToLegend();
				treeDisplay.repaint();
			}
			return true;
		}
		else if (tool == focusTipTool) {
			if (!tree.nodeIsTerminal(N))
				return false;
			if (tipFocussedDisplay && N == tipFocusNode){
				tipFocussedDisplay = false;
				ordinalShown = -1;
				tipFocusNode = -1;
				resetSelectSubmenu();
				treeDisplay.repaint();
			}
			else {
				if (tipFocussedDisplay && tipFocusNode != N)
					ordinalShown = -1;

				tipFocussedDisplay = true;
				tipFocusNode = N;
				detailsToLegend();
				treeDisplay.repaint();
			}
			return true;
		}
		return false;
	}
	public void cursorTouchTaxon(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){ //$%$%$%
		if (tool != focusCladeTool)
			return ;
		if (calculationPending)
			return;
		if (modifiers != 0)
			cursorTouchBranch(tree, nodeOfTaxon(N), g, modifiers, tool);
	}

	/*
	public void cursorEnterBranch(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){
		if (tool != focusTool)
			return;
		if (calculationPending)
			return;
		if (!holdHighlight) {
			legendHighlightNode = N;
			detailsToLegend(tree, N, modifiers);
		}
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){
		if (tool != focusTool && tool != outgroupTool)
			return;
		if (calculationPending)
			return;
		if (!holdHighlight){
			legendHighlightNode = -1;
			resetLegend(null);
		}
	}
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		if (tool != focusTool && tool != outgroupTool)
			return;
		if (calculationPending)
			return;
		if (!holdHighlight){
			legendHighlightNode = -1;
			resetLegend(null);
		}
	}
	 */
	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		borders.minimalHeightFromTips = (int)(longestArc/2);
		return borders;
	}

	/* ................................................................................................................. */
	CharacterState cs = null;

	/** return a text version of information at node */
	public String textAtNode(Tree tree, int node) {
		return "";
	}

	/** return any additional explanatory text, e.g. if there is extensive information too verbose for a legend but which should be output to text view */
	public String additionalText(Tree tree, int node) {
		return "";
	}

	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
	}
	/*	private void outgroupClade(MesquiteTree tree, int node, int touched, boolean withinClade, boolean downward) {  //returns bits of focal taxa in clade
		if (tree.nodeIsTerminal(node)) {
			if (withinClade && !downward){
			}
		}
		else {
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
				outgroupClade(tree,  d, touched, withinClade || d == touched, downward);
			}

		}
	}
	 */
	MesquiteInteger pos = new MesquiteInteger();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Focus for GhostParser search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocus")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;

		}
		else if (checker.compare(this.getClass(), "Available outgroups for GhostParser search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				if (taxonFound == outgroupTaxon)
					return null;
				deDesignateAll(outgroupNR);
				designateNode(nodeOfTaxon(taxonFound), true, outgroupNR);
				outgroupTaxon = taxonFound;
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Available outgroups for GhostParser search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				int taxonFound= taxonOfNode(branchFound);
				if (taxonFound == outgroupTaxon)
					return null;
				deDesignateAll(outgroupNR);
				designateNode(nodeOfTaxon(taxonFound), true, outgroupNR);
				outgroupTaxon = taxonFound;
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}

		}



		/*
			boolean selectBelow = (StringUtil.indexOfIgnoreCase(arguments, "option")>=0);
				boolean accumulate = arguments.indexOf("command")>=0;
				if (selectBelow){
					if (allDesignatedBelow(myTree, myTree.getRoot(), branchFound, outgroupNR))
						designateUnClade(myTree, myTree.getRoot(), branchFound, false, outgroupNR);
					else {
						if (!accumulate)
							deDesignateAll(outgroupNR);
						designateUnClade(myTree, myTree.getRoot(), branchFound, true, outgroupNR);
					}
				}
				else {
					if (allDesignated(myTree, branchFound, outgroupNR))
						designateClade(myTree, branchFound, false, outgroupNR);
					else {
						if (!accumulate)
							deDesignateAll(outgroupNR);
						designateClade(myTree, branchFound, true, outgroupNR);
					}
				}
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		 */
		else if (checker.compare(this.getClass(), "Excluded from for GhostParser search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Excluded from GhostParser search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, excludeNR), excludeNR); //toggle outgroup
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
			else {
				MesquitePopup popup = new MesquitePopup(treeDisplay);
				popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to excluded", new MesquiteCommand("addCladeToExcluded", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be excluded", new MesquiteCommand("setCladeAsExcluded", this), Integer.toString(branchFound));
				popup.addItem("Remove from excluded", new MesquiteCommand("removeCladeAsExcluded", this),  Integer.toString(branchFound));
				popup.addItem("-",  MesquiteCommand.nullCommand, null);
				popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to excluded", new MesquiteCommand("addUnCladeToExcluded", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be excluded", new MesquiteCommand("setUnCladeAsExcluded", this), Integer.toString(branchFound));
				popup.addItem("Remove from excluded", new MesquiteCommand("removeUnCladeAsExcluded", this),  Integer.toString(branchFound));
				popup.showPopup(x, y);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa in clade among those excluded", "[node number]", commandName, "addCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those excluded", "[node number]", commandName, "setCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateClade(myTree, branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those excluded", "[node number]", commandName, "removeCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those excluded", "[node number]", commandName, "addUnCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those excluded. ", "[node number]", commandName, "setUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those excluded", "[node number]", commandName, "removeUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from for ABBA-BABBA search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from ABBA-BABBA display", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, hiddenNR), hiddenNR); //toggle outgroup
				resetLegend(null);
				treeDisplay.repaint();
			}
			else {
				MesquitePopup popup = new MesquitePopup(treeDisplay);
				popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to hidden", new MesquiteCommand("addCladeToHidden", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be hidden", new MesquiteCommand("setCladeAsHidden", this), Integer.toString(branchFound));
				popup.addItem("Remove from hidden", new MesquiteCommand("removeCladeAsHidden", this),  Integer.toString(branchFound));
				popup.addItem("-",  MesquiteCommand.nullCommand, null);
				popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to hidden", new MesquiteCommand("addUnCladeToHidden", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be hidden", new MesquiteCommand("setUnCladeAsHidden", this), Integer.toString(branchFound));
				popup.addItem("Remove from hidden", new MesquiteCommand("removeUnCladeAsHidden", this),  Integer.toString(branchFound));
				popup.showPopup(x, y);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa in clade among those hidden", "[node number]", commandName, "addCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those hidden", "[node number]", commandName, "setCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateClade(myTree, branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those hidden", "[node number]", commandName, "removeCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those hidden", "[node number]", commandName, "addUnCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those hidden. ", "[node number]", commandName, "setUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those hidden", "[node number]", commandName, "removeUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}		return null;
	}
	boolean isDesignatedNode(int node, NameReference nr){
		if (node<=0)
			return false;
		if (myTree.getAssociatedBits(nr) == null)
			return false;
		return myTree.getAssociatedBit(nr, node);
	}

	boolean designateInternals(MesquiteTree tree, int node, NameReference nr){
		if (tree.nodeIsTerminal(node))
			return (isDesignatedNode(node, nr));
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			if (!designateInternals(tree, d, nr)) {
				designateNode(node, false, nr);
				return false;
			}
		}
		designateNode(node, true, nr);
		return true;
	}
	boolean anyDesignatedRec(MesquiteTree tree, int node, NameReference nr){
		if (tree.nodeIsTerminal(node)){
			if (isDesignatedNode(node, nr))
				return true;
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			if (anyDesignatedRec(tree, d, nr))
				return true;
		}
		return false;
	}
	boolean anyDesignatedNodes(NameReference nr){
		if (myTree == null)
			return false;
		if (myTree.getAssociatedBits(nr) == null)
			return false;
		return anyDesignatedRec(myTree, myTree.getRoot(), nr);
	}
	void flipDesignationNode(int node, NameReference nr){

		boolean emphasized = isDesignatedNode(node, nr);
		designateNode(node, !emphasized, nr);
	}
	void designateNode(int node, boolean designate, NameReference nr){
		myTree.setAssociatedBit(nr, node, designate);
	}
	void deDesignateAll(NameReference nr){
		Bits b = myTree.getAssociatedBits(nr);
		if (b != null)
			b.clearAllBits();
	}
	/*-----------------------------------------*/
	/** Designates or dedesignates all nodes in the clade */
	private void designateClade(MesquiteTree tree, int node, boolean select, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			designateNode(node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			designateClade(tree, d, select, nr);
		}
	}
	/*-----------------------------------------*/
	/** Selects or deselects all nodes outside the clade */
	private void designateUnClade(MesquiteTree tree, int node, int targetNode, boolean select, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			designateNode(node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (d != targetNode)
				designateUnClade(tree, d, targetNode, select, nr);
		}
	}
	/*-----------------------------------------*/
	/** Returns whether all nodes in clade selected */
	private boolean allDesignated(MesquiteTree tree, int node, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			return (isDesignatedNode(node, nr));
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (!allDesignated(tree, d, nr))
				return false;
		}
		return true;
	}
	/*-----------------------------------------*/
	/** Returns whether all nodes in clade selected */
	private boolean allDesignatedBelow(MesquiteTree tree, int node, int targetNode, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			return (isDesignatedNode(node, nr));
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (d != targetNode){
				if (!allDesignatedBelow(tree, d, targetNode, nr))
					return false;
			}
		}
		return true;
	}
	/*-----------------------------------------*/
	public void turnOff() {
		turnedOff = true;
		if (parallelizer != null)
			parallelizer.shutDown();
		removePanelPlease(legend);
		if (ownerModule != null && ownerModule.containerOfModule() instanceof MesquiteWindow) {
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusCladeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusTipTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(excludeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(hideTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(outgroupTool);
		}
		super.turnOff();
	}

}

class ABLegend extends TreeDisplayLegend {

	StringInABox text;
	MQTextArea scrollText;
	int scrollHeight = 200; //make it enlargeable!
	public ABLegend(TreeDisplay treeDisplay) {
		super(treeDisplay,254, 64);
		setVisible(false);

		setOffsetX(50);
		setOffsetY(0);
		setLayout(null);
		setSize(legendWidth, legendHeight);
		int fontsize = MesquiteInteger.maximum(MesquiteFrame.resourcesFontSize, 12);
		text = new StringInABox("", new Font("SansSerif", Font.PLAIN, fontsize), getWidth());
		scrollText = new MQTextArea("", 3, 3, TextArea.SCROLLBARS_VERTICAL_ONLY);
		scrollText.setFont(new Font("SansSerif", Font.PLAIN, fontsize));
		scrollText.setLocation(4, 4);
		scrollText.setSize(legendWidth-8, scrollHeight);
		add(scrollText);
	}

	public void checkSize(){
		int boxRequest = text.getHeight();
		if (boxRequest<16)
			boxRequest = 16;
		scrollText.setLocation(4, boxRequest+16);
		scrollText.setSize(getWidth()-8, scrollHeight);

		setSize(getWidth(), boxRequest +scrollHeight+16+8);
	}
	public void paint(Graphics g){
		if (text != null){
			//g.setColor(Color.gray);
			g.drawRect(0, 0, legendWidth-1, legendHeight-1);
			text.setWidth(legendWidth-12);
			text.draw(g, 6,0);
		}
	}

	public void setIntroText(String s){
		text.setWidth(legendWidth-12);
		text.setString(s);
		checkSize();
	}
	public void setDetail(String s){
		scrollText.setText(s);
		scrollText.setCaretPosition(0);
		checkSize();
	}
	public void legendResized(int widthChange, int heightChange){
		scrollText.setSize(getWidth()-8, scrollHeight);
	}

}

