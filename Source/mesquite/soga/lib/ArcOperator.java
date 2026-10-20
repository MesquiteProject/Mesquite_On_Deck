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

import mesquite.lib.Binomial;
import mesquite.lib.CommandChecker;
import mesquite.lib.Commandable;
import mesquite.lib.Debugg;
import mesquite.lib.Double2DArray;
import mesquite.lib.Integer2DArray;
import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteThread;
import mesquite.lib.NameReference;
import mesquite.lib.Object2DArray;
import mesquite.lib.ObjectArray;
import mesquite.lib.Parser;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.ArcToolManager.ArcToolManager;

/*====================================*/

public abstract class ArcOperator extends TreeDisplayDrawnExtra implements Commandable, ArcToolsClient   {
	protected MesquiteTree myTree;
	//TreeTool focusTool;

	protected boolean verbose = false;
	protected boolean turnedOff = false;
	protected ArcLegend legend;
	protected ProgressIndicator progIndicator;
	//int numThreads = 4;
	//	public TreeTool focusCladeTool, focusTipTool, outgroupTool, excludeTool, hideTool;
	protected boolean firstShow = true;
	protected boolean resultsShown = false;
	protected NameReference outgroupNR, excludeNR, hiddenNR, focalCladeNR, focalTipNR;
	public boolean calculationsStale = true;
	protected Vector arcsHighestToLowest = new Vector();
	protected double longestArc = 0; //in pixels, to estimate the extra room needed for the arc on in the tree window
	protected int ordinalShown = -1;
	protected int highestOrdinal = -1;

	public int widthContrast = 2;
	public int colorContrast = 0;
	public boolean fallToAncestor = false; //if a series of arcs all go from taxon A to all the members of clade B, then draw arc from A to MRCA of B; if all to all, then from MRCA A to MRCA B
	public boolean rescaleWidthsWithinClade = false;
	public boolean restrictArcsWithinFocalClade = false;
	public boolean scaleToSpecified = false;
	public double specifiedScale = 100;
	public boolean scaleToGlobal = true;
	boolean showUnpolarized = true;
	boolean showPolarized = true;
	boolean showBidirectional = true;
	boolean showGhost = true;

	public double ancestorCollapseThreshold = 0;
	protected boolean okToCollapse= false;


	protected boolean cladeFocussedDisplay = false;
	protected boolean tipFocussedDisplay = false;
	ArcToolManager atManager;

	//protected int[] numQuartetsAsPlayer;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	protected int[] numSetsAsExchangeable;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	//protected int[] numQuartetsAsFork;  //counts number of times a tip appears in a quartet, or a node is at the CD fork


