/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.HighlightBranchesOfConcern;
/*~~  */

import java.util.*;

import java.awt.*;

import mesquite.align.lib.MultipleSequenceAligner;
import mesquite.charMatrices.BasicDataWindowCoord.BasicDataWindowCoord;
import mesquite.genomic.lib.TreeFlagger;
import mesquite.genomic.lib.TreeFlags;
import mesquite.lib.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayExtraMW;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteCursor;
import mesquite.lib.ui.MesquiteMenu;
import mesquite.lib.ui.MesquiteMenuItem;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;

/* ======================================================================== */
public class HighlightBranchesOfConcern extends TreeDisplayAssistantMA {
	Vector extras;
	TreeFlagger flaggerTask;
	MesquiteString flaggerName = new MesquiteString();
	MesquiteCommand cstC;

	double multiplier = 2.0;
	static String black = "#000000";
	static String red = "#ff0000";
	static String yellow = "#ffff00";
	static String green = "#00ff00";
	static String blue = "#0000ff";
	String cloudColor = blue;
	int offset = 0;
	TreeVectorHolder treeVectorHolder;

	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		if (!MesquiteThread.isScripting()){
			flaggerTask = (TreeFlagger)hireEmployee(TreeFlagger.class, "Criterion to assess concern about tree or its branches");
			if (flaggerTask == null)
				return sorry("an assessment module is needed.");
		}
		makeMenu("Branches_Of_Concern");
		addMenuItem(null, "Close Branches Of Concern", makeCommand("closeConcern", this));
		addMenuSeparator();
		flaggerName = new MesquiteString();
		cstC = makeCommand("setFlagger",  this);
		if (flaggerTask!= null) {
			flaggerName.setValue(flaggerTask.getName());
			flaggerTask.setHiringCommand(cstC);
		}
		if (numModulesAvailable(TreeFlagger.class)>1){
			MesquiteSubmenuSpec mss = addSubmenu(null, "Assessment of concern", cstC, TreeFlagger.class);
			mss.setSelected(flaggerName);
		}
		MesquiteSubmenuSpec mss = addSubmenu(null, "Color of Concerning Clouds");
		addItemToSubmenu(null, mss, "Black", new MesquiteCommand("cloudColor", StringUtil.tokenize(black), this));
		addItemToSubmenu(null, mss, "Red", new MesquiteCommand("cloudColor", StringUtil.tokenize(red), this));
		addItemToSubmenu(null, mss, "Yellow", new MesquiteCommand("cloudColor", StringUtil.tokenize(yellow), this));
		addItemToSubmenu(null, mss, "Green", new MesquiteCommand("cloudColor", StringUtil.tokenize(green), this));
		addItemToSubmenu(null, mss, "Blue", new MesquiteCommand("cloudColor", StringUtil.tokenize(blue), this));
		addItemToSubmenu(null, mss, "Enter Hex Value of Color...", new MesquiteCommand("cloudColor", this));
		//	addMenuItem("Size of Clouds...", makeCommand("cloudSize", this));
		treeVectorHolder = findVectorHolder();
		return true;
	}
	TreeVectorHolder findVectorHolder(){
		MesquiteModule employer = getEmployer();
		while (employer != null){
			if (employer instanceof TreeVectorHolder)
				return (TreeVectorHolder)employer;
			employer = employer.getEmployer();
		}
		return null;
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return false;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		BranchesOfConcernDrawing clouds = new BranchesOfConcernDrawing(this, treeDisplay, 0); 
		extras.addElement(clouds);
		return clouds;
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		//	temp.addLine("cloudSize " + cloudSize); 
		temp.addLine("cloudColor " + StringUtil.tokenize(cloudColor));
		temp.addLine("setFlagger", flaggerTask);
		temp.addLine("reflag");
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes", null, commandName, "closeConcern")) {
			iQuit();
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets current cloud color", "[hex color, as in #0000ff for blue]", commandName, "cloudColor")) {
			String temp = parser.getFirstToken(arguments);
			if (StringUtil.blank(temp) && !MesquiteThread.isScripting()){
				temp = MesquiteString.queryString(containerOfModule(), "Hex value of color", "Set current color as a hex string (e.g., red would be #ff0000):", cloudColor);
			}
			Color c = ColorDistribution.colorFromHex(temp);
			if (c!= null)
				cloudColor = temp;
			for (int i = 0; i< extras.size(); i++) {
				BranchesOfConcernDrawing clouds = (BranchesOfConcernDrawing)extras.elementAt(i);
				clouds.setCloudColor(cloudColor);
			}
		}
		else if (checker.compare(this.getClass(), "Sets flagger", "[name of module]", commandName, "setFlagger")) {
			TreeFlagger temp = (TreeFlagger)replaceEmployee(TreeFlagger.class, arguments, "Flagger", flaggerTask);
			if (temp != null){
				flaggerTask = temp;
				flaggerTask.setHiringCommand(cstC);
				flaggerName.setValue(flaggerTask.getName());
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return flaggerTask;
			}
		}
		else if (checker.compare(this.getClass(), "Forces a reflagging", "[]", commandName, "reflag")) {
			for (int i = 0; i< extras.size(); i++) {
				BranchesOfConcernDrawing clouds = (BranchesOfConcernDrawing)extras.elementAt(i);
				clouds.reflag();
			}
			return null;
		}
	/*
		else if (checker.compare(this.getClass(), "Sets cloud size", null, commandName, "cloudSize")) {
			int ic = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(ic)){
				cloudSize = ic;
				for (int i = 0; i< extras.size(); i++) {
					BranchesOfConcernDrawing clouds = (BranchesOfConcernDrawing)extras.elementAt(i);
					clouds.setCloudSize(cloudSize);
				}
			}
			else if (!MesquiteThread.isScripting()){
				ic = MesquiteInteger.queryInteger(containerOfModule(), "Cloud Size", "Size of cloud", (int)cloudSize, 1, 40);
				if (MesquiteInteger.isCombinable(ic)){
					cloudSize = ic;
					for (int i = 0; i< extras.size(); i++) {
						BranchesOfConcernDrawing clouds = (BranchesOfConcernDrawing)extras.elementAt(i);
						clouds.setCloudSize(cloudSize);
					}
				}
			}
		} */
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Show Branches Of Concern";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Show Branches Of Concern...";
	}

	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows what branches are concerning, e.g. with respect to possible paralogy." ;
	}
	public void endJob(){
		for (int i = 0; i< extras.size(); i++) {
			BranchesOfConcernDrawing clouds = (BranchesOfConcernDrawing)extras.elementAt(i);
			clouds.turnOff(); 
		}
		super.endJob();
	}
}

