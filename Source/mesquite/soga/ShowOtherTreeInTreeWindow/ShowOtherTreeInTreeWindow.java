/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ShowOtherTreeInTreeWindow;

import java.awt.*;

import mesquite.cont.lib.ContinuousAdjustable;
import mesquite.cont.lib.ContinuousDistribution;
import mesquite.cont.lib.ContinuousHistory;
import mesquite.cont.lib.SquaredReconstructor;
import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDecorator;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteCMenuItemSpec;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MiniScroll;
import mesquite.lib.ui.MousePanel;
import mesquite.soga.lib.RotateTreeToMatchTree;
import mesquite.soga.lib.GeneScoreOfTree;
import mesquite.soga.lib.RotateTreeToMatchTree;
import mesquite.trees.ShadeNumbersOnTree.ShadeNumbersOnTree;
import mesquite.trees.lib.TaxonPolygon;

/* ======================================================================== */
public class ShowOtherTreeInTreeWindow extends TreeDisplayAssistantMA  {
	DrawTreeCoordinator treeDrawCoordTask;
	TreeSource extraTreeSource;
	ShowOtherTreeExtra extra;
	RotateTreeToMatchTree rotatorTask;
	ShadeNumbersOnTree colorTask;
	int mainPending = 0;
	int extraPending = 0;
	MesquiteCommand ctC = null;
	MesquiteString rotatorTaskName = new MesquiteString();
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		makeMenu("Compare_Tree");
		treeDrawCoordTask= (DrawTreeCoordinator)hireEmployee(DrawTreeCoordinator.class, null);
		treeDrawCoordTask.setUseMenubar(false);
		extraTreeSource= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		rotateMenuItem = addCheckMenuItem(null, "Rotate Main Tree for Better Match", new MesquiteCommand("rotateMain", this), rotateMainTree);
		showColorsMenuItem = addCheckMenuItem(null, "Show Colors", new MesquiteCommand("showColors", this), showColors);
		colorTask = (ShadeNumbersOnTree)hireNamedEmployee(ShadeNumbersOnTree.class, "#ShadeNumbersOnTree");
		//colorTask.doCommand("showTerminalBoxes", "off", CommandChecker.defaultChecker);
		colorTask.setUseMenubar(false);
		rotatorTask = (RotateTreeToMatchTree)hireEmployee(RotateTreeToMatchTree.class, "Rotator to make trees align as well as possible");
		if (rotatorTask == null)
			return sorry("Rotator not found!");
		ctC = makeCommand("setRotator",  this);
		rotatorTaskName.setValue(rotatorTask.getName());
		if (numModulesAvailable(RotateTreeToMatchTree.class)>1) {
			MesquiteSubmenuSpec mss = addSubmenu(null, "Rotator to Align Trees", ctC, RotateTreeToMatchTree.class);
			mss.setSelected(rotatorTaskName);
		}
				addMenuItem("Close Compare Tree", new MesquiteCommand("close", this));
				addMenuSeparator();
		return true;
	}


	//This method is optional for TreeWindowAssistants, unlike TreeDisplayAssistants
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay){
		extra = new ShowOtherTreeExtra(this, treeDisplay);
		extraTreeSource.setPreferredTaxa(treeDisplay.getTaxa());
		extra.setTree(treeDisplay.getTree());
		return extra;
	}


	public boolean isSubstantive(){
		return false;
	}

	// settings ******
	MesquiteBoolean rotateMainTree = new MesquiteBoolean(true);
	MesquiteBoolean showColors = new MesquiteBoolean(false);
	MesquiteCMenuItemSpec rotateMenuItem= null;
	MesquiteCMenuItemSpec showColorsMenuItem= null;
	int currentTree = 0;

	// ******************

	String treeName = null;
	boolean warned = false;
	Taxa taxa = null;
	Tree tree = null;
	/*.................................................................................................................*/
	public   void setTree(Tree tree) {
		treeName = tree.getName();
		taxa = tree.getTaxa();
		this.tree = tree;
	}


	/* ................................................................................................................. */
	/** passes which object changed (from MesquiteListener interface) */
	public void changed(Object caller, Object obj, Notification notification) {
		int code = Notification.getCode(notification);
		int[] parameters = Notification.getParameters(notification);
		if (caller == this)
			return;
		if (obj instanceof Tree || obj instanceof TreeVector || obj instanceof MesquiteProject) 
			extra.forceRefresh();
	}
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (employee == extraTreeSource)
			extra.forceRefresh();

	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {

		Snapshot sn = new Snapshot();


		sn.addLine("setTaxa " + getProject().getTaxaReferenceExternal(taxa));
		sn.addLine("getTreeSource", extraTreeSource);
		sn.addLine("getTreeDrawCoordinator", treeDrawCoordTask);
		sn.addLine("setRotator", rotatorTask);
		sn.addLine("setExtraTree " + (currentTree+1));

		sn.addLine("rotateMain " + rotateMainTree.toOffOnString());
		sn.addLine("showColors " + showColors.toOffOnString());
		sn.addLine("repaint");
		return sn;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets the taxa block", "[block reference, number, or name]", commandName, "setTaxa")){
			Taxa t = getProject().getTaxa(checker.getFile(), parser.getFirstToken(arguments));
			if (t!=null){
				taxa = t;
				if (extraTreeSource!= null)
					extraTreeSource.setPreferredTaxa(taxa);

				return taxa;
			}
		} 

		else if (checker.compare(this.getClass(), "Whether to rotate the main tree", "[true/false]", commandName, "rotateMain")) {
			rotateMainTree.toggleValue(arguments);
			if (extra!= null){
				extra.rotateAndRefresh();
			}
		}
		else if (checker.compare(this.getClass(), "Rotator module to use", "[module]", commandName, "setRotator")) {
			RotateTreeToMatchTree temp = (RotateTreeToMatchTree)replaceEmployee(RotateTreeToMatchTree.class, arguments, "Rotator to make trees align as well as possible", rotatorTask);
			if (temp !=null){
				rotatorTask = temp;
				rotatorTaskName.setValue(rotatorTask.getName());
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return rotatorTask;
			}
		}
		else if (checker.compare(this.getClass(), "Whether to show colors", "[true/false]", commandName, "showColors")) {
			showColors.toggleValue(arguments);
			if (extra!= null){
				extra.rotateAndRefresh();
			}
		}

		else if (checker.compare(this.getClass(), "Repaint the tree display and the extra tree", "[]", commandName, "repaint")) {
			if (extra!= null){
				extra.repaintBoth();
			}
		}
		else if (checker.compare(this.getClass(), "Returns the tree source module", "[module]", commandName, "getTreeSource")) {
			return extraTreeSource;
		}
		else if (checker.compare(this.getClass(), "Returns the tree source module", "[module]", commandName, "getTreeDrawCoordinator")) {
			return treeDrawCoordTask;
		}
		else if (checker.compare(this.getClass(), "Returns the tree source module", "[module]", commandName, "silenceTreeDrawCoordinator")) {
			return new MesquiteCommandAbsorber();

		}
		else if (checker.compare(this.getClass(), "Sets which extra tree is shown", "[tree number]", commandName, "setExtraTree")) {
			int index = MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0)); 

			if (MesquiteInteger.isCombinable(index)) {
				currentTree = index-1;

			}
		}
		else if (checker.compare(this.getClass(), "Closes comparison", "[]", commandName, "close")) {
			turnOff();
			iQuit();
		}

		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	void turnOff(){
		if (extra!= null){
			extra.turnOnOff(false);
			deleteMenuItem(rotateMenuItem);
			deleteMenuItem(showColorsMenuItem);
			rotateMenuItem = null;
			showColorsMenuItem = null;
			resetContainingMenuBar();
		}
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Tanglegram: Compare Other Tree";
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Displays other tree with the current tree." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return MesquiteModule.NEXTRELEASE;  
	}

}

