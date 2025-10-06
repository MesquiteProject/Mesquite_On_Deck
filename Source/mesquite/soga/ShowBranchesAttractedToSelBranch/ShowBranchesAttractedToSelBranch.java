/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ShowBranchesAttractedToSelBranch;
/*~~  */

import java.util.*;
import java.awt.*;
import java.awt.image.*;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegendSimpleText;
import mesquite.lib.ui.ColorDistribution;

/* ======================================================================== */
public class ShowBranchesAttractedToSelBranch extends TreeWindowAssistantSGA {  //SHOULD BE ONE TREE ONLY
	TreeSource geneTreeSource;
	NumberFor2Trees distanceTask;
	AttractedBranchesExtra qSExtra;
	boolean ready = true;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		makeMenu("AttractedBranches");
		addMenuItem( "Close Attracted Branches", makeCommand("closeAttracted",  this));
		if (!MesquiteThread.isScripting()){
			geneTreeSource = (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
			distanceTask = (NumberFor2Trees)hireEmployee(NumberFor2Trees.class, "Distance measure between locus trees and concatenated tree");
		}
		else
			ready = false;
		return true;
	} 
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		qSExtra = new AttractedBranchesExtra(this, treeDisplay);
		return qSExtra;
	}
	/* ................................................................................................................. */
	public void endJob(){
		qSExtra.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	/** Returns the purpose for which the employee was hired (e.g., "to reconstruct ancestral states" or "for X axis"). */
	public String purposeOfEmployee(MesquiteModule employee) {
		return "to supply gene trees for comparison with concatenated tree"; // to be overridden
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("setGeneTreeSource ", geneTreeSource); 
		temp.addLine("setDistance ", distanceTask); 
		temp.addLine("ready"); 
		return temp;
	}
	MesquiteInteger pos = new MesquiteInteger();
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of branches attracted to selected branch", "[on or off]", commandName, "closeAttracted")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Ready", "[]", commandName, "ready")) {
			ready = true;
			qSExtra.doCalcs();
		}
		else if (checker.compare(this.getClass(), "Sets gene tree source", "[module]", commandName, "setGeneTreeSource")) {
			TreeSource temp = (TreeSource)replaceEmployee(TreeSource.class, arguments, "Source of gene trees", geneTreeSource);
			if (temp !=null){
				geneTreeSource = temp;
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return geneTreeSource;
			}
		}
		else if (checker.compare(this.getClass(), "Sets tree distance calculator", "[module]", commandName, "setDistance")) {
			NumberFor2Trees temp = (NumberFor2Trees)replaceEmployee(NumberFor2Trees.class, arguments, "Distances between trees", distanceTask);
			if (temp !=null){
				distanceTask = temp;
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return distanceTask;
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Show Attracted Branches";
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows other branches attracted to selected branch, i.e. if the other branch were moved to the selected, then some of the gene trees would fit better." ;
	}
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
		if (qSExtra!= null)
			qSExtra.setTree(tree);
	}


}

/* ======================================================================== */
/* ======================================================================== */
/* ======================================================================== */
/* ======================================================================== */
class AttractedBranchesExtra extends TreeDisplayExtra implements Parallelizable   {
	ShowBranchesAttractedToSelBranch module;
	//Quartet quartet;
	ColorDistribution colorSelected = new ColorDistribution(Color.green);
	ColorDistribution colorChecking = new ColorDistribution(Color.red);
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	TreeDisplayLegendSimpleText legend;
	String legendMessage = "";

