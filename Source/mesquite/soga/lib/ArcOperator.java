/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.lib;

import java.awt.Checkbox;
import java.awt.Choice;
import java.awt.Color;
import java.awt.Graphics;
import java.util.Vector;

import mesquite.categ.lib.CategoricalState;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Commandable;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTimer;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.NameReference;
import mesquite.lib.ObjectArray;
import mesquite.lib.Parser;
import mesquite.lib.ResultCodes;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterState;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.lib.*;

/*====================================*/
public abstract class ArcOperator extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, Commandable   {
	protected MesquiteTree myTree;
	//TreeTool focusTool;

	protected boolean verbose = false;
	protected boolean turnedOff = false;
	protected ArcLegend legend;
	protected ProgressIndicator progIndicator;
	//int numThreads = 4;
	public TreeTool focusCladeTool, focusTipTool, outgroupTool, excludeTool, hideTool;
	protected boolean firstShow = true;
	protected boolean resultsShown = false;
	protected NameReference outgroupNR;
	protected NameReference excludeNR;
	protected NameReference hiddenNR;
	public boolean calculationsStale = true;
	protected Vector arcsHighestToLowest = new Vector();
	protected double longestArc = 0; //in pixels, to estimate the extra room needed for the arc on in the tree window
	protected int ordinalShown = -1;
	protected int highestOrdinal = -1;

	public int widthContrast = 2;
	public int colorContrast = 0;
	public boolean rescaleWidthsWithinClade = false;
	public boolean restrictArcsWithinFocalClade = false;
	public boolean scaleToSpecified = false;
	public double specifiedScale = 100;
	boolean showUnpolarized = true;
	boolean showPolarized = true;
	boolean showGhost = true;

	public ArcOperator(MesquiteModule ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		//module = ownerModule;
		legend = new ArcLegend(treeDisplay);
		legend.setSize(450, 400);
		legend.setLocation(50, 50);
		resetLegend(null, false);
		addPanelPlease(legend);
		legend.setVisible(true);	
		outgroupNR = NameReference.getNameReference("IntrTestOutgr");
		excludeNR = NameReference.getNameReference("IntrTestExcl");
		hiddenNR = NameReference.getNameReference("IntrTestHid");
		focusCladeTool = new TreeTool(this, getNameForCommands() + " Focus on Clade", ownerModule.getPath(), "focalClade.gif", 1,1,"Focus on clade in " + getNameForCommands() + " introgression signal search", "This tool sets the focal clade of introgression signal search.");
		focusCladeTool.setTouchedCommand(new MesquiteCommand("toggleFocusClade",  this));
		focusCladeTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffClade",  this));
		focusTipTool = new TreeTool(this, getNameForCommands() + " Focus on Tip", ownerModule.getPath(), "focalTip.gif", 1,1,"Focus on tip in " + getNameForCommands() + " introgression signal search", "This tool sets the focal tip of introgression signal search.");
		focusTipTool.setTouchedCommand(new MesquiteCommand("toggleFocusTip",  this));
		focusTipTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocusTaxonTip",  this));
		focusTipTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffTip",  this));
		outgroupTool = new TreeTool(this, getNameForCommands() + " Designate outgroup", ownerModule.getPath(), "outgroup.gif", 1,1,"Designate outgroups for " + getNameForCommands() + " introgression signal search", "This tool designates taxa available as outgroups for introgression signal search. ");
		outgroupTool.setTouchedTaxonCommand(new MesquiteCommand("touchOutgroupTaxon",  this));
		outgroupTool.setTouchedCommand(new MesquiteCommand("touchOutgroupNode",  this));
		excludeTool = new TreeTool(this, getNameForCommands() + " Designate excluded", ownerModule.getPath(), "exclude.gif", 1,1,"Set excluded taxa for " + getNameForCommands() + " introgression signal search", "This tool designates taxa available as excluded for introgression signal search. ");
		excludeTool.setTouchedTaxonCommand(new MesquiteCommand("touchExcludeTaxon",  this));
		excludeTool.setTouchedCommand(new MesquiteCommand("touchExcludeNode",  this));
		hideTool = new TreeTool(this, getNameForCommands() + " Designate hidden", ownerModule.getPath(), "hide.gif", 1,1,"Hide taxon's signals for " + getNameForCommands() + " introgression signal search", "This tool hides the display of introgression signal signals. ");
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

	public abstract String getNameForCommands(); //e.g. 	"ABBA-BABA"
	public abstract String getLegendHeading(); //e.g. 	"ABBA-BABA Search for Introgression Signal \nMeasure of discordance: " + module.calculatorTask.getNameAndParameters();
	public abstract String getSignalExplanation(); //e.g. 	"\nSignal measured by " + metricExplanation();

	public abstract boolean canDistinguishPolarized();
	public abstract boolean canDistinguishGhost();


	/*void setNumThreads(int n){
		numThreads =n;
		if (parallelizer != null){
			parallelizer.setNumThreads(numThreads);
		}
	}
	 */
	protected void logTop(int n){
		if (arcsHighestToLowest != null){
			for (int i = 0; i<n && i<arcsHighestToLowest.size(); i++){
				ArcQuartetRecord qr = (ArcQuartetRecord)arcsHighestToLowest.elementAt(i);
				ownerModule.logln("" + i + "  " + qr);
			}
		}
	}
	protected ArcQuartetRecord ordinalQuartetShown(){
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null){
			return null;
		}
		if (ordinalShown<arcsHighestToLowest.size()){
			ArcQuartetRecord qR = (ArcQuartetRecord)arcsHighestToLowest.elementAt(ordinalShown);
			return qR;
		}
		return null;
	}