/* ===================================================================================================== */
/* ===================================================================================================== */
class ShowOtherTreeExtra extends TreeDisplayExtra implements Commandable  {
	ShowOtherTreeInTreeWindow ownerModule;
	TreeDisplay mainTreeDisplay, extraTreeDisplay;
	TreeDrawing mainTreeDrawing;
	boolean naiveFieldWidth = true;
	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	DoubleArray boxEdges;
	MesquiteTree extraTree, mainTree;
	Taxa taxa;
	ExtraExtra extraExtra;
	TreeDecorator decoratorMain, decoratorExtra;
	ContinuousAdjustable colorStates;
	Rectangle rotateRect = new Rectangle(0,0,0,0);
	SquaredReconstructor colorReconstructor = new SquaredReconstructor();
	NumberArray colorsAtNodesMain, colorsAtNodesExtra;
	ExtraExtraColor colorTDE = null;
	public TScroll extraTreeScroll = null;
	Image rotateImage;
	public ShowOtherTreeExtra(ShowOtherTreeInTreeWindow ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		this.ownerModule = ownerModule;
		this.mainTreeDisplay = treeDisplay;
		rotateImage = MesquiteImage.getImage(ownerModule.getPath() +  "rotate.gif");  
		if (ownerModule.extraTreeSource != null)
			ownerModule.extraTreeSource.setPreferredTaxa(treeDisplay.getTaxa());
		extraTreeDisplay =ownerModule.treeDrawCoordTask.createOneTreeDisplay(mainTreeDisplay.getTaxa(), mainTreeDisplay.getWindow()); //TODO: set tree display when tree is set for first time
		mainTreeDisplay.add(extraTreeDisplay);
		extraTreeDisplay.autoStretchIfNeeded = true;
		if (mainTreeDisplay.isUp())
			extraTreeDisplay.setOrientation(TreeDisplay.DOWN);
		else if (mainTreeDisplay.isDown())
			extraTreeDisplay.setOrientation(TreeDisplay.UP);
		else if (mainTreeDisplay.isRight())
			extraTreeDisplay.setOrientation(TreeDisplay.LEFT);
		else if (mainTreeDisplay.isLeft())
			extraTreeDisplay.setOrientation(TreeDisplay.RIGHT);
		extraTreeDisplay.setAllowReorientation(false);
		extraTreeDisplay.setBounds(0, 0, 0, 0);
		extraTreeDisplay.setBackground(ColorDistribution.veryVeryVeryLightGray);
		extraTreeScroll = new TScroll(MesquiteModule.makeCommand("setExtraTree",  this), false, 1,1,1,"");
		extraTreeDisplay.add(extraTreeScroll);
		extraTreeScroll.setLocation(0,0); 
		extraExtra = new ExtraExtra(ownerModule, extraTreeDisplay, mainTreeDisplay, extraTreeScroll);
		extraTreeDisplay.addExtra(extraExtra);
		extraTreeDisplay.setVisible(true);
		extraTreeScroll.setVisible(true); 
		colorsAtNodesMain = new NumberArray(1);
		colorsAtNodesExtra = new NumberArray(1);
		decoratorMain = ownerModule.colorTask.createTreeDecorator( treeDisplay,  this);
		decoratorMain.useColorTable(MesquiteColorTable.DEFAULTALLCOLORTABLE);
		decoratorExtra = ownerModule.colorTask.createTreeDecorator( extraTreeDisplay,  this);
		decoratorExtra.useColorTable(MesquiteColorTable.DEFAULTALLCOLORTABLE);
		colorTDE = new ExtraExtraColor(ownerModule, extraTreeDisplay, decoratorExtra, this);
		extraTreeDisplay.addExtra(colorTDE);

		recalculateField(23);
	}
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		borders.rightBorder = 0;
		borders.leftBorder = 0;
		borders.topBorder = 0;
		borders.bottomBorder = 0;
		naiveFieldWidth = false;
		recalculateField(1);
		return borders;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets which extra tree is shown", "[tree number]", commandName, "setExtraTree")) {
			int index = MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0)); 

			if (MesquiteInteger.isCombinable(index)) {
				ownerModule.currentTree = index-1;
				if (ownerModule.extraTreeSource == null)
					return null;
				Tree tree = ownerModule.extraTreeSource.getTree(taxa, ownerModule.currentTree);
				if (tree == null && !MesquiteThread.isScripting()){
					ownerModule.alert("No comparison tree is available.");
					turnOff();
					return null;
				}
				setExtraTree(ownerModule.extraTreeSource.getTree(taxa, ownerModule.currentTree), ownerModule.currentTree+1);

			}
		}

		return null;
	}
	void recalculateField(int where){
		if (mainTreeDisplay == null || mainTreeDisplay.getTreeDrawing() == null)
			return;

		borders.rightBorder = 0;
		borders.leftBorder = 0;
		borders.topBorder = 0;
		borders.bottomBorder = 0;
		if (mainTreeDisplay.isUp()) { // x y w h
			borders.topBorder = mainTreeDisplay.getHeight()/2;
			extraTreeDisplay.setAllowReorientation(true);
			extraTreeDisplay.setOrientation(TreeDisplay.DOWN);
			extraTreeDisplay.setAllowReorientation(false);
			extraTreeDisplay.setBounds(mainTreeDisplay.effectiveFieldLeftMargin(), mainTreeDisplay.effectiveFieldTopMargin()-borders.topBorder, mainTreeDisplay.effectiveFieldWidth(),borders.topBorder);
			extraTreeScroll.setLocation(extraTreeDisplay.getWidth()-extraTreeScroll.getWidth()-2, 2); 
		}
		else if (mainTreeDisplay.isDown()) {  // x y w h
			borders.bottomBorder = mainTreeDisplay.getHeight()/2;
			extraTreeDisplay.setAllowReorientation(true);
			extraTreeDisplay.setOrientation(TreeDisplay.UP);
			extraTreeDisplay.setAllowReorientation(false);
			extraTreeDisplay.setBounds(mainTreeDisplay.effectiveFieldLeftMargin(), mainTreeDisplay.effectiveFieldTopMargin()+ mainTreeDisplay.effectiveFieldHeight(), mainTreeDisplay.effectiveFieldWidth(), borders.bottomBorder);
			extraTreeScroll.setLocation(extraTreeDisplay.getWidth()-extraTreeScroll.getWidth()-2, extraTreeDisplay.getHeight()-extraTreeScroll.getHeight()-2); 
		}
		else if (mainTreeDisplay.isRight()) { // x y w h
			borders.rightBorder = mainTreeDisplay.getWidth()/2;
			extraTreeDisplay.setAllowReorientation(true);
			extraTreeDisplay.setOrientation(TreeDisplay.LEFT);
			extraTreeDisplay.setAllowReorientation(false);
			extraTreeDisplay.setBounds(mainTreeDisplay.effectiveFieldLeftMargin()+ mainTreeDisplay.effectiveFieldWidth(), mainTreeDisplay.effectiveFieldTopMargin(), borders.rightBorder, mainTreeDisplay.effectiveFieldHeight());
			extraTreeScroll.setLocation(extraTreeDisplay.getWidth()-extraTreeScroll.getWidth()-2, extraTreeDisplay.getHeight()-extraTreeScroll.getHeight()-2); 
		}
		else if (mainTreeDisplay.isLeft()) {  // x y w h
			borders.leftBorder = mainTreeDisplay.getWidth()/2;
			extraTreeDisplay.setAllowReorientation(true);
			extraTreeDisplay.setOrientation(TreeDisplay.RIGHT);
			extraTreeDisplay.setAllowReorientation(false);
			extraTreeDisplay.setBounds(mainTreeDisplay.effectiveFieldLeftMargin()-borders.leftBorder, treeDisplay.effectiveFieldTopMargin(), borders.leftBorder, mainTreeDisplay.effectiveFieldHeight());
			extraTreeScroll.setLocation(2, extraTreeDisplay.getHeight()-extraTreeScroll.getHeight()-2); 
		}
		extraTreeDisplay.setFont(mainTreeDisplay.getFont());
		extraTreeDisplay.setFieldSize(extraTreeDisplay.getWidth(), extraTreeDisplay.getHeight());
	}


	void turnOnOff(boolean on){
		mainTreeDisplay.reviseBorders(false);
		mainTreeDisplay.removeExtra(this);
		extraTreeDisplay.removeExtra(colorTDE);
		forceRefresh();
	}

	void forceRefresh(){
		recalculateField(2);
		mainTreeDisplay.redoCalculations(78344);
		extraTreeDisplay.redoCalculations(78243);
		repaintBoth();
	}
	void repaintBoth(){
		ownerModule.mainPending = 2;
		ownerModule.extraPending = 2;
		extraTreeDisplay.forceRepaint();
		mainTreeDisplay.forceRepaint();
		extraTreeDisplay.forceRepaint();
		mainTreeDisplay.forceRepaint();
	}
	/*=======================================================*/
	boolean nearRoot(Tree tree, int  node){
		int depth = tree.depthToAncestor(node, tree.getRoot());
		return depth>0 && depth<5;
	}
	/*-----------------------------------------*/
	/** Fills array with sequence of taxa for coloring */
	private void fillTaxonSequence(Tree tree, int node, double[] states, MesquiteInteger num, int jump) {
		if (tree.nodeIsTerminal(node)){
			int t = tree.taxonNumberOfNode(node);
			states[t] = num.getValue();
			num.increment();
		}
			
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (nearRoot(tree, node))
				num.add(jump);
			fillTaxonSequence(tree, d, states, num, jump);
			if (nearRoot(tree, node))
				num.add(jump);
		}
	}

	/*=======================================================*/
	void rotateAndRefresh(){
		boolean mainRotated = false;
		boolean extraRotated = false;
		if (mainTree != null){
			int tries = 0;
			boolean rotated = true;
			while (tries++<20 && rotated){
				extraRotated = ownerModule.rotatorTask.adjustTreeToMatch(extraTree, mainTree, null, null, null);
				if (ownerModule.rotateMainTree.getValue()) {
					ownerModule.rotatorTask.adjustTreeToMatch(mainTree, extraTree, null, null, null);
				}
				rotated = extraRotated || mainRotated;
			}
			extraRotated = ownerModule.rotatorTask.adjustTreeToMatch(extraTree, mainTree, null, null, null);
		}
		if (ownerModule.showColors.getValue()){
			double[][] colorStatesM = new double[1][taxa.getNumTaxa()];
			MesquiteInteger num = new MesquiteInteger(1);
			int jump = mainTree.numberOfVisibleTerminalsInClade(mainTree.getRoot())/8;
			if (jump<5)
				jump = 5;
			fillTaxonSequence(mainTree, mainTree.getRoot(), colorStatesM[0], num, jump);
			colorReconstructor.reconstruct(mainTree, colorStatesM, false, true, null);
			colorsAtNodesMain.resetSize(mainTree.getNumNodeSpaces());
			colorsAtNodesMain.deassignArray();
			colorReconstructor.placeReconstructedStates(colorsAtNodesMain);
			colorStates = new ContinuousAdjustable(taxa, taxa.getNumTaxa());
			for (int it = 0; it< taxa.getNumTaxa(); it++)
				colorStates.setState(it, 0, colorStatesM[0][it]);

			colorReconstructor.reconstruct(extraTree, colorStatesM, false, true, null);
			colorsAtNodesExtra.resetSize(extraTree.getNumNodeSpaces());
			colorsAtNodesExtra.deassignArray();
			colorReconstructor.placeReconstructedStates(colorsAtNodesExtra);

		}
		recalculateField(3);
		extraTreeDisplay.setTree(extraTree);
		extraTreeDisplay.redoCalculations(17463);
		extraTreeDisplay.recalculatePositions();
		extraTreeDisplay.setVisible(true);

		if (ownerModule.rotateMainTree.getValue()) {
			mainTreeDisplay.redoCalculations(12263);
			mainTreeDisplay.recalculatePositions();
		}
		repaintBoth();	
		if (mainRotated)
			mainTree.notifyListeners(ownerModule, new Notification(MesquiteListener.PARTS_SWAPPED));
	}
	/*=======================================================*/
	/*=======================================================*/
	void setExtraTree(Tree tree, int whichNumber){
		if (extraTreeDisplay == null || tree == null)
			return;
		extraTree = tree.cloneTree();
		extraTreeScroll.setCurrentValue(whichNumber);
		rotateAndRefresh();
	}
	public void setTree(Tree tree) {
		mainTree = (MesquiteTree)tree;

		if (tree == null)
			return;
		taxa = mainTree.getTaxa();
		if (ownerModule.extraTreeSource == null){
			ownerModule.turnOff();
			return;
		}
		if (extraTreeScroll!= null)  //Make sure this is done if later turned on
			extraTreeScroll.setMaximumValue(ownerModule.extraTreeSource.getNumberOfTrees(tree.getTaxa()));
		if (ownerModule.currentTree>= ownerModule.extraTreeSource.getNumberOfTrees(tree.getTaxa()))
			ownerModule.currentTree = 0;
		Tree extraTree = ownerModule.extraTreeSource.getTree(tree.getTaxa(), ownerModule.currentTree);
		if (extraTree == null){
			ownerModule.turnOff();
			return;
		}
		setExtraTree(extraTree, ownerModule.currentTree+1);
		if (boxEdges == null)
			boxEdges = new DoubleArray(tree.getTaxa().getNumTaxa());
		else if (tree.getTaxa().getNumTaxa()>boxEdges.getSize())
			boxEdges.resetSize(tree.getTaxa().getNumTaxa());
		boxEdges.deassignArray();

	}


	int lastOrientation = -100;
	/* ========================================= */
	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		//pending
		if (ownerModule.mainPending>0){
			ownerModule.mainPending--; //this has already been done
			if (ownerModule.extraPending==0){ //extra has been done, and now that this had been done, extra can be called again
				extraTreeDisplay.forceRepaint();
			}
		}
		mainTree = (MesquiteTree)tree;
		if (extraTreeScroll!= null){  //Make sure this is done if later turned on
			extraTreeScroll.setMaximumValue(ownerModule.extraTreeSource.getNumberOfTrees(tree.getTaxa()));
		}
		if (!treeDisplay.isUpDownRightLeft()){
			ownerModule.turnOff();
			return;
		}
		else
			if (lastOrientation != treeDisplay.getOrientation()){
				recalculateField(4);
				extraTreeDisplay.redoCalculations(871129);
				treeDisplay.repaint();
				lastOrientation = treeDisplay.getOrientation();
			}
		if (extraTree == null)
			return;
		Taxa taxa = mainTree.getTaxa();

		TaxonPolygon[] mainPolys = mainTreeDisplay.getTreeDrawing().namePolys;
		if (mainPolys == null)
			return;
		TaxonPolygon[] extraPolys = extraTreeDisplay.getTreeDrawing().namePolys;
		if (extraPolys == null)
			return;

		if (ownerModule.rotateMainTree.getValue()){
			int rootX = (int)mainTreeDisplay.getTreeDrawing().x[mainTree.getRoot()];
			int rootY = (int)mainTreeDisplay.getTreeDrawing().y[mainTree.getRoot()];
			rotateRect.x = rootX+8; rotateRect.y=rootY+8;
			rotateRect.width = 22; rotateRect.height=22;
			if (mainTreeDisplay.isUp())
				g.drawImage(rotateImage, rootX+8, rootY+8, mainTreeDisplay);
			else if (mainTreeDisplay.isDown()){
				g.drawImage(rotateImage, rootX+8, rootY-8, mainTreeDisplay);
				rotateRect.y=rootY-8;
			}
			else if (mainTreeDisplay.isLeft())
				g.drawImage(rotateImage, rootX+8, rootY+8, mainTreeDisplay);
			else if (mainTreeDisplay.isRight()){
				g.drawImage(rotateImage, rootX-24, rootY+8, mainTreeDisplay);
				rotateRect.x = rootX-24;
			}
		}
		else {
			rotateRect.x = 0; rotateRect.y=0;
			rotateRect.width = 0; rotateRect.height=0;
		}

		for (int it = 0; it<taxa.getNumTaxa(); it++){
			int xMain=0;
			int yMain=0;
			int xExtra=0;
			int yExtra=0;
			int buffer = 4;
			if (mainTree.nodeExists(mainTree.nodeOfTaxonNumber(it)) && extraTree.nodeExists(extraTree.nodeOfTaxonNumber(it))){
				if (mainTreeDisplay.isUp()){
					xMain = mainPolys[it].getBounds().x +mainPolys[it].getBounds().width/2;
					yMain = mainPolys[it].getBounds().y - buffer;
					xExtra = extraPolys[it].getBounds().x +extraPolys[it].getBounds().width/2;
					yExtra = extraPolys[it].getBounds().y +extraPolys[it].getBounds().height + buffer;;
				}
				else if (mainTreeDisplay.isDown()){
					xMain = mainPolys[it].getBounds().x +mainPolys[it].getBounds().width/2;
					yMain = mainPolys[it].getBounds().y +mainPolys[it].getBounds().height + buffer;
					xExtra = extraPolys[it].getBounds().x +extraPolys[it].getBounds().width/2;
					yExtra = extraPolys[it].getBounds().y - buffer;
				}
				else if (mainTreeDisplay.isLeft()){
					xMain = mainPolys[it].getBounds().x - buffer;
					yMain = mainPolys[it].getBounds().y +mainPolys[it].getBounds().height/2;
					xExtra = extraPolys[it].getBounds().x +extraPolys[it].getBounds().width + buffer;
					yExtra = extraPolys[it].getBounds().y +extraPolys[it].getBounds().height/2;
				}
				else if (mainTreeDisplay.isRight()){
					xMain = mainPolys[it].getBounds().x +mainPolys[it].getBounds().width + buffer;
					yMain = mainPolys[it].getBounds().y +mainPolys[it].getBounds().height/2;
					xExtra = extraPolys[it].getBounds().x - buffer;
					yExtra = extraPolys[it].getBounds().y +extraPolys[it].getBounds().height/2;
				}
				drawLine(xMain, yMain, xExtra, yExtra, g);
			}

		}
		extraTreeDisplay.repaint();
		if (ownerModule.showColors.getValue()){
			decoratorMain.drawOnTree(tree, drawnRoot,  colorsAtNodesMain, colorStates, true, g); //decorator
		}

	}

	void drawLine(int xMain, int yMain, int xExtra, int yExtra, Graphics g){
		Color c = g.getColor();
		GraphicsUtil.drawTransparentLine(g, xMain, yMain, xExtra + extraTreeDisplay.getBounds().x, yExtra + extraTreeDisplay.getBounds().y, Color.gray, 2);
		g.setColor(c);
	}
	/*.................................................................................................................*/


	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
	}
	public boolean requestTraceMode(){
		return ownerModule.showColors.getValue();
	}
	/* ========================================= */

	void resetFieldSize(int increase){
		if (((mainTreeDisplay.isRight() || mainTreeDisplay.isLeft()) && mainTreeDisplay.effectiveFieldWidth()-mainTreeDisplay.getTipsMargin()-increase<100)
				|| ((mainTreeDisplay.isUp() || mainTreeDisplay.isDown()) && mainTreeDisplay.effectiveFieldHeight()-mainTreeDisplay.getTipsMargin()<100))
			return;

		mainTreeDisplay.reviseBorders(false);
		recalculateField(5);
		mainTreeDisplay.redoCalculations(78244);
		extraTreeDisplay.redoCalculations(78243);
		repaintBoth();
	}


	public void cursorMove(Tree tree, int x, int y, Graphics g){

	}
	public boolean cursorTouchField(Tree tree, Graphics g, int x, int y, int modifiers, int clickID){
		if (rotateRect.contains(x, y)) {
			ownerModule.alert("This symbol indicates that the primary tree is actively being reoriented by rotating the nodes to match to compared tree. This does not change the phylogenetic relationships of the primary tree; "
					+ "It changes only how the tree is presented.\n\n"
					+"To turn this off, uncheck the menu item \"Rotate Main Tree for Better Match\".");
			return true;
		}
		return false;
	}

}
/* ===================================================================================================== */
class TScroll extends MiniScroll {
	public TScroll (MesquiteCommand command, boolean stacked, int currentValue, int minValue, int maxValue, String itemName) {
		super(command, stacked, currentValue, minValue, maxValue, itemName);
		setBackground(ColorDistribution.veryVeryLightGray);
	}
	public void mouseClicked(int modifiers, int x, int y, MesquiteTool tool) {
	}