	MesquiteTree myTree;
	public AttractedBranchesExtra (ShowBranchesAttractedToSelBranch ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		legend = new TreeDisplayLegendSimpleText(treeDisplay);
		legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);	

	}
	/* ................................................................................................................. */
	void resetLegend(){
		String s = null;
		s = "Attracted branches";
		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		legend.setText(s);
		legend.checkSize();
	}
	/* ................................................................................................................. */
	void resetLegend(String sm){
		legendMessage = sm;
		String s = null;
		s = "Attracted branches";
		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		legend.setText(s);
		legend.checkSize();
	}
	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		if (node == selectedBranch)
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorSelected, g);			
		else if (parallelizer.itemBeingCalculated(node))
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorChecking, g);			
		else {
			if (!calculationsPending  && branchPreferenceForMoved != null) {
				int numGenesPreferring = branchPreferenceForMoved.getValue(node);
				int maxValue = IntegerArray.maximum(branchPreferenceForMoved.getMatrix());
				double strength =  1.0 - numGenesPreferring/(maxValue*1.0);
				//	double strength = 1.0 - numGenesPreferring/(numGeneTrees*0.5);
				if (strength<0)
					strength = 0;
				ColorDistribution c = new ColorDistribution(new Color((float)strength, (float)strength, 1.0F));
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, c, g);			
			}
			else 
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			
		}
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		drawOnTree(tree, node, g);
	}

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		return null;
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}

	public void turnOff() {
		parallelizer.shutDown();
		legend.setVisible(false);	
		removePanelPlease(legend);
		super.turnOff();
	}
	/*.................................................................................................................*/
	public void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
		doCalcs();
	}
	/* ................................................................................................................. */

	int selectedBranch = -1;
	int altMovingBranch = -1;
	NumberArray geneHappinessWithCurrent; //, geneHappinessWithMoved;
	IntegerArray branchPreferenceForMoved;
	int numGeneTrees = 0;

	
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	Parallelizer parallelizer = new Parallelizer(this, 8);
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	/* ................................................................................................................. */
	boolean calculationsPending = true;
	void doCalcs(){
		if (myTree == null){
			resetLegend("There is no tree");
			return;
		}
		if (module.geneTreeSource == null || module.distanceTask == null){
			resetLegend("Not ready");
			return;
		}
		selectedBranch = myTree.singleSelected();
		if (selectedBranch <0){
			resetLegend("You must select exactly one branch (try using the arrow tool)");
			return;
		}
		if (!module.ready){
			resetLegend("The module says it's not ready");
			return;
	}
		resetLegend("Calculations underway");
		calculationsPending = true;

		//Debugg.println("@@@@@@@@@@@@@@doCalcs@@@@@@");
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		parallelizer.go();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		calculationsPending = false;
		resetLegend("Done");

	}

	/* ................................................................................................................. */
	void calculateHappinessWithTreeP(Tree concatTree, TreeSource geneTreeSource, NumberFor2Trees distanceTask, NumberArray geneHappiness, boolean verbose){
		Taxa taxa = concatTree.getTaxa();
		if (verbose) System.err.println(" concattree " + ((MesquiteTree)concatTree).writeTreeSimpleByNames(concatTree.getRoot(), false));

		geneHappiness.resetSize(numGeneTrees);
		geneHappiness.deassignArray();
		MesquiteNumber result = new MesquiteNumber();
		for (int iG = 0; iG < numGeneTrees; iG++){
			Tree geneTree = geneTreeSource.getTree(taxa, iG);
			result.setToUnassigned();
			if (verbose)
				System.err.println(" genetree " + ((MesquiteTree)geneTree).writeTreeSimpleByNames(geneTree.getRoot(), false));
			distanceTask.calculateNumber(concatTree, geneTree, result, null);
			if (verbose)
				System.err.println(" result " + result);
			if (distanceTask.largerIsFurther())
				result.changeSign();
			if (verbose)
				System.err.println(" result2 " + result);
			geneHappiness.setValue(iG, result);
		}
	}
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	//Following to satisfy Parallelizable interface
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public int getTotalPossibleParallelItemCount(){
		return myTree.getNumNodeSpaces();
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public int getNextParallelItem(){ //return -1 if none more
		int iN = 0;
		while (iN< myTree.getNumNodeSpaces()){
			if (myTree.nodeInTree(iN) && myTree.legalBranchMove(iN, selectedBranch) && parallelizer.itemUncalculated(iN))
				return iN;
			iN++;
		}
		return -1;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public ParallelParams doFirstParallelCalculation(){
		if (verbose) System.err.println("@ doFirstParallelCalculation 1 ");
		resetLegend("Calculations underway.");
		altMovingBranch = -1;
		calculationsPending = true;
		if (branchPreferenceForMoved != null) 
			branchPreferenceForMoved.zeroArray();
		if (myTree == null){
			resetLegend("There is no tree");
			return null;
		}
		if (module.geneTreeSource == null || module.distanceTask == null){
			resetLegend("Not ready");
			return null;
		}
		selectedBranch = myTree.singleSelected();
		if (selectedBranch <0){
			resetLegend("You must select exactly one branch (try using the arrow tool)");
			return null;
		}
		numGeneTrees = module.geneTreeSource.getNumberOfTrees(myTree.getTaxa());		if (geneHappinessWithCurrent == null)
			geneHappinessWithCurrent = new NumberArray(numGeneTrees);
		else {
			geneHappinessWithCurrent.resetSize(numGeneTrees);
			geneHappinessWithCurrent.deassignArray();
		}
		if (branchPreferenceForMoved == null) 
			branchPreferenceForMoved = new IntegerArray(myTree.getNumNodeSpaces());
		else 
			branchPreferenceForMoved.resetSize(myTree.getNumNodeSpaces());
		branchPreferenceForMoved.zeroArray();

		treeDisplay.repaint();
		if (verbose) System.err.println("@ doFirstParallelCalculation 2");
		//calculating happiness with current tree
		calculateHappinessWithTreeP(myTree,module.geneTreeSource, module.distanceTask, geneHappinessWithCurrent, false);

		treeDisplay.repaint();
		ParallelParams pp = new ParallelParams();
		pp.responsibleEmployer = module;
		pp.employees = new MesquiteModule[]{module.geneTreeSource, module.distanceTask};
		pp.threadObjects = new Object[]{ myTree.cloneTree(), new NumberArray(numGeneTrees)};

		if (verbose) System.err.println("@ doFirstParallelCalculation 3");
		//now calculating happiness with first alternative tree
		int firstItem = getNextParallelItem();
		int result = doParallelCalculation(firstItem, pp);
		treeDisplay.repaint();
		if (result > 0)
			parallelizer.setItemStatus(firstItem, 2);
		else
			parallelizer.setItemStatus(firstItem, 3);
		if (verbose) System.err.println("@ doFirstParallelCalculation 4");

		return pp;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public ParallelParams cloneForParallel(ParallelParams params){
		if (params == null)
			return null;
		ParallelParams pp = new ParallelParams();
		pp.responsibleEmployer = module;
		pp.employees = new MesquiteModule[]{parallelizer.cloneEmployee(module, module.geneTreeSource, TreeSource.class), parallelizer.cloneEmployee(module, module.distanceTask, NumberFor2Trees.class)};
		pp.threadObjects = new Object[]{ myTree.cloneTree(), new NumberArray(numGeneTrees)};
		return pp; //not parallel yet!
	}
	
	public boolean pleaseReuseParallelThreads(){
		return true;
	}

	boolean verbose = false;
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	public int doParallelCalculation(int item, ParallelParams params){ //returns success result when finished
		if (verbose) System.err.println("@ doParallelCalculation 1 ITEM " + item);
		treeDisplay.repaint();
		MesquiteTree alternative = (MesquiteTree)params.threadObjects[0];
		NumberArray geneHappinessWithMoved = (NumberArray)params.threadObjects[1];

		TreeSource geneTreeSource = (TreeSource)params.employees[0];
		NumberFor2Trees distanceTask = (NumberFor2Trees)params.employees[1];
		alternative.setToClone(myTree);
		boolean moveSuccessful = alternative.moveBranch(item, selectedBranch, false);
		if (!moveSuccessful)
			System.err.println("@@@@@@@@ unsuccessful move from " + item + " to " + selectedBranch);
		CommandRecord.tick("Calculating matches of gene trees to alternative tree (branch " + item + " moved)"); 
		if (verbose) System.err.println("Calculating matches of gene trees to alternative tree (branch " + item + " moved)");
		treeDisplay.repaint();
		calculateHappinessWithTreeP(alternative, geneTreeSource, distanceTask, geneHappinessWithMoved, false);

		//now count how many gene trees are happier with alternative
		MesquiteNumber happinessC = new MesquiteNumber();
		MesquiteNumber happinessM = new MesquiteNumber();
		if (verbose) System.err.println("@ doParallelCalculation 2 ");
		for (int iG = 0; iG < numGeneTrees; iG++){
			geneHappinessWithCurrent.placeValue(iG, happinessC);
			geneHappinessWithMoved.placeValue(iG, happinessM);
			if (verbose) System.err.println("@ doParallelCalculation 3 " + iG + " current " + happinessC + " moved " + happinessM);
			if (happinessM.greaterThan(happinessC))
				branchPreferenceForMoved.increment(item);

		}
		treeDisplay.repaint();
		return 0;
	}


}


