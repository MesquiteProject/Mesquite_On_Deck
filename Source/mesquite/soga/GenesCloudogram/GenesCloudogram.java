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
public class GenesCloudogram extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	CloudogramExtra cloudExtra;
	AdjustTreeToMatchTree rerootTask, rotateTask, stretchTask;
	TreeSourceDefinite extraTreeSource;
	MesquiteMenuItemSpec nextGeneTreeMMS;

	/* TO DO:
	 * snapshot of rerooter
	 * toggle for live updating
	 * toggle for tree muting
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
		addMenuItem( "Draw", makeCommand("repaint",  this));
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
	int geneTreeShown = -1;
	MesquiteTree myTree;
	public CloudogramExtra (GenesCloudogram ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		excludeNR = NameReference.getNameReference("IntrTestExcl");
		focalCladeNR = NameReference.getNameReference("IntrTestFocClade");
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);

	}
	public void changed(Object caller, Object obj, Notification notification) {
		if (caller == atManager && obj instanceof NameReference){
			NameReference whatChangedNR = (NameReference)obj;
			if (whatChangedNR.equals(excludeNR) || whatChangedNR.equals(focalCladeNR))
				treeDisplay.repaint();
		}
	}
	/*.................................................................................................................*/
	double[] gx, gy, bestCorrespondence;
	int[] nodeCorrespondences;
	boolean[][] geneCladeMembership;
	boolean[][] speciesCladeMembership;
	int[][] nodeCorrespondenceCandidates;

	void mergeGeneMembers(int collecting, int donating){
		for (int k = 0; k<geneCladeMembership[donating].length; k++)
			geneCladeMembership[collecting][k] = geneCladeMembership[collecting][k] || geneCladeMembership[donating][k];
	}
	void mergeSpeciesMembers(int collecting, int donating){
		for (int k = 0; k<speciesCladeMembership[donating].length; k++)
			speciesCladeMembership[collecting][k] = speciesCladeMembership[collecting][k] || speciesCladeMembership[donating][k];
	}
	double overlapOfTaxaMembership(boolean[] speciesTaxa, boolean[] geneTaxa){
		//Jaccard coefficient
		int countUnion =0;
		int countIntersection = 0;
		for (int i=0; i<speciesTaxa.length && i<geneTaxa.length; i++){
			if (speciesTaxa[i] || geneTaxa[i]){
				countUnion++;
				if (speciesTaxa[i] && geneTaxa[i])
					countIntersection++;
			}
		}
		if (countUnion == 0)
			return 0;
		else 
			return 1.0*countIntersection/countUnion;
	}

	void resetNodeLocStorage(int numNodeSpacesG){
		if (gx == null || gx.length<numNodeSpacesG){
			gx = new double[numNodeSpacesG];
			gy = new double[numNodeSpacesG];
		}
		for (int i = 0; i<gx.length; i++){
			gx[i] = -1;
			gy[i] = -1;
		}	
	}
	/*void resetGeneTreeStorage(int numNodeSpacesG, int numTaxa){
		if (gx == null || gx.length<numNodeSpacesG){
			gx = new double[numNodeSpacesG];
			gy = new double[numNodeSpacesG];
			bestCorrespondence = new double[numNodeSpacesG];
			nodeCorrespondences = new int[numNodeSpacesG];
			geneCladeMembership = new boolean[numNodeSpacesG][numTaxa];
			nodeCorrespondenceCandidates = new int[numNodeSpacesG][numTaxa]; //actually second is all the nodes of the species tree, but they are lined up in order, and can't be more than numTaxa
		}
		else if (geneCladeMembership[0].length<numTaxa){ //the two should be at same time
			geneCladeMembership = new boolean[numNodeSpacesG][numTaxa];
			nodeCorrespondenceCandidates = new int[numNodeSpacesG][numTaxa]; //actually second is all the nodes of the species tree, but they are lined up in order, and can't be more than numTaxa
		}
		for (int i = 0; i<gx.length; i++){
			gx[i] = -1;
			gy[i] = -1;
			bestCorrespondence[i] = -1;
			nodeCorrespondences[i] = -1;
			for (int k = 0; k<geneCladeMembership[i].length; k++){
				geneCladeMembership[i][k] = false;
				nodeCorrespondenceCandidates[i][k]=-1;
			}
		}	
	}
	void resetSpeciesTreeStorage(int numNodeSpacesS, int numTaxa){
		if (speciesCladeMembership== null || speciesCladeMembership.length < numNodeSpacesS){
			speciesCladeMembership = new boolean[numNodeSpacesS][numTaxa];
		}
		else if (speciesCladeMembership[0].length<numTaxa){ //the two should be at same time
			speciesCladeMembership = new boolean[numNodeSpacesS][numTaxa];
		}
		for (int i = 0; i<speciesCladeMembership.length; i++){
			for (int k = 0; k<speciesCladeMembership[i].length; k++)
				speciesCladeMembership[i][k] = false;
		}	
	}

	/*.................................................................................................................*
	void addCandidate(int[] ncc, int candidate){
		for (int i = 0; i<ncc.length; i++){
			if (ncc[i]<=0) {
				ncc[i] = candidate;
				return;
			}
		}
	}
	void deleteCandidates(int[] ncc){
		for (int i = 0; i<ncc.length; i++)
			ncc[i] = -1;
	}
	boolean anyCandidates(int[] ncc){
		return ncc[0]>0;
	}
	void countSpeciesCladeMembership(MesquiteTree speciesTree, int node) {
		if (speciesTree.nodeIsTerminal(node)){
			int taxon = speciesTree.taxonNumberOfNode(node);
			speciesCladeMembership[node][taxon] = true;
		}
		else {
			for (int d = speciesTree.firstDaughterOfNode(node); speciesTree.nodeExists(d); d = speciesTree.nextSisterOfNode(d)){
				countSpeciesCladeMembership(speciesTree, d);
				mergeSpeciesMembers(node, d);
			}
		}
	}	
	/*.................................................................................................................*
	public double findBestMatchesCladeSpeciesTree(MesquiteTree speciesTree, int node, boolean[] taxaToMatch, int geneNode) {
		if (speciesTree.nodeIsInternal(node)){
			double bestMatchDaughterClade = 0;
			for (int d = speciesTree.firstDaughterOfNode(node); speciesTree.nodeExists(d); d = speciesTree.nextSisterOfNode(d)){
				double dM = findBestMatchesCladeSpeciesTree(speciesTree, d, taxaToMatch, geneNode);
				if (dM > bestMatchDaughterClade)
					bestMatchDaughterClade = dM;
			}
			//need to pass down # gene clade tips in species clade and # tips in species clade
			double cladeOverlap = overlapOfTaxaMembership(taxaToMatch, speciesCladeMembership[node]);
			if (cladeOverlap> 0){
				//if greater than previous best, then choose it. If equal, then choose among equals based on which has better overlap from 
				if (cladeOverlap > bestCorrespondence[geneNode]) { 
					deleteCandidates(nodeCorrespondenceCandidates[geneNode]);
					addCandidate(nodeCorrespondenceCandidates[geneNode], node);
					bestCorrespondence[geneNode] = cladeOverlap;
					return cladeOverlap;
				}
				else if (cladeOverlap == bestCorrespondence[geneNode]){
					//if equal to previous best, then choose among equals based on which has better overlap between mother clade in gene tree, and this node in species tree 
					addCandidate(nodeCorrespondenceCandidates[geneNode], node);
				}

			}
			else
				return bestMatchDaughterClade;
		}
		return 0;
	}	
	/*.................................................................................................................*
	public void findCandidateCorrespondingNodes(MesquiteTree geneTree, int geneNode, MesquiteTree speciesTree, int drawnRoot) {
		if (geneTree.nodeIsTerminal(geneNode)){
			int taxon = geneTree.taxonNumberOfNode(geneNode);
			int nodeInSpeciesTree = speciesTree.nodeOfTaxonNumber(taxon);
			if (nodeInSpeciesTree > 0 && speciesTree.isAncestor(drawnRoot, nodeInSpeciesTree))
				nodeCorrespondences[geneNode] = nodeInSpeciesTree;
			else
				nodeCorrespondences[geneNode] = -1;
			geneCladeMembership[geneNode][taxon] = true;
		}
		else {
			for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				findCandidateCorrespondingNodes(geneTree, d, speciesTree, drawnRoot);
				mergeGeneMembers(geneNode, d);
			}
			//At this point we have the terminal taxa membership at node. Ask which species node correspondes most closely, and then get it x, y
			deleteCandidates(nodeCorrespondenceCandidates[geneNode]);
			findBestMatchesCladeSpeciesTree(speciesTree, speciesTree.getRoot(), geneCladeMembership[geneNode], geneNode);
		}
	}	
	/*.................................................................................................................*
	public void findCorrespondingNodes(MesquiteTree geneTree, int geneNode, MesquiteTree speciesTree, int drawnRoot) {
		if (geneTree.nodeIsInternal(geneNode)){
			for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				findCorrespondingNodes(geneTree, d, speciesTree, drawnRoot);
			}
			if (anyCandidates(nodeCorrespondenceCandidates[geneNode])){
				//now, in nodeCorrespondenceCandidates[node], should be the best species node matches
				double bestMotherMatch = 0;
				int bestCandidate = -1;
				int gMother = geneTree.motherOfNode(geneNode);
				for (int i = 0; i<nodeCorrespondenceCandidates[geneNode].length && nodeCorrespondenceCandidates[geneNode][i]>=0; i++){
					int candidate = nodeCorrespondenceCandidates[geneNode][i];
					if (candidate == speciesTree.getRoot()){
						bestCandidate = candidate;
						break;
					}
					double cladeOverlap = overlapOfTaxaMembership(geneCladeMembership[gMother], speciesCladeMembership[candidate]);

					if (cladeOverlap > 0 && cladeOverlap >= bestMotherMatch){
						bestCandidate = candidate;
						bestMotherMatch = cladeOverlap;
					}
				}

				if (drawnRoot == bestCandidate || speciesTree.isAncestor(drawnRoot, bestCandidate))
					nodeCorrespondences[geneNode] = bestCandidate;
				else
					nodeCorrespondences[geneNode] = -1;
			}
			else
				nodeCorrespondences[geneNode] = -1;
			//	Debugg.errln(" found at species  node" + nodeCorrespondences[geneNode]);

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
			if (current == -1 || current<option)
				return option;
		}
		else {
			if (current == -1 || current>option)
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

	public void nodeLocsGeneTree(MesquiteTree geneTree, int geneNode, int drawnSpeciesRoot) {
		double rootmostDaughter = -1;
		for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			nodeLocsGeneTree(geneTree, d, drawnSpeciesRoot);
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
			gx[geneNode] = -1;
			gy[geneNode] = -1;
		}

	}


	/*.................................................................................................................*/
	void drawGeneTree(MesquiteTree geneTree,int node, Graphics g, MesquiteTree speciesTree,  int drawnRoot) {
		if (geneTree.nodeIsInternal(node)){
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				drawGeneTree(geneTree,d, g, speciesTree, drawnRoot);
				if (anyExcluded && (ArcUtils.isDesignatedNode(speciesTree, d, excludeNR) || ArcUtils.isDesignatedNode(speciesTree, node, excludeNR))){
				}
				else if (gx[node]> 0 && gy[node]>0 && gx[d]>0 && gy[d]>0) {
					Graphics2D g2 = (Graphics2D)g.create();
					if (focalCladeInSpeciesTree<0 || (speciesTree.isAncestor(focalCladeInSpeciesTree, nodeCorrespondences[node]) || speciesTree.isAncestor(focalCladeInSpeciesTree, nodeCorrespondences[d]))){
						if (nodeCorrespondences[node] == drawnRoot)
							GraphicsUtil.drawLine(g2, gx[node], gy[node], gx[d], gy[d], rootDaughterThickness);
						else 
							GraphicsUtil.drawLine(g2, gx[node], gy[node], gx[d], gy[d], focalThickness);
					}
					else 
						GraphicsUtil.drawLine(g2, gx[node], gy[node], gx[d], gy[d], outerThickness);
					g2.dispose();
				}
			}
		}
	}


	int focalCladeInSpeciesTree =-1;
	boolean anyExcluded = false;
	//MesquiteTimer[] timers = MesquiteTimer.makeTimers(6);
	AlphaComposite alphaCompositeP1 =  AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.1f);
	AlphaComposite alphaCompositeP01 =  AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.01f);
	AlphaComposite alphaCompositeP005 =  AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.005f);
	AlphaComposite alphaCompositeP001 =  AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.001f);
	double rootDaughterThickness, focalThickness, outerThickness;
	TreeNodeMatcher nodeMatcher = new TreeNodeMatcher();
	
	void prepareAndDrawGeneTree(Taxa taxa, MesquiteTree speciesTree, int drawnRoot, MesquiteTree geneTree, int treeToShow, Graphics g){
		MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, treeToShow);
		if (geneTreeShown>=0) Debugg.errln("gene tree " + gT.writeTree());
		//clone gene tree because we don't want to change it
		geneTree.setToClone(gT);
		//for each gene tree, reroot it for deep coalescence, and rotate is simply
		
		//MUST TURN REROOT BACK ON ONCE STRETCH IS BUILT
	//	module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
		module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
		module.stretchTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
		//then using current tip places, do simply draw down diagonal tree
		nodeCorrespondences = nodeMatcher.getNodesCorrespondingToTargetTree(geneTree, drawnRoot);
		resetNodeLocStorage(geneTree.getNumNodeSpaces());
		nodeLocsGeneTree(geneTree, geneTree.getRoot(), drawnRoot);
		drawGeneTree(geneTree, geneTree.getRoot(), g, speciesTree, drawnRoot);
	}
	/*....##############################################################################....*/
	void drawOnTreeInner(Tree tree, int drawnRoot, Graphics g, boolean printing) {
		if (geneTreeShown<0 && !printing && !redrawNeeded)
			return;
		Taxa taxa = tree.getTaxa();
		MesquiteTree speciesTree = (MesquiteTree)tree;
		nodeMatcher.setTargetTree(speciesTree, drawnRoot);
		int numTrees = module.extraTreeSource.getNumberOfTrees(taxa);
		focalCladeInSpeciesTree = 	ArcUtils.findDesignatedNode((MesquiteTree)speciesTree, focalCladeNR);
		anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		if (anyExcluded)
			ArcUtils.designateInternals(speciesTree, speciesTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		Composite composite = ColorDistribution.getComposite(g);
		if (geneTreeShown>=0){
			ColorDistribution.setComposite(g, alphaCompositeP1);
			focalThickness = 8;
			rootDaughterThickness = 8;
			outerThickness = 2;
		}
		else {
			if (numTrees >50)
				ColorDistribution.setComposite(g, alphaCompositeP01);
			else
				ColorDistribution.setComposite(g, alphaCompositeP1);
			focalThickness = 1000.0/numTrees;
			rootDaughterThickness = 250.0/numTrees;
			outerThickness = 100.0/numTrees;
			if (focalThickness > 4)
				focalThickness =4.0;
			if (rootDaughterThickness>2)
				rootDaughterThickness = 2.0;
			if (outerThickness>1.0)
				outerThickness = 1.0;
		}
		Color c = g.getColor();
		g.setColor(ColorDistribution.strongGreen);
		MesquiteTree geneTree = new MesquiteTree(taxa);
		if (geneTreeShown>=0){
			prepareAndDrawGeneTree(taxa, speciesTree, drawnRoot, geneTree, geneTreeShown, g);
		}
		else
			for (int ig = 0; ig< numTrees; ig++)
				prepareAndDrawGeneTree(taxa, speciesTree, drawnRoot, geneTree, ig, g);

		ColorDistribution.setComposite(g, composite);
		g.setColor(c);
		redrawNeeded = false;
	}

	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTreeInner(tree, drawnRoot, g, false);
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		drawOnTreeInner(tree, node, g, true);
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
		super.turnOff();
	}

	void refresh(){
		redrawNeeded = true;
		treeDisplay.repaint();
	}
	public boolean requestMuteTree(){
		return true;
	}
	public void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
		//doCalcs(myTree);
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