	public void paint(Graphics g){
		GraphicsUtil.fillTransparentRect(g, 0, 0, getBounds().width, getBounds().height, ColorDistribution.veryLightGray, 2);
	}

}

/* ===================================================================================================== */
class OffPanel extends MousePanel {
	ShowOtherTreeInTreeWindow ownerModule;
	TreeDisplay treeDisplay;
	Image offImage;
	public OffPanel(ShowOtherTreeInTreeWindow ownerModule, TreeDisplay treeDisplay){
		this.ownerModule = ownerModule;
		this.treeDisplay = treeDisplay;
		offImage = MesquiteImage.getImage(MesquiteModule.getRootImageDirectoryPath() + "goaway.gif");  
	}
	public void mouseClicked(int modifiers, int x, int y, MesquiteTool tool) {
		ownerModule.turnOff();
		ownerModule.iQuit();
	}

	public void paint(Graphics g){
		GraphicsUtil.fillTransparentRect(g, 0, 0, getBounds().width, getBounds().height, ColorDistribution.veryLightGray, 2);

		g.drawImage(offImage, 0, 0, treeDisplay);
	}

}
/* ===================================================================================================== */

class ExtraExtra extends TreeDisplayExtra implements TreeDisplayBkgdExtra  {
	TreeDisplay mainTreeDisplay, extraTreeDisplay;
	MesquiteTree mainTree, extraTree;
	OffPanel offPanel;
	MiniScroll scroll;
	Rectangle offRect = new Rectangle(0,0,16, 16);
	ShowOtherTreeInTreeWindow ownerModule;
	public ExtraExtra(ShowOtherTreeInTreeWindow ownerModule, TreeDisplay treeDisplay, TreeDisplay mainTreeDisplay, MiniScroll scroll) {
		super(ownerModule, treeDisplay);
		this.ownerModule = ownerModule;
		extraTreeDisplay = treeDisplay;
		offPanel = new OffPanel(ownerModule, treeDisplay);
		offPanel.setBounds(0,0, 18, 18);
		extraTreeDisplay.add(offPanel);
		offPanel.setVisible(true);
		this.mainTreeDisplay = mainTreeDisplay;
		this.scroll = scroll;
	}

