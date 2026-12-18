/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.HighlightTreeConcerns;
/*~~  */

import java.util.*;

import javax.swing.plaf.basic.BasicGraphicsUtils;

import java.awt.*;
import java.awt.event.KeyEvent;

import mesquite.lib.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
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
import mesquite.lib.tree.TreeWindowWShowTree;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquiteMenuSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.secateur.lib.TreeFlagger;
import mesquite.secateur.lib.TreeFlags;
import mesquite.soga.lib.SogaUtil;
import mesquite.trees.lib.DrawTreeUtil;

/* ======================================================================== */
public class HighlightTreeConcerns extends TreeDisplayAssistantMA {
	Vector extras;
	TreeFlagger flaggerTask;
	MesquiteString flaggerName = new MesquiteString();
	MesquiteCommand cstC;

	double multiplier = 2.0;
	static String black = "#000000";
	static String red = "#ff0000";
	static String yellow = "#ffff00";
	static String green = "#08bb11"; //or previous, 00bb00?
	static String bluegreen = "#099999";
	static String cyan = "#00cdcd";
	static String blue = "#0000ff";
	String cloudColor = green;
	int offset = 0;
	TreeVectorHolder treeVectorHolder;
	MesquiteMenuItemSpec mmis, colorNameMenuItem;

	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		if (!MesquiteThread.isScripting()){
			flaggerTask = (TreeFlagger)hireEmployee(TreeFlagger.class, "Criterion to assess concern about tree or its branches");
			if (flaggerTask == null)
				return sorry("an assessment module is needed.");
		}
		MesquiteMenuSpec concernMenu = makeMenu("Tree_Concerns");
		addMenuItem(null, "Close Tree Concerns", makeCommand("closeConcern", this));
		addMenuSeparator();
		flaggerName = new MesquiteString();
		cstC = makeCommand("setFlagger",  this);
		if (flaggerTask!= null) {
			flaggerName.setValue(flaggerTask.getName());
			flaggerTask.setHiringCommand(cstC);
		}
		if (numModulesAvailable(TreeFlagger.class)>1){
			MesquiteSubmenuSpec mss = addSubmenu(concernMenu, "Assessment of concern", cstC, TreeFlagger.class);
			mss.setSelected(flaggerName);
		}
		MesquiteSubmenuSpec mss = addSubmenu(concernMenu, "Color of Concerning Clouds");
		addItemToSubmenu(concernMenu, mss, "Black", new MesquiteCommand("cloudColor", StringUtil.tokenize(black), this));
		addItemToSubmenu(concernMenu, mss, "Red", new MesquiteCommand("cloudColor", StringUtil.tokenize(red), this));
		addItemToSubmenu(concernMenu, mss, "Yellow", new MesquiteCommand("cloudColor", StringUtil.tokenize(yellow), this));
		addItemToSubmenu(concernMenu, mss, "Green", new MesquiteCommand("cloudColor", StringUtil.tokenize(green), this));
		addItemToSubmenu(concernMenu, mss, "Cyan", new MesquiteCommand("cloudColor", StringUtil.tokenize(cyan), this));
		addItemToSubmenu(concernMenu, mss, "Blue", new MesquiteCommand("cloudColor", StringUtil.tokenize(blue), this));
		addItemToSubmenu(concernMenu, mss, "Enter Hex Value of Color...", new MesquiteCommand("cloudColor", this));
		colorNameMenuItem = addMenuItem("Current color: " + colorName(cloudColor), null);
		//	addMenuItem("Size of Clouds...", makeCommand("cloudSize", this));
		MesquiteMenuItemSpec mmisNP = addMenuItem("Next Tree with Concerns", makeCommand("nextConcern", this));
		mmisNP.setShortcut(KeyEvent.VK_0); // all
		//mmis.setShortcutNeedsShift(true);
		mmisNP = addMenuItem("Previous Tree with Concerns", makeCommand("prevConcern", this));
		mmisNP.setShortcut(KeyEvent.VK_9); // all
		//mmis.setShortcutNeedsShift(true);
		treeVectorHolder = findVectorHolder();
		addMenuSeparator();
		String fN = "";
		if (flaggerTask != null)
			fN = flaggerTask.getVeryShortName();
		mmis = addMenuItem("(" + fN + ")", null);
		mmis.setEnabled(false);

