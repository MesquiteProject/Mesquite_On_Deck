/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.GeneTreeThicket;
/*~~  */

import java.awt.Checkbox;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.util.Random;
import java.util.Vector;

import mesquite.lib.*;
import mesquite.lib.duties.TreeSourceDefinite;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.*;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.AdjustTreeToMatchTree;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.RerootTreeToMatchTree;

/* ======================================================================== */
public class GeneTreeThicket extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	ThicketExtra thicketExtra;
	AdjustTreeToMatchTree rerootTask, rotateTask;
	TreeSourceDefinite extraTreeSource;
	MesquiteMenuItemSpec nextGeneTreeMMS;
	boolean useCurvedLines = false;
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
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extraTreeSource = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
		rerootTask = (AdjustTreeToMatchTree)hireEmployee(RerootTreeToMatchTree.class, "Rerooting method to match species tree");
		rotateTask = (AdjustTreeToMatchTree)hireNamedEmployee(AdjustTreeToMatchTree.class, "#SimpleTreeRotateToMatch");

		makeMenu("Thicket");
		addMenuItem( "Calculate", makeCommand("calculate",  this));
		addMenuItem( "Draw Thicket", makeCommand("repaint",  this));
		addMenuSeparator( );
		addMenuItem( "Close Thicket", makeCommand("closeThicket",  this));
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
		return "(!) Gene Trees Thicket";
	}


	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows gene tree thicket on the tree." ;
	}

	public boolean queryDisplay(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Gene Thicket display",buttonPressed);  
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
		if (checker.compare(this.getClass(), "Closes display of thicket", "[on or off]", commandName, "closeThicket")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Repaint the thicket", "[]", commandName, "repaint")) {
			thicketExtra.okToDraw = true;
			thicketExtra.refresh();
		}
		else if (checker.compare(this.getClass(), "Recalculate the thicket", "[]", commandName, "calculate")) {
			thicketExtra.doCalcs(true);
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryDisplay")) {
			if (queryDisplay()){
				if (!MesquiteThread.isScripting()){
					thicketExtra.okToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows previous gene tree", null, commandName, "prevGeneTree")) {
			thicketExtra.prevGeneTree();
		}
		else if (checker.compare(this.getClass(), "Shows next lower alarm", null, commandName, "nextGeneTree")) {
			thicketExtra.nextGeneTree();
		}
		else if (checker.compare(this.getClass(), "Show all alarms", null, commandName, "showAll")) {
			thicketExtra.showAll();
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		thicketExtra = new ThicketExtra(this, treeDisplay);
		//	extraTreeSource.setPreferredTaxa(treeDisplay.getTaxa());
		MesquiteTree gT = (MesquiteTree)extraTreeSource.getTree(treeDisplay.getTaxa(), 0);
		return thicketExtra;
	}
	/*.................................................................................................................*/
	public void endJob() {
		if (thicketExtra != null)
			thicketExtra.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (thicketExtra != null) {
			thicketExtra.calculationsStale = true;
			thicketExtra.refresh();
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
class ThicketExtra extends TreeDisplayExtra implements Commandable, ArcToolsClient   {
	GeneTreeThicket module;
	ArcToolManager atManager;
	protected NameReference excludeNR, focalCladeNR;

	boolean calculationsStale =true;
	boolean repaintRequested = false;
	boolean okToDraw = true;

	int geneTreeShown = -1;  //set to 0 to start with single tree
	MesquiteTree myTree;
	TreeDisplayLegendSimpleText legend;
	String legendMessage = "";
	double[] gx, gy;
	int[] nodeCorrespondences;
	Vector geneTrees = new Vector();

	public ThicketExtra (GeneTreeThicket ownerModule, TreeDisplay treeDisplay) {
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
	public void changed(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR) || whatChangedNR.equals(focalCladeNR))
			calculationsStale = true;
		refresh();
		ignoreSetTree = false;
	}
	boolean ignoreSetTree = false;
	public void aboutToChange(NameReference whatChangedNR) {
		if (whatChangedNR.equals(excludeNR))
			return;
		ignoreSetTree = true;

	}
	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return true; }
	public boolean usesFocalNode(){ return false; }
	public boolean usesFocalClade(){ return true; }
	public boolean permitFocalCladeAsTip(){ return false; }
	public boolean permitFocalNodeAsInternal(){return false;}
	public boolean usesLock(){ return false; }

	public boolean usesHidden(){ return false; }
	public TreeDisplayExtra getOperator(){ return this;}

	/* ................................................................................................................. */
	void resetLegend(){
		String s ="Thicket\n";
		boolean w = false;
		if (geneTreeShown <0){
			if (repaintRequested){
				w = true;
				s += "To show thicket of gene trees, select Draw Thicket from Thicket menu\n---\n";
			}
			else if (calculationsStale){
				w = true;
				s += "Gene tree fitting needs to be calculated. Select Calculate from Thicket menu\n---\n";
			}
		}

		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		s += "\n\n";
		if (!w)
			s += "\n---\nIf no gene tree thicket is showing, select Draw Thicket from Thicket menu\n";
		legend.setText(s);
		legend.checkSize();
	}
	/*.................................................................................................................*/
	void cladeMembership(MesquiteTree tree,int node, boolean[][] members) {
		if (tree.nodeIsTerminal(node))
			members[node][tree.taxonNumberOfNode(node)] = true;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			cladeMembership(tree,d, members);
			Bits.unionInto(members[node], members[d]);
		}	
	}
	/*.................................................................................................................*/
	void compareMembership(MesquiteTree geneTree,int node, boolean[][] geneMembers, boolean[][] speciesMembers, Double2DArray proximities) {
		//should do something quicker for terminals!
		for (int speciesClade = 0; speciesClade<speciesMembers.length; speciesClade++){
			int nonOverlapping = 0;
			int overlapping = 0;
			for (int it = 0; it<geneMembers[node].length; it++){
				if (geneMembers[node][it] != speciesMembers[speciesClade][it]) //taxon in one but not other
					nonOverlapping++;
				else if (geneMembers[node][it])  //same, and gene node has it, so overlapping
					overlapping++;
			}
			double proximity = 0.0;
			if (nonOverlapping + overlapping > 0)
				proximity = ( overlapping)*1.0/(nonOverlapping +overlapping);
			proximities.setValue(node, speciesClade, proximity);
		}
		for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			compareMembership(geneTree,d, geneMembers, speciesMembers, proximities);
		}	
	}

	//calculate Double2DArray of nodeNumSpacesGeneTree x nodeNumSpacesSpeciesTree, for each node in the gene tree, the overlap between its clade copmposition and eery clade in the species tree
	Double2DArray calculateProximities(MesquiteTree geneTree, MesquiteTree speciesTree, boolean[][] speciesCladeMembership){
		Double2DArray prox = new Double2DArray(geneTree.getNumNodeSpaces(), speciesTree.getNumNodeSpaces());
		prox.zeroArray();
		boolean[][] geneCladeMembership = new boolean[geneTree.getNumNodeSpaces()][geneTree.getTaxa().getNumTaxa()];
		cladeMembership(geneTree, geneTree.getRoot(), geneCladeMembership);
		compareMembership(geneTree, geneTree.getRoot(), geneCladeMembership, speciesCladeMembership, prox);
		return prox;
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
		int numTrees = module.extraTreeSource.getNumberOfTrees(taxa);
		anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		geneTrees.removeAllElements();
		boolean[][] speciesCladeMembership = new boolean[speciesTree.getNumNodeSpaces()][speciesTree.getTaxa().getNumTaxa()];
		cladeMembership(speciesTree, speciesTree.getRoot(), speciesCladeMembership);
		if (anyExcluded)
			ArcUtils.designateInternals(speciesTree, speciesTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		if (geneTreeShown>=0){
			MesquiteTree geneTree = new MesquiteTree(taxa);
			MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, geneTreeShown);
			geneTree.setToClone(gT); //clone gene tree because we don't want to change it
			geneTree.pruneTaxaNotInCommon(speciesTree, false);
			geneTree.detachAllObjects();
			module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
			module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
			Double2DArray proximities = calculateProximities((MesquiteTree)geneTree, (MesquiteTree)speciesTree, speciesCladeMembership);
			proximities.setName("Proximities");
			geneTree.detachAllObjectsOfName("Proximities");
			geneTree.attach(proximities);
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
				geneTree.detachAllObjects();
				//Reroot tree to approximate species tree
				module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
				//Rotate nodes to appoximate sequence in species tree
				module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
				//Calculate the proximities of each node in the gene tree to each of the nodes in the species tree
				Double2DArray proximities = calculateProximities((MesquiteTree)geneTree, (MesquiteTree)speciesTree, speciesCladeMembership);
				proximities.setName("Proximities");
				geneTree.detachAllObjectsOfName("Proximities");
				geneTree.attach(proximities);
				//Debugg.errln("attached? " + geneTree.listAttachments());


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


		legendMessage = "Gene trees placed on species tree by approximate matches of clade composition, NOT based on population genetics theory.";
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

	public void nodeLocsGeneTreeWithoutLengths(MesquiteTree geneTree, int geneNode, int drawnSpeciesRoot, Double2DArray proximities, TreeDrawing treeDrawing) {
		for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			nodeLocsGeneTreeWithoutLengths(geneTree, d, drawnSpeciesRoot, proximities, treeDrawing);
		}
		if (geneNode == geneTree.getRoot()){
			gx[geneNode] = treeDrawing.x[drawnSpeciesRoot];
			gy[geneNode] = treeDrawing.y[drawnSpeciesRoot];
		}
		else {
			double xNode = 0;
			double yNode = 0;
			double totalWeight = 0;
			boolean exactFound = false;
			for (int otherNode = 0; otherNode<proximities.getSizeC() && !exactFound; otherNode++){
				double prox = proximities.getValue(geneNode, otherNode);
				if (prox > 0.999999){
					xNode = treeDrawing.x[otherNode];
					yNode = treeDrawing.y[otherNode];
					exactFound = true;
				}
				else if (prox>0){
					prox = prox*prox; //to emphasize closer
					xNode += prox* treeDrawing.x[otherNode];
					yNode += prox* treeDrawing.y[otherNode];
					totalWeight += prox;
				}
			}
			if (exactFound){
				gx[geneNode] = xNode + randomJiggle(true, geneTree.nodeIsTerminal(geneNode));
				gy[geneNode] = yNode + randomJiggle(false, geneTree.nodeIsTerminal(geneNode));
			}
			else if (totalWeight >0){
				gx[geneNode] = xNode/totalWeight;
				gy[geneNode] = yNode/totalWeight;
			}
			else {
				gx[geneNode] = MesquiteDouble.unassigned;
				gy[geneNode] = MesquiteDouble.unassigned;
			}
			if (false && !exactFound)
				Debugg.errln(" nLGTWL " + exactFound + " gene node " + geneNode + " " + gx[geneNode] + " " + gy[geneNode]);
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
	int numGeneTreesDrawn = 0;
	//MesquiteTimer[] timers = MesquiteTimer.makeTimers(6);
	MesquiteDouble lengthsCenterOffset = new MesquiteDouble();
	float rootDaughterThickness, focalThickness, outerThickness;

	/*....##############################################################################....*/
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	void placeAndDrawGeneTree(Taxa taxa, MesquiteTree speciesTree, int drawnRoot, MesquiteTree geneTree, Graphics g){


		//then using current tip places, do simply draw down diagonal tree
		resetNodeLocStorage(geneTree.getNumNodeSpaces());
		Double2DArray proximities = (Double2DArray)geneTree.getAttachment("Proximities");
		if (proximities == null){
			Debugg.errln("NO PROXIMITIES #################");
			//Debugg.errln("attachments: " + geneTree.listAttachments());
		}
		else {
			Debugg.err(".");
			nodeLocsGeneTreeWithoutLengths(geneTree, geneTree.getRoot(), drawnRoot, proximities, treeDisplay.getTreeDrawing());
			drawGeneTree(geneTree, geneTree.getRoot(), (Graphics2D)g, speciesTree, drawnRoot);
		}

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

		int numTrees = geneTrees.size();
		focalCladeInSpeciesTree = 	ArcUtils.findDesignatedNode((MesquiteTree)speciesTree, focalCladeNR);
		anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		if (anyExcluded)
			ArcUtils.designateInternals(speciesTree, speciesTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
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
			focalThickness = 1;
			rootDaughterThickness = 1;
			outerThickness = 1;
		}
		Color c = g.getColor();
		g.setColor(ColorDistribution.strongGreen);
		if (geneTreeShown>=0){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(geneTreeShown);
			placeAndDrawGeneTree(taxa, speciesTree, drawnRoot, geneTree, g);
			g.drawString(geneTree.getName(), 30, 30);
		}
		else
			for (int ig = 0; ig< numTrees; ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				placeAndDrawGeneTree(taxa, speciesTree, drawnRoot,geneTree, g);
				numGeneTreesDrawn ++;
			}

		ColorDistribution.setComposite(g, composite);
		g.setColor(c);

		legendMessage = "Gene trees placed on species tree by approximate matches of clade composition, NOT based on population genetics theory.";
		if (numGeneTreesDrawn>0)
			legendMessage += "\n" + numGeneTreesDrawn + " gene trees drawn";
		//okToDraw = false;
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

