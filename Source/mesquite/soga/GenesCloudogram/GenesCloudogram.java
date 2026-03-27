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
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegendSimpleText;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.AdjustTreeToMatchTree;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.RerootTreeToMatchTree;
import mesquite.soga.lib.StretchTreeToMatchTree;
import mesquite.soga.lib.TreeNodeMatcher;

/* ======================================================================== */
public class GenesCloudogram extends TreeWindowAssistantISGA { //SHOULD BE ONE TREE ONLY
	CloudogramExtra cloudExtra;
	AdjustTreeToMatchTree rerootTask, rotateTask, stretchTask;
	TreeSourceDefinite extraTreeSource;
	MesquiteMenuItemSpec nextGeneTreeMMS;

	/* TO DO:
	 * snapshot of rerooter, etc.
	 * Fix rerooter near root by adding implicit outgroup for each of basal split
	 * toggle for live updating
	 * options for tree muting
	 * */
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extraTreeSource = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
		rerootTask = (AdjustTreeToMatchTree)hireEmployee(RerootTreeToMatchTree.class, "Rerooting method to match species tree");
		rotateTask = (AdjustTreeToMatchTree)hireNamedEmployee(AdjustTreeToMatchTree.class, "#SimpleTreeRotateToMatch");
		stretchTask = (AdjustTreeToMatchTree)hireNamedEmployee(StretchTreeToMatchTree.class, "#SimpleTreeStretchToMatch");

		makeMenu("Cloudogram");
		addMenuItem( "Close Cloudogram", makeCommand("closeCloudogram",  this));
		addMenuSeparator( );
		addMenuItem( "Draw Clouds", makeCommand("repaint",  this));
		addMenuSeparator( );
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
		return "Gene Trees Cloudogram";
	}


	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows gene cloudogram on the tree." ;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of cloudogram", "[on or off]", commandName, "closeCloudogram")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Repaint the cloudogram", "[]", commandName, "repaint")) {
			cloudExtra.refresh();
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
class CloudogramExtra extends TreeDisplayExtra implements Commandable, MesquiteListener   {
	GenesCloudogram module;
	ArcToolManager atManager;
	protected NameReference excludeNR, focalCladeNR;
	boolean redrawNeeded = false;
	boolean pleaseRedraw = false;
	boolean drawnOnce = false;
	int geneTreeShown = 0;
	MesquiteTree myTree;
	TreeDisplayLegendSimpleText legend;
	String legendMessage = "";