	protected boolean selectMenuItemsActive = false;
	protected void resetSelectSubmenu(){
		//only done if applies to module's case
	}
	/*
	void resetSelectSubmenu(){
		ABBABABAQuartetRecord shownQuartet = ordinalQuartetShown();
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null || shownQuartet == null){
			module.nextLowerMmis.setName("Show Quartet of Highest Signal");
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
	 */
	public String getListOfSignals(){
		int contextCladeForDrawing = myTree.getRoot();
		if (cladeFocussedDisplay) 
			contextCladeForDrawing = cladeFocusNode;
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return "No signals";
		StringBuffer msb = new StringBuffer();
		for (int k = 0; k< arcsHighestToLowest.size(); k++){  //listing all quartets in sequence
			ArcQuartetRecord qRecord = (ArcQuartetRecord)arcsHighestToLowest.elementAt(k);
			//Show only the introgressed node's record to make sure each quartet is represented once each
			if ((qRecord.storedAtNode == qRecord.receivingNode) && showableQuartetArc(qRecord, false, false) && myTree.isAncestor(contextCladeForDrawing, qRecord.forkNode)) {
				msb.append(qRecord.toString() + "\n");
			}
		}
		return msb.toString();
	}

	public int getHighestOrdinal(){
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return -1;
		int countShowable = 0;
		int countTotal = 0;
		ArcQuartetRecord qR = (ArcQuartetRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!

		while (qR != null){
			if (showableQuartetArc(qR, false, false, true))
				countShowable++;
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				qR = (ArcQuartetRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				qR = null;
		}
		return countShowable-1;
	}
	protected ArcQuartetRecord getOrdinalQuartet(Vector alarms, int ordinal){
		if (alarms == null || alarms.size() == 0)
			return null;
		int countShowable = 0;
		int countTotal = 0;
		ArcQuartetRecord qR = (ArcQuartetRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!

		while (qR != null){
			if (showableQuartetArc(qR, false, false, true)){
				if (countShowable == ordinal)
					return qR;
				countShowable++;
			}
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				qR = (ArcQuartetRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				qR = null;
		}
		return null;
	}

	public void showAll(){
		ordinalShown = -1;
		if (selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();
	}
	public void nextHigher(){
		if (ordinalShown <= 0)
			return;
		ordinalShown--;
		if (!selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();
	}
	public void nextLower(){
		//	if (cladeFocussedDisplay)//this will be removed when ordinals allowed for a focused node
		//		return;

		if (ordinalShown >=getHighestOrdinal())
			return;
		ordinalShown++;
		if (!selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();

	}
	/*
	void togglePattern(boolean discordant){
		ArcQuartetRecord qR = ordinalQuartetShown();
		if (qR == null)
			return;
		if (discordant)
			module.calculatorTask.selectSupporting(myTree.getTaxa(),  qR.focalTaxa[0], qR.focalTaxa[1], qR.focalTaxa[2], qR.focalTaxa[3], 0, 0);
		else
			module.calculatorTask.selectSupporting(myTree.getTaxa(),  qR.focalTaxa[0], qR.focalTaxa[1], qR.focalTaxa[2], qR.focalTaxa[3], 2, 0);


	}
	 */

	/**/
	protected int[] numQuartetsAsC_inOut;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	protected int[] numQuartetsAsA_or_B;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	protected int[] numQuartetsAsFork;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	/*_________________________________________________*/

	protected int taxonOfNode(int node){
		return myTree.taxonNumberOfNode(node);
	}
	protected int nodeOfTaxon(int taxon){
		return myTree.nodeOfTaxonNumber(taxon);
	}
	protected int numTerminals(){
		if (terminalNodes == null)
			return 0;
		return terminalNodes.length;
	}
	/*-------------ListableVector----------------*/
	//This assumes v is already sorted into descending order!
	public void insertElementInDescendingOrder(Vector v, ArcQuartetRecord hd) {
		if (hd==null) {
			MesquiteMessage.warnProgrammer("null object added to Vector " + v);
			MesquiteMessage.printStackTrace();
			return;
		}
		for (int i = 0; i<v.size(); i++){
			Object obj = v.elementAt(i);
			if (obj instanceof ArcQuartetRecord){
				ArcQuartetRecord hoi = (ArcQuartetRecord)obj;
				if (hd.getDouble()>hoi.getDouble()) {
					v.insertElementAt(hd, i);
					return;
				}
			}
		}
		v.addElement(hd);
	}
	/* ##################################################################################################################. */
	/* ................................................................................................................. */
	protected ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	protected ColorDistribution colorWhite = new ColorDistribution(Color.white);
	protected Color colorViolet = ColorDistribution.colorFromHex("#a540ff");  //"#8d02f9"
	protected ObjectArray alarmQuartets = new ObjectArray(8);
	protected DoubleArray highestToOtherNode = new DoubleArray(8);
	protected IntegerArray highestToOtherPolarity = new IntegerArray(8);
	protected boolean ready = false;
	//String legendMessage = "";
	//	PQT first_pqt = new PQT();
	/* ................................................................................................................. */
	protected int[] terminalNodes;
	protected boolean calculationPending = false;
	protected int totalValidQuartets = 0;
	protected int numCompleted = 0;
	//	int totalQuartetsPassingGlobalBonferroni = 0;
	protected int allQuartetsOfIncluded = 0;
	protected int[] currentFocals = null;
	//	double highestAlarmRegardlessWhetherPasses = 0;

	/* ##################################################################################################################. */
	void OOOOOOOOOOOOOOO___CALC___OOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find doCalcs in Outline view in Eclipse
	}

	/* ##################################################################################################################. */
	public abstract void doCalcs();

	protected void summarizeQuartets(Vector alarms, String title){
		System.err.println(title);
		for (int i = 0; i<alarms.size(); i++)
			System.err.println(" alarm " + i + " " + alarms.elementAt(i));
	}
	/*
	void sortQuartets(Vector v, String notice){
		if (v == null || v.size() <2)
			return;
		for (int i=1; i<v.size(); i++) {
			if (i% 100 == 0) progIndicator.setText(notice + " [" + i + " of " + v.size() + "]", true, true);
			for (int k= i-1; k>=0 && alarmInVector(v, k)<alarmInVector(v, k+1); k--) {
				swapParts(v, k, k+1);
			}
		}
	}
	void swapParts(Vector v, int k, int kplusone){
		QuartetRecord qRk = (QuartetRecord)v.elementAt(k);  //second in sequence
		QuartetRecord qRkplusone = (QuartetRecord)v.elementAt(kplusone);  //first in sequence
		v.removeElement(qRk);
		v.insertElementAt(qRk, kplusone);
		v.removeElement(qRkplusone);
		v.insertElementAt(qRkplusone, k);
	}
	 */
	protected double alarmInVector(Vector v, int i){
		if (v == null || i>= v.size())
			return 0;
		ArcQuartetRecord qR = (ArcQuartetRecord)v.elementAt(i);
		return qR.alarmLevel;
	}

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
	protected Vector maxAlarmQsHighlighted = new Vector();

	protected boolean cladeFocussedDisplay = false;
	protected int cladeFocusNode = -1;
	protected boolean tipFocussedDisplay = false;
	protected int tipFocusNode = -1;

	protected double colorContrast(double strength){
		if (colorContrast == 0)
			return 1.0;
		if (colorContrast == 1)
			return Math.sqrt(strength);
		if (colorContrast == 2)
			return strength;
		if (colorContrast == 3)
			return strength*strength;
		return strength*strength*strength;
	}
	protected double widthContrast(double strength){
		if (widthContrast == 0)
			return 1.0;
		double s = strength;
		for (int i=0; i<widthContrast; i++) 
			s *= strength;
		return s;
	}

	protected int basicArcOffset = 6;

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


	protected boolean showableQuartetArc(ArcQuartetRecord qRecord, boolean global, boolean countCladeContext){
		return showableQuartetArc(qRecord,global, countCladeContext, false);
	}
	protected boolean showableQuartetArc(ArcQuartetRecord qRecord, boolean global, boolean countCladeContext, boolean pureDisplayContext){
		//all must pass Bonferroni if active
		/*	if (module.alarmToCalculate == module.P_ALARM && module.showOnlyBonferroni && ! qRecord.passesGlobalBonferroni)
			return false; //already figured out in calculations
		 */
		//pureDisplayContext disables global and countClade context
		if (pureDisplayContext){
			if (isDesignatedNode(qRecord.receivingNode, hiddenNR) || isDesignatedNode(qRecord.donatingNode, hiddenNR))
				return false;
			if ((canDistinguishPolarized() || canDistinguishGhost()) && !showUnpolarized && qRecord.conclusion == ArcQuartetRecord.noInflowConclusion)
				return false;
			if (canDistinguishPolarized() && !showPolarized && qRecord.conclusion == ArcQuartetRecord.inflowConclusion)
				return false;
			if (canDistinguishGhost() && !showGhost && qRecord.conclusion == ArcQuartetRecord.unsampledIntrConclusion)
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
			if (restrictArcsWithinFocalClade){
				if (!introgressedInClade || !donatingInClade)
					return false;
			}
		}
		return true;
	}

	protected void updateLowestAlarm(int node, MesquiteNumber value, boolean global){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)alarmQuartets.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			ArcQuartetRecord qRecord = (ArcQuartetRecord)alarms.elementAt(k);
			if (showableQuartetArc(qRecord, global, false))
				value.setMeIfIAmMoreThan(qRecord.alarmLevel);  //find highestAlarm at node
		}
	}
	protected void updateHighestAlarm(int node, MesquiteNumber value, boolean global){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)alarmQuartets.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			ArcQuartetRecord qRecord = (ArcQuartetRecord)alarms.elementAt(k);
			if (showableQuartetArc(qRecord, global, false))
				value.setMeIfIAmLessThan(qRecord.alarmLevel);  //find highestAlarm at node
		}
	}
	MesquiteNumber tempMN = new MesquiteNumber(); 
	protected double getHighestAlarmAtNode(int node, boolean global){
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
		resetLegend(null, false);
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
					ArcQuartetRecord qRecord = (ArcQuartetRecord)alarms.elementAt(k);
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
		highestToOtherNode.resetSize(myTree.getNumNodeSpaces());
		highestToOtherPolarity.resetSize(myTree.getNumNodeSpaces());
		resultsShown = false;
		ordinalMessage = "";
		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();
		boolean colourBranches = !calculationPending && !calculationsStale && alarmQuartets != null;
		colourBranches  = colourBranches && (!cladeFocussedDisplay || (!isDesignatedNode(cladeFocusNode, outgroupNR) && !allDesignated((MesquiteTree)tree, cladeFocusNode, outgroupNR)));
		colourBranches  = colourBranches && (!tipFocussedDisplay || (!isDesignatedNode(tipFocusNode, outgroupNR)));
		if (colourBranches){
			MesquiteNumber minAlarmGlobal = new MesquiteNumber();  //Over the whole 
			MesquiteNumber maxAlarmGlobal = new MesquiteNumber();
			assessMinMaxAlarm(tree, tree.getRoot(), minAlarmGlobal, maxAlarmGlobal, !rescaleWidthsWithinClade);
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
				ArcQuartetRecord qR = getOrdinalQuartet(arcsHighestToLowest, ordinalShown);
				if (qR != null) {
					double alarm = qR.alarmLevel;
					double aD = alarm/maxAlarmGlobal.getDoubleValue();
					if (scaleToSpecified)
						aD= alarm/specifiedScale;
					Color cc = g.getColor();
					ArcUtils.spotAtNode(treeDisplay, qR.sittingNode, Color.gray, g, 0.7);
					ArcUtils.spotAtNode(treeDisplay, qR.outgroupNode, colorViolet, g, 0.7);
					if (qR.conclusion == ArcQuartetRecord.unsampledIntrConclusion) {
						ArcUtils.spotAtNode(treeDisplay, qR.receivingNode, Color.red, g, aD);
						ArcUtils.triangleAtNode(treeDisplay, qR.receivingNode, Color.red, 1.4*aD, g, true);
					}
					else {
						if (qR.conclusion == ArcQuartetRecord.inflowConclusion) {
							ArcUtils.triangleAtNode(treeDisplay, qR.receivingNode, ColorDistribution.aquamarine, 1.8*aD, g, true);
							ArcUtils.triangleAtNode(treeDisplay, qR.donatingNode, ColorDistribution.aquamarine, 1.8*aD, g, false);
						}
						if (aD>1) {
							g.setColor(Color.blue);
							aD = 1.0;
						}
						else
							g.setColor(ColorDistribution.aquamarine);
						ArcUtils.drawArcNodeToNode( g, treeDisplay,qR.donatingNode, qR.receivingNode, edgeWidth*2*widthContrast(aD), 0.3F);
					}
					ordinalMessage = qR.getOrdinalMessage(ordinalShown);
					g.setColor(cc);
					resetLegend(null, false);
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
								ArcQuartetRecord qRecord = (ArcQuartetRecord)alarms.elementAt(k);
								if (showableQuartetArc(qRecord, false, false, true)){
									boolean inflow = (qRecord.conclusion == ArcQuartetRecord.inflowConclusion);
									if (qRecord.conclusion == ArcQuartetRecord.unsampledIntrConclusion) {
										double aDWidth;
										if (rescaleWidthsWithinClade)
											aDWidth = qRecord.alarmLevel/maxAlarmContextClade.getDoubleValue();
										else
											aDWidth = qRecord.alarmLevel/maxAlarmGlobal.getDoubleValue();
										ArcUtils.spotAtNode(treeDisplay, qRecord.receivingNode, Color.red, g, aDWidth);
										ArcUtils.triangleAtNode(treeDisplay, qRecord.receivingNode, Color.red, 1.4*aDWidth, g, true);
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
							for (int k = 0; k < highestToOtherNode.getSize(); k++){
								double alarm = highestToOtherNode.getValue(k);
								int polarity = highestToOtherPolarity.getValue(k);
								if (alarm > 0.0) {
									double aDWidth = 0;
									if (scaleToSpecified){
										aDWidth= alarm/specifiedScale;
										if (aDWidth >1)
											aDWidth = 1;
									}
									else
										if (rescaleWidthsWithinClade)
											aDWidth = alarm/maxAlarmContextClade.getDoubleValue();
										else
											aDWidth = alarm/maxAlarmGlobal.getDoubleValue();
									double aDColor = alarm/maxAlarmContextClade.getDoubleValue();
									Color colorTriangle = ColorDistribution.strongGreen;
									if (scaleToSpecified){
										aDColor= alarm/specifiedScale;
										if (aDColor>1)
											aDColor = 1;
										g.setColor(Color.blue);
									}
									ArcUtils.drawArcNodeToNode( g, treeDisplay, terminalNodes[i], k, edgeWidth*2*widthContrast(aDWidth), (float)(colorContrast(aDColor)*0.3));
									if (polarity == -1 || polarity == 2) 
										ArcUtils.triangleAtNode(treeDisplay,  terminalNodes[i], colorTriangle, 1.6*aDWidth, g, true);  //widthContrast
									if (polarity ==1 || polarity == 2) 
										ArcUtils.triangleAtNode(treeDisplay,terminalNodes[i], colorTriangle, 1.6*aDWidth, g, false);


									if (scaleToSpecified)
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
			if (isDesignatedNode(node, outgroupNR) && ordinalShown<0) 
				ArcUtils.spotAtNode(treeDisplay, node, colorViolet, g, 0.9, 0.677);
			if (isDesignatedNode(node, excludeNR) && ordinalShown<0) 
				ArcUtils.XAtNode(treeDisplay, node, Color.black, g);
			if (isDesignatedNode(node, hiddenNR) && ordinalShown<0) 
				ArcUtils.spotAtNode(treeDisplay, node, Color.black, g, 0.6, 0.5);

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
	protected String calculationsUnderwayLegendMessage;
	protected String calculationsSummaryLegendMessage;
	protected String ordinalMessage;
	protected String previousLegendText = "";
	/*We know ordinal is on because ordinal < 0
	// we know calculations are pending or stale becuase of calculationPending or calculationsState
	// basicLegendMessage tells us what is the calculations.
	 * */
	protected void resetLegend(String specialMessage, boolean force){
		String introString = "";
		String scrollString = "";
		introString = getLegendHeading();

		if (calculationPending){
			introString += "\n---\nCalculations in progress.";
			if (!StringUtil.blank(specialMessage)) {
				scrollString += specialMessage;
			}
			if (!StringUtil.blank(calculationsUnderwayLegendMessage)) {
				if (!StringUtil.blank(scrollString))
					scrollString += "\n---\n";

				scrollString += calculationsUnderwayLegendMessage;
			}		}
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
			introString += getSignalExplanation(); 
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
		if (!force && previousLegendText.equals(scrollString))
			return;
		previousLegendText = scrollString;
		legend.setIntroText(introString);
		legend.setDetail(scrollString);
		legend.checkSize();
		legend.adjustLocation();
		legend.repaint();
		treeDisplay.repaint();
	}

	protected boolean respondToOutgroup(Tree tree, int node){
		if (isDesignatedNode(node, outgroupNR)){
			resetLegend("\n- - -\nNo signal can be inferred at this branch because it is designated as an outgroup.", false);
			return true;
		}
		else if (allDesignated((MesquiteTree)tree, node, outgroupNR)){
			resetLegend("\n- - -\nThere are no quartets in this region because all are designated as outgroups.", false);
			return true;
		}
		return false;
	}
	protected void detailsToLegend(){
		String legendMessage = "";
		if (calculationPending || calculationsStale)
			resetLegend("Calculations not done", false);

		if (numCompleted < totalValidQuartets)
			legendMessage += "INCOMPLETE SEARCH. Not all appropriate quartets examined. Quartets using tips toward the right side of the tree will be underrepresented.\n---\n";

		if (cladeFocusNode>=0) {
			int countTotalInContext = 0;
			double maxAlarmContext = 0;
			for (int i = 0; i< arcsHighestToLowest.size(); i++){ //this has only one copy of each quartet record
				ArcQuartetRecord qR = (ArcQuartetRecord)arcsHighestToLowest.elementAt(i);
				if (showableQuartetArc(qR, false, true)){
					countTotalInContext++;
					if (qR.alarmLevel > maxAlarmContext) 
						maxAlarmContext = qR.alarmLevel;
				}
			}
			if (restrictArcsWithinFocalClade){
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
						ArcQuartetRecord qR = (ArcQuartetRecord)alarmQsAtHighlightNode.elementAt(i);
						if ((qR.receivingNode == tipFocusNode || qR.donatingNode == tipFocusNode) && showableQuartetArc(qR, false, false)){ 
							countVisible++;
							if (qR.alarmLevel > maxAlarm) 
								maxAlarm = qR.alarmLevel;
						}
					}		
				}
			}
			else if (cladeFocusNode>=0)
				legendMessage += "\nIn " + (countVisible) + " quartets within the focal clade involving this focal taxon (cyan spot), there is signal of introgression with another.";
			else if (numQuartetsAsA_or_B != null)
				legendMessage += "\nIn " + (countVisible) + " quartets out of " + (numQuartetsAsC_inOut[tipFocusNode] + numQuartetsAsA_or_B[tipFocusNode]) +" involving this focal taxon (cyan spot), there is signal of introgression with another.";
		}

		resetLegend(legendMessage, false);
		//treeDisplay.repaint();
	}
	/*
	public boolean cursorTouchField(Tree tree, Graphics g, int x, int y, int modifiers, int clickID, MesquiteTool tool){
		if (true || calculationPending || calculationsStale)
			return false;
		if (tool == focusCladeTool){
			if (cladeFocussedDisplay)
				ordinalShown = -1;
			cladeFocusNode = -1;
			boolean wasCladeFocussed = cladeFocussedDisplay;
			cladeFocussedDisplay = false;
			if (wasCladeFocussed)
				resetSelectSubmenu();
			if (calculationPending || calculationsStale)
				resetLegend(null, false);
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
			resetLegend(null, false);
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
			if (false){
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
			}
			return true;
		}
		else if (tool == focusTipTool) {
		if (false){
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
	protected Parser parser = new Parser();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Focus for " + getNameForCommands() + " search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusClade")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
				if (respondToOutgroup(myTree, nodeFound) || myTree.nodeIsTerminal(nodeFound))
					return null;
				if (cladeFocussedDisplay && nodeFound == cladeFocusNode){
					cladeFocussedDisplay = false;
					ordinalShown = -1;
					cladeFocusNode = -1;
					resetSelectSubmenu();
					treeDisplay.repaint();
				}
				else {
					if (cladeFocussedDisplay && cladeFocusNode != nodeFound)
						ordinalShown = -1;
					cladeFocussedDisplay = true;
					cladeFocusNode = nodeFound;
					detailsToLegend();
					treeDisplay.repaint();
				}
			
			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for " + getNameForCommands() + " search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffClade")) {
			if (cladeFocussedDisplay)
				ordinalShown = -1;
			cladeFocusNode = -1;
			boolean wasCladeFocussed = cladeFocussedDisplay;
			cladeFocussedDisplay = false;
			if (wasCladeFocussed)
				resetSelectSubmenu();
			resetLegend(null, false);
			treeDisplay.repaint();
		}
		else if (checker.compare(this.getClass(), "Focus for " + getNameForCommands() + " search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusTip")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (respondToOutgroup(myTree, nodeFound) || !treeDisplay.getTree().nodeIsTerminal(nodeFound))
				return null;
			if (tipFocussedDisplay && nodeFound == tipFocusNode){
				tipFocussedDisplay = false;
				ordinalShown = -1;
				tipFocusNode = -1;
				resetSelectSubmenu();
				treeDisplay.repaint();
			}
			else {
				if (tipFocussedDisplay && tipFocusNode != nodeFound)
					ordinalShown = -1;

				tipFocussedDisplay = true;
				tipFocusNode = nodeFound;
				detailsToLegend();
				treeDisplay.repaint();
			}
			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for " + getNameForCommands() + " search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusTaxonTip")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(taxonFound))
				return null;
			int nodeFound = nodeOfTaxon(taxonFound);
			if (respondToOutgroup(myTree, nodeFound) || !treeDisplay.getTree().nodeIsTerminal(nodeFound))
				return null;
			if (tipFocussedDisplay && nodeFound == tipFocusNode){
				tipFocussedDisplay = false;
				ordinalShown = -1;
				tipFocusNode = -1;
				resetSelectSubmenu();
				treeDisplay.repaint();
			}
			else {
				if (tipFocussedDisplay && tipFocusNode != nodeFound)
					ordinalShown = -1;
				tipFocussedDisplay = true;
				tipFocusNode = nodeFound;
				detailsToLegend();
				treeDisplay.repaint();
			}
			return null;		}
		else if (checker.compare(this.getClass(), "Focus for " + getNameForCommands() + " search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffTip")) {
			if (tipFocussedDisplay)
				ordinalShown = -1;
			tipFocusNode = -1;
			boolean wasTipFocussed = tipFocussedDisplay;
			tipFocussedDisplay = false;
			if (wasTipFocussed)
				resetSelectSubmenu();
			resetLegend(null, false);
			treeDisplay.repaint();
		}
		else if (checker.compare(this.getClass(), "Available outgroups for " + getNameForCommands() + " search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Available outgroups for " + getNameForCommands() + " search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, outgroupNR), outgroupNR); //toggle outgroup
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
			else {
				MesquitePopup popup = new MesquitePopup(treeDisplay);
				popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to available outgroups", new MesquiteCommand("addCladeToOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Set as available outgroups", new MesquiteCommand("setCladeAsOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Remove from available outgroups", new MesquiteCommand("removeCladeAsOutgroups", this),  Integer.toString(branchFound));
				popup.addItem("-",  MesquiteCommand.nullCommand, null);
				popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to available outgroups", new MesquiteCommand("addUnCladeToOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Set as available outgroups", new MesquiteCommand("setUnCladeAsOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Remove from available outgroups", new MesquiteCommand("removeUnCladeAsOutgroups", this),  Integer.toString(branchFound));
				popup.showPopup(x, y);
			}
		}
		else if (checker.compare(this.getClass(), "Includes taxa in clade among available outgroups", "[node number]", commandName, "addCladeToOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be the available outgroups", "[node number]", commandName, "setCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(outgroupNR);
				designateClade(myTree, branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from available outgroups", "[node number]", commandName, "removeCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Includes taxa outside of clade to be among available outgroups", "[node number]", commandName, "addUnCladeToOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be the available outgroups. ", "[node number]", commandName, "setUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(outgroupNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from available outgroups", "[node number]", commandName, "removeUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, outgroupNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}

		else if (checker.compare(this.getClass(), "Excluded from for " + getNameForCommands() + " search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), excludeNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Excluded from " + getNameForCommands() + " search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, excludeNR), excludeNR); //toggle outgroup
				calculationsStale = true;
				resetLegend(null, false);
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
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those excluded", "[node number]", commandName, "setCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateClade(myTree, branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those excluded", "[node number]", commandName, "removeCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, excludeNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those excluded", "[node number]", commandName, "addUnCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those excluded. ", "[node number]", commandName, "setUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those excluded", "[node number]", commandName, "removeUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, excludeNR);
				calculationsStale = true;
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from for " + getNameForCommands() + " search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), hiddenNR);
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from " + getNameForCommands() + " display", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, hiddenNR), hiddenNR); //toggle outgroup
				resetLegend(null, false);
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
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those hidden", "[node number]", commandName, "setCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateClade(myTree, branchFound, true, hiddenNR);
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those hidden", "[node number]", commandName, "removeCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, hiddenNR);
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those hidden", "[node number]", commandName, "addUnCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, hiddenNR);
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those hidden. ", "[node number]", commandName, "setUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, hiddenNR);
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those hidden", "[node number]", commandName, "removeUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, hiddenNR);
				resetLegend(null, false);
				treeDisplay.repaint();
			}
		}		
		else if (checker.compare(this.getClass(), "Sets focus tip tool as window's current tool", null, commandName, "setFocusTipToolAsCurrent")) {
			((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusTipTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets hide tool as window's current tool", null, commandName, "setHideToolAsCurrent")) {
			((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(hideTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets focus clade tool as window's current tool", null, commandName, "setFocusToolAsCurrent")) {
			((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusCladeTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets outgroup tool as window's current tool", null, commandName, "setOutgroupToolAsCurrent")) {
			((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(outgroupTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets exclude tool as window's current tool", null, commandName, "setExcludeToolAsCurrent")) {
			((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(excludeTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets whether to rescale widths within focal clade.", "[true or false]", commandName, "rescaleWidthsWithinClade")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != rescaleWidthsWithinClade){
				rescaleWidthsWithinClade = temp; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to restrict arcs to focal clade.", "[true or false]", commandName, "restrictArcsWithinFocalClade")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != restrictArcsWithinFocalClade){
				restrictArcsWithinFocalClade = temp; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to show unpolarized.", "[true or false]", commandName, "showUnpolarized")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showUnpolarized){
				showUnpolarized = temp; 
				if (!MesquiteThread.isScripting())
					refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to show polarized.", "[true or false]", commandName, "showPolarized")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showPolarized){
				showPolarized = temp; 
				if (!MesquiteThread.isScripting())
					refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to show ghost lineage introgression.", "[true or false]", commandName, "showGhost")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showGhost){
				showGhost = temp; 
				if (!MesquiteThread.isScripting())
					refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Sets contrast gradient for width.", "[integer]", commandName, "widthContrast")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				widthContrast = s; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets contrast gradient for color.", "[integer]", commandName, "colorContrast")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				colorContrast = s; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}		return null;
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		//	temp.addLine("setLastTouched " + lastTouched);
		temp.addLine("colorContrast " + colorContrast);
		temp.addLine("widthContrast " + widthContrast);
		temp.addLine("rescaleWidthsWithinClade " + rescaleWidthsWithinClade);
		temp.addLine("restrictArcsWithinFocalClade " + restrictArcsWithinFocalClade);

		if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == focusCladeTool)
			temp.addLine("setFocusToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == focusTipTool)
			temp.addLine("setFocusTipToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == hideTool)
			temp.addLine("setHideToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == outgroupTool)
			temp.addLine("setOutgroupToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == outgroupTool)
			temp.addLine("setOutgroupToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == excludeTool)
			temp.addLine("setExcludeToolAsCurrent");

		return temp;
	}


	public boolean queryDisplay(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(ownerModule.containerOfModule(),  "Display of discordant gene signals",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		/* color contrast
		 * width contrast
		 */
		dialog.addLabel("When a clade is in focus:");
		Checkbox restrictArcsCB = dialog.addCheckBox("Show signal only when contained within focal clade", restrictArcsWithinFocalClade);
		Checkbox rescaleWidthsCB = dialog.addCheckBox("Rescale arc widths to maximum within clade", rescaleWidthsWithinClade);
		dialog.addHorizontalLine(1);
		dialog.addLabel("Show signal of these types:");

		Checkbox[] row = null;
		if (canDistinguishGhost() && canDistinguishPolarized()) {
			row = dialog.addCheckboxRow(new String[]{"Unpolarized", "Polarized direction of gene flow", "Ghost (Unsampled source of introgression)"}, 
					new boolean[] {showUnpolarized, showPolarized, showGhost});
		}
		else if (canDistinguishPolarized()) {
			row = dialog.addCheckboxRow(new String[]{"Unpolarized", "Polarized direction of gene flow"}, 
					new boolean[] {showUnpolarized, showPolarized});
		}
		dialog.addHorizontalLine(1);
		dialog.addLabel("Emphasis of stronger versus weaker signals:");
		Choice widthChoice = dialog.addPopUpMenu("Width contrast", new String[]{"None", "Low (Proportional)", "Medium", "High", "Very high"},widthContrast);
		Choice colorChoice = dialog.addPopUpMenu("Color contrast", new String[]{"None", "Low", "Medium", "High", "Very High"},colorContrast);

		//dialog.addLabel("Show arcs for high p-value signals if they exceed");
		dialog.addHorizontalLine(1);

		Checkbox scaleToSpecifiedCB = dialog.addCheckBox("Scale signal width and colour to specified", scaleToSpecified);
		DoubleField scaleF = dialog.addDoubleField("Specified scale:", specifiedScale, 5);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			widthContrast = widthChoice.getSelectedIndex();
			colorContrast = colorChoice.getSelectedIndex();
			restrictArcsWithinFocalClade = restrictArcsCB.getState();
			rescaleWidthsWithinClade = rescaleWidthsCB.getState();
			scaleToSpecified = scaleToSpecifiedCB.getState();
			specifiedScale = scaleF.getValue();
			if (canDistinguishGhost() && canDistinguishPolarized()) {
				showUnpolarized = row[0].getState();
				showPolarized = row[1].getState();
				showGhost = row[2].getState();
			}
			else if (canDistinguishPolarized()) {
				showUnpolarized = row[0].getState();
				showPolarized = row[1].getState();
				showGhost = row[2].getState();
			}
			ownerModule.storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	protected boolean isDesignatedNode(int node, NameReference nr){
		if (node<=0)
			return false;
		if (myTree.getAssociatedBits(nr) == null)
			return false;
		return myTree.getAssociatedBit(nr, node);
	}

	protected 	boolean designateInternals(MesquiteTree tree, int node, NameReference nr){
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
	protected boolean anyDesignatedRec(MesquiteTree tree, int node, NameReference nr){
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
	protected boolean anyDesignatedNodes(NameReference nr){
		if (myTree == null)
			return false;
		if (myTree.getAssociatedBits(nr) == null)
			return false;
		return anyDesignatedRec(myTree, myTree.getRoot(), nr);
	}
	protected void flipDesignationNode(int node, NameReference nr){

		boolean emphasized = isDesignatedNode(node, nr);
		designateNode(node, !emphasized, nr);
	}
	protected void designateNode(int node, boolean designate, NameReference nr){
		myTree.setAssociatedBit(nr, node, designate);
	}
	protected void deDesignateAll(NameReference nr){
		Bits b = myTree.getAssociatedBits(nr);
		if (b != null)
			b.clearAllBits();
	}
	/*-----------------------------------------*/
	/** Designates or dedesignates all nodes in the clade */
	protected  void designateClade(MesquiteTree tree, int node, boolean select, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			designateNode(node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			designateClade(tree, d, select, nr);
		}
	}
	/*-----------------------------------------*/
	/** Selects or deselects all nodes outside the clade */
	protected  void designateUnClade(MesquiteTree tree, int node, int targetNode, boolean select, NameReference nr) {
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
	protected  boolean allDesignated(MesquiteTree tree, int node, NameReference nr) {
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
	protected  boolean allDesignatedBelow(MesquiteTree tree, int node, int targetNode, NameReference nr) {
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
		//if (parallelizer != null)
		//	parallelizer.shutDown();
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