	public void setTree(Tree tree) {
		scroll.repaint();

	}

	/* ========================================= */
	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		//pending
		if (ownerModule.extraPending>0){
			ownerModule.extraPending--; //this has now been done
			if (ownerModule.mainPending>0) //main has been done, and now that this had been done, extra can be called again
				mainTreeDisplay.forceRepaint();
			scroll.repaint();
		}

		extraTree = (MesquiteTree)tree;
		if (extraTree == null || mainTreeDisplay == null)
			return;
		Taxa taxa = extraTree.getTaxa();
		if (scroll!= null){  //Make sure this is done if later turned on
			scroll.setMaximumValue(ownerModule.extraTreeSource.getNumberOfTrees(tree.getTaxa()));
		}
		mainTree = (MesquiteTree)mainTreeDisplay.getTree();
		TaxonPolygon[] mainPolys = mainTreeDisplay.getTreeDrawing().namePolys;
		if (mainPolys == null)
			return;
		TaxonPolygon[] extraPolys = extraTreeDisplay.getTreeDrawing().namePolys;
		if (extraPolys == null)
			return;
		offPanel.setLocation(scroll.getLocation().x - 22, scroll.getLocation().y + 2);
		for (int it = 0; it<taxa.getNumTaxa(); it++){
			int xMain=0;
			int yMain=0;
			int xExtra=0;
			int yExtra=0;

			int buffer = 4;
			if (mainTree.nodeExists(mainTree.nodeOfTaxonNumber(it)) && extraTree.nodeExists(extraTree.nodeOfTaxonNumber(it))){
				if (mainTreeDisplay.isUp()){
					xMain = mainPolys[it].getBounds().x +mainPolys[it].getBounds().width/2;
					yMain = mainPolys[it].getBounds().y - buffer;
					xExtra = extraPolys[it].getBounds().x +extraPolys[it].getBounds().width/2;
					yExtra = extraPolys[it].getBounds().y +extraPolys[it].getBounds().height + buffer;;
				}
				else if (mainTreeDisplay.isDown()){
					xMain = mainPolys[it].getBounds().x +mainPolys[it].getBounds().width/2;
					yMain = mainPolys[it].getBounds().y +mainPolys[it].getBounds().height + buffer;
					xExtra = extraPolys[it].getBounds().x +extraPolys[it].getBounds().width/2;
					yExtra = extraPolys[it].getBounds().y - buffer;
				}
				else if (mainTreeDisplay.isLeft()){
					xMain = mainPolys[it].getBounds().x - buffer;
					yMain = mainPolys[it].getBounds().y +mainPolys[it].getBounds().height/2;
					xExtra = extraPolys[it].getBounds().x +extraPolys[it].getBounds().width + buffer;
					yExtra = extraPolys[it].getBounds().y +extraPolys[it].getBounds().height/2;
				}
				else if (mainTreeDisplay.isRight()){
					xMain = mainPolys[it].getBounds().x +mainPolys[it].getBounds().width + buffer;
					yMain = mainPolys[it].getBounds().y +mainPolys[it].getBounds().height/2;
					xExtra = extraPolys[it].getBounds().x - buffer;
					yExtra = extraPolys[it].getBounds().y +extraPolys[it].getBounds().height/2;
				}
				drawLine(xMain, yMain, xExtra, yExtra, g);
			}

		}
		g.drawString(extraTree.getName(), 4, extraTreeDisplay.getHeight()-6); 
	}

	void drawLine(int xMain, int yMain, int xExtra, int yExtra, Graphics g){
		Color c = g.getColor();
		GraphicsUtil.drawTransparentLine(g, xMain - extraTreeDisplay.getBounds().x, yMain - extraTreeDisplay.getBounds().y, xExtra, yExtra, Color.gray, 2);
		g.setColor(c);
	}

	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
	}

	public void drawUnderTree(Tree tree, int drawnRoot, Graphics g) {
		int right = extraTreeDisplay.getBounds().width - 4;
		int bottom = extraTreeDisplay.getBounds().height - 4;
		GraphicsUtil.fillTransparentRect(g, 2, 2, right, bottom, ColorDistribution.veryLightGray, 2);
		/*	GraphicsUtil.drawTransparentLine(g, 2, 2, right, 2, Color.orange, 2);
		GraphicsUtil.drawTransparentLine(g, 2, 2, 2, bottom, Color.orange, 2);
		GraphicsUtil.drawTransparentLine(g, 2, bottom, right, bottom, Color.orange, 2);
		GraphicsUtil.drawTransparentLine(g, right, 2, right, bottom, Color.orange, 2);
		 */
	}


	public void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
	}

}

class ExtraExtraColor extends TreeDisplayExtra {
	ShowOtherTreeInTreeWindow ownerModule;
	Tree extraTree;
	TreeDecorator decorator;
	ShowOtherTreeExtra mainTDE;

	public ExtraExtraColor(ShowOtherTreeInTreeWindow ownerModule, TreeDisplay treeDisplay, TreeDecorator decorator, ShowOtherTreeExtra mainTDE) {
		super(ownerModule, treeDisplay);
		this.ownerModule = ownerModule;
		extraTree = treeDisplay.getTree();
		this.decorator = decorator;
		this.mainTDE = mainTDE;
	}

	public void setTree(Tree tree) {
		
		extraTree = tree;
	}

	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		if (ownerModule.showColors.getValue()){
			decorator.drawOnTree(tree, tree.getRoot(),  mainTDE.colorsAtNodesExtra, mainTDE.colorStates, true, g); //decorator
		}
		
	}

	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
		
	}
	public boolean requestTraceMode(){
		return ownerModule.showColors.getValue();
	}
}
