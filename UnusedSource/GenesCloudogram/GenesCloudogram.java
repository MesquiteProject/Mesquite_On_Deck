/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.GenesCloudogram;
/*~~  */

import java.util.*;

import java.awt.*;
import java.awt.event.KeyEvent;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.*;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.AdjustTreeToMatchTree;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.RerootTreeToMatchTree;
import mesquite.soga.lib.StretchTreeToMatchTree;
import mesquite.soga.lib.TreeNodeMatcher;

/* ======================================================================== */
public class GenesCloudogram extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	CloudogramExtra cloudExtra;
	AdjustTreeToMatchTree rerootTask, rotateTask, stretchTask;
	TreeSourceDefinite extraTreeSource;
	MesquiteMenuItemSpec nextGeneTreeMMS;
	boolean useCurvedLines = true;
	//replaced by Thicket
	/* TO DO:
	* CALCULATIONS
	* calculations option dialog
			* live updating
			* parallelization (# threads)
	 * hiring menu for rerooter, etc
	 * allow menu items for employees
	 * snapshot of rerooter, etc.
	 * parallelization
	 * DISPLAY
	 * display options:
	 		* use gene tree branch lengths
	 		* darkness, width, etc.
	 		* options for tree muting
	 * adjust floating above branch so as not to leave artifact spur?
	 * */
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extraTreeSource = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
		rerootTask = (AdjustTreeToMatchTree)hireEmployee(RerootTreeToMatchTree.class, "Rerooting method to match species tree");
		rotateTask = (AdjustTreeToMatchTree)hireNamedEmployee(AdjustTreeToMatchTree.class, "#SimpleTreeRotateToMatch");
		stretchTask = (AdjustTreeToMatchTree)hireNamedEmployee(StretchTreeToMatchTree.class, "#SimpleTreeStretchToMatch");

		makeMenu("Cloudogram");
		addMenuItem( "Calculate", makeCommand("calculate",  this));
		addMenuItem( "Draw Clouds", makeCommand("repaint",  this));
		addMenuSeparator( );
		addMenuItem( "Close Cloudogram", makeCommand("closeCloudogram",  this));
		addMenuSeparator( );
		addMenuItem("Display Options...", new MesquiteCommand("queryDisplay", this));
		nextGeneTreeMMS = addMenuItem("Show Individual Gene Trees", new MesquiteCommand("nextGeneTree", this));
		nextGeneTreeMMS.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		MesquiteMenuItemSpec nextHigherMmis = addMenuItem("Previous Gene Tree", new MesquiteCommand("prevGeneTree", this));
		nextHigherMmis.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		MesquiteMenuItemSpec mmis = addMenuItem("Show All Gene Trees", new MesquiteCommand("showAll", this));
		mmis.setShortcut(KeyEvent.VK_A); // all
		mmis.setShortcutNeedsShift(true);
		addMenuSeparator( );
		return true;
	} 

	/*.................................................................................................................*/
	public String getName() {
		return "(!) Gene Trees Cloudogram";
	}


	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows gene cloudogram on the tree." ;
	}

	public boolean queryDisplay(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Gene Cloudogram display",buttonPressed);  
		//	dialog.addLabel("When a clade is in focus:");
		Checkbox curvedCB = dialog.addCheckBox("Use curved lines", useCurvedLines);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			useCurvedLines = curvedCB.getState();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of cloudogram", "[on or off]", commandName, "closeCloudogram")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Repaint the cloudogram", "[]", commandName, "repaint")) {
			cloudExtra.okToDraw = true;
			cloudExtra.refresh();
		}
		else if (checker.compare(this.getClass(), "Recalculate the cloudogram", "[]", commandName, "calculate")) {
			cloudExtra.doCalcs(true);
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryDisplay")) {
			if (queryDisplay()){
				if (!MesquiteThread.isScripting()){
					cloudExtra.okToDraw = true;
					cloudExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows previous gene tree", null, commandName, "prevGeneTree")) {
			cloudExtra.prevGeneTree();
		}
		else if (checker.compare(this.getClass(), "Shows next lower alarm", null, commandName, "nextGeneTree")) {
			cloudExtra.nextGeneTree();
		}
		else if (checker.compare(this.getClass(), "Show all alarms", null, commandName, "showAll")) {
			cloudExtra.showAll();
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		cloudExtra = new CloudogramExtra(this, treeDisplay);
		//	extraTreeSource.setPreferredTaxa(treeDisplay.getTaxa());
		MesquiteTree gT = (MesquiteTree)extraTreeSource.getTree(treeDisplay.getTaxa(), 0);
		return cloudExtra;
	}
	/*.................................................................................................................*/
	public void endJob() {
		if (cloudExtra != null)
			cloudExtra.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (cloudExtra != null) {
			cloudExtra.calculationsStale = true;
			cloudExtra.refresh();
		}
	}

	/*.................................................................................................................*/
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
	}


}
/* ======================================================================== */
class CloudogramExtra extends TreeDisplayExtra implements Commandable, ArcToolsClient   {
	GenesCloudogram module;
	ArcToolManager atManager;
	protected NameReference excludeNR, focalCladeNR;