	public CloudogramExtra (GenesCloudogram ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		excludeNR = NameReference.getNameReference("IntrTestExcl");
		focalCladeNR = NameReference.getNameReference("IntrTestFocClade");
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);
		legend = new TreeDisplayLegendSimpleText(treeDisplay);
		legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);

	}
	public void changed(Object caller, Object obj, Notification notification) {
		if (caller == atManager && obj instanceof NameReference){
			NameReference whatChangedNR = (NameReference)obj;
			if (whatChangedNR.equals(excludeNR) || whatChangedNR.equals(focalCladeNR))
				redrawNeeded = true;
				resetLegend();
				treeDisplay.repaint();
		}
	}
	/* ................................................................................................................. */
	void resetLegend(){
		String s ="Cloudogram\n";
		boolean w = false;
		if ((!drawnOnce || pleaseRedraw || redrawNeeded) && geneTreeShown <0){
			w = true;
			s += "To show clouds of gene trees, select Draw Clouds from Cloudogram menu\n---\n";
		}

		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		s += "\n\n";
		if (!w)
			s += "\n---\nIf no gene tree clouds are showing, select Draw Clouds from Cloudogram menu\n";
		legend.setText(s);
		legend.checkSize();
	}
	/*.................................................................................................................*/
	double[] gx, gy;
	int[] nodeCorrespondences;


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

	/*.................................................................................................................*/
	String taxaList(boolean[] taxa){
		String s = "";
		for (int it = 0; it<taxa.length; it++)
			if (taxa[it]) s += " " + it;
		return s;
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
	if (false)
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
		/*
		Color c = g.getColor();
		g.setColor(Color.blue);
		int sp = 16;
		g.fillOval((int)(xN-sp/2), (int)(yN-sp/2), sp, sp);
		g.setColor(c);
*/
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
	void prepareAndDrawGeneTree(Taxa taxa, MesquiteTree speciesTree, MesquiteTree speciesTreeRescaled, int drawnRoot, MesquiteTree geneTree, int treeToShow, Graphics g){
		MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, treeToShow);
		if (geneTreeShown>=0) Debugg.errln("gene tree " + gT.writeTree());
		//clone gene tree because we don't want to change it
		
		//=================== GENE TREE ADJUSTING ====================
		geneTree.setToClone(gT);
		//for each gene tree, reroot it for deep coalescence, and rotate is simply

		//Reroot tree to approximate species tree
		module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);

		//Rotate nodes to appoximate sequence in species tree
		module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);

		lengthsCenterOffset.setToUnassigned();
		//Stretch gene tree to best fit into species tree
		if (useBranchLengths && treeDisplay.showBranchLengths() && geneTree.hasBranchLengths()){
			module.stretchTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTreeRescaled, null, lengthsCenterOffset, null);
		}
		//========================================================
	
		//then using current tip places, do simply draw down diagonal tree
		nodeCorrespondences = nodeMatcher.getNodesCorrespondingToTargetTree(geneTree, drawnRoot);
		resetNodeLocStorage(geneTree.getNumNodeSpaces());
		if (useBranchLengths && treeDisplay.showBranchLengths() && geneTree.hasBranchLengths()){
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
			nodeLocsGeneTreeWithLengths(geneTree, geneTree.getRoot(), rootPixel);
			if (geneTreeShown>=0 && speciesTree.isAncestor(drawnRoot, nodeCorrespondences[geneTree.getRoot()]))
				GraphicsUtil.fillOval(g, gx[geneTree.getRoot()], gy[geneTree.getRoot()], 16, 16);
		}
		else
			nodeLocsGeneTreeWithoutLengths(geneTree, geneTree.getRoot(), drawnRoot);
		drawGeneTree(geneTree, geneTree.getRoot(), (Graphics2D)g, speciesTree, drawnRoot);
		
		
	}
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	void drawOnTreeInner(Tree tree, int drawnRoot, Graphics g, boolean printing) {
		numGeneTreesDrawn = 0;
		if (geneTreeShown<0 && !printing && !pleaseRedraw) {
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
		int numTrees = module.extraTreeSource.getNumberOfTrees(taxa);
		focalCladeInSpeciesTree = 	ArcUtils.findDesignatedNode((MesquiteTree)speciesTreeRescaled, focalCladeNR);
		anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTreeRescaled, excludeNR);
		if (anyExcluded)
			ArcUtils.designateInternals(speciesTreeRescaled, speciesTreeRescaled.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		Composite composite = ColorDistribution.getComposite(g);
		if (geneTreeShown>=0){
			ColorDistribution.setComposite(g, ColorDistribution.alphaComposite2);
			focalThickness = 6;
			rootDaughterThickness = 4;
			outerThickness = 2;
		}
		else {
			if (numTrees >1000)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite005);  
			else if (numTrees >20)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite01);  
			else if (numTrees >50)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite03);  
			else
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite1);
			focalThickness = (float)(1000.0/numTrees);
			rootDaughterThickness = (float)(250.0/numTrees);
			outerThickness = (float)(100.0/numTrees);
			if (focalThickness > 4)
				focalThickness =4.0f;
			if (rootDaughterThickness>2)
				rootDaughterThickness = 2.0f;
			if (outerThickness>1.0)
				outerThickness = 1.0f;
			if (printing)
				focalThickness = 1;
		}
		Color c = g.getColor();
		g.setColor(ColorDistribution.strongGreen);
		MesquiteTree geneTree = new MesquiteTree(taxa);
		if (geneTreeShown>=0){
			prepareAndDrawGeneTree(taxa, speciesTree, speciesTreeRescaled, drawnRoot, geneTree, geneTreeShown, g);
			g.drawString(geneTree.getName(), 30, 30);
		}
		else
			for (int ig = 0; ig< numTrees; ig++){
				prepareAndDrawGeneTree(taxa, speciesTree, speciesTreeRescaled, drawnRoot, geneTree, ig, g);
				if (false && numGeneTreesDrawn % 50 == 0){
					Debugg.errln("gene tree " + geneTree.writeTree());
					Debugg.errln("species tree " + speciesTree.writeTree());
					Debugg.errln("species tree rescaled " + speciesTreeRescaled.writeTree());
			}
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
		pleaseRedraw = false;
		redrawNeeded = false;
		drawnOnce = true;
		resetLegend();
	}

	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTreeInner(tree, drawnRoot, g, false);
		Debugg.errln("Gene trees drawn in painting: " + numGeneTreesDrawn + " g " + (g instanceof Graphics2D) + " " + g);
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		
		boolean wasPR = pleaseRedraw;
		pleaseRedraw = true;
		drawOnTreeInner(tree, node, g, true);
		Debugg.errln("Gene trees drawn in printing: " + numGeneTreesDrawn + " g " + (g instanceof Graphics2D) + " " + g);
		pleaseRedraw = wasPR;
	}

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

	public void turnOff() {
		if (atManager != null)
			atManager.deregisterToListen(this);
		removePanelPlease(legend);
		super.turnOff();
	}

	void refresh(){
		pleaseRedraw = true;
		resetLegend();
		treeDisplay.repaint();
	}
	public int requestMuteTree(){
		return 1;
	}
	public void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
		redrawNeeded = true;
		Debugg.errln("setTree");
	}

	public void disposing(Object obj) {
	}
	public boolean okToDispose(Object obj, int queryUser) {
		return false;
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