		return true;
	}
	String colorName(String code){
		if  (code == null)
			return "none";
		else if (code.equals(black))
			return "Black";
		else if (code.equals(red))
			return "Red";
		else if (code.equals(yellow))
			return "Yellow";
		else if (code.equals(green))
			return "Green";
		else if (code.equals(cyan))
			return "Cyan";
		else if (code.equals(blue))
			return "Blue";
		else
			return code;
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
		TreeConcernsExtra clouds = new TreeConcernsExtra(this, treeDisplay, 0); 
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
				TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
				clouds.setCloudColor(cloudColor);
			}
			colorNameMenuItem.setName("Current color: " + colorName(cloudColor));
			resetContainingMenuBar();
		}
		else if (checker.compare(this.getClass(), "Sets flagger", "[name of module]", commandName, "setFlagger")) {
			TreeFlagger temp = (TreeFlagger)replaceEmployee(TreeFlagger.class, arguments, "Flagger", flaggerTask);
			if (temp != null){
				flaggerTask = temp;
				flaggerTask.setHiringCommand(cstC);
				flaggerName.setValue(flaggerTask.getName());
				mmis.setName("(" + flaggerTask.getVeryShortName() +")");
				resetContainingMenuBar();
				Taxa taxa = null;
				boolean mixedTaxaBlocks = false;
				for (int i = 0; i< extras.size() && !mixedTaxaBlocks; i++) {
					TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
					if (taxa == null)
						taxa = clouds.getTreeDisplay().getTaxa();
					else if (taxa != clouds.getTreeDisplay().getTaxa()){
						mixedTaxaBlocks = true;
						taxa = null;
					}
				}
				if (!MesquiteThread.isScripting()){
					for (int i = 0; i< extras.size(); i++) {
						TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
						clouds.reflag();
					}
					parametersChanged();
				}
				return flaggerTask;
			}
		}
		else if (checker.compare(this.getClass(), "Forces a reflagging", "[]", commandName, "reflag")) {
			Taxa taxa = null;
			boolean mixedTaxaBlocks = false;
			for (int i = 0; i< extras.size() && !mixedTaxaBlocks; i++) {
				TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
				if (taxa == null)
					taxa = clouds.getTreeDisplay().getTaxa();
				else if (taxa != clouds.getTreeDisplay().getTaxa()){
					mixedTaxaBlocks = true;
					taxa = null;
				}
			}
			for (int i = 0; i< extras.size(); i++) {
				TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
				clouds.reflag();
			}
			return null;
		}
		else if (checker.compare(this.getClass(), "Finds the next tree that is concerning and asks tree window to show it", "[]", commandName, "nextConcern")) {
			TreeVectorHolder mbTW = (TreeVectorHolder)findEmployerWithDuty(TreeVectorHolder.class);
			if (mbTW != null && mbTW instanceof TreeWindowWShowTree){
				TreeWindowWShowTree tWWST = (TreeWindowWShowTree)mbTW;
				TreeVector tv = mbTW.getCurrentTreeVector(tWWST.getTaxa());
				int highestTree = tWWST.getLastTreeShown();
				Debugg.errln("nextConcern " + highestTree);
				if (highestTree>= tWWST.getNumTreesShowable())
					return null;
				TreeFlags treeFlags = null;
				int found = -1;
				for (int i = highestTree+1; i< tv.size(); i++) {
					treeFlags = flaggerTask.flagTree((MesquiteTree)tv.getTree(i), tv, treeFlags, null);
					if (treeFlags.anyFlagsSet()){
						tWWST.showTree(i);
						return null;

					}
				}
				return null;
			}
			return null;
		}
		else if (checker.compare(this.getClass(), "Finds the next tree that is concerning and asks tree window to show it", "[]", commandName, "prevConcern")) {
			TreeVectorHolder mbTW = (TreeVectorHolder)findEmployerWithDuty(TreeVectorHolder.class);
			if (mbTW != null && mbTW instanceof TreeWindowWShowTree){
				TreeWindowWShowTree tWWST = (TreeWindowWShowTree)mbTW;
				TreeVector tv = mbTW.getCurrentTreeVector(tWWST.getTaxa());
				int lowestTree = tWWST.getFirstTreeShown();
				Debugg.errln("prevConcern " + lowestTree);
				if (lowestTree<0)
					return null;
				TreeFlags treeFlags = null;
				int found = -1;
				for (int i = lowestTree-1; i>=0; i--) {
					treeFlags = flaggerTask.flagTree((MesquiteTree)tv.getTree(i), tv, treeFlags, null);
					if (treeFlags.anyFlagsSet()){
						tWWST.showTree(i);
						return null;

					}
				}
				return null;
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
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (employee == flaggerTask){
			for (int i = 0; i< extras.size(); i++) {
				TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
				clouds.reflag();
				clouds.treeDisplay.repaint();
			}
		}
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Highlight Concerns about Tree";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Highlight Concerns about Tree...";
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
		return "Shows any concerns about the tree, e.g. unusually long branches as a sign of possible paralogy." ;
	}
	public void endJob(){
		for (int i = 0; i< extras.size(); i++) {
			TreeConcernsExtra clouds = (TreeConcernsExtra)extras.elementAt(i);
			clouds.turnOff(); 
		}
		super.endJob();
	}
}