	boolean calculationsStale =true;
	boolean repaintRequested = false;
	boolean okToDraw = false;

	int geneTreeShown = -1;  //set to 0 to start with single tree
	MesquiteTree myTree;
	TreeDisplayLegendSimpleText legend;
	String legendMessage = "";
	double[] gx, gy;
	int[] nodeCorrespondences;
	Vector geneTrees = new Vector();

	public CloudogramExtra (GenesCloudogram ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		excludeNR = ArcUtils.excludeNR;
		focalCladeNR = ArcUtils.focalCladeNR;
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);
		legend = new TreeDisplayLegendSimpleText(treeDisplay);
		legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);
	}
	public void changed(NameReference whatChangedNR, boolean live) {
			if (whatChangedNR.equals(excludeNR) || whatChangedNR.equals(focalCladeNR))
				calculationsStale = true;
			refresh();
			ignoreSetTree = false;
		}
		boolean ignoreSetTree = false;
		public void aboutToChange(NameReference whatChangedNR, boolean live) {
			if (whatChangedNR.equals(excludeNR))
				return;
			ignoreSetTree = true;

		}
		public boolean respondsLive(){ return true; }
	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return true; }
	public boolean usesFocalNode(){ return false; }
	public boolean usesFocalClade(){ return true; }
	public boolean permitFocalCladeAsTip(){ return false; }
	public boolean permitFocalNodeAsInternal(){return false;}
	public boolean usesHidden(){ return false; }
	public boolean usesLock(){ return false; }
	public TreeDisplayExtra getOperator(){ return this;}

	/* ................................................................................................................. */
	void resetLegend(){
		String s ="Cloudogram\n";
		boolean w = false;
		if (geneTreeShown <0){
			if (repaintRequested){
				w = true;
				s += "To show clouds of gene trees, select Draw Clouds from Cloudogram menu\n---\n";
			}
			else if (calculationsStale){
				w = true;
				s += "Gene tree fitting needs to be calculated. Select Calculate from Cloudogram menu\n---\n";
			}
		}

		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		s += "\n\n";
		if (!w)
			s += "\n---\nIf no gene tree clouds are showing, select Draw Clouds from Cloudogram menu\n";
		legend.setText(s);
		legend.checkSize();
	}
	/*.....#####################################################...*/
	void ooooooooCALCSooooooooooooooooooo(){
	}
	/*.....#####################################################...*/

	void doCalcs(boolean andDraw){
		Debugg.errln("@doCalcs start");
		MesquiteTree tree = myTree;
		Taxa taxa = tree.getTaxa();
		MesquiteTree speciesTree = new MesquiteTree(taxa);
		speciesTree.setToClone((MesquiteTree)tree);//make clone and reset branch lengths to be pixel based 
		branchLengthFit = false;
		int numTrees = module.extraTreeSource.getNumberOfTrees(taxa);
		anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		geneTrees.removeAllElements();
		if (anyExcluded)
			ArcUtils.designateInternals(speciesTree, speciesTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		if (geneTreeShown>=0){
			MesquiteTree geneTree = new MesquiteTree(taxa);
			MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, geneTreeShown);
			geneTree.setToClone(gT); //clone gene tree because we don't want to change it
			geneTree.pruneTaxaNotInCommon(speciesTree, false);
			module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
			module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
			geneTrees.addElement(geneTree);
		}
		else {
			if (numTrees>100)
				module.log("Calculating fit of gene trees into species tree ");
			for (int ig = 0; ig< numTrees; ig++){
				MesquiteTree geneTree = new MesquiteTree(taxa);
				MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, ig);
				geneTree.setToClone(gT); //clone gene tree because we don't want to change it
				geneTree.pruneTaxaNotInCommon(speciesTree, false);
				//Reroot tree to approximate species tree
				module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
				//Rotate nodes to appoximate sequence in species tree
				module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
				geneTrees.addElement(geneTree);
				if (numTrees>100 && ig != 0) {
					if ((ig+1) % 100 == 0)
						module.log(" " + (ig+1));
					else if ((ig+1)  % 10 == 0)
						module.log(".");
				}
			}
			if (numTrees>100)
				module.logln(" ");
		}


		if (useBranchLengths && treeDisplay.showBranchLengths() && branchLengthFit)
			legendMessage = "Branch-length fitting: Gene trees placed on species tree using rescaled branch lengths based on a criterion that is heuristic, NOT based on population genetics theory.";
		else 
			legendMessage = "Topology-only fitting: Gene trees placed on species tree by approximate matches of clade composition, NOT based on population genetics theory.";
		if (numTrees>0 && geneTreeShown<0)
			legendMessage += "\n" + numTrees + " gene trees drawn";
		okToDraw = andDraw;
		calculationsStale = false;
		Debugg.errln("@doCalcs done");

		refresh();


	}


	/*.....#####################################################...*/
	void ooooooooDRAWINGooooooooooooooooooo(){
	}
	/*.....#####################################################...*/

	void resetNodeLocStorage(int numNodeSpacesG){
		if (gx == null || gx.length<numNodeSpacesG){
			gx = new double[numNodeSpacesG];
			gy = new double[numNodeSpacesG];
		}
		for (int i = 0; i<gx.length; i++){
			gx[i] = MesquiteDouble.unassigned;
			gy[i] = MesquiteDouble.unassigned;
		}	
	}

	void pixelsToBranchLengths(MesquiteTree tree, int node, double[] pixels){
		if (node != tree.getRoot())
			tree.setBranchLength(node, Math.abs(pixels[node]-pixels[tree.motherOfNode(node)]), false);
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			pixelsToBranchLengths(tree, d, pixels);
		}
	}

	float minMax(float current, float min, float max){
		if (current>max)
			return max;
		if (current<min)
			return min;
		return current;
	}
	/*.................................................................................................................*/
	Random rng = new Random();
	double choose(double current, double option, boolean LT){
		if (LT){
			if (current == MesquiteDouble.unassigned || current<option)
				return option;
		}
		else {
			if (current == MesquiteDouble.unassigned || current>option)
				return option;
		}
		return current;
	}
	int randomBlock = 20;
	double randomJiggle(boolean isX, boolean isTerminal){
		//jiggle unless it's terminal, updown, and Y, or terminal, rightleft, and X
		if (isTerminal){
			if (!isX && (treeDisplay.isUp() || treeDisplay.isDown()))
				return 0;
			if (isX && (treeDisplay.isRight() || treeDisplay.isLeft()))
				return 0;
		}
		return (rng.nextDouble()-0.5)*randomBlock;
	}

	public void nodeLocsGeneTreeWithoutLengths(MesquiteTree geneTree, int geneNode, int drawnSpeciesRoot) {
		double rootmostDaughter = MesquiteDouble.unassigned;
		for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			nodeLocsGeneTreeWithoutLengths(geneTree, d, drawnSpeciesRoot);
			if (treeDisplay.isUp() || treeDisplay.isDown())
				rootmostDaughter= choose(rootmostDaughter, gy[d], treeDisplay.isUp());
			else if (treeDisplay.isRight() || treeDisplay.isLeft())
				rootmostDaughter= choose(rootmostDaughter, gx[d], treeDisplay.isLeft());
		}
		if (nodeCorrespondences[geneNode] >0){
			double randomX = randomJiggle(true, geneTree.nodeIsTerminal(geneNode));
			double randomY =  randomJiggle(false, geneTree.nodeIsTerminal(geneNode));
			double daughterBoostX = 0;
			double daughterBoostY = 0;
			if (geneTree.nodeIsInternal(geneNode)) {
				if (nodeCorrespondences[geneNode] == nodeCorrespondences[geneTree.motherOfNode(geneNode)] && drawnSpeciesRoot != nodeCorrespondences[geneNode]){
					double boost = 0.5 + 0.2*(rng.nextDouble());
					if (treeDisplay.isUp() || treeDisplay.isDown()){
						double defNodeY = treeDisplay.getTreeDrawing().y[nodeCorrespondences[geneNode]];
						daughterBoostY = -((defNodeY-rootmostDaughter)*boost);
					}
					else if (treeDisplay.isRight() || treeDisplay.isLeft()){
						double defNodeX = treeDisplay.getTreeDrawing().x[nodeCorrespondences[geneNode]];
						daughterBoostX = -((defNodeX-rootmostDaughter)*boost);
					}
				}
			}
			gx[geneNode] = treeDisplay.getTreeDrawing().x[nodeCorrespondences[geneNode]] + randomX + daughterBoostX;
			gy[geneNode] = treeDisplay.getTreeDrawing().y[nodeCorrespondences[geneNode]] + randomY + daughterBoostY;
		}
		else {
			gx[geneNode] = MesquiteDouble.unassigned;
			gy[geneNode] = MesquiteDouble.unassigned;
		}

	}

	public void nodeLocsGeneTreeWithLengths(MesquiteTree geneTree, int geneNode, double mothersPixel) {
		double thisPixel = mothersPixel;
		if (nodeCorrespondences[geneNode] >0){
			if (treeDisplay.isUp() || treeDisplay.isDown())
				gx[geneNode] = treeDisplay.getTreeDrawing().x[nodeCorrespondences[geneNode]];
			else if (treeDisplay.isRight() || treeDisplay.isLeft())
				gy[geneNode] = treeDisplay.getTreeDrawing().y[nodeCorrespondences[geneNode]];
			double thisLength = geneTree.getBranchLength(geneNode, 0);
			if (treeDisplay.isUp())
				gy[geneNode] = thisPixel = mothersPixel - thisLength;
			else if (treeDisplay.isDown())
				gy[geneNode] = thisPixel = mothersPixel + thisLength;
			else if (treeDisplay.isRight())
				gx[geneNode] = thisPixel = mothersPixel + thisLength;
			else if ( treeDisplay.isLeft())
				gx[geneNode] = thisPixel = mothersPixel - thisLength;
		}
		else {
			gx[geneNode] = MesquiteDouble.unassigned;
			gy[geneNode] = MesquiteDouble.unassigned;
		}
		for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			nodeLocsGeneTreeWithLengths(geneTree, d, thisPixel);
		}

	}

	void drawBranch(Graphics2D g, double xN, double yN, double xD, double yD, float thickness){
		if (!module.useCurvedLines)
			GraphicsUtil.drawLine(g, xN, yN, xD, yD, thickness);
		else {
			if (treeDisplay.isUp()){
				if (xD<xN)
					GraphicsUtil.drawArc( g, xD, yD-(yN-yD), (xN-xD)*2, (yN-yD)*2, 180, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN - (xD-xN), yD-(yN-yD), (xD-xN)*2, (yN-yD)*2, 0, -90, thickness);
			}
			else if (treeDisplay.isDown()){
				if (xD<xN)
					GraphicsUtil.drawArc( g, xD, yN, (xN-xD)*2, (yD-yN)*2, 90, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN - (xD-xN), yN, (xD-xN)*2, (yD-yN)*2, 0, 90, thickness);
			}
			else if (treeDisplay.isRight()){
				if (yD<yN)
					GraphicsUtil.drawArc( g, xN, yD, (xD-xN)*2, (yN-yD)*2, 90, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN, yN-(yD-yN), (xD-xN)*2, (yD-yN)*2, 180, 90, thickness);

			}
			else if ( treeDisplay.isLeft()){
				if (yD<yN)
					GraphicsUtil.drawArc( g, xD-(xN-xD), yD, (xN-xD)*2, (yN-yD)*2, 0, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xD-(xN-xD), yN-(yD-yN),  (xN-xD)*2, (yD-yN)*2, 0, -90, thickness);
			}
		}
	}
	/*.................................................................................................................*/
	void drawGeneTree(MesquiteTree geneTree,int node, Graphics2D g, MesquiteTree speciesTree,  int drawnRoot) {
		if (geneTree.nodeIsInternal(node)){
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				drawGeneTree(geneTree,d, g, speciesTree, drawnRoot);
				if (anyExcluded && (ArcUtils.isDesignatedNode(speciesTree, d, excludeNR) || ArcUtils.isDesignatedNode(speciesTree, node, excludeNR))){
				}
				else if (MesquiteDouble.isCombinable(gx[node]) && MesquiteDouble.isCombinable(gy[node]) && MesquiteDouble.isCombinable(gx[d]) && MesquiteDouble.isCombinable(gy[d])) {
					//Graphics2D g2 = (Graphics2D)g.create();
					if (focalCladeInSpeciesTree<0 || (speciesTree.isAncestor(focalCladeInSpeciesTree, nodeCorrespondences[node]) || speciesTree.isAncestor(focalCladeInSpeciesTree, nodeCorrespondences[d]))){
						if (nodeCorrespondences[node] == drawnRoot)
							drawBranch(g, gx[node], gy[node], gx[d], gy[d], rootDaughterThickness);
						else 
							drawBranch(g, gx[node], gy[node], gx[d], gy[d], focalThickness);
					}
					else 
						drawBranch(g, gx[node], gy[node], gx[d], gy[d], outerThickness);
					//g2.dispose();
				}
			}
		}
	}


	int focalCladeInSpeciesTree =-1;
	boolean anyExcluded = false;
	boolean useBranchLengths = true;
	boolean branchLengthFit = false;
	int numGeneTreesDrawn = 0;
	//MesquiteTimer[] timers = MesquiteTimer.makeTimers(6);
	MesquiteDouble lengthsCenterOffset = new MesquiteDouble();
	float rootDaughterThickness, focalThickness, outerThickness;
	TreeNodeMatcher nodeMatcher = new TreeNodeMatcher();

	/*....##############################################################################....*/
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	void stretchAndDrawGeneTree(Taxa taxa, MesquiteTree speciesTree, MesquiteTree speciesTreeRescaled, int drawnRoot, MesquiteTree tempGeneTree, MesquiteTree geneTree, Graphics g){

		//Stretching to match pixels
		tempGeneTree.setToClone(geneTree);
		lengthsCenterOffset.setToUnassigned();
		//Stretch gene tree to best fit into species tree
		if (useBranchLengths && treeDisplay.showBranchLengths() && tempGeneTree.hasBranchLengths()){
			module.stretchTask.adjustTreeToMatch((MesquiteTree)tempGeneTree, (MesquiteTree)speciesTreeRescaled, null, lengthsCenterOffset, null);
		}

		//then using current tip places, do simply draw down diagonal tree
		nodeCorrespondences = nodeMatcher.getNodesCorrespondingToTargetTree(tempGeneTree, drawnRoot);
		resetNodeLocStorage(tempGeneTree.getNumNodeSpaces());
		if (useBranchLengths && treeDisplay.showBranchLengths() && tempGeneTree.hasBranchLengths()){
			branchLengthFit = true;
			double rootPixel = 0;
			if (treeDisplay.isUp())
				rootPixel = treeDisplay.getTreeDrawing().y[speciesTree.getRoot()]+lengthsCenterOffset.getValue();
			else if (treeDisplay.isDown())
				rootPixel = treeDisplay.getTreeDrawing().y[speciesTree.getRoot()]-lengthsCenterOffset.getValue();
			else if (treeDisplay.isRight())
				rootPixel = treeDisplay.getTreeDrawing().x[speciesTree.getRoot()]-lengthsCenterOffset.getValue();
			else if ( treeDisplay.isLeft())
				rootPixel = treeDisplay.getTreeDrawing().x[speciesTree.getRoot()]+lengthsCenterOffset.getValue();
			nodeLocsGeneTreeWithLengths(tempGeneTree, tempGeneTree.getRoot(), rootPixel);
			if (geneTreeShown>=0 && speciesTree.isAncestor(drawnRoot, nodeCorrespondences[tempGeneTree.getRoot()]))
				GraphicsUtil.fillOval(g, gx[tempGeneTree.getRoot()], gy[tempGeneTree.getRoot()], 16, 16);
		}
		else
			nodeLocsGeneTreeWithoutLengths(tempGeneTree, tempGeneTree.getRoot(), drawnRoot);
		drawGeneTree(tempGeneTree, tempGeneTree.getRoot(), (Graphics2D)g, speciesTree, drawnRoot);

	}
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	void drawOnTreeInner(Tree tree, int drawnRoot, Graphics g, boolean printing) {
		if (calculationsStale){
			Debugg.errln("sorry, calculationsStale");
			return;
		}
		numGeneTreesDrawn = 0;
		if (geneTreeShown<0 && !printing && !okToDraw) {
			Debugg.errln("sorry, not timeToDraw");
			return;
		}
		Taxa taxa = tree.getTaxa();
		MesquiteTree speciesTree = new MesquiteTree(taxa);
		speciesTree.setToClone((MesquiteTree)tree);//make clone and reset branch lengths to be pixel based 
		MesquiteTree speciesTreeRescaled = new MesquiteTree(taxa);
		speciesTreeRescaled.setToClone((MesquiteTree)tree);//make clone and reset branch lengths to be pixel based 
		if (useBranchLengths && treeDisplay.showBranchLengths()){
			double[] pixels = null;
			if (treeDisplay.isUp() || treeDisplay.isDown())
				pixelsToBranchLengths(speciesTreeRescaled, speciesTreeRescaled.getRoot(), treeDisplay.getTreeDrawing().y);
			else
				pixelsToBranchLengths(speciesTreeRescaled, speciesTreeRescaled.getRoot(), treeDisplay.getTreeDrawing().x);
		}
		branchLengthFit = false;
		nodeMatcher.setTargetTree(speciesTreeRescaled, drawnRoot);
		int numTrees = geneTrees.size();
		focalCladeInSpeciesTree = 	ArcUtils.findDesignatedNode((MesquiteTree)speciesTreeRescaled, focalCladeNR);
		anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTreeRescaled, excludeNR);
		if (anyExcluded)
			ArcUtils.designateInternals(speciesTreeRescaled, speciesTreeRescaled.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		Composite composite = ColorDistribution.getComposite(g);
		if (geneTreeShown>=0){
			Debugg.errln("geneTreeShown " + geneTreeShown);
			ColorDistribution.setComposite(g, ColorDistribution.alphaComposite2);
			focalThickness = 6;
			rootDaughterThickness = 4;
			outerThickness = 2;
		}
		else {
			Debugg.errln("drawing " + numTrees);
			if (numTrees >1000)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite01);  //01  good for 1000
			else if (numTrees >500)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite03);  //005
			else if (numTrees >100)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite03);  //03  good for 400
			else if (numTrees >20)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite1);  
			else
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite5);
			focalThickness = minMax((float)(300.0/numTrees), 1f, 4f); //  good for 400
			rootDaughterThickness = minMax((float)(200.0/numTrees), 0.1f, 3f);
			outerThickness = minMax((float)(50.0/numTrees), 0.1f, 1f);
			if (printing)
				focalThickness = 1;
		}
		Color c = g.getColor();
		g.setColor(ColorDistribution.strongGreen);
		MesquiteTree tempGeneTree = new MesquiteTree(taxa);
		if (geneTreeShown>=0){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(geneTreeShown);
			stretchAndDrawGeneTree(taxa, speciesTree, speciesTreeRescaled, drawnRoot, tempGeneTree, geneTree, g);
			g.drawString(geneTree.getName(), 30, 30);
		}
		else
			for (int ig = 0; ig< numTrees; ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				stretchAndDrawGeneTree(taxa, speciesTree, speciesTreeRescaled, drawnRoot, tempGeneTree,geneTree, g);
				numGeneTreesDrawn ++;
			}

		ColorDistribution.setComposite(g, composite);
		g.setColor(c);
	
		if (useBranchLengths && treeDisplay.showBranchLengths() && branchLengthFit)
			legendMessage = "Branch-length fitting: Gene trees placed on species tree using rescaled branch lengths based on a criterion that is heuristic, NOT based on population genetics theory.";
		else 
			legendMessage = "Topology-only fitting: Gene trees placed on species tree by approximate matches of clade composition, NOT based on population genetics theory.";
		if (numGeneTreesDrawn>0)
			legendMessage += "\n" + numGeneTreesDrawn + " gene trees drawn";
		okToDraw = false;
		repaintRequested = false;
	}

	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		Debugg.errln("@drawOnTree Start");
		drawOnTreeInner(tree, drawnRoot, g, false);
		Debugg.errln("@drawOnTree Done");
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {

		boolean wasPR = okToDraw;
		okToDraw = true;
		drawOnTreeInner(tree, node, g, true);
		okToDraw = wasPR;
	}
	/*.....#####################################################...*/
	void ooooooooENDDRAWINGooooooooooooooooooo(){
	}
	/*.....#####################################################...*/

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		return null;
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}
	int getNumGeneTrees(){
		if (myTree != null)
			return module.extraTreeSource.getNumberOfTrees(myTree.getTaxa());
		return 0;
	}

	public void showAll(){
		geneTreeShown = -1;
		resetShowIndividual();
		refresh();
	}
	public void prevGeneTree(){
		if (geneTreeShown <= 0)
			return;
		geneTreeShown--;
		resetShowIndividual();
		treeDisplay.repaint();
	}
	public void nextGeneTree(){
		if (geneTreeShown >=getNumGeneTrees())
			return;
		geneTreeShown++;
		resetShowIndividual();
		treeDisplay.repaint();

	}
	protected void resetShowIndividual(){
		if (geneTreeShown<0){
			module.nextGeneTreeMMS.setName("Show Individual Gene Trees");
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else  {  //ordinal being shown
			module.nextGeneTreeMMS.setName("Next Gene Tree");
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}
	/*.................................................................................................................*/
	String taxaList(boolean[] taxa){
		String s = "";
		for (int it = 0; it<taxa.length; it++)
			if (taxa[it]) s += " " + it;
		return s;
	}

	public void turnOff() {
		if (atManager != null)
			atManager.deregisterToListen(this);
		removePanelPlease(legend);
		super.turnOff();
	}

	void refresh(){
		repaintRequested = true;
		resetLegend();
		treeDisplay.repaint();
	}
	public int requestMuteTree(){
		return 1;
	}
	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return true;
	}
	public void setTree(Tree tree) {
	if (ignoreSetTree)
	return;
		myTree = (MesquiteTree)tree;
		calculationsStale = true;
		refresh();
		Debugg.errln("setTree");
	}

	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		return null;
	}
}

