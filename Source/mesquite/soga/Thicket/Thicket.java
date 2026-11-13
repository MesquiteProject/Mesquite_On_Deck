/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.Thicket;
/*~~  */

import java.awt.AlphaComposite;
import java.awt.Checkbox;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Label;
import java.awt.event.KeyEvent;
import java.util.Random;
import java.util.Vector;
import java.util.zip.CRC32;

import mesquite.lib.*;
import mesquite.lib.duties.TreeSourceDefinite;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.*;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.RadioButtons;
import mesquite.lib.ui.RepaintListener;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.AdjustTreeToMatchTree;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.RerootTreeToMatchTree;
import mesquite.soga.lib.SogaLegend;

/* ======================================================================== */
public class Thicket extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	ThicketExtra thicketExtra;
	AdjustTreeToMatchTree rerootTask, rotateTask;
	TreeSourceDefinite extraTreeSource;
	MesquiteMenuItemSpec nextTreeMMS;
	int lineStyle = 0; //0 automatic, 1 curved, 2 straight
	boolean showOnTop = false;
	double proximityEmphasis = 2.0;

	// ##########  Control over recalculation and repainting #############
	boolean suppressed = false;
	boolean fileReadFinished = true;
	MesquiteBoolean calculateAutomatically = new MesquiteBoolean(true);
	boolean redrawAutomatically = true;
	// #####################################################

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
		rerootTask = (AdjustTreeToMatchTree)hireNamedEmployee(RerootTreeToMatchTree.class, "#RerootToMatchTPCSS");
		rotateTask = (AdjustTreeToMatchTree)hireNamedEmployee(AdjustTreeToMatchTree.class, "#SimpleTreeRotateToMatch");
		if (extraTreeSource == null || rerootTask == null || rotateTask == null)
			return sorry("Thicket could not start because needed modules weren't found.");
		if (!MesquiteThread.isScripting()){
			if (!queryOptions(true))
				return false;
		}
		if (MesquiteThread.isScripting()){
			suppressed = true;
			fileReadFinished = false;
		}
		makeMenu("Thicket");
		MesquiteMenuItemSpec mmis = addMenuItem("Calculate & Draw", new MesquiteCommand("calculate", this)); 
		addCheckMenuItem(null, "Recalculate Automatically", makeCommand("calculateAutomatically", this), calculateAutomatically);
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
		mmis = addMenuItem( "Redraw Thicket", makeCommand("redraw",  this));
		mmis.setShortcut(KeyEvent.VK_D); // all
		mmis.setShortcutNeedsShift(true);
		addMenuSeparator( );
		addMenuItem( "Close Thicket", makeCommand("closeThicket",  this));
		addMenuSeparator( );
		addMenuItem("Display Options...", new MesquiteCommand("queryDisplay", this));
		nextTreeMMS = addMenuItem("Show Individual Trees", new MesquiteCommand("nextTree", this));
		nextTreeMMS.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		MesquiteMenuItemSpec nextHigherMmis = addMenuItem("Previous Tree", new MesquiteCommand("prevTree", this));
		nextHigherMmis.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		mmis = addMenuItem("Show All Trees", new MesquiteCommand("showAll", this));
		mmis.setShortcut(KeyEvent.VK_A); // all
		mmis.setShortcutNeedsShift(true);
		addMenuSeparator( );
		return true;
	} 

	/*.................................................................................................................*/
	public String getName() {
		return "Thicket";
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows thicket of trees (e.g., of gene trees) with the tree." ;
	}
	/*.................................................................................................................*/

	public boolean queryOptions(boolean startup){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Thicket display",buttonPressed); 
		Checkbox recalcCB = null; 
		if (startup){
			dialog.addLargeOrSmallTextLabel("Thicket shows the diversity of trees in a tree block by overlaying them on top of one another. See link below for documentation.");
			recalcCB = dialog.addCheckBox("Recalculate automatically", calculateAutomatically.getValue());
			dialog.addHorizontalLine(1);
			dialog.setHelpURL(null, getPath() + "index.html");

		}

		Checkbox onTopCB = dialog.addCheckBox("Layer over primary tree", showOnTop);
		DoubleField proxEmphDF = dialog.addDoubleField("Proximity emphasis (default 2.0)", proximityEmphasis, 4, 0.01, 10);
		Checkbox redrawCB = dialog.addCheckBox("Redraw automatically", redrawAutomatically);
		dialog.addHorizontalLine(1);
		dialog.addLabel("Line style:", Label.LEFT);
		RadioButtons rb = dialog.addRadioButtons(new String[] { "Choose line style automatically", "Use curved lines (best if branch lengths)", "Use straight lines" }, lineStyle);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			lineStyle = rb.getValue();
			redrawAutomatically = redrawCB.getState();
			proximityEmphasis = proxEmphDF.getValue();
			if (startup){
				calculateAutomatically.setValue(recalcCB.getState());
			}
			showOnTop = onTopCB.getState();  //IF SO NEED TO REDO CALCULATIONS OF TREE WINDOW
			if (thicketExtra != null)
				thicketExtra.refresh();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void fileReadIn(MesquiteFile file){
		if (file == getProject().getHomeFile() && !fileReadFinished){
			fileReadFinished = true;
			//Debugg.errln("file read");
			if (!suppressed){
				if (calculateAutomatically.getValue())
					thicketExtra.doCalcs(true);
				thicketExtra.commandedToDraw = true;
				thicketExtra.refresh();
				thicketExtra.repaintsRequested = 1;
			}
		}
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getTreeSource", extraTreeSource);
		temp.addLine("lineStyle " + lineStyle);
		temp.addLine("showOnTop " + showOnTop);
		temp.addLine("proximityEmphasis " + proximityEmphasis);
		temp.addLine("calculateAutomatically " + calculateAutomatically.getValue());
		temp.addLine("redrawAutomatically " + redrawAutomatically);
		temp.addLine("desuppress");
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of thicket", "[on or off]", commandName, "closeThicket")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Gets the tree source", null, commandName, "getTreeSource")) {
			return extraTreeSource;
		}
		else if (checker.compare(this.getClass(), "Sets proximity emphasis", "[double]", commandName, "proximityEmphasis")) {
			proximityEmphasis = MesquiteDouble.fromString(arguments);
			if (!MesquiteThread.isScripting()){
				thicketExtra.commandedToDraw = true;
				thicketExtra.refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getURLString(),  false);
		}
		else if (checker.compare(this.getClass(), "Repaint the thicket", "[]", commandName, "redraw")) {
			if (thicketExtra.calculationsStale){
				if (calculateAutomatically.getValue())
					thicketExtra.doCalcs(false);
				else if (!MesquiteThread.isScripting()) {
					alert("Calculations have not yet been done, and they are not set to be done automatically. Please choose the menu item to calculate.");
					return null;
				}
			}
			thicketExtra.commandedToDraw = true;
			thicketExtra.forgive(true);
			thicketExtra.repaintsRequested = 0;
			thicketExtra.refresh();
		}
		else if (checker.compare(this.getClass(), "Desuppress", "[]", commandName, "desuppress")) {
			suppressed = false;
			if (fileReadFinished){
				if (calculateAutomatically.getValue())
					thicketExtra.doCalcs(true);
				thicketExtra.commandedToDraw = true;
				thicketExtra.refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Recalculate the thicket", "[]", commandName, "calculate")) {
			suppressed = false;
			fileReadFinished = true;
			thicketExtra.commandedToDraw = true;
			thicketExtra.forgive(true);
			thicketExtra.doCalcs(true);
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryDisplay")) {
			if (queryOptions(false)){
				if (!MesquiteThread.isScripting()){
					thicketExtra.treeDisplay.redoCalculations(8828);

					thicketExtra.forgive(true);
					thicketExtra.commandedToDraw = redrawAutomatically;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows previous tree", null, commandName, "prevTree")) {
			thicketExtra.prevTree();
		}
		else if (checker.compare(this.getClass(), "Shows next tree", null, commandName, "nextTree")) {
			thicketExtra.nextTree();
		}
		else if (checker.compare(this.getClass(), "Show all alarms", null, commandName, "showAll")) {
			thicketExtra.showAll();
		}
		else if (checker.compare(this.getClass(), "Sets which line style to use.", "[integer]", commandName, "lineStyle")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				lineStyle = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to layer over the tree.", "[true or false]", commandName, "showOnTop")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showOnTop) {
				showOnTop = temp;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to redraw automatically.", "[true or false]", commandName, "redrawAutomatically")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != redrawAutomatically) {
				redrawAutomatically = temp;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to calculate automatically.", "[true or false]", commandName, "calculateAutomatically")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != calculateAutomatically.getValue()) {
				calculateAutomatically.setValue(temp);
				if (!MesquiteThread.isScripting()) {
					if (thicketExtra.calculationsStale && calculateAutomatically.getValue())
						thicketExtra.doCalcs(true);
				}
			}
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
		if (fileReadFinished) suppressed = false;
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
			if (calculateAutomatically.getValue()){
				thicketExtra.doCalcs(redrawAutomatically);
				if (!redrawAutomatically)
					thicketExtra.refresh();

			}
			else {
				thicketExtra.calculationsStale = true;
				Debugg.errln("EPC STALE");
				thicketExtra.refresh();
			}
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

	/** Returns a String containing the URL for this module */
	public String getURLString(){
		return getPath() + "index.html";
	}

}
/* ======================================================================== */
class ThicketExtra extends TreeDisplayExtra implements Commandable, ArcToolsClient, RepaintListener   {
	Thicket module;
	ArcToolManager atManager;

	// ##########  Control over recalculation and repainting #############
	boolean calculationsStale =true;
	int repaintsRequested = 0;
	private boolean forgiveTooManyRepaints = true;
	boolean commandedToDraw = true;
	boolean ignoreSetTree = false;
	// #####################################################


	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	boolean naiveFieldWidth = true;

	int treeShown = -1;  //set to 0 to start with single tree
	MesquiteTree myTree;
	SogaLegend legend;
	String legendMessage = "";
	
	class RenderingPackage {
		//for one thread
		double[] gx, gy;
		int[] representingNodes;
		MesquiteTree speciesTree;
		int[] highlightedTipsInSpeciesTree;
	}
	
	/*For direct painting
	double[] gx, gy;
	int[] highlightedTipsInSpeciesTree =null;
	int[] representingNodes;
	//MesquiteTree speciesTree;
	*/
	//shared by all threads
	Vector geneTrees = new Vector();
	int numGeneTreesDrawn = 0;
	float rootDaughterThickness, focalThickness, outerThickness;
	int numGeneTrees = 0;


	public ThicketExtra (Thicket ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		//excludeNR = ArcUtils.excludeNR;
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);
		legend = new SogaLegend(treeDisplay, module, this, 250, 80, 32);
		legend.setTitleText("Thicket");
		legend.setQueryURL(module.getURLString());

		//legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);
		treeDisplay.addRepaintListener(this);
		// treeDisplay.errRepaints = true;
	}
	public void changed(NameReference whatChangedNR, boolean live) {
		if (whatChangedNR.equals(ArcUtils.highlightTipsNR))
			repaintsRequested=0;
		if (live){
			return;
		}
		refresh();
		//forgive(module.redrawAutomatically);
		ignoreSetTree = false;
	}
	public void aboutToChange(NameReference whatChangedNR, boolean live) {
		if (live){
			ignoreSetTree = true;
			return;
		}
		ignoreSetTree = true;

	}
	public boolean focalRespondsLive(){ return false; }
	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return false; }
	public boolean permitFocalNode(){ return false; }
	public boolean permitFocalClade(){ return false; }
	public boolean permitFocalCladeAsTip(){ return false; }
	public boolean permitFocalNodeAsInternal(){return false;}
	public boolean usesLock(){ return false; }
	public boolean usesHighlights(){ return true; }

	public boolean permitHidden(){ return false; }
	public TreeDisplayExtra getOperator(){ return this;}
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		borders.rightBorder = 0;
		borders.leftBorder = 0;
		borders.topBorder = 0;
		borders.bottomBorder = 0;
		naiveFieldWidth = false;
		if (!module.showOnTop){
			if (treeDisplay.isUp()) { // x y w h
				borders.topBorder = treeDisplay.getHeight()*4/10;
			}
			else if (treeDisplay.isDown()) {  // x y w h
				borders.bottomBorder = treeDisplay.getHeight()*4/10;
			}
			else if (treeDisplay.isRight()) { // x y w h
				borders.rightBorder = treeDisplay.getWidth()*4/10;
			}
			else if (treeDisplay.isLeft()) {  // x y w h
				borders.leftBorder = treeDisplay.getWidth()*4/10;
			}
		}
		return borders;
	}

	/* ................................................................................................................. */
	void resetLegend(){
		legend.setShowingText(module.extraTreeSource.getParameters());
		String s = "Trees placed on primary tree by approximate matches of clade composition, not based on evolutionary theory.";
		boolean w = false;
		if (treeShown <0){
			if (repaintsRequested>0){
				w = true;
				if (!module.redrawAutomatically) s += "\n\nTo show thicket of trees, select Draw Thicket from Thicket menu.";
			}
			else if (calculationsStale){
				w = true;
				s += "\n\nTree fitting needs to be calculated. Select Calculate & Draw from Thicket menu.";
			}
		}
		if (!w && repaintsRequested>0)
			s += "\n\nIf no tree thicket is showing, select Draw Thicket from Thicket menu.";
		legend.setParamsText(s);
		legend.checkSize();
		legend.repaint();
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
	int recalcCount = 0;
	int redrawCount = 0;
	void doCalcs(boolean andDraw){
		//Debugg.errln("++++ dc " + recalcCount++ + " thread " + Thread.currentThread());
		if (module.suppressed || !module.fileReadFinished)
			return;
		//Debugg.printStackTrace("=====================");
		MesquiteWindow.tickClock("Calculating thicket");
		MesquiteTree tree = myTree;
		Taxa taxa = tree.getTaxa();
		MesquiteTree speciesTree = new MesquiteTree(taxa);
		speciesTree.setToClone((MesquiteTree)tree);//make clone just in case
		numGeneTrees = module.extraTreeSource.getNumberOfTrees(taxa);
		//	anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		geneTrees.removeAllElements();
		boolean[][] speciesCladeMembership = new boolean[speciesTree.getNumNodeSpaces()][speciesTree.getTaxa().getNumTaxa()];
		cladeMembership(speciesTree, speciesTree.getRoot(), speciesCladeMembership);
		//	if (anyExcluded)
		//		ArcUtils.designateInternals(speciesTree, speciesTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
		if (treeShown>=0){
			MesquiteTree geneTree = new MesquiteTree(taxa);
			MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, treeShown);
			geneTree.setToClone(gT); //clone gene tree because we don't want to change it
			geneTree.pruneTaxaNotInCommon(speciesTree, false);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>3){
				geneTree.detachAllObjects();
				module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
				module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
				Double2DArray proximities = calculateProximities((MesquiteTree)geneTree, (MesquiteTree)speciesTree, speciesCladeMembership);
				proximities.setName("Proximities");
				geneTree.detachAllObjectsOfName("Proximities");
				geneTree.attach(proximities);
				geneTrees.addElement(geneTree);
			}
		}
		else {
			if (numGeneTrees>100)
				module.log("Calculating fit of trees into primary tree ");
			for (int ig = 0; ig< numGeneTrees; ig++){
				MesquiteTree geneTree = new MesquiteTree(taxa);
				MesquiteTree gT = (MesquiteTree)module.extraTreeSource.getTree(taxa, ig);
				geneTree.setToClone(gT); //clone gene tree because we don't want to change it
				geneTree.pruneTaxaNotInCommon(speciesTree, false);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>3){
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


					geneTrees.addElement(geneTree);
					if (numGeneTrees>100 && ig != 0) {
						if ((ig+1) % 100 == 0)
							module.log(" " + (ig+1));
						else if ((ig+1)  % 10 == 0)
							module.log(".");
					}
				}
			}
			if (numGeneTrees>100)
				module.logln(" ");
		}



		commandedToDraw = andDraw;

		calculationsStale = false;

		refresh();


	}


	/*.....#####################################################...*/
	/*.....#####################################################...*/
	/*.....#####################################################...*/
	/*.....#####################################################...*/
	void ooooooooDRAWINGoooooooooooooooooooooooooo(){
	}
	/*.....#####################################################...*/

	void resetNodeLocStorage(int numNodeSpacesG, RenderingPackage rp){
		if (rp.gx == null || rp.gx.length<numNodeSpacesG){
			rp.gx = new double[numNodeSpacesG];
			rp.gy = new double[numNodeSpacesG];
		}
		for (int i = 0; i<rp.gx.length; i++){
			rp.gx[i] = MesquiteDouble.unassigned;
			rp.gy[i] = MesquiteDouble.unassigned;
		}	
	}

	/*.................................................................................................................*/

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
	/*.................................................................................................................*/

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
	/*.................................................................................................................*/

	public void nodeLocsGeneTreeWithoutLengths(MesquiteTree geneTree, int geneNode, Tree speciesTree, int drawnSpeciesRoot, Double2DArray proximities, TreeDrawing treeDrawing, RenderingPackage rpkg) {
		for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			nodeLocsGeneTreeWithoutLengths(geneTree, d, speciesTree, drawnSpeciesRoot, proximities, treeDrawing, rpkg);
		}
		if (geneNode == geneTree.getRoot()){ // && speciesTree.getRoot() == drawnSpeciesRoot){
			rpkg.gx[geneNode] = treeDrawing.x[drawnSpeciesRoot];
			rpkg.gy[geneNode] = treeDrawing.y[drawnSpeciesRoot];
		}
		else {
			double xNode = 0;
			double yNode = 0;
			double totalWeight = 0;
			boolean exactFound = false;
			for (int otherNode = 0; otherNode<proximities.getSizeC() && !exactFound; otherNode++){
				if (otherNode == drawnSpeciesRoot || speciesTree.isAncestor(drawnSpeciesRoot,otherNode)){
					double prox = proximities.getValue(geneNode, otherNode);
					if (prox > 0.999999){
						xNode = treeDrawing.x[otherNode];
						yNode = treeDrawing.y[otherNode];
						exactFound = true;
					}
					else if (prox>0){
						prox = Math.pow(prox, module.proximityEmphasis); //to emphasize closer  //Debugg.println offer options?
						xNode += prox* treeDrawing.x[otherNode];
						yNode += prox* treeDrawing.y[otherNode];
						totalWeight += prox;
					}
				}
			}
			if (exactFound){
				rpkg.gx[geneNode] = xNode + randomJiggle(true, geneTree.nodeIsTerminal(geneNode));
				rpkg.gy[geneNode] = yNode + randomJiggle(false, geneTree.nodeIsTerminal(geneNode));
			}
			else if (totalWeight >0){
				rpkg.gx[geneNode] = xNode/totalWeight;
				rpkg.gy[geneNode] = yNode/totalWeight;
			}
			else {
				rpkg.gx[geneNode] = MesquiteDouble.unassigned;
				rpkg.gy[geneNode] = MesquiteDouble.unassigned;
			}
			if (false && !exactFound)
				Debugg.errln(" nLGTWL " + exactFound + " gene node " + geneNode + " " + rpkg.gx[geneNode] + " " + rpkg.gy[geneNode]);
		}

	}
	/*.................................................................................................................*/

	void drawBranch(Graphics2D g, double xN, double yN, double xD, double yD, float thickness){
		if (module.lineStyle == 2 || (module.lineStyle == 0 && !treeDisplay.showBranchLengths()))
			GraphicsUtil.drawLine(g, xN, yN, xD, yD, thickness);
		else {
			if ((treeDisplay.isUp() && module.showOnTop) || (treeDisplay.isDown() && !module.showOnTop)){
				if (xD<xN)
					GraphicsUtil.drawArc( g, xD, yD-(yN-yD), (xN-xD)*2, (yN-yD)*2, 180, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN - (xD-xN), yD-(yN-yD), (xD-xN)*2, (yN-yD)*2, 0, -90, thickness);
			}
			else if ((treeDisplay.isDown() && module.showOnTop) || (treeDisplay.isUp() && !module.showOnTop)){
				if (xD<xN)
					GraphicsUtil.drawArc( g, xD, yN, (xN-xD)*2, (yD-yN)*2, 90, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN - (xD-xN), yN, (xD-xN)*2, (yD-yN)*2, 0, 90, thickness);
			}
			else if ((treeDisplay.isRight() &&  module.showOnTop) || (treeDisplay.isLeft() && !module.showOnTop)){
				if (yD<yN)
					GraphicsUtil.drawArc( g, xN, yD, (xD-xN)*2, (yN-yD)*2, 90, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN, yN-(yD-yN), (xD-xN)*2, (yD-yN)*2, 180, 90, thickness);

			}
			else if (( treeDisplay.isLeft() && module.showOnTop) || (treeDisplay.isRight() && !module.showOnTop)){
				if (yD<yN)
					GraphicsUtil.drawArc( g, xD-(xN-xD), yD, (xN-xD)*2, (yN-yD)*2, 0, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xD-(xN-xD), yN-(yD-yN),  (xN-xD)*2, (yD-yN)*2, 0, -90, thickness);
			}
		}
	}

	/*.................................................................................................................*/
	boolean highlightedLineage(Tree geneTree, int node, Tree speciesTree, RenderingPackage rpkg){
		for (int i= 0; i<rpkg.highlightedTipsInSpeciesTree.length; i++){
			int taxon = speciesTree.taxonNumberOfNode(rpkg.highlightedTipsInSpeciesTree[i]);
			int nodeOfTaxonInGeneTree = geneTree.nodeOfTaxonNumber(taxon);
			if (node == nodeOfTaxonInGeneTree || geneTree.isAncestor(node, nodeOfTaxonInGeneTree))
				return true;
		}
		return false;
	}

	/*.................................................................................................................*/
	//returns last node with multiple descendants in species tree, or terminal present
	void findRepresentingNode(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  int drawnSpeciesRoot, int[] representingNodes) {
		if (geneTree.nodeIsTerminal(node)){
			if (speciesTree.taxonInClade(drawnSpeciesRoot, geneTree.taxonNumberOfNode(node)))
				representingNodes[node] = node;
			else 
				representingNodes[node] = 0;
		}
		else {

			int numFound = 0;
			int lastFound = 0;
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				findRepresentingNode(geneTree,d, speciesTree, drawnSpeciesRoot, representingNodes);
				if (representingNodes[d]>0){
					numFound++;
					lastFound= representingNodes[d];
				}
			}
			if (numFound == 0)
				representingNodes[node] = 0;
			else if (numFound == 1)
				representingNodes[node] = lastFound;
			else
				representingNodes[node] = node;

		}
	}
	//returns last node with multiple descendants in species tree, or terminal present
	void drawGeneTree(MesquiteTree geneTree,int node, Graphics2D g, MesquiteTree speciesTree,  RenderingPackage rpkg) {
		if (geneTree.nodeIsInternal(node)){
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				drawGeneTree(geneTree,d, g, speciesTree, rpkg);
				if (rpkg.representingNodes[node] == node && rpkg.representingNodes[d]>0) {
					int rD = rpkg.representingNodes[d];
					if (MesquiteDouble.isCombinable(rpkg.gx[node]) && MesquiteDouble.isCombinable(rpkg.gy[node]) && MesquiteDouble.isCombinable(rpkg.gx[rD]) && MesquiteDouble.isCombinable(rpkg.gy[rD])) {


						if (rpkg.highlightedTipsInSpeciesTree==null)
							drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], outerThickness);
						else {
							if (highlightedLineage(geneTree, rD, speciesTree, rpkg)){ //d == nodeOfTaxonInGeneTree || geneTree.isAncestor(d, nodeOfTaxonInGeneTree)){
								Color c = g.getColor();
								g.setColor(Color.blue);
								drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], focalThickness);
								g.setColor(c);
							}
							else 
								drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], outerThickness);
						}
					}
				}
			}
		}
	}

	/*.................................................................................................................*/


	
	void drawName(Graphics g, String name, int x, int y){
		Composite aC = ((Graphics2D)g).getComposite();
		((Graphics2D)g).setComposite(AlphaComposite.Src);
		g.drawString(name, x, y);
		((Graphics2D)g).setComposite(aC);

	}
	/*....##############################################################################....*/
	void flipTree(MesquiteTree speciesTree, Tree geneTree, Graphics g, boolean singleTree, RenderingPackage rpkg){
		if (treeDisplay.isUp()){
			//x's can state the same; y's need to be flipped over border
			int newTipsPos = treeDisplay.effectiveFieldTopMargin();
			int newHeight = borders.topBorder;
			int oldTipsPos = treeDisplay.effectiveFieldTopMargin()+treeDisplay.getTipsMargin();
			//int oldTipsPos = treeDisplay.getTipsMargin()+treeDisplay.effectiveFieldTopMargin();
			double oldHeight = treeDisplay.getTreeDrawing().y[speciesTree.getRoot()]-oldTipsPos;

			for (int gNode = 0; gNode<rpkg.gy.length; gNode++){
				if (rpkg.gy[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gy[gNode])){
					rpkg.gy[gNode] = newTipsPos-((rpkg.gy[gNode]-oldTipsPos)*newHeight/oldHeight);
				}
			}

			if (singleTree) drawName(g, "Tree " + (treeShown+1), treeDisplay.effectiveFieldLeftMargin(), 20);
			//DRAW NAME IF SINGLE
		}
		else if (treeDisplay.isDown()){
			//x's can state the same; y's need to be flipped over border
			int newTipsPos = treeDisplay.effectiveFieldTopMargin() + treeDisplay.effectiveFieldHeight();
			int newHeight = treeDisplay.getFieldHeight() - newTipsPos;
			int oldTipsPos = treeDisplay.effectiveFieldHeight()+treeDisplay.effectiveFieldTopMargin()-treeDisplay.getTipsMargin();

			double oldHeight = oldTipsPos-treeDisplay.getTreeDrawing().y[speciesTree.getRoot()];
			for (int gNode = 0; gNode<rpkg.gy.length; gNode++){
				if (rpkg.gy[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gy[gNode])){
					rpkg.gy[gNode] = newTipsPos+((oldTipsPos-rpkg.gy[gNode])*newHeight/oldHeight);

				}
			}
			if (singleTree) drawName(g,"Tree " + (treeShown+1), treeDisplay.effectiveFieldLeftMargin(), newTipsPos-20);

		}
		else if (treeDisplay.isRight()){
			//y's can state the same; x's need to be flipped over border
			int newTipsPos = treeDisplay.effectiveFieldLeftMargin() + treeDisplay.effectiveFieldWidth();
			int newHeight = treeDisplay.getFieldWidth() - newTipsPos;
			int oldTipsPos = treeDisplay.effectiveFieldWidth()+treeDisplay.effectiveFieldLeftMargin()-treeDisplay.getTipsMargin();
			double oldHeight = oldTipsPos-treeDisplay.getTreeDrawing().x[speciesTree.getRoot()];
			for (int gNode = 0; gNode<rpkg.gx.length; gNode++){
				if (rpkg.gx[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gx[gNode])){
					rpkg.gx[gNode] = newTipsPos+((oldTipsPos-rpkg.gx[gNode])*newHeight/oldHeight);

				}
			}
			if (singleTree) drawName(g,"Tree " + (treeShown+1), newTipsPos, treeDisplay.effectiveFieldTopMargin()+10);

		}
		else if ( treeDisplay.isLeft()){
			//y's can state the same; x's need to be flipped over border
			int newTipsPos = treeDisplay.effectiveFieldLeftMargin();
			int newHeight = borders.leftBorder;
			int oldTipsPos = treeDisplay.effectiveFieldLeftMargin()+treeDisplay.getTipsMargin();
			double oldHeight = treeDisplay.getTreeDrawing().x[speciesTree.getRoot()]-oldTipsPos;

			for (int gNode = 0; gNode<rpkg.gx.length; gNode++){
				if (rpkg.gx[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gx[gNode])){
					rpkg.gx[gNode] = newTipsPos-((rpkg.gx[gNode]-oldTipsPos)*newHeight/oldHeight);
				}
			}
			if (singleTree) drawName(g,"Tree " + (treeShown+1), newTipsPos, treeDisplay.effectiveFieldBottomMargin()+10);
		}
	}


	/*....##############################################################################....*/

	void placeAndDrawGeneTree(Taxa taxa, MesquiteTree speciesTree, int drawnSpeciesRoot, MesquiteTree geneTree, Graphics g, boolean singleTree, RenderingPackage rpkg){


		//then using current tip places, do simply draw down diagonal tree
		resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
		Double2DArray proximities = (Double2DArray)geneTree.getAttachment("Proximities");
		if (proximities == null){
			Debugg.errln("NO PROXIMITIES #################");
		}
		else {
			if (rpkg.representingNodes == null || rpkg.representingNodes.length< geneTree.getNumNodeSpaces())
				rpkg.representingNodes = new int[geneTree.getNumNodeSpaces()];
			else
				IntegerArray.zeroArray(rpkg.representingNodes);
			findRepresentingNode(geneTree, geneTree.getRoot(), speciesTree, drawnSpeciesRoot, rpkg.representingNodes);

			nodeLocsGeneTreeWithoutLengths(geneTree, geneTree.getRoot(), speciesTree, drawnSpeciesRoot, proximities, treeDisplay.getTreeDrawing(), rpkg);
			if (!module.showOnTop && (treeDisplay.isUpDownRightLeft())){
				flipTree(speciesTree, geneTree, g, singleTree, rpkg);
			}
			drawGeneTree(geneTree, geneTree.getRoot(), (Graphics2D)g, speciesTree, rpkg);
		}

	}
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	

	void drawOnTreeInner(Tree tree, int drawnRoot, Graphics g, boolean printing) {
		if (bailoutCondition('*'))
			return;
		numGeneTreesDrawn = 0;
		Taxa taxa = tree.getTaxa();
		
		MesquiteTree speciesTree = new MesquiteTree(taxa);
		speciesTree.setToClone((MesquiteTree)tree);//make clone and reset branch lengths to be pixel based 

		numGeneTrees = geneTrees.size();
		
		RenderingPackage rpkg = new RenderingPackage();
		rpkg.highlightedTipsInSpeciesTree = 	ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ArcUtils.highlightTipsNR);

		//anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		Composite composite = ColorDistribution.getComposite(g);
		if (treeShown>=0){
			ColorDistribution.setComposite(g, ColorDistribution.alphaComposite2);
			focalThickness = 6;
			rootDaughterThickness = 4;
			outerThickness = 2;
		}
		else {
			if (numGeneTrees >1000)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite01);  //01  good for 1000
			else if (numGeneTrees >500)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite03);  //005
			else if (numGeneTrees >100)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite03);  //03  good for 400
			else if (numGeneTrees >20)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite1);  
			else
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite5);
			focalThickness = minMax((float)(300.0/numGeneTrees), 1f, 4f); //  good for 400
			rootDaughterThickness = minMax((float)(200.0/numGeneTrees), 0.1f, 3f);
			outerThickness = minMax((float)(50.0/numGeneTrees), 0.1f, 1f);
			if (printing)
				focalThickness = 1;
			focalThickness = 1;
			rootDaughterThickness = 1;
			outerThickness = 1;
		}
		Color c = g.getColor();
		g.setColor(ColorDistribution.strongGreen);
		if (treeShown>=0){
			if (treeShown<geneTrees.size()){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(treeShown);
				/*if (anyExcluded){
					ArcUtils.deDesignateAll(geneTree, excludeNR); //mark clades as entirely excluded to speed recursion
					ArcUtils.transferTipDesignations(speciesTree, geneTree, excludeNR);
					ArcUtils.designateInternals(geneTree, geneTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
				}*/
				placeAndDrawGeneTree(taxa, speciesTree, drawnRoot, geneTree, g, true, rpkg);

			}
		}
		else
			
			for (int ig = 0; ig< numGeneTrees && ig < geneTrees.size(); ig++){
				if (bailoutCondition('*'))
					return;
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				/*if (anyExcluded){
					ArcUtils.deDesignateAll(geneTree, excludeNR); //mark clades as entirely excluded to speed recursion
					ArcUtils.transferTipDesignations(speciesTree, geneTree, excludeNR);
					ArcUtils.designateInternals(geneTree, geneTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion
				}*/
				MesquiteWindow.tickClock("Drawing thicket, tree " + (ig+1), true);
				placeAndDrawGeneTree(taxa, speciesTree, drawnRoot,geneTree, g, false, rpkg);
				numGeneTreesDrawn ++;
			}

		MesquiteWindow.hideClock();
		ColorDistribution.setComposite(g, composite);
		g.setColor(c);

		legendMessage = "Trees placed on primary tree by approximate matches of clade composition, NOT based on evolutionary theory.";
		if (numGeneTreesDrawn>0)
			legendMessage += "\n" + numGeneTreesDrawn + " trees drawn";
	}
	/*....##############################################################################....*/
	boolean verboseOnBailout = true;
	boolean bailoutCondition(char where){
		if (repaintsRequested>0){ //there are other queued repaints, so just get out!
			if (verboseOnBailout) Debugg.errln("bail? repaintsRequested " + repaintsRequested + " forgiveTooManyRepaints " + forgiveTooManyRepaints);
			if (forgiveTooManyRepaints){
				repaintsRequested = 0;
				forgiveTooManyRepaints = false;
				if (verboseOnBailout) Debugg.errln("   ....forgiving ");
			}
			else {
				if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ RRR " + repaintsRequested);
				return true;
			}
		}
		if (repaintsRequested <0)
			repaintsRequested = 0;
		if (module.suppressed) {
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ suppressed ");
			return true;
		}
		if (calculationsStale){
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ calculationsStale ");
			return true;
		}
		if (!module.fileReadFinished){
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ not yet fileReadFinished ");
			return true;
		}
		if (treeShown<0 && !(commandedToDraw || module.redrawAutomatically) ){
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~  " + countDraws + " treeShown " + treeShown + " commandedToDraw " + commandedToDraw + " module.redrawAutomatically " + module.redrawAutomatically);
			return true;
		}
		return false;
	}
	/*.....#####################################################...*/
	void ooooooooDRAWONTREEoooooooooooooooooooooooooo(){
	}
	/*.....#####################################################...*/
	/*....##############################################################################....*/
	int countDraws = 0;
	long startTime = 0;
	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		repaintsRequested--;
		if (bailoutCondition(' '))
				return;
		startTime = System.currentTimeMillis();
		drawOnTreeInner(tree, drawnRoot, g, false);
		long directDrawTime = System.currentTimeMillis() - startTime;
		Debugg.errln("######### direct " + directDrawTime);
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {

		boolean wasPR = commandedToDraw;
		commandedToDraw = true;
		drawOnTreeInner(tree, node, g, true);
		commandedToDraw = wasPR;
	}
	/*.....#####################################################...*/
	void ooooooooENDDRAWINGooooooooooooooooooo(){
	}
	/*.....#####################################################...*/
	/*....##############################################################################....*/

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
		treeShown = -1;
		resetShowIndividual();
		refresh();
	}
	public void prevTree(){
		if (treeShown <= 0)
			return;
		treeShown--;
		resetShowIndividual();
		//	repaintsRequested++;
		treeDisplay.repaint();
	}
	public void nextTree(){
		if (treeShown >=getNumGeneTrees())
			return;
		treeShown++;
		resetShowIndividual();
		//	repaintsRequested++;
		treeDisplay.repaint();

	}
	protected void resetShowIndividual(){
		if (treeShown<0){
			module.nextTreeMMS.setName("Show Individual Trees");
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else  {  //ordinal being shown
			module.nextTreeMMS.setName("Next Tree");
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
		if (treeDisplay != null)
			treeDisplay.removeRepaintListener(this);
		removePanelPlease(legend);
		super.turnOff();
	}
	int refreshCount = 0;
	void refresh(){
		if (module.suppressed)
			return;
		CommandRecord.tick("Drawing");
		//	Debugg.errln("~~~~~ Refresh " + refreshCount++ + " repaintsRequested " + repaintsRequested + " " + Thread.currentThread());
		resetLegend();
		treeDisplay.repaint();
	}
	void forgive(boolean b){
		forgiveTooManyRepaints = b;
	}
	public void repainting(Object obj){
		if (obj == treeDisplay){
			repaintsRequested++;
			Debugg.errln("repaint request queued " + repaintsRequested);
		}
	}
	public int requestMuteTree(){
		if (module.showOnTop)
			return 1;
		return 0;
	}
	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return false;
	}

	long previousFormChecksum = 0;

	public void setTree(Tree tree) {
		if (ignoreSetTree)
			return;
		if (myTree == tree){
			CRC32 crc32 = new CRC32();
			crc32.reset();
			((MesquiteTree)tree).getFormChecksum(tree.getRoot(), crc32);
			long checksum = crc32.getValue();
			if (checksum == previousFormChecksum)
				return;
			previousFormChecksum = checksum;
		}
		myTree = (MesquiteTree)tree;
		if (module.calculateAutomatically.getValue()){
			doCalcs(module.redrawAutomatically);
			if (!module.redrawAutomatically)
				refresh();

		}
		else {
			calculationsStale = true;
			refresh();
		}
	}

	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		return null;
	}
}