/* ======================================================================== */
class BranchesOfConcernDrawing extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, TreeDisplayExtraMW, Commandable {
	HighlightBranchesOfConcern nsModule;
	String currentColorHex = HighlightBranchesOfConcern.black;
	Color currentColor = Color.black;
	MesquiteTree myTree = null;

	public BranchesOfConcernDrawing (HighlightBranchesOfConcern ownerModule, TreeDisplay treeDisplay, int numTaxa) {
		super(ownerModule, treeDisplay);
		nsModule = ownerModule;

		setCloudColor(ownerModule.cloudColor);
		//	setCloudSize(ownerModule.cloudSize);
	}

	/*
	void setCloudSize(long t){
		currentCloudSize = t;
		treeDisplay.repaint();
	}
	 */
	void setCloudColor(String t){
		currentColorHex = t;
		currentColor = ColorDistribution.colorFromHex(t);
		treeDisplay.repaint();
	}
	TreeDisplayRequests borderRequests = new TreeDisplayRequests(0, 0, 0, 0, 0, 0); 
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		borderRequests.bottomBorder = 0;
		if (treeDisplay.isLeft() || treeDisplay.isRight())
			borderRequests.bottomBorder = 20; //for tree name
		return borderRequests;
	}

	double centeringOffsetX = 0; double centeringOffsetY = 0;  //These are the offsets needed to center the spot over the branch, considering branch width and tree orientation
	/*_________________________________________________*/
	private void drawCloudsRec(TreeDisplay treeDisplay, MesquiteTree tree, Graphics g, int node) {
		if (tree.withinCollapsedClade(node))
			return;
		if (treeFlags != null){
			if (treeFlags.isBranchFlagOn(node)) {
				double bx = treeDisplay.getTreeDrawing().lineBaseX[node];
				double by = treeDisplay.getTreeDrawing().lineBaseY[node];
				double tx = treeDisplay.getTreeDrawing().lineTipX[node];
				double ty = treeDisplay.getTreeDrawing().lineTipY[node];
				double centreX = (bx+tx)/2.0 + centeringOffsetX;
				double centreY =(by+ty)/2.0 + centeringOffsetY;
				double adjMultiplier = nsModule.multiplier*0.8;
				double cloudWidth = MesquiteDouble.minimum(treeDisplay.getTaxonSpacing()*adjMultiplier,  treeDisplay.getTreeDrawing().useEdgeWidth()*adjMultiplier*4);
				double cloudLength = cloudWidth;
				if (bx == tx){ //up down
					cloudLength = Math.abs(by-ty)/1.3;
					if (cloudLength < cloudWidth)
						cloudLength = cloudWidth;
					GraphicsUtil.fillFadingOval(g, centreX-cloudWidth/2, centreY-cloudLength/2, cloudWidth,cloudLength, currentColor);
				}
				else if (by == ty){ // left right
					cloudLength = Math.abs(bx-tx)/1.3;
					if (cloudLength < cloudWidth)
						cloudLength = cloudWidth;
					GraphicsUtil.fillFadingOval(g, centreX-cloudLength/2, centreY-cloudWidth/2, cloudLength,cloudWidth, currentColor);
				}
				else
					GraphicsUtil.fillFadingOval(g, centreX-cloudWidth/2, centreY-cloudWidth/2, cloudWidth,cloudWidth, currentColor);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawCloudsRec(treeDisplay, tree, g, d);

	}
	/*_________________________________________________*/
	public   void drawBranchClouds(TreeDisplay treeDisplay, Tree tree, int drawnRoot, Graphics g) {
		if (treeFlags == null)
			return;
	double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();

		if (treeDisplay.isUp()){
			centeringOffsetX = edgeWidth/2;
			centeringOffsetY = edgeWidth/2;
		}
		else if (treeDisplay.isDown()){
			centeringOffsetX = edgeWidth/2;
			centeringOffsetY = -edgeWidth/2;
		}
		else if (treeDisplay.isRight()){
			centeringOffsetY = edgeWidth/2;
			centeringOffsetX = -edgeWidth/2;
		}
		else if (treeDisplay.isLeft()){
			centeringOffsetY = edgeWidth/2;
		}
		if (MesquiteTree.OK(tree)) {
			drawCloudsRec(treeDisplay, (MesquiteTree)tree, g, drawnRoot);  
		}
	}
	/*_________________________________________________*/
	private void drawTipCloudsRec(TreeDisplay treeDisplay, MesquiteTree tree, Graphics g, int node) {
		if (tree.withinCollapsedClade(node))
			return;
		if (treeFlags != null){
			if (tree.nodeIsTerminal(node) && treeFlags.isTaxonFlagOn(tree.taxonNumberOfNode(node))){
				double x = treeDisplay.getTreeDrawing().x[node] + centeringOffsetX;
				double y = treeDisplay.getTreeDrawing().y[node] + centeringOffsetY;
				double cloudWidth = MesquiteDouble.minimum(treeDisplay.getTaxonSpacing()*nsModule.multiplier,  treeDisplay.getTreeDrawing().useEdgeWidth()*nsModule.multiplier*5);
				GraphicsUtil.fillFadingOval(g, x-cloudWidth/2, y-cloudWidth/2, cloudWidth,cloudWidth, currentColor);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawTipCloudsRec(treeDisplay, tree, g, d);

	}	/*_________________________________________________*/
	public   void drawTipClouds(TreeDisplay treeDisplay, Tree tree, int drawnRoot, Graphics g) {
		if (treeFlags == null)
			return;
		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();
		double treeOffX = 0;
		double treeOffY = 0;
		double spanTree = 0;
		double subRootX = treeDisplay.getTreeDrawing().lineBaseX[tree.getRoot()];
		double subRootY = treeDisplay.getTreeDrawing().lineBaseY[tree.getRoot()];
		
		if (treeDisplay.isUp()){
			centeringOffsetX = edgeWidth/2;
			centeringOffsetY = edgeWidth/2;
			treeOffY = 1.0;
			subRootY = treeDisplay.effectiveFieldHeight() + treeDisplay.effectiveFieldBottomMargin();
			spanTree = Math.abs(treeDisplay.getTreeDrawing().x[tree.rightmostTerminalOfNode(tree.getRoot())]-treeDisplay.getTreeDrawing().x[tree.leftmostTerminalOfNode(tree.getRoot())])*0.6;
		}
		else if (treeDisplay.isDown()){
			centeringOffsetX = edgeWidth/2;
			centeringOffsetY = -edgeWidth/2;
			treeOffY = -1.0;
			subRootY = 0;
			spanTree = Math.abs(treeDisplay.getTreeDrawing().x[tree.rightmostTerminalOfNode(tree.getRoot())]-treeDisplay.getTreeDrawing().x[tree.leftmostTerminalOfNode(tree.getRoot())])*0.6;
		}
		else if (treeDisplay.isRight()){
			centeringOffsetY = edgeWidth/2;
			centeringOffsetX = -edgeWidth/2;
			treeOffX = -1.0;
			spanTree = Math.abs(treeDisplay.getTreeDrawing().y[tree.rightmostTerminalOfNode(tree.getRoot())]-treeDisplay.getTreeDrawing().y[tree.leftmostTerminalOfNode(tree.getRoot())])*0.6;
			subRootX = 0; //treeDisplay.effectiveFieldLeftMargin();
		}
		else if (treeDisplay.isLeft()){
			centeringOffsetY = edgeWidth/2;
			treeOffX = 1.0;
			spanTree = Math.abs(treeDisplay.getTreeDrawing().y[tree.rightmostTerminalOfNode(tree.getRoot())]-treeDisplay.getTreeDrawing().y[tree.leftmostTerminalOfNode(tree.getRoot())])*0.6;
			subRootX = treeDisplay.effectiveFieldWidth() + treeDisplay.effectiveFieldRightMargin();
		}
			
		if (MesquiteTree.OK(tree)) {
			if (treeFlags != null && treeFlags.getTreeFlag()){
				double cloudWidth = MesquiteDouble.minimum(treeDisplay.getTaxonSpacing()*nsModule.multiplier,  treeDisplay.getTreeDrawing().useEdgeWidth()*nsModule.multiplier*5);
				tree.rightmostTerminalOfNode(tree.getRoot());
				if (treeDisplay.isUp() || treeDisplay.isDown())
					GraphicsUtil.fillFadingOval(g, subRootX-spanTree/2, subRootY-cloudWidth/2, spanTree,cloudWidth, currentColor);
				else if (treeDisplay.isLeft() || treeDisplay.isRight())
					GraphicsUtil.fillFadingOval(g, subRootX-cloudWidth/2, subRootY-spanTree/2, cloudWidth,spanTree, currentColor);
				else
					GraphicsUtil.fillFadingOval(g, subRootX-cloudWidth/2, subRootY-cloudWidth/2, cloudWidth,cloudWidth, currentColor);
			}
			drawTipCloudsRec(treeDisplay, (MesquiteTree)tree, g, drawnRoot);  
		}
	}
	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		drawBranchClouds(treeDisplay, tree, drawnRoot, g);
	}
	public   void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		drawOnTree(tree, drawnRoot, g);
	}
	public   void drawUnderTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		drawTipClouds(treeDisplay, tree, drawnRoot, g);
		
	}
	public   void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		drawUnderTree(tree, drawnRoot, g);
	}
	
	/**Add any desired menu items to the right click popup*/
	public void addToRightClickPopup(MesquitePopup popup, MesquiteTree tree, int branch){
		MesquiteProject proj = nsModule.getProject();
		CharacterData data = ((MesquiteTree)treeDisplay.getTree()).findLinkedMatrix(proj);
	//		popup.addItem("Selected" + data.getName(), nsModule, new MesquiteCommand("showInTreeWindow", this), "link");
		
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes", null, commandName, "link")) {
			return null;
		}
		

		return null;
	}
	/*
	public void cursorTouchTaxon(Tree tree, int M, Graphics g, int modifiers, MesquiteTool tool){ //$%$%$%
		//
		}
	public boolean cursorTouchBranch(Tree tree, int branch, Graphics g, int modifiers, MesquiteTool tool){ //$%$%$%
		return false;
	}
*/
	TreeFlags treeFlags;
	public   void setTree(Tree tree) {
		if (tree == null)
			return;
		myTree = (MesquiteTree)tree;
		reflag();
	}

	public   void reflag() {
		if (myTree == null)
			return;
		TreeVector tv = null;
		if (nsModule.treeVectorHolder != null)
			tv = nsModule.treeVectorHolder.getCurrentTreeVector(myTree.getTaxa());
		if (treeFlags != null)
			treeFlags.clear();
		if (nsModule.flaggerTask != null)
			treeFlags = nsModule.flaggerTask.flagTree(myTree, tv, treeFlags);
	}



}