/*Old direct version which didn't work really but here in case we need to resurrect direct method
 * 	public void nodeLocsGeneTree(MesquiteTree geneTree, MesquiteTree speciesTree, double[] gx, double[] gy, double[] leftmost, double[] rightmost,  int node, Graphics g) {
		if (geneTree.nodeIsTerminal(node)){
			int nodeInSpeciesTree = speciesTree.nodeOfTaxonNumber(geneTree.taxonNumberOfNode(node));
			if (nodeInSpeciesTree > 0){
				gx[node] = treeDisplay.getTreeDrawing().x[nodeInSpeciesTree] + (rng.nextDouble()-0.5)*10;
				gy[node] = treeDisplay.getTreeDrawing().y[nodeInSpeciesTree] + (rng.nextDouble()-0.5)*10;
			}
			else {
				gx[node] = -1;
				gy[node] = -1;
			}
			leftmost[node]= gx[node];
			rightmost[node]= gx[node];
		}
		else {
			double left = -1;
			double right = -1;
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				nodeLocsGeneTree(geneTree, speciesTree,gx, gy, leftmost, rightmost, d, g);
				if (leftmost[d]>=0 && (left == -1 || leftmost[d]<left))
					left = leftmost[d];
				if (rightmost[d]>=0 && (right == -1 || rightmost[d]>right))
					right = rightmost[d];
			}
			leftmost[node] = left;
			rightmost[node] = right;
			int fD =geneTree.firstDaughterOfNode(node);
			int lD =geneTree.lastDaughterOfNode(node);
			if (lD==fD)   {//only one descendant
				gy[node] = gy[fD];
				gx[node] =gx[fD];
			}
			else { //UP
				double nFDx = left; //gx[fD];
				double nFDy = gy[fD];
				double nLDx = right; //gx[lD];
				double nLDy = gy[lD];
				double depth = (-nFDx + nLDx+nFDy + nLDy) / 2;
				double middle =(nFDx + nLDx) / 2;
				if (middle > nLDx)
					middle = nLDx;
				if (middle < nFDx)
					middle = nFDx;
				depth = MesquiteDouble.maximum(depth, nFDy);
				depth = MesquiteDouble.maximum(depth, nLDy);

				gy[node]  = depth;
				gx[node] = middle;
			}
		}
	}*/
