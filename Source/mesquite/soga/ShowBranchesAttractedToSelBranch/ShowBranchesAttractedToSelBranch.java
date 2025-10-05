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
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		makeMenu("AttractedBranches");
		addMenuItem( "Close Attracted Branches", makeCommand("closeAttracted",  this));
		if (!MesquiteThread.isScripting()){
			geneTreeSource = (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
			distanceTask = (NumberFor2Trees)hireEmployee(NumberFor2Trees.class, "Distance measure between locus trees and concatenated tree");
		}
		return true;
	} 
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		qSExtra = new AttractedBranchesExtra(this, treeDisplay);
		return qSExtra;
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
		return temp;
	}
	MesquiteInteger pos = new MesquiteInteger();
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of branches attracted to selected branch", "[on or off]", commandName, "closeAttracted")) {
			iQuit();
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
class AttractedBranchesExtra extends TreeDisplayExtra   {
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
	
	
	
	int selectedBranch = -1;
	int altMovingBranch = -1;
	NumberArray geneHappinessWithCurrent, geneHappinessWithMoved;
	IntegerArray branchPreferenceForMoved;
	int numGeneTrees = 0;
	
	void calculateHappinessWithTree(Tree concatTree, NumberArray geneHappiness, boolean verbose){
		Taxa taxa = concatTree.getTaxa();
		if (verbose) System.err.println(" concattree " + ((MesquiteTree)concatTree).writeTreeSimpleByNames(concatTree.getRoot(), false));
		MesquiteNumber result = new MesquiteNumber();
		for (int iG = 0; iG < numGeneTrees; iG++){
			Tree geneTree = module.geneTreeSource.getTree(taxa, iG);
			result.setToUnassigned();
			if (verbose)
				System.err.println(" genetree " + ((MesquiteTree)geneTree).writeTreeSimpleByNames(geneTree.getRoot(), false));
			module.distanceTask.calculateNumber(concatTree, geneTree, result, null);
			if (verbose)
				System.err.println(" result " + result);
		   	if (module.distanceTask.largerIsFurther())
		   		result.changeSign();
			if (verbose)
				System.err.println(" result2 " + result);
			geneHappiness.setValue(iG, result);
		}
	}
	boolean calculationsPending = true;
	private void doCalcs(){
		Debugg.printStackTrace("redoing calcs");
		resetLegend("Calculations underway.");
		altMovingBranch = -1;
		calculationsPending = true;
		if (branchPreferenceForMoved != null) 
			branchPreferenceForMoved.zeroArray();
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
		numGeneTrees = module.geneTreeSource.getNumberOfTrees(myTree.getTaxa());
		if (geneHappinessWithCurrent == null)
			geneHappinessWithCurrent = new NumberArray(numGeneTrees);
		else {
			geneHappinessWithCurrent.resetSize(numGeneTrees);
			geneHappinessWithCurrent.deassignArray();
		}
		if (geneHappinessWithMoved == null)
			geneHappinessWithMoved = new NumberArray(numGeneTrees);
		else {
			geneHappinessWithMoved.resetSize(numGeneTrees);
			geneHappinessWithMoved.deassignArray();
		}
		if (branchPreferenceForMoved == null) 
			branchPreferenceForMoved = new IntegerArray(myTree.getNumNodeSpaces());
		else 
			branchPreferenceForMoved.resetSize(myTree.getNumNodeSpaces());
		branchPreferenceForMoved.zeroArray();
		
		MesquiteNumber happinessC = new MesquiteNumber();
		MesquiteNumber happinessM = new MesquiteNumber();
		
		boolean verbose = false;
		//firstCalculate happiness with current
		if (verbose){
			System.err.println("@#################");
		System.err.println("@=====distanceTask " + module.distanceTask.getName());
		}
		CommandRecord.tick("Calculating matches of gene trees to current tree"); 
		System.err.println("Calculating matches of gene trees to current tree"); 
		treeDisplay.repaint();
		calculateHappinessWithTree(myTree, geneHappinessWithCurrent, verbose);
		if (verbose){
			System.err.println("@current " + geneHappinessWithCurrent);
		System.err.println("@ALT ==================");
		}
		
		
		//Now try all viable branch moves onto selected and calculate happiness
		MesquiteTree alternative = myTree.cloneTree();
		for (int iN = 0; iN < myTree.getNumNodeSpaces(); iN++){
			if (myTree.nodeInTree(iN) && myTree.legalBranchMove(iN, selectedBranch)){
				alternative.setToClone(myTree);
				boolean moveSuccessful = alternative.moveBranch(iN, selectedBranch, false);
				if (!moveSuccessful)
					System.err.println("@@@@@@@@ unsuccessful move from " + iN + " to " + selectedBranch);
				CommandRecord.tick("Calculating matches of gene trees to alternative tree (branch " + iN + " moved)"); 
				System.err.println("Calculating matches of gene trees to alternative tree (branch " + iN + " moved)");
				altMovingBranch = iN;
				treeDisplay.repaint();
				calculateHappinessWithTree(alternative, geneHappinessWithMoved, verbose);
				/*if (iN == 35){
					System.err.println("@ node " + iN + "  "  + geneHappinessWithMoved);
					System.err.println("@ alt " + alternative.writeTreeSimpleByNames(alternative.getRoot(), false));
				}*/
				//now count how many gene trees are happier with alternative
				for (int iG = 0; iG < numGeneTrees; iG++){
					geneHappinessWithCurrent.placeValue(iG, happinessC);
					geneHappinessWithMoved.placeValue(iG, happinessM);
					if (happinessM.greaterThan(happinessC))
						branchPreferenceForMoved.increment(iN);
						
				}
			}
		}
	if (verbose)
		System.err.println("@branchPreferenceForMoved " + branchPreferenceForMoved);
		
		resetLegend("There are " + numGeneTrees + " gene trees");

		calculationsPending = false;
		altMovingBranch = -1;
		// run through all gene trees
		// for each
	}
	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {
		
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		/*if (tree.getRoot() == node || tree.nodeIsTerminal(node) || 
				(tree.getRoot() == tree.motherOfNode(node) && 
				!tree.nodeIsPolytomous(tree.getRoot()) && 
				(tree.nodeIsTerminal(tree.previousSisterOfNode(node))||tree.nodeIsTerminal(tree.nextSisterOfNode(node))))){
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			
			return;
		}*/
		if (node == selectedBranch)
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorSelected, g);			
		else if (node == altMovingBranch)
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
		/*		if (quartet.compatible(tree, node))
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorYes, g);
		 */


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
		super.turnOff();
	}


	public void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
		doCalcs();
		
	}
}
/*
 MQParallelizer is instantiated
Constructor is passed number of threads

go method:
-- callsback to get item number
-- callback to do first calculation on that item, passing null for array of employees, and gets in return an array of employees that need to be cloned for subsequent ones and an array of objects needed for that thread
-- Sets up threads and gets them going, and monitors their progress

Setting up threads:
in constructor of each thread, calls back to ask each of employees to be cloned. Gets new employee, which at end will have to be fired.

in thread.run():
Has loop calling back to do calculation on next item, passing array of employees & array of objects to be used for the calculation 


 * */

class MQParallelizer {
	MesquiteModule module;
	int nThreads;
	public MQParallelizer(MesquiteModule module, int nThreads){
		this.module = module;
		this.nThreads = nThreads;
	}
	void doCalc(int item){
	}
	
	int getNextItem(){
		return -1;//
	}
	public void go(){
		//first step, do one calculation, and use its snapshot to build others
		
		//Next, build others and set them going
		
		//Manage the thread ing and reporting
	}
	class PThread extends MesquiteThread {
		public PThread(){
		}
		public void run(){
			
		}
	}
}