	public ArcOperator(MesquiteModule ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		//module = ownerModule;
		legend = new ArcLegend(treeDisplay);
		legend.setSize(450, 400);
		legend.setLocation(50, 50);
		resetLegend(null, false, false);
		addPanelPlease(legend);
		legend.setVisible(true);	
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null) {
			atManager.registerToListen(this);
			atManager.loadPreferences();
			widthContrast = atManager.getDefaultWidthContrast();
			colorContrast = atManager.getDefaultColorContrast();
		}
		outgroupNR = NameReference.getNameReference("IntrTestOutgr");
		excludeNR = NameReference.getNameReference("IntrTestExcl");
		hiddenNR = NameReference.getNameReference("IntrTestHid");
		focalCladeNR = NameReference.getNameReference("IntrTestFocClade");
		focalTipNR = NameReference.getNameReference("IntrTestFocTip");
	}

	public abstract String getNameForCommands(); //e.g. 	"ABBA-BABA"
	public abstract String getLegendHeading(); //e.g. 	"ABBA-BABA Search for Introgression Signal \nMeasure of discordance: " + module.calculatorTask.getNameAndParameters();
	public abstract String getSignalExplanation(); //e.g. 	"\nSignal measured by " + metricExplanation();

	public abstract boolean canDistinguishBidirectional();
	public abstract boolean canDistinguishPolarized();
	public abstract boolean canDistinguishGhost();

	//this is a not very threadsafe way to avoid responding to strongly to change in focal clade, tips, hidden.
	boolean ignoreSetTree = false;
	public void aboutToChange(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR) || whatChangedNR.equals(outgroupNR))
			return;
		ignoreSetTree = true;

	}
	public void changed(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR) || whatChangedNR.equals(outgroupNR))
			calculationsStale = true;
		cladeFocussedDisplay = usesFocalClade() && ArcUtils.anyDesignatedNodes(myTree, focalCladeNR);
		tipFocussedDisplay = usesFocalTip() && ArcUtils.anyDesignatedNodes(myTree, focalTipNR);
		resetSelectSubmenu();
		resetLegend(null, false, false);
		treeDisplay.repaint();
		ignoreSetTree = false;
	}
	public boolean usesOutgroups(){ return true; }
	public boolean usesExcluded(){ return true; }
	public boolean usesFocalTip(){ return true; }
	public boolean usesFocalClade(){ return true; }
	public boolean permitFocalCladeAsTip(){ return false; }
	public boolean usesHidden(){ return true; }
	public TreeDisplayExtra getOperator(){ return this;}

	protected boolean anyDesignatedNodes(NameReference nr){
		return ArcUtils.anyDesignatedNodes(myTree, nr);
	}
	protected boolean isDesignatedNode(int node, NameReference nr){
		return ArcUtils.isDesignatedNode(myTree, node, nr);
	}
	/*_________________________________________________*/
	protected boolean selectMenuItemsActive = false;
	protected void resetSelectSubmenu(){
		//only done if applies to module's case
	}

	/*_________________________________________________*/

	public String getListOfSignals(){
		int contextCladeForDrawing = myTree.getRoot();
		if (cladeFocussedDisplay) 
			contextCladeForDrawing = getFocalClade();
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return "No signals";
		StringBuffer msb = new StringBuffer();
		int cladeFocusNode =getFocalClade();
		int tipFocusNode = getFocalTip();
		for (int k = 0; k< arcsHighestToLowest.size(); k++){  //listing all quartets in sequence
			ArcRecord arcR = (ArcRecord)arcsHighestToLowest.elementAt(k);
			//Show only the introgressed node's record to make sure each quartet is represented once each
			if ((arcR.storedAtNode == arcR.receivingNode) && showableArc(arcR, cladeFocusNode, tipFocusNode, false, false) && myTree.isAncestor(contextCladeForDrawing, arcR.forkNode)) {
				msb.append(arcR.toString() + "\n");
			}
		}
		return msb.toString();
	}

	/*_________________________________________________*/
	protected ArcRecord ordinalArcShown(){
		if (ordinalShown<0  || myTree == null){
			return null;
		}
		if (ordinalShown<arcsHighestToLowest.size()){
			ArcRecord arcR = (ArcRecord)arcsHighestToLowest.elementAt(ordinalShown);
			return arcR;
		}
		return null;
	}
	public int getHighestOrdinal(){
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return -1;
		int countShowable = 0;
		int countTotal = 0;
		ArcRecord arcR = (ArcRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!
		int cladeFocusNode =getFocalClade();
		int tipFocusNode = getFocalTip();

		while (arcR != null){
			if (showableArc(arcR, cladeFocusNode, tipFocusNode, false, false, true))
				countShowable++;

			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				arcR = (ArcRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				arcR = null;
		}
		return countShowable-1;
	}
	protected ArcRecord getOrdinalArc(Vector alarms, int ordinal){
		if (alarms == null || alarms.size() == 0)
			return null;
		int countShowable = 0;
		int countTotal = 0;
		ArcRecord arcR = (ArcRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!
		int cladeFocusNode = getFocalClade();
		int tipFocusNode = getFocalTip();
		while (arcR != null){
			if (showableArc(arcR, cladeFocusNode, tipFocusNode, false, false, true)){
				if (countShowable == ordinal) {
					return arcR;
				}
				countShowable++;
			}
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				arcR = (ArcRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				arcR = null;
		}
		return null;
	}

	/*_________________________________________________*/
	public void showAll(){
		ordinalShown = -1;
		resetSelectSubmenu();
		treeDisplay.repaint();
	}
	public void nextHigher(){
		if (ordinalShown <= 0)
			return;
		ordinalShown--;
		resetSelectSubmenu();
		treeDisplay.repaint();
	}
	public void nextLower(){
		if (ordinalShown >=getHighestOrdinal())
			return;
		ordinalShown++;
		resetSelectSubmenu();
		treeDisplay.repaint();

	}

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
	public void insertElementInDescendingOrder(Vector v, ArcRecord hd) {
		if (hd==null) {
			MesquiteMessage.warnProgrammer("null object added to Vector " + v);
			MesquiteMessage.printStackTrace();
			return;
		}
		if (v == null){
			MesquiteMessage.warnProgrammer("no Vector in ArcOperator");
			return;
		}
		for (int i = 0; i<v.size(); i++){
			Object obj = v.elementAt(i);
			if (obj instanceof ArcRecord){
				ArcRecord hoi = (ArcRecord)obj;
				if (hd.getSignalLevel()>hoi.getSignalLevel()) {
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
	protected ColorDistribution colorBlack = new ColorDistribution(Color.black);
	protected ColorDistribution colorVVLGray = new ColorDistribution(ColorDistribution.veryVeryLightGray);
	protected Color violet = ColorDistribution.colorFromHex("#a540ff");  //"#8d02f9"
	protected ColorDistribution colorArc = new ColorDistribution(ColorDistribution.colorFromHex("#a090ff"));
	protected ObjectArray signalArcs = new ObjectArray(8); //This is called "alarm" rather than "significant" because there might or might not be a statistical test. These are the ones strong enough to show
	protected Object2DArray highestArcToOtherNode = new Object2DArray(8, 8);
	protected Double2DArray highestToOtherNode = new Double2DArray(8, 8);
	protected Double2DArray highestToOtherNodeAncMax = new Double2DArray(8, 8);
	protected Integer2DArray highestToOtherPolarity = new Integer2DArray(8,8);
	protected boolean ready = false;
	/* ................................................................................................................. */
	protected int[] terminalNodes;
	protected boolean calculationPending = false;
	protected int totalValidSets = 0;
	protected int numCompleted = 0;
	protected int allSetsOfIncluded = 0;
	protected int[] currentFocals = null;

	/* ##################################################################################################################. */
	void OOOOOOOOOOOOOOO___CALC___OOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find doCalcs in Outline view in Eclipse
	}

	/* ##################################################################################################################. */
	public abstract void doCalcs();

	/* ................................................................................................................. */
	public void setTree(Tree tree) {
		if (ignoreSetTree)
			return;

		myTree = (MesquiteTree)tree;
		if (turnedOff)
			return;
		terminalNodes = myTree.getTerminalNodes(myTree.getRoot());
		cladeFocussedDisplay = usesFocalClade() && ArcUtils.anyDesignatedNodes(myTree, focalCladeNR);
		tipFocussedDisplay = usesFocalTip() &&  ArcUtils.anyDesignatedNodes(myTree, focalTipNR);
		calculationsStale = true;
		refresh();
	}

	/* ##################################################################################################################. */
	void OOOOOO___DRAWING___OOOOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}
	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		int fullW = treeDrawing.getTreeDisplay().getField().width;
		int fullH = treeDrawing.getTreeDisplay().getField().height;
		borders.minimalHeightFromTips = (int)(longestArc/1.3);
		if (longestArc>fullW/6 || longestArc>fullH/6)
			borders.minimalHeightFromTips = (int)(longestArc/1.5);
		else if (longestArc>fullW/3 || longestArc>fullH/3)
			borders.minimalHeightFromTips = (int)(longestArc/2);
		return borders;
	}


	protected double colorContrast(double strength){
		if (colorContrast == 0)
			return 1.0;
		if (colorContrast == 1)
			return Math.sqrt(strength);
		if (colorContrast == 2)
			return strength;
		if (colorContrast == 3)
			return strength*strength;
		if (colorContrast == 4)
			return strength*strength*strength;
		if (colorContrast == 5)
			return strength*strength*strength*strength*strength;
		return Math.pow(strength, 20);
	}
	protected double widthContrast(double strength){
		if (widthContrast == 0)
			return 1.0;
		else if (widthContrast == 1)
			return strength;
		else if (widthContrast == 2)
			return strength*strength;
		else if (widthContrast == 3)
			return strength*strength*strength;
		else if (widthContrast == 4)
			return strength*strength*strength*strength;
		else if (widthContrast == 5)
			return strength*strength*strength*strength*strength*strength;

		return Math.pow(strength, 20);
	}

	/*.................................................................................................................*/
	public   void assessMinMaxSignal(Tree tree, int node, MesquiteNumber min, MesquiteNumber max, boolean global, int cladeFocusNode, int tipFocusNode) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			assessMinMaxSignal(tree, d, min, max, global, cladeFocusNode, tipFocusNode);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		updateLowestShowableSignal(node, min, global,  cladeFocusNode,  tipFocusNode);
		updateHighestSignal(node, max, global,  cladeFocusNode,  tipFocusNode);
	}

	
	protected boolean showableArc(ArcRecord arcR, int cladeFocusNode, int tipFocusNode, boolean global, boolean countCladeContext){
		return showableArc(arcR,cladeFocusNode, tipFocusNode, global, countCladeContext, !scaleToGlobal);
	}
	protected boolean showableArc(ArcRecord arcR, int cladeFocusNode, int tipFocusNode, boolean global, boolean countCladeContext, boolean pureDisplayContext){
		if (!arcR.hasAcceptableSignal())
			return false;
		//pureDisplayContext disables global and countClade context
		if (pureDisplayContext){
			if (usesHidden() && (ArcUtils.isDesignatedNode(myTree, arcR.receivingNode, hiddenNR) || ArcUtils.isDesignatedNode(myTree,arcR.donatingNode, hiddenNR)))
				return false;
			if (canDistinguishPolarized() && !showUnpolarized && arcR.conclusion == ArcRecord.introgressionUnpolarized)
				return false;
			if (canDistinguishPolarized() && !showPolarized && arcR.conclusion == ArcRecord.introgressionPolarized)
				return false;
			if (canDistinguishBidirectional() && !showBidirectional && arcR.conclusion == ArcRecord.introgressionBidirectional)
				return false;
			if (canDistinguishGhost() && !showGhost && arcR.conclusion == ArcRecord.ghostIntrogression)
				return false;
			global= false;
			countCladeContext = false;
		}
		//If global count, then all 
		if (global)
			return true;

		if (tipFocussedDisplay && !countCladeContext){  //if countCladeContext, we don't focus only on quartets involved the focal tip regardless
			if (arcR.receivingNode != tipFocusNode && arcR.donatingNode != tipFocusNode)
				return false;
		}
		if (cladeFocussedDisplay) {
			boolean introgressedInClade = myTree.isAncestor(cladeFocusNode, arcR.receivingNode);
			boolean donatingInClade = myTree.isAncestor(cladeFocusNode, arcR.donatingNode);
			if (!introgressedInClade && !donatingInClade)
				return false;
			if (restrictArcsWithinFocalClade){
				if (!introgressedInClade || !donatingInClade)
					return false;
			}
		}
		return true;
	}

	protected void updateLowestShowableSignal(int node, MesquiteNumber value, boolean global, int cladeFocusNode, int tipFocusNode){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)signalArcs.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			ArcRecord arcR = (ArcRecord)alarms.elementAt(k);
			if (showableArc(arcR, cladeFocusNode, tipFocusNode, global, false))
				value.setMeIfIAmMoreThan(arcR.getSignalLevel());  //find highestAlarm at node
		}
	}
	protected void updateHighestSignal(int node, MesquiteNumber value, boolean global, int cladeFocusNode, int tipFocusNode){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)signalArcs.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			ArcRecord arcR = (ArcRecord)alarms.elementAt(k);
			if (showableArc(arcR, cladeFocusNode, tipFocusNode, global, false))
				value.setMeIfIAmLessThan(arcR.getSignalLevel());  //find highestAlarm at node
		}
	}
	MesquiteNumber tempMN = new MesquiteNumber(); 
	protected double getHighestSignalAtNode(int node, boolean global, int cladeFocusNode, int tipFocusNode){
		//find highest alarm among quartets at this node
		tempMN.setValue(0);
		updateHighestSignal(node, tempMN, global, cladeFocusNode, tipFocusNode);
		return tempMN.getDoubleValue();
	}


	/*.................................................................................................................*/
	public   void drawSignalOnTreeBranches(Tree tree, int node, Graphics g, MesquiteNumber minAlarm, MesquiteNumber maxAlarm, int cladeFocusNode, int tipFocusNode) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawSignalOnTreeBranches(tree, d, g, minAlarm, maxAlarm, cladeFocusNode, tipFocusNode);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		//for strength of color, use alarm as proportion of highest alarm among similar nodes
		ColorDistribution c = null;
		double alarm = getHighestSignalAtNode(node, false,  cladeFocusNode,  tipFocusNode);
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
	public int drawArc(Tree tree, int node, Graphics g, ArcRecord arcR) {
		int desc = 0;
		if (arcR instanceof ArcQuartetRecord) {
			ArcQuartetRecord quartetRecord = (ArcQuartetRecord)arcR;
			if (quartetRecord.sittingNode == node) 
				desc = 1;
		}
		if (arcR.outgroupNode == node || arcR.donatingNode == node || arcR.receivingNode == node)
			desc = 1;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			desc += drawArc(tree, d, g, arcR);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return desc;
		//for strength of color, use alarm as proportion of highest alarm among similar nodes
		ColorDistribution c = colorVVLGray;

		if (desc>0 && desc<4)
			c = colorArc;
		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, c, g);	
		return desc;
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
				Vector alarms = (Vector)signalArcs.getValue(layerHighlightNode); //look only at alarming quartets of highlighted node
				if (alarms == null) {
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
					return;
				}
				MesquiteNumber maxAtNode = new MesquiteNumber();
				for (int k = 0; k<alarms.size(); k++){
					ArcRecord arcR = (ArcRecord)alarms.elementAt(k);
					//determine if this arc includes this terminal node as a participant
					if (arcR.receivingNode == node && withinHighlight) 
						maxAtNode.setMeIfIAmLessThan(arcR.getSignalLevel());
					else if (arcR instanceof ArcQuartetRecord) {
						ArcQuartetRecord quartetRecord = (ArcQuartetRecord)arcR;
						if (nodeOfTaxon(quartetRecord.focalTaxa[1])== node && !withinHighlight) 
							maxAtNode.setMeIfIAmLessThan(arcR.getSignalLevel());
					}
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
		int cladeFocusNode = getFocalClade();
		int tipFocusNode = getFocalTip();
		highestToOtherNode.resetSize(myTree.getNumNodeSpaces(), myTree.getNumNodeSpaces());
		highestToOtherNodeAncMax.resetSize(myTree.getNumNodeSpaces(), myTree.getNumNodeSpaces());
		highestArcToOtherNode.resetSize(myTree.getNumNodeSpaces(), myTree.getNumNodeSpaces());
		highestToOtherPolarity.resetSize(myTree.getNumNodeSpaces(), myTree.getNumNodeSpaces());
		resultsShown = false;
		visibleArcsMessage = "";
		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();

		boolean drawSomething = !calculationPending && !calculationsStale && signalArcs != null;
		drawSomething  = drawSomething && (!cladeFocussedDisplay || (!usesOutgroups() || (!ArcUtils.isDesignatedNode(myTree, cladeFocusNode, outgroupNR) && !ArcUtils.allDesignated((MesquiteTree)tree, cladeFocusNode, outgroupNR))));
		drawSomething  = drawSomething && (!tipFocussedDisplay || (!usesOutgroups() ||  (!ArcUtils.isDesignatedNode(myTree, tipFocusNode, outgroupNR))));

		if (drawSomething){

			//################################################  ASSESSING MIN MAX  ################################################
			// Find the minimum and maximum alarm levels
			MesquiteNumber minAlarmGlobal = new MesquiteNumber();  //Over the whole 
			MesquiteNumber maxAlarmGlobal = new MesquiteNumber();
			assessMinMaxSignal(tree, tree.getRoot(), minAlarmGlobal, maxAlarmGlobal, !rescaleWidthsWithinClade, cladeFocusNode, tipFocusNode);
			MesquiteNumber minAlarmContextClade = null;
			MesquiteNumber maxAlarmContextClade = null;

			int contextCladeForDrawing = drawnRoot;
			if (cladeFocussedDisplay) {
				//if the cladeFocusNode is not contained inside the drawn clade, the drawnRoot must stay the same
				if (tree.isAncestor(drawnRoot, cladeFocusNode))
					contextCladeForDrawing = cladeFocusNode;
				minAlarmContextClade = new MesquiteNumber();
				maxAlarmContextClade = new MesquiteNumber();
				assessMinMaxSignal(tree, cladeFocusNode, minAlarmContextClade, maxAlarmContextClade, false, cladeFocusNode, tipFocusNode);
			}
			else {
				minAlarmContextClade = minAlarmGlobal;
				maxAlarmContextClade = maxAlarmGlobal;
			}


			//################################################  DRAW ARCS & SPOTS  ################################################
			if (ordinalShown >= 0) {	//>>>>>>>>>>>>>>>>  SHOWING ORDINALS WITHIN THIS CONTEXT  <<<<<<<<<<<<<<<<<<<

				ArcRecord arcR = getOrdinalArc(arcsHighestToLowest, ordinalShown);
				if (arcR != null) {
					drawArc(tree, contextCladeForDrawing, g, arcR);

					double alarm = arcR.getSignalLevel();
					double aD = alarm/maxAlarmGlobal.getDoubleValue();
					if (scaleToSpecified)
						aD= alarm/specifiedScale;
					Color cc = g.getColor();
					if (tree.nodeExists(arcR.outgroupNode)){
						ArcUtils.spotAtNode(treeDisplay, arcR.outgroupNode, violet, g, 0.7);
						ArcUtils.spotAtNode(treeDisplay, arcR.outgroupNode, violet, g, 0.5);
					}
					if (arcR instanceof ArcQuartetRecord){
						ArcQuartetRecord quartetRecord = (ArcQuartetRecord)arcR;
						if (tree.nodeExists(quartetRecord.sittingNode)){
							ArcUtils.spotAtNode(treeDisplay, quartetRecord.sittingNode, Color.blue, g, 0.7);
							ArcUtils.spotAtNode(treeDisplay, quartetRecord.sittingNode, Color.white, g, 0.5);
						}

						if (!tree.nodeExists(arcR.outgroupNode) || !tree.nodeExists(quartetRecord.sittingNode)) {
							for (int i = 0; i<quartetRecord.focalTaxa.length; i++){
								int node = nodeOfTaxon(quartetRecord.focalTaxa[i]);
								if (tree.nodeExists(node) && node != arcR.outgroupNode && node != quartetRecord.sittingNode && node != arcR.receivingNode && node != arcR.donatingNode){
									ArcUtils.spotAtNode(treeDisplay, node, arcR.getColor(), g, 0.7);
									ArcUtils.spotAtNode(treeDisplay, node, arcR.getColor(), g, 0.5);
								}
							}
						}
					}

					if (arcR.conclusion == ArcRecord.ghostIntrogression) {
						ArcUtils.spotAtNode(treeDisplay, arcR.receivingNode, arcR.getColor(), g, aD);
						ArcUtils.triangleAtNode(treeDisplay, arcR.receivingNode, arcR.getColor(), 1.4*aD, g, true);
					}
					else {
						if (arcR.conclusion == ArcRecord.introgressionPolarized) {
							ArcUtils.triangleAtNode(treeDisplay, arcR.receivingNode, arcR.getColor(), 1.8*widthContrast(aD), g, true);
							ArcUtils.triangleAtNode(treeDisplay, arcR.donatingNode, arcR.getColor(), 1.8*widthContrast(aD), g, false);
						}
						if (aD>1) {
							g.setColor(arcR.getOverflowColor());
							aD = 1.0;
						}
						else
							g.setColor(arcR.getColor());
						ArcUtils.drawArcNodeToNode( g, treeDisplay,arcR.donatingNode, arcR.receivingNode, edgeWidth*2*widthContrast(aD), 0.3F);
					}
					visibleArcsMessage = arcR.getOrdinalMessage(ordinalShown);
					g.setColor(cc);
					resetLegend(null, false, false);
				}

			}
			else {	//>>>>>>>>>>>>>>>>  SHOWING ALL ARCS FOR CONTEXT  <<<<<<<<<<<<<<<<<<<
				//################################################  COLOUR BRANCHES  ################################################
				drawSignalOnTreeBranches(tree, contextCladeForDrawing, g, minAlarmGlobal, maxAlarmGlobal, cladeFocusNode, tipFocusNode);

				Color cc = g.getColor();
				int numAlarmsInContext = 0;
				Vector passingArcs = new Vector();
				highestToOtherNode.zeroArray();
				highestToOtherPolarity.zeroArray(); // 0 no polarity; -1 incoming; 1 outgoing; 2 both
				highestArcToOtherNode.zeroArray();

				// @@@@@@@@@@@@@@@@@@@@@@@@  ASSESSING TERMINAL BY TERMINAL NODE @@@@@@@@@@@@@@@@@@@@@
				for (int i = 0; i< numTerminals(); i++){  //show all highest arcs
					int thisTerminalNode = terminalNodes[i];
					if (tree.isAncestor(contextCladeForDrawing, thisTerminalNode)) {
						Vector alarms = (Vector)signalArcs.getValue(thisTerminalNode); //look only at alarming quartets of terminal node i
						if (alarms != null) {

							//******************* AMONG ARCS SHARING SAME DONATING+RECEIVING, FIND HIGHEST SIGNAL. WILL DRAW ONLY THAT ONE *********************
							//highestToOtherNode.zeroArray();
							//highestToOtherPolarity.zeroArray(); // 0 no polarity; -1 incoming; 1 outgoing; 2 both
							for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
								ArcRecord arcR = (ArcRecord)alarms.elementAt(k);
								g.setColor(arcR.getColor());
								if (showableArc(arcR, cladeFocusNode, tipFocusNode, false, false, true)){
									/* Counting total signals in context is complex, because a signal could be counted twice
										if both donating and receiving are within the visible context, but we can't simply divide by 2,
										because some have only donating or receiving witin the visible context. Thus, need to keep track of quartet identities already counted.
										Therefore here we simply keep vector of all passing quartets, and later filter, and then count.
									 */
									passingArcs.addElement(arcR);
									boolean polarized = (arcR.conclusion == ArcRecord.introgressionPolarized);
									if (arcR.conclusion == ArcRecord.ghostIntrogression) {
										double aDWidth;
										if (rescaleWidthsWithinClade)
											aDWidth = arcR.getSignalLevel()/maxAlarmContextClade.getDoubleValue();
										else
											aDWidth = arcR.getSignalLevel()/maxAlarmGlobal.getDoubleValue();
										ArcUtils.spotAtNode(treeDisplay, arcR.receivingNode, arcR.ghostColor, g, aDWidth);
										ArcUtils.triangleAtNode(treeDisplay, arcR.receivingNode, arcR.ghostColor, 1.4*aDWidth, g, true);
									}
									else if (arcR.receivingNode == thisTerminalNode){
										double currentHigh = highestToOtherNode.getValue(thisTerminalNode, arcR.donatingNode);
										if (currentHigh < arcR.getSignalLevel()){

											highestToOtherNode.setValue(thisTerminalNode, arcR.donatingNode, arcR.getSignalLevel());
											highestArcToOtherNode.setValue(thisTerminalNode, arcR.donatingNode, arcR.getClone());
											if (polarized) highestToOtherPolarity.setValue(thisTerminalNode, arcR.donatingNode, -1);  //wrt donating node, it's treated as incoming

										} 
										else if (currentHigh == arcR.getSignalLevel()){
											int currentPolarity = highestToOtherPolarity.getValue(thisTerminalNode, arcR.donatingNode);
											if (currentPolarity == 1 && polarized)
												highestToOtherPolarity.setValue(thisTerminalNode, arcR.donatingNode, 2);  //wrt donating node, it's treated as incoming
										}
									}
									else if (arcR.donatingNode == thisTerminalNode){
										double currentHigh = highestToOtherNode.getValue(thisTerminalNode, arcR.receivingNode);
										if (currentHigh < arcR.getSignalLevel()){
											highestToOtherNode.setValue(thisTerminalNode, arcR.receivingNode, arcR.getSignalLevel());
											highestArcToOtherNode.setValue(thisTerminalNode, arcR.receivingNode, arcR.getClone());
											if (polarized) highestToOtherPolarity.setValue(thisTerminalNode, arcR.receivingNode, 1);  //wrt introgressed node, it's treated as outgoing
										}
										else if (currentHigh == arcR.getSignalLevel()){
											int currentPolarity = highestToOtherPolarity.getValue(thisTerminalNode, arcR.receivingNode);
											if (currentPolarity == 1 && polarized)
												highestToOtherPolarity.setValue(thisTerminalNode, arcR.receivingNode, 2);  //wrt donating node, it's treated as incoming
										}
									}
								}
							}

						}
					}
				}

				//Debugg.errln("###DRAWING NOW###");
				// @@@@@@@@@@@@@@@@@@@@@@@@@ NOW DRAWING @@@@@@@@@@@@@@@@@@@@@@@@@@@@@
				if (!fallToAncestor){ //******************* DRAW THE ARCS TIP TO TIP *********************
					for (int i = 0; i< numTerminals(); i++){  //show all highest arcs
						int thisTerminalNode = terminalNodes[i];

						for (int k = 0; k < highestToOtherNode.getSizeT(); k++){
							double alarm = highestToOtherNode.getValue(thisTerminalNode, k);
							int polarity = highestToOtherPolarity.getValue(thisTerminalNode, k);
							ArcRecord highestArcR = (ArcRecord)highestArcToOtherNode.getValue(thisTerminalNode, k);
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
								Color useColor = ColorDistribution.aquamarine;
								if (highestArcR != null)
									useColor = highestArcR.getColor();
								g.setColor(useColor);
								if (scaleToSpecified){
									aDColor= alarm/specifiedScale;
									if (aDColor>1){
										aDColor = 1;
										if (highestArcR != null)
											g.setColor(highestArcR.getOverflowColor());
										else
											g.setColor(Color.gray);
									}
								}
								ArcUtils.drawArcNodeToNode( g, treeDisplay, terminalNodes[i], k, edgeWidth*2*widthContrast(aDWidth), (float)(colorContrast(aDColor)*0.3));
								if (polarity == -1 || polarity == 2) 
									ArcUtils.triangleAtNode(treeDisplay,  terminalNodes[i], useColor, 1.6*aDWidth, g, true);  //widthContrast
								if (polarity ==1 || polarity == 2) {
									ArcUtils.triangleAtNode(treeDisplay,terminalNodes[i], useColor, 1.6*aDWidth, g, false);
								}


								if (scaleToSpecified)
									g.setColor(ColorDistribution.aquamarine);
							}
						}
					}
				}
				else {//******************* DRAW THE ARCS COLLAPSED TO ANCESTORS *********************
					/* Collapse signals to MRCA of group of signals */
					highestToOtherNodeAncMax.zeroArray();
					for (int i = 0; i< numTerminals(); i++)
						collapseToAncestorsViewing((MesquiteTree)tree, drawnRoot, highestToOtherNode, terminalNodes[i]);
					for (int node = 0; node<tree.getNumNodeSpaces(); node++)
						collapseToAncestorsViewed((MesquiteTree)tree, drawnRoot, highestToOtherNode, node);
					for (int node = 0; node<tree.getNumNodeSpaces(); node++)
						collapseToAncestorsViewing((MesquiteTree)tree, drawnRoot, highestToOtherNode, node);
					/* The following code is first attempt to collapse only those with non-significant differences in imbalance with highest. 
					 * This ends up being super conservative; almost no collapses happen. *
						int vNode = 12;
						String w;
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("*********\n0—viewing " + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("0—viewed " + w);
						}
						for (int i = 0; i< numTerminals(); i++)
							recordCladeMaxToAncestorsViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, terminalNodes[i]);
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("1—rec viewing" + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("1—rec viewed" + w);
						}
						for (int node = 0; node<tree.getNumNodeSpaces(); node++)
							recordCladeMaxToAncestorsViewed((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, node);
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("2—rec viewing" + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("2—rec viewed" + w);
						}
						for (int node = 0; node<tree.getNumNodeSpaces(); node++)
							recordCladeMaxToAncestorsViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, node);
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("3—rec viewing" + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("3—rec viewed" + w);
						}

						for (int i = 0; i< numTerminals(); i++)
							collapseRecordToAncestorsViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, terminalNodes[i]);
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("4—col viewing" + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("4—col viewed" + w);
						}
						for (int node = 0; node<tree.getNumNodeSpaces(); node++)
							collapseRecordToAncestorsViewed((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, node);
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("5—col viewing" + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("5—col viewed" + w);
						}
						for (int node = 0; node<tree.getNumNodeSpaces(); node++)
							collapseRecordToAncestorsViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, node);
						if (verbose){
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, true);
							Debugg.errln("6—col viewing" + w);
							w = writeHQTONViewing((MesquiteTree)tree, drawnRoot, highestQuartetToOtherNode, vNode, false);
							Debugg.errln("6—col viewed" + w);
						}

						for (int node1 = 0; node1<tree.getNumNodeSpaces(); node1++)
							for (int node2 = 0; node2<tree.getNumNodeSpaces(); node2++) {
								ArcRecord aqr = getHighestQuartet(highestQuartetToOtherNode, node1, node2);
								if (aqr == null)
									highestToOtherNode.setValue(node1, node2, 0);
								else
									highestToOtherNode.setValue(node1, node2, aqr.getPValueNegLog10());
							}
					}
					 */
					double maxAlarm = highestToOtherNodeAncMax.maximum();
					if (maxAlarm > 0)
						for (int node = 0; node<tree.getNumNodeSpaces(); node++){  //show all highest arcs
							if (tree.isAncestor(drawnRoot, node)){
								//******************* NOW DRAW THE ARCS *********************
								for (int k = 0; k < highestToOtherNode.getSizeT(); k++){
									if (tree.isAncestor(drawnRoot, k)){
										double alarmMin = highestToOtherNode.getValue(node, k);
										double alarmMax = highestToOtherNodeAncMax.getValue(node, k);
										ArcRecord highestArcR = (ArcRecord)highestArcToOtherNode.getValue(node, k);
										if (alarmMin > 0.0) {
											double aDWidthMin = 0;
											double aDWidthMax = 0;
											if (scaleToSpecified){
												aDWidthMin= alarmMin/specifiedScale;
												if (aDWidthMin >1)
													aDWidthMin = 1;
												aDWidthMax= alarmMax/specifiedScale;
												if (aDWidthMax >1)
													aDWidthMax = 1;
											}
											else {
												aDWidthMin = alarmMin/maxAlarm;
												aDWidthMax = alarmMax/maxAlarm;
											}
											double aDColor = alarmMax/maxAlarm;
											Color colorArc = ColorDistribution.aquamarine;
											if (highestArcR != null) {
												colorArc = highestArcR.getColor();
												if (tree.nodeIsInternal(node) || tree.nodeIsInternal(k))
													colorArc = highestArcR.collapseColor;
											}
											else
												colorArc = ColorDistribution.strongGreen;

											if (scaleToSpecified){
												aDColor= alarmMin/specifiedScale;
												if (aDColor>1)
													aDColor = 1;
											}
											g.setColor(colorArc);
											ArcUtils.drawArcNodeToNode( g, treeDisplay, node, k, edgeWidth*2*widthContrast(aDWidthMax), (float)(colorContrast(aDColor)*0.3));
											ArcUtils.drawArcNodeToNode( g, treeDisplay, node, k, edgeWidth*2*widthContrast(aDWidthMin), (float)(colorContrast(aDColor)*0.3));

										}
									}
								}
							}
						}
				}


				// @@@@@@@@@@@@@@@@@@@@@@@@@@@@@ FINISHED DRAWING @@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
				//>>>>>>>>>>>>>>>>  PREPARE LEGEND NOTES  <<<<<<<<<<<<<<<<<<<
				if (passingArcs.size() > 0 && (tipFocussedDisplay || cladeFocussedDisplay)){
					for (int ip = 0; ip<passingArcs.size(); ip++){
						numAlarmsInContext++; 
						ArcRecord arcR = (ArcRecord)passingArcs.elementAt(ip);
						long id = arcR.ID;
						for (int k = passingArcs.size()-1; k>ip; k--){
							ArcRecord arcRK = (ArcRecord)passingArcs.elementAt(k);
							if (arcRK.ID == id) {
								passingArcs.removeElementAt(k);
							}
						}
					}
					visibleArcsMessage = Integer.toString(numAlarmsInContext) + " show a threshold-passing signal in the chosen context (focusing on";
					if (tipFocussedDisplay){
						visibleArcsMessage += " taxon " + tree.getTaxa().getTaxonName(taxonOfNode(tipFocusNode));
						if (cladeFocussedDisplay)
							visibleArcsMessage += " and";
					}
					if (cladeFocussedDisplay)
						visibleArcsMessage += " clade of orange spot";
					visibleArcsMessage += ")";
				}

				g.setColor(cc);
				resetLegend(null, false, false);
			}
		}
	}
	/* ................................................................................................................. */
	public int getCountAcceptableSignals(){
		int count = 0;
		for (int i=0; i<arcsHighestToLowest.size(); i++) {
			ArcRecord arcR = (ArcRecord)arcsHighestToLowest.elementAt(i);
			if (arcR != null && arcR.hasAcceptableSignal()){
				count++;
			}
		}
		return count;
	}

	/* ................................................................................................................. */

	class MinMaxSignal {
		double min, max;
		public MinMaxSignal(double mn, double mx){
			this.min = mn; this.max = mx;
		}
	}
	protected MinMaxSignal collapseToAncestorsViewing(MesquiteTree tree, int node, Double2DArray highestToOtherNode, int viewingNode){
		double fromViewToHere = highestToOtherNode.getValue(viewingNode, node);
		if (tree.nodeIsTerminal(node)){
			highestToOtherNodeAncMax.setValue(viewingNode, node, fromViewToHere);
			return new MinMaxSignal(fromViewToHere, fromViewToHere);
		}
		if (fromViewToHere>ancestorCollapseThreshold)
			return new MinMaxSignal(fromViewToHere, highestToOtherNodeAncMax.getValue(viewingNode, node));

		double cladeMin = MesquiteDouble.unassigned;
		double cladeMax = MesquiteDouble.unassigned;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			MinMaxSignal mmD = collapseToAncestorsViewing(tree, d, highestToOtherNode, viewingNode);
			cladeMin = MesquiteDouble.minimum(mmD.min, cladeMin);
			cladeMax = MesquiteDouble.maximum(mmD.max, cladeMax);
		}
		if (cladeMin>ancestorCollapseThreshold && MesquiteDouble.isCombinable(cladeMin)){
			//zap daughters since moved to here
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
				highestToOtherNode.setValue(viewingNode, d, 0);
				highestToOtherNodeAncMax.setValue(viewingNode, d, 0);
			}
		}
		highestToOtherNode.setValue(viewingNode, node, cladeMin);
		highestToOtherNodeAncMax.setValue(viewingNode, node, cladeMax);

		return new MinMaxSignal(cladeMin, cladeMax);
	}
	protected MinMaxSignal collapseToAncestorsViewed(MesquiteTree tree, int node, Double2DArray highestToOtherNode, int viewedNode){
		double fromViewToHere = highestToOtherNode.getValue(node, viewedNode);
		if (tree.nodeIsTerminal(node)){
			highestToOtherNodeAncMax.setValue(node, viewedNode, fromViewToHere);
			return new MinMaxSignal(fromViewToHere, fromViewToHere);
		}
		if (fromViewToHere>ancestorCollapseThreshold)
			return new MinMaxSignal(fromViewToHere, highestToOtherNodeAncMax.getValue(node, viewedNode));

		double cladeMin = MesquiteDouble.unassigned;
		double cladeMax = MesquiteDouble.unassigned;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			MinMaxSignal mmD = collapseToAncestorsViewed(tree, d, highestToOtherNode, viewedNode);
			cladeMin = MesquiteDouble.minimum(mmD.min, cladeMin);
			cladeMax = MesquiteDouble.maximum(mmD.max, cladeMax);
		}
		if (cladeMin>ancestorCollapseThreshold && MesquiteDouble.isCombinable(cladeMin)){
			//zap daughters since moved to here
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
				highestToOtherNode.setValue(d, viewedNode, 0);
				highestToOtherNodeAncMax.setValue(d, viewedNode, 0);
			}
		}
		highestToOtherNode.setValue(node, viewedNode, cladeMin);
		highestToOtherNodeAncMax.setValue(node, viewedNode, cladeMax);

		return new MinMaxSignal(cladeMin, cladeMax);
	}
	/*

	protected double collapseToAncestorsViewed(MesquiteTree tree, int node, Double2DArray highestToOtherNode, int viewedNode){
		double fromHereToView = highestToOtherNode.getValue(node, viewedNode);
		int reportNode = -1;
		if (tree.nodeIsTerminal(node) || fromHereToView>ancestorCollapseThreshold){
			if (viewedNode == reportNode)
				Debugg.errln("term " + node + ", " + reportNode + " " +  fromHereToView);
			return fromHereToView;
		}

		double cladeMin = MesquiteDouble.unassigned;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			double dcladeMin = collapseToAncestorsViewed(tree, d, highestToOtherNode, viewedNode);
			cladeMin = MesquiteDouble.minimum(dcladeMin, cladeMin);
		}
		if (viewedNode == reportNode)
			Debugg.errln("cladeMin " + node + ", " + reportNode + " " +  cladeMin);

		if (cladeMin>ancestorCollapseThreshold && MesquiteDouble.isCombinable(cladeMin)){
			//zap daughters since moved to here
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
				highestToOtherNode.setValue(d, viewedNode, 0);
			}
		}
		highestToOtherNode.setValue(node, viewedNode, cladeMin);
		return cladeMin;
	}
	/* ................................................................................................................. */


	protected ArcRecord recordCladeMaxToAncestorsViewing(MesquiteTree tree, int node, Object2DArray highestArcToOtherNode, int viewingNode){
		if (tree.nodeIsTerminal(node)){
			ArcRecord arcR = getHighestArc(highestArcToOtherNode, viewingNode, node);
			if (arcR == null)
				return null;
			return arcR.getClone();
		}
		double max = 0;
		ArcRecord maxRecord = null;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			ArcRecord arcR = recordCladeMaxToAncestorsViewing(tree, d, highestArcToOtherNode, viewingNode);
			if (arcR != null && arcR.getSignalLevel() > max){
				max = arcR.getSignalLevel();
				maxRecord = arcR; //links to same arc record stored at ancestors
			}
		}
		if (maxRecord != null){
			maxRecord = maxRecord.getClone();
			moveArc(maxRecord, node, viewingNode);
		}
		highestArcToOtherNode.setValue(viewingNode, node, maxRecord);
		return maxRecord;
	}
	protected ArcRecord recordCladeMaxToAncestorsViewed(MesquiteTree tree, int node, Object2DArray highestArcToOtherNode, int viewedNode){
		if (tree.nodeIsTerminal(node)){
			ArcRecord arcR = getHighestArc(highestArcToOtherNode, node, viewedNode);
			if (arcR == null)
				return null;
			return arcR.getClone();
		}
		double max = 0;
		ArcRecord maxRecord = null;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			ArcRecord dArcR = recordCladeMaxToAncestorsViewed(tree, d, highestArcToOtherNode, viewedNode);
			if (dArcR != null && dArcR.getSignalLevel() > max){
				max = dArcR.getSignalLevel();
				maxRecord = dArcR;//links to same arc record stored at ancestors
			}
		}
		if (maxRecord != null){
			maxRecord = maxRecord.getClone();
			moveArc(maxRecord, node, viewedNode);
		}
		highestArcToOtherNode.setValue(node, viewedNode, maxRecord);
		return maxRecord;
	}



	/*We know the most extreme quartet record in each clade. Can be collapsed to this clade if all tips close enough.
	 * For such clades, move highestQuartetToOtherNode down to those nodes.
	 * Returns true if collapsed*/
	protected void collapseRecordToAncestorsViewing(MesquiteTree tree, int node, Object2DArray highestArcToOtherNode, int viewingNode){
		if (tree.nodeIsTerminal(node))
			return;
		//On way up, see if can collapse clade here.
		ArcRecord maxAboveNode = getHighestArc(highestArcToOtherNode, viewingNode, node);
		if (maxAboveNode != null){
			//Debugg.errln(">>>>crtavg " +node + " " + viewingNode + " maxAbove " + maxAboveNode);
			if (collapsible(tree, node, viewingNode, true, maxAboveNode)){
				maxAboveNode = maxAboveNode.getClone();
				//Debugg.errln("    ===>>collapsible " +node + " " + viewingNode);
				//viewing node doesn't change. Find which of receiving, donating is NOT the viewingNode, and move it here to node
				moveArc(maxAboveNode, node, viewingNode);
				//Debugg.errln("    >collapsed " +node + " " + maxAboveNode);
				cleanRecords(tree, node, node, viewingNode, true);
				return;
			}
			else {  //not collapsible, so this should be null
				highestArcToOtherNode.setValue(viewingNode, node, null);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			collapseRecordToAncestorsViewing(tree, d, highestArcToOtherNode, viewingNode);
		return;
	}

	protected void collapseRecordToAncestorsViewed(MesquiteTree tree, int node, Object2DArray highestArcToOtherNode, int viewedNode){
		if (tree.nodeIsTerminal(node))
			return;
		//On way up, see if can collapse clade here.
		ArcRecord maxAboveNode = getHighestArc(highestArcToOtherNode, node, viewedNode);
		if (maxAboveNode != null){
			if (collapsible(tree, node, viewedNode, false, maxAboveNode)){
				maxAboveNode = maxAboveNode.getClone();
				//Debugg.errln("    ===>>collapsible " +node + " " + viewedNode);
				//viewing node doesn't change. Find which of receiving, donating is NOT the viewingNode, and move it here to node
				moveArc(maxAboveNode, node, viewedNode);

				//	Debugg.errln("    >collapsed " +node + " " + maxAboveNode);
				cleanRecords(tree, node, node, viewedNode, false);
				return;
			}
			else {  //not collapsible, so this should be null if there's nothing going back the other way
				ArcRecord reverse = getHighestArc(highestArcToOtherNode, viewedNode, node);
				if (reverse == null)
					highestArcToOtherNode.setValue(node, viewedNode, null);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			collapseRecordToAncestorsViewed(tree, d, highestArcToOtherNode, viewedNode);
		return;
	}

	/*
	protected void xcollapseRecordToAncestorsViewed(MesquiteTree tree, int node, Object2DArray highestQuartetToOtherNode, int viewedNode){
		if (tree.nodeIsTerminal(node))
			return;
		//On way up, see if can collapse clade here.
		ArcRecord maxAboveNode = getHighestQuartet(highestQuartetToOtherNode, node, viewedNode);
		if (maxAboveNode != null && collapsible(tree, node, viewedNode, false, maxAboveNode)){
			//viewed node doesn't change. Find which of receiving, donating is NOT the viewedNode, and move it here to node
			maxAboveNode = maxAboveNode.getClone();
			if (maxAboveNode.receivingNode == viewedNode){ //relink to this node
				if (maxAboveNode.storedAtNode == maxAboveNode.donatingNode)
					maxAboveNode.storedAtNode = node;
				maxAboveNode.donatingNode = node;
			}
			else if (maxAboveNode.donatingNode == viewedNode){
				if (maxAboveNode.storedAtNode == maxAboveNode.receivingNode)
					maxAboveNode.storedAtNode = node;
				maxAboveNode.receivingNode = node;
			}
			else
				Debugg.errln("oops at " + node + " " + maxAboveNode + " (viewed)");
			cleanRecords(tree, node, node, viewedNode, false);
			return;
		}
		else //not collapsible, so continue up
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
				collapseRecordToAncestorsViewed(tree, d, highestQuartetToOtherNode, viewedNode);
		return;
	}
	 */
	int countErr = 0;
	ArcRecord getHighestArc(Object2DArray highestArcToOtherNode, int nodeViewing, int nodeViewed){
		ArcRecord arcR = (ArcRecord)highestArcToOtherNode.getValue(nodeViewing,  nodeViewed);
		if (arcR == null)
			return arcR;
		boolean receivingFound = (arcR.receivingNode == nodeViewing || arcR.receivingNode == nodeViewed);
		boolean donatingFound = (arcR.donatingNode == nodeViewing || arcR.donatingNode == nodeViewed);
		if (!donatingFound || ! receivingFound){
			if (countErr++ < 10)
				Debugg.printStackTrace("nVg " + nodeViewing + " nVd " + nodeViewed + " arcReceiving " + arcR.receivingNode + " arcDonating " + arcR.donatingNode);
		}
		return arcR;
	}
	boolean collapsible(MesquiteTree tree, int node, int vNode, boolean viewing, ArcRecord cladeMax){
		if (tree.nodeIsTerminal(node)){
			ArcRecord arcHere = null;
			if (viewing)
				arcHere = getHighestArc(highestArcToOtherNode, vNode, node);
			else
				arcHere = getHighestArc(highestArcToOtherNode, node, vNode);

			boolean closeEnough = closeEnoughToMax(cladeMax, arcHere);
			return closeEnough;
		}
		boolean cladeCollapsible = true;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			boolean dcladeCollapsible = collapsible(tree, d, vNode, viewing, cladeMax);
			cladeCollapsible = cladeCollapsible && dcladeCollapsible;
		}
		return cladeCollapsible;
	}
	void cleanRecords(MesquiteTree tree, int node, int startNode, int vNode, boolean viewing){
		if (node != startNode){
			if (viewing)
				highestArcToOtherNode.setValue(vNode, node, null);
			else
				highestArcToOtherNode.setValue(node, vNode, null);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			cleanRecords(tree, d, startNode, vNode, viewing);
		}
	}
	void moveArc(ArcRecord arcR, int node, int vNode){
		if (arcR.receivingNode == vNode){ 
			if (arcR.storedAtNode == arcR.donatingNode)
				arcR.storedAtNode = node;
			arcR.donatingNode = node;
		}
		else if (arcR.donatingNode == vNode){
			if (arcR.storedAtNode == arcR.receivingNode)
				arcR.storedAtNode = node;
			arcR.receivingNode = node;
		}
		else
			Debugg.errln("oops at " + node + " " + arcR + " (vN) " + vNode);
	}

	protected String writeHArcONViewing(MesquiteTree tree, int node, Object2DArray highestArcToOtherNode, int vNode, boolean viewing){

		ArcRecord archR = null;
		if (viewing)
			archR = getHighestArc(highestArcToOtherNode, vNode, node);
		else
			archR = getHighestArc(highestArcToOtherNode, node, vNode);
		if (tree.nodeIsTerminal(node)){
			String s = "[" + node + ":" + tree.taxonNumberOfNode(node) +"]";
			if (archR != null)
				s += "@" + MesquiteDouble.toStringDigitsSpecified(archR.getSignalLevel(), 2);
			return s;
		}
		String s = "(";
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			s += writeHArcONViewing(tree, d, highestArcToOtherNode, vNode, viewing);
		}
		s += ")" + node;
		if (archR != null)
			s += "@" + MesquiteDouble.toStringDigitsSpecified(archR.getSignalLevel(), 2);
		return s;
	}

	double negLog10Alpha = -Math.log10(0.0001);


	//returns whether prob diff so large is <0.05; not really Fisher's exact because ratio of max is assumed fixed
	boolean maxSigMoreImbalanced(int m1, int m2, int a1, int a2){
		System.err.println("@ msmi 00000 sum "  + (a1+a2));
		if (a1+a2 == 0)
			return false; //because no data
		System.err.println("@ msmi 1111");
		if (m1+m2 == 0) {
			Debugg.errln("ERROR: max not max (a) " + m1  + " " + m2  + " " + a1  + " " + a2);
			return false; //because no data, but bad! Implies max not max
		}
		if (m1<m2){ //calc assums m2 is smaller, so flip tails
			int temp = m1;
			m1 = m2;
			m2 = temp;
			temp = a1;
			a1 = a2;
			a2 = temp;
		}
		System.err.println("@ msmi 22222");
		double propM = m2*1.0/(m1+m2);
		if (propM< a2*1.0/(a1+a2)){
			Debugg.errln("ERROR: max not max (b) " + m1  + " " + m2  + " " + a1  + " " + a2);
			return false; // bad! Implies max not max
		}
		MesquiteBigDecimal mbd = Binomial.rightTailMBD(a1 + a2, a1, propM, true);
		double negLog10P = -mbd.getLog10();
		System.err.println("@ msmi " + negLog10P + " " + negLog10Alpha);
		return negLog10P>negLog10Alpha;
	}
	boolean closeEnoughToMax(ArcRecord max, ArcRecord assessing){
		if (assessing == null)
			return false;
		System.err.println("@ closeEnoughToMax " + assessing + "\n       " + max);
		//For debugging: To bypass test and mimic "any signal", just ask whether assessing not null and negLog >0
		if (false) {
			//	Debugg.errln(">>>>max " +max);
			//	Debugg.errln("   vs assessing " +assessing);
			return assessing != null && assessing.getSignalLevel()>0;
		}
		//if neither donating nor receiving the same, no! (reality check)
		if (max.receivingNode != assessing.receivingNode && max.donatingNode != assessing.donatingNode)
			return false;
		System.err.println("@ closeEnoughToMax 2");
		//check whether assessing discord imbalance is significantly different from the maximum
		if (maxSigMoreImbalanced(max.factors[0], max.factors[1], assessing.factors[0],assessing.factors[1])) {
			return false;
		}
		return true;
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
	protected String visibleArcsMessage;
	protected String previousLegendText = "";
	/*We know ordinal is on because ordinal < 0
	// we know calculations are pending or stale becuase of calculationPending or calculationsState
	// basicLegendMessage tells us what is the calculations.
	 * */
	protected void resetLegend(String specialMessage, boolean force, boolean repaintTreeDisplay){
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
			}		
			legend.setBackground(ColorDistribution.veryVeryLightGray);
		}
		else if (calculationsStale){
			introString += "\n---\nCalculations need to be done. ";
			boolean exDesig = usesExcluded() &&ArcUtils.anyDesignatedNodes(myTree, excludeNR);
			boolean outgroupsDesig = usesOutgroups() && ArcUtils.anyDesignatedNodes(myTree, outgroupNR);
			if (outgroupsDesig)
				scrollString += "The violet spots indicate taxa designated as outgroups. If desired, change this using the Outgroup tool.\n";
			else if (usesOutgroups())
				scrollString += "Designate taxa as outgroups if desired using the Outgroup tool.\n";

			if (exDesig)
				scrollString += "The X's indicate taxa excluded from the calculations. If desired, change this using the Exclude tool.\n";
			else if (usesExcluded())
				scrollString += "Designate excluded taxa using the Exclude tool if desired.\n";
			if (!outgroupsDesig && !exDesig && ( usesExcluded() ||  usesOutgroups()))
				scrollString += " Then, choose Calculate from the menu.\n";
			legend.setBackground(ColorDistribution.veryVeryLightGray);
		}
		else {
			introString += getSignalExplanation(); 
			if (!StringUtil.blank(specialMessage)) 
				scrollString += specialMessage;

			if (!StringUtil.blank(visibleArcsMessage))
				scrollString += visibleArcsMessage;
			if (!StringUtil.blank(calculationsSummaryLegendMessage)) {
				if (!StringUtil.blank(scrollString))
					scrollString += "\n---\n";

				scrollString += calculationsSummaryLegendMessage;
			}
			legend.setBackground(Color.white);
		}
		if (!force && previousLegendText.equals(scrollString))
			return;
		previousLegendText = scrollString;
		legend.setIntroText(introString);
		legend.setDetail(scrollString);
		legend.checkSize();
		legend.adjustLocation();
		legend.repaint();
		if (repaintTreeDisplay)
			treeDisplay.repaint();
	}

	protected boolean okToShowFocus(Tree tree, int node){
		if (!usesOutgroups() && ArcUtils.isDesignatedNode(myTree, node, outgroupNR)){
			resetLegend("\n- - -\nNo signal can be inferred at this branch because it is designated as an outgroup.", false, true);
			return false;
		}
		else if (!usesOutgroups() && ArcUtils.allDesignated((MesquiteTree)tree, node, outgroupNR)){
			resetLegend("\n- - -\nThere are no calculated signals in this region because all are designated as outgroups.", false, true);
			return false;
		}
		else if (!usesExcluded() && ArcUtils.isDesignatedNode(myTree, node, excludeNR)){
			resetLegend("\n- - -\nNo signal can be inferred at this branch because it is excluded from the calculations.", false, true);
			return false;
		}
		else if (!usesExcluded() && ArcUtils.allDesignated((MesquiteTree)tree, node, excludeNR)){
			resetLegend("\n- - -\nThere are no calculated signals in this region because all are excluded from the calculations.", false, true);
			return false;
		}
		return true;
	}
	protected void detailsToLegend(){
		String legendMessage = "";
		if (calculationPending || calculationsStale){
			resetLegend("Calculations not done", false, true);
			return;
		}
		int cladeFocusNode =getFocalClade();
		int tipFocusNode = getFocalTip();
		if (numCompleted < totalValidSets)
			legendMessage += "INCOMPLETE SEARCH. Not all appropriate sets or quartets examined. Sets or quartets using tips toward the right side of the tree will be underrepresented.\n---\n";

		if (getFocalClade()>=0) {
			int countTotalInContext = 0;
			double maxAlarmContext = 0;
			for (int i = 0; i< arcsHighestToLowest.size(); i++){ //this has only one copy of each quartet record
				ArcRecord arcR = (ArcRecord)arcsHighestToLowest.elementAt(i);
				if (showableArc(arcR, cladeFocusNode, tipFocusNode, false, true)){
					countTotalInContext++;
					if (arcR.getSignalLevel() > maxAlarmContext) 
						maxAlarmContext = arcR.getSignalLevel();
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
			Object obj = signalArcs.getValue(tipFocusNode);
			int countVisible = 0;
			if (obj != null){
				Vector alarmArcsAtHighlightNode = (Vector)obj;
				if (alarmArcsAtHighlightNode.size()>0){
					double maxAlarm = 0;

					for (int i = 0; i< alarmArcsAtHighlightNode.size(); i++){
						ArcRecord arcR = (ArcRecord)alarmArcsAtHighlightNode.elementAt(i);
						if ((arcR.receivingNode == tipFocusNode || arcR.donatingNode == tipFocusNode) && showableArc(arcR,cladeFocusNode, tipFocusNode,  false, false)){ 
							countVisible++;
							if (arcR.getSignalLevel() > maxAlarm) 
								maxAlarm = arcR.getSignalLevel();
						}
					}		
				}
			}
			else if (getFocalClade()>=0)
				legendMessage += "\nIn " + (countVisible) + " sets or quartets within the focal clade involving this focal taxon (cyan spot), there is signal of introgression with another.";
			else if (numSetsAsExchangeable != null)
				legendMessage += "\nIn " + (countVisible) + " sets or quartets out of " + (numSetsAsExchangeable[tipFocusNode]) +" involving this focal taxon (cyan spot), there is signal of introgression with another.";
		}

		resetLegend(legendMessage, false, true);
		//treeDisplay.repaint();
	}

	/* ................................................................................................................. */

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

	MesquiteInteger pos = new MesquiteInteger();
	protected Parser parser = new Parser();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets whether to rescale widths within focal clade.", "[true or false]", commandName, "rescaleWidthsWithinClade")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != rescaleWidthsWithinClade){
				rescaleWidthsWithinClade = temp; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to collapse signal to MRCAs.", "[true or false]", commandName, "fallToAncestor")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != fallToAncestor){
				fallToAncestor = temp; 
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
		}		
		else if (checker.compare(this.getClass(), "Sets whether to scale arcs globally even if only some are shown.", "[true or false]", commandName, "scaleToGlobal")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != scaleToGlobal){
				scaleToGlobal = temp; 
				if (!MesquiteThread.isScripting())
					refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to scale arcs to a specific scale.", "[true or false]", commandName, "scaleToSpecified")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != scaleToSpecified){
				scaleToSpecified = temp; 
				if (!MesquiteThread.isScripting())
					refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Scales arcs by this number.", "[double]", commandName, "specifiedScale")) {
			double s = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(s)){
				specifiedScale = s; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}		
		else if (checker.compare(this.getClass(), "Sets minimum common alarm threshold for collapsing to ancestor.", "[decimal]", commandName, "ancestorCollapseThreshold")) {
			double s = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (MesquiteDouble.isCombinable(s)){
				ancestorCollapseThreshold = s; 
				if (!MesquiteThread.isScripting()){
					refresh();
				}
			}
		}		
		return null;
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		//	temp.addLine("setLastTouched " + lastTouched);
		temp.addLine("colorContrast " + colorContrast);
		temp.addLine("widthContrast " + widthContrast);
		temp.addLine("scaleToSpecified " + scaleToSpecified);
		temp.addLine("specifiedScale " + specifiedScale);
		temp.addLine("scaleToGlobal " + scaleToGlobal);
		temp.addLine("rescaleWidthsWithinClade " + rescaleWidthsWithinClade);
		temp.addLine("fallToAncestor " + fallToAncestor);
		temp.addLine("ancestorCollapseThreshold " + ancestorCollapseThreshold);
		temp.addLine("restrictArcsWithinFocalClade " + restrictArcsWithinFocalClade);

		return temp;
	}

	/* ................................................................................................................. */

	public boolean queryContrast(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(ownerModule.containerOfModule(),  "Emphasis of signals",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		dialog.addLabel("Emphasis of stronger versus weaker signals:");
		Choice widthChoice = dialog.addPopUpMenu("Width contrast", new String[]{"None", "Low (Proportional)", "Medium", "High", "Very high","Extremely High", "11"},widthContrast);
		Choice colorChoice = dialog.addPopUpMenu("Color contrast", new String[]{"None", "Low", "Medium", "High", "Very High", "Extremely High", "11"},colorContrast);

		dialog.addHorizontalLine(1);
		Checkbox scaleToGlobalCB = dialog.addCheckBox("Scale signal globally, even if some are hidden", scaleToGlobal);
		dialog.addHorizontalLine(1);

		Checkbox scaleToSpecifiedCB = dialog.addCheckBox("Scale signal width and colour to specified", scaleToSpecified);
		DoubleField scaleF = dialog.addDoubleField("Specified scale:", specifiedScale, 5);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			widthContrast = widthChoice.getSelectedIndex();
			colorContrast = colorChoice.getSelectedIndex();
			scaleToSpecified = scaleToSpecifiedCB.getState();
			scaleToGlobal = scaleToGlobalCB.getState();
			specifiedScale = scaleF.getValue();
			ownerModule.storePreferences();
			if (atManager != null)
				atManager.storeContrastPreferences(widthContrast, colorContrast);

		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	public boolean querySignalShow(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(ownerModule.containerOfModule(),  "Discordant gene signals to display",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);
		Checkbox restrictArcsCB=null;
		Checkbox rescaleWidthsCB=null;
		boolean somethingToDo = false;
		if (usesFocalClade()){
			dialog.addLabel("When a clade is in focus:");
			restrictArcsCB = dialog.addCheckBox("Show signal only when contained within focal clade", restrictArcsWithinFocalClade);
			rescaleWidthsCB = dialog.addCheckBox("Rescale arc widths to maximum within clade", rescaleWidthsWithinClade);
			dialog.addHorizontalLine(1);
			somethingToDo = true;
		}
		Checkbox fallToAncestorCB = null;
		DoubleField ancestorCollapseThresholdF = null;
		if (okToCollapse){
			fallToAncestorCB= dialog.addCheckBox("Draw loop to ancestor if all clade shows signal", fallToAncestor);
			ancestorCollapseThresholdF = dialog.addDoubleField("Loop to ancestor threshold:", ancestorCollapseThreshold, 5);
			dialog.addHorizontalLine(1);
			somethingToDo = true;
		}
		boolean polarityChoices = (canDistinguishPolarized() || canDistinguishBidirectional() || canDistinguishGhost());

		Checkbox[] row = null;
		if (polarityChoices){
			dialog.addLabel("Show signal of these types:");
			row = dialog.addCheckboxRow(new String[]{"Unpolarized", "Polarized direction of gene flow", "Bidirectional gene flow", "Ghost (Unsampled source of introgression)"}, 
					new boolean[] {showUnpolarized, showPolarized, showBidirectional, showGhost});
			row[1].setEnabled(canDistinguishPolarized());
			row[2].setEnabled(canDistinguishBidirectional());
			row[3].setEnabled(canDistinguishGhost());
		}
		somethingToDo = somethingToDo || polarityChoices;
		if (!somethingToDo){
			dialog.dispose();
			atManager.alert("Sorry, no options available now.");
			return false;
		}
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			if (restrictArcsCB!= null){
				restrictArcsWithinFocalClade = restrictArcsCB.getState();
				rescaleWidthsWithinClade = rescaleWidthsCB.getState();
			}
			if (okToCollapse){
				fallToAncestor = fallToAncestorCB.getState();
				ancestorCollapseThreshold = ancestorCollapseThresholdF.getValue();
			}
			if (polarityChoices){
				showUnpolarized = row[0].getState();
				showPolarized = row[1].getState();
				showBidirectional = row[2].getState();
				showGhost = row[3].getState();
			}
			ownerModule.storePreferences();

		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	/* ................................................................................................................. */
	protected int getOutgroupNode(){
		return ArcUtils.findDesignatedNode(myTree, outgroupNR);
	}
	protected int getFocalClade(){
		return ArcUtils.findDesignatedNode(myTree, focalCladeNR);
	}
	protected int getFocalTip(){
		return ArcUtils.findDesignatedNode(myTree, focalTipNR);
	}

	protected void designateNode(MesquiteTree tree, int node, boolean designate, NameReference nr){
		tree.setAssociatedBit(nr, node, designate);
	}


	/*-----------------------------------------*/
	public boolean requestTraceMode(){
		return true;
	}

	/* ................................................................................................................. */
	public void refresh() {
		if (turnedOff)
			return;
		resetLegend(null, false, false);
		treeDisplay.redoCalculations(88129);
		treeDisplay.repaint();
	}
	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return true;
	}

	/*-----------------------------------------*/
	public void turnOff() {
		turnedOff = true;
		if (atManager != null)
			atManager.deregisterToListen(this);
		removePanelPlease(legend);

		super.turnOff();
	}

}