/* ======================================================================== */
class TreeConcernsExtra extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, TreeDisplayExtraMW, Commandable, MesquiteListener {
	HighlightTreeConcerns module;
	String currentColorHex = HighlightTreeConcerns.black;
	Color currentColor = Color.black;
	MesquiteTree myTree = null;

	public TreeConcernsExtra (HighlightTreeConcerns ownerModule, TreeDisplay treeDisplay, int numTaxa) {
		super(ownerModule, treeDisplay);
		module = ownerModule;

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

	/*_________________________________________________*/
	private void drawCloudsRec(TreeDisplay treeDisplay, MesquiteTree tree, Graphics g, int node) {
		if (tree.withinCollapsedClade(node))
			return;
		if (treeFlags != null){
			if (treeFlags.isBranchFlagOn(node)) {
				double adjMultiplier = module.multiplier*0.8;
				DrawTreeUtil.drawBranchCloud(treeDisplay, tree, node, g, currentColor, adjMultiplier, ColorDistribution.mediumRamp); //strong, medium, or soft?
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawCloudsRec(treeDisplay, tree, g, d);

	}
	/*_________________________________________________*/
	public   void drawBranchClouds(TreeDisplay treeDisplay, Tree tree, int drawnRoot, Graphics g) {
		if (treeFlags == null)
			return;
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
				Color color = currentColor;
				if (tree.getAssociatedBit(Associable.strikeoutNR, node))  //WAYNECHECK:  do we have a generic way of indicating a marked node?
					color = ColorDistribution.darker(color, 0.4);
				DrawTreeUtil.drawTipCloud(treeDisplay, tree, node, g, color, module.multiplier, ColorDistribution.mediumRamp); //strong, medium, or soft?
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawTipCloudsRec(treeDisplay, tree, g, d);

	}	/*_________________________________________________*/
	public   void drawTipClouds(TreeDisplay treeDisplay, Tree tree, int drawnRoot, Graphics g) {
		if (treeFlags == null)
			return;

		if (MesquiteTree.OK(tree)) {
			if (treeFlags != null && treeFlags.getTreeFlag()){
				DrawTreeUtil.drawTreeCloud(treeDisplay, (MesquiteTree)tree, g, currentColor, module.multiplier, ColorDistribution.softRamp); //strong, medium, or soft?
			}
			drawTipCloudsRec(treeDisplay, (MesquiteTree)tree, g, drawnRoot);  
		}
	}
	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		if (treeFlags == null)
			return;
		myTree = (MesquiteTree)tree;
		drawBranchClouds(treeDisplay, tree, drawnRoot, g);
		String report =  treeFlags.toShortString();
		if (!StringUtil.blank(report)){
			int whichConcernAmI = concernIndex();
			int startX = treeDisplay.effectiveFieldWidth()+treeDisplay.effectiveFieldLeftMargin()-treeDisplay.getTipsMargin();
			Color c = g.getColor();
			if (HighlightTreeConcerns.yellow.equals(currentColorHex))
				g.setColor(ColorDistribution.strongOrange);
			else
				g.setColor(currentColor);
			g.drawString(module.flaggerTask.getVeryShortName() + ": " + treeFlags.toShortString(), startX, treeDisplay.getFieldHeight() - 12*(whichConcernAmI)-8);
			g.setColor(c);
		}

	}
	int concernIndex(){
		MesquiteModule[] sisters = module.getEmployer().getImmediateEmployeesWithDuty(HighlightTreeConcerns.class);
		for (int i = 0; i<sisters.length; i++)
			if (sisters[i] == module)
				return i;
		return 0;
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
	String colorShown(){
		if (HighlightTreeConcerns.black.equals(currentColorHex))
			return "Black";
		if (HighlightTreeConcerns.red.equals(currentColorHex))
			return "Red";
		if (HighlightTreeConcerns.yellow.equals(currentColorHex))
			return "Yellow";
		if (HighlightTreeConcerns.green.equals(currentColorHex))
			return "Green";
		if (HighlightTreeConcerns.cyan.equals(currentColorHex))
			return "Cyan";
		if (HighlightTreeConcerns.blue.equals(currentColorHex))
			return "Blue";
		return "?";

	}
	/**Add any desired menu items to the right click popup*/
	public void addToRightClickPopup(MesquitePopup popup, MesquiteTree tree, int branch){
		if (tree.nodeExists(branch)) // only in field
			return;
		MesquiteProject proj = module.getProject();
		CharacterData data = ((MesquiteTree)treeDisplay.getTree()).findLinkedMatrix(proj);

		if (treeFlags != null) {
			if (treeFlags != null && treeFlags.anyFlagsSet()){
				popup.addItem("["+colorShown() + " clouds show concern about " + module.flaggerTask.getVeryShortName()+"]", module, new MesquiteCommand(null, null), null);
			}
			if (treeFlags.anyTaxonFlagsSet()) {
				popup.addItem("Select Flagged Tips", module, new MesquiteCommand("selectFlaggedTips", this), null);
				popup.addItem("Delete Flagged Sequences and Strikeout Mark Tips", module, new MesquiteCommand("deleteFlaggedSequencesAndTips", this), null);
			}
			if (treeFlags.anyBranchFlagsSet())
				popup.addItem("Select Taxa in Flagged Clades", module, new MesquiteCommand("selectFlaggedClades", this), null);
		}

	}

	/*.................................................................................................................*/
	Object deleteFlagged(boolean deleteSequences, boolean markTips, boolean notify) {
		if (treeFlags != null && treeFlags.anyTaxonFlagsSet()) {
			MesquiteTree originalTree  = (MesquiteTree)treeDisplay.getOriginalTree();
			Taxa taxa = originalTree.getTaxa();
			CharacterData data = originalTree.findLinkedMatrix(module.getProject());
			for (int it = 0; it<taxa.getNumTaxa(); it++)
				if (treeFlags.isTaxonFlagOn(it)) {
					if (deleteSequences && data != null)
						data.setToInapplicable(it);  
					if (markTips)
						originalTree.setAssociatedBit(Associable.strikeoutNR, originalTree.nodeOfTaxonNumber(it), true);
					//originalTree.deleteClade(originalTree.nodeOfTaxonNumber(it), true);  
				}
			treeDisplay.repaint();
		}
		return null;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Select flagged tips", null, commandName, "selectFlaggedTips")) {
			if (treeFlags != null && treeFlags.anyTaxonFlagsSet()) {
				Tree tree = treeDisplay.getTree();
				Taxa taxa = tree.getTaxa();
				for (int it = 0; it<taxa.getNumTaxa(); it++)
					taxa.setSelected(it, treeFlags.isTaxonFlagOn(it));
				tree.getTaxa().notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
			}
			return null;
		}
		else if (checker.compare(this.getClass(), "Delete flagged sequences and mark tips on tree", null, commandName, "deleteFlaggedSequencesAndTips")) { 
			//DAVIDCHECK:  //WAYNECHECK:  Debugg.println: also have option to delete tips from other tree blocks?
			return deleteFlagged(true, true, true);
		}
		else if (checker.compare(this.getClass(), "Select flagged clades", null, commandName, "selectFlaggedClades")) {
			if (treeFlags != null && treeFlags.anyBranchFlagsSet()) {
				Tree tree = treeDisplay.getTree();
				selectCladesAboveFlaggedBranches(tree, tree.getRoot(), false, treeFlags);
				tree.getTaxa().notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
			}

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
	/*.................................................................................................................*/
	public void selectCladesAboveFlaggedBranches(Tree tree, int node, boolean select, TreeFlags treeFlags) {
		select = select || treeFlags.isBranchFlagOn(node);
		if (tree.nodeIsTerminal(node)){
			int it = tree.taxonNumberOfNode(node);
			if (select) 
				tree.getTaxa().setSelected(it, true);
			return;
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			selectCladesAboveFlaggedBranches(tree, d, select, treeFlags);
		}
	}
	/*.................................................................................................................*/

	TreeFlags treeFlags;
	Taxa taxa;
	public   void setTree(Tree tree) {
		if (tree == null)
			return;
		if (taxa == null){
			this.taxa = tree.getTaxa();
			taxa.addListener(this);
		}
		else if (taxa != tree.getTaxa())
			taxa.removeListener(this);
		this.taxa = tree.getTaxa();
		taxa.addListener(this);

		myTree = (MesquiteTree)tree;
		reflag();
	}
	int whichTree(TreeVector tv){
		if (tv == null)
			return -1;
		int w = tv.indexOf(myTree);
		Debugg.errln("  wt " + w);
		return w;
	}
	public   void reflag() {
		if (myTree == null)
			return;
		TreeVector tv = null;
		if (module.treeVectorHolder != null)
			tv = module.treeVectorHolder.getCurrentTreeVector(myTree.getTaxa());
		if (treeFlags != null)
			treeFlags.clear();
		if (module.flaggerTask != null) {
			userAborted.setValue(false);

			treeFlags = module.flaggerTask.flagTree(myTree, tv, treeFlags, userAborted);
			if (userAborted.getValue())
				module.iQuit();   
		}
	}


	public void changed(Object caller, Object obj, Notification notification) {
		if (obj == taxa)
			treeDisplay.repaint();
	}

	public void disposing(Object obj) {
	}
	public boolean okToDispose(Object obj, int queryUser) {
		return true;
	}

	public void turnOff() {
		if (taxa != null)
			taxa.removeListener(this);
		super.turnOff();
	}


}



