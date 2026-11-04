/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.IQTREEConcordanceAnalysis;
/*~~  */


import java.awt.Button;


import java.awt.Checkbox;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Label;
import java.awt.Panel;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Enumeration;
import java.util.Random;

import javax.swing.JLabel;

import org.apache.commons.math3.stat.inference.ChiSquareTest;

import mesquite.categ.lib.DNAData;
import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;
import mesquite.soga.IQTREEConcordanceRunner.IQTREEConcordanceRunner;
import mesquite.soga.ShowConcordanceFactorsIQTREE.ShowConcordanceFactorsIQTREE;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.IQTConcordanceResult;

/* ======================================================================== */
public class IQTREEConcordanceAnalysis extends TreeWindowAssistantSGA {  
	IQTREEConcordanceRunner concordanceRunner;
	// OPTIONS OF WHAT TO SHOW
	static int SHOWsCF = 0;
	static int SHOWgCF = 1;
	static int SHOWgDF = 2;
	StringArray showOptions;
	int whatToShow = 0;
	MesquiteString optionShown = new MesquiteString();
	int preferredSpotSize = 40;

	double contrastPower = 2.0;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();

		if (concordanceRunner == null)
			concordanceRunner = (IQTREEConcordanceRunner)hireNamedEmployee(IQTREEConcordanceRunner.class, "#IQTREEConcordanceRunner");

		if (concordanceRunner == null) {
			return sorry(getName() + " couldn't start.");
		}
		makeMenu("IQ-TREE_Concordance");
		addMenuItem( "Calculate", makeCommand("calculate",  this));
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));

		addMenuItem( "-", null);
		addMenuItem( "Close IQ-TREE Concordance", makeCommand("close", this));
		addMenuItem( "-", null);
		showOptions = new StringArray(2);
		showOptions.setValue(0, "Site Concordance Factor (sCF)");
		showOptions.setValue(1, "Gene Concordance Factor (gCF)");
		//	showOptions.setValue(2, "Discordance Asymmetry (gDFs)");
		MesquiteSubmenuSpec mss = addSubmenu(null, "Show", new MesquiteCommand("setShow", this));
		mss.setList(showOptions);
		mss.setSelected(optionShown);
		optionShown.setValue(showOptions.getValue(whatToShow));
		addMenuItem( "Preferred Spot Size...", makeCommand("setSpotDiameter",  this));
		suppressed = MesquiteThread.isScripting();
		return true;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "IQ-TREE Concordance Analysis";
	}
	public String getNameForMenuItem() {
		return "IQ-TREE Concordance Analysis...";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Does an IQ-TREE concordance analysis and displays the results";
	}
	/* ................................................................................................................. */
	public void endJob() {
		if (operator != null) operator.turnOff();
		super.endJob();
	}

	ConcordanceExtra operator;
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {  //ONE ONLY
		operator = new ConcordanceExtra(this, treeDisplay);
		return operator;
	}
	/*.................................................................................................................*/
	Taxa taxa = null;
	Tree speciesTree = null;
	boolean singleMatrix = false;
	IQTConcordanceResult[] results;
	public void setTree(Tree tree) {
	}

	void doCalcs(Tree tree){
		speciesTree = tree;
		taxa = speciesTree.getTaxa();
		if (suppressed )
			return;
		results = concordanceRunner.doIQTCA(speciesTree);
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getRunner", concordanceRunner);
		temp.addLine("setShow " + ParseUtil.tokenize(optionShown.getValue()));
		temp.addLine("setSpotDiameter " + preferredSpotSize); 
		temp.addLine("desuppress"); 
		/*if (operator != null){
			temp.addLine("getOperator");
			temp.addLine("tell It");
			Snapshot opSnap = operator.getSnapshot(file);
			temp.incorporate(opSnap, true);
			temp.addLine("endTell");
		}*/
		return temp;
	}
	boolean suppressed = true;
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getPath() + "index.html", false);
		}
		else if (checker.compare(this.getClass(), "Closes", null, commandName, "close")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Desuppresses", null, commandName, "desuppress")) {
			suppressed = false;
		}
		else if (checker.compare(this.getClass(), "Calculate", null, commandName, "calculate")) {
			suppressed = false;
			doCalcs(speciesTree);
			operator.update();
		}
		else if (checker.compare(this.getClass(), "Sets the diameter of the spots", "[diameter in pixels]", commandName, "setSpotDiameter")) {

			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (!MesquiteInteger.isCombinable(newDiameter))
				newDiameter = MesquiteInteger.queryInteger(containerOfModule(), "Set spot diameter", "Enter preferred diameter of spots at nodes.  This sets the preferred spot size; if there is not room in the drawing for spots so large, then the actual spot size may be smaller.", preferredSpotSize, 6, 100);
			if (newDiameter>=6 && newDiameter<100 && newDiameter!=preferredSpotSize) {
				preferredSpotSize = newDiameter;
				operator.update();
			}

		}

		else if (checker.compare(this.getClass(), "Returns the module that runs the IQ-TREE concordance analysis", null, commandName, "getRunner")) {
			return concordanceRunner;
		}
		else if (checker.compare(this.getClass(), "Sets option of what to show", "[item number]", commandName, "setShow")) {
			String option = ParseUtil.getFirstToken(arguments, new MesquiteInteger(0));
			int which = showOptions.indexOf(option);
			if (MesquiteInteger.isCombinable(which)){
				whatToShow = which;
				optionShown.setValue(option);
				operator.update();
			}
		}

		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	/* ................................................................................................................. */



}


/* ======================================================================== */
class ConcordanceExtra extends TreeDisplayExtra   {
	IQTREEConcordanceAnalysis module;
	Color colorConcordant = Color.black;
	Color colorLeft = new Color(0.7F, 1.0F, 0.0F);
	Color colorRight = new Color(0.1F, 0.8F, 1.0F);

	MesquiteTree myTree;
	public ConcordanceExtra (IQTREEConcordanceAnalysis ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;

	}
	public void update(){
		treeDisplay.repaint();
	}
	double[] expEqual = new double[]{0.5, 0.5};
	ChiSquareTest chi2 = new ChiSquareTest();

	double chiSqEqualFreq(long[] obs){
		return chi2.chiSquareTest(expEqual, obs);
	}/*
	public boolean requestTraceMode(){
		return true;
	}

	/*----------------------------------------------------------------*/
	void drawArcs(Tree tree, int node, Graphics g){
		if (tree.nodeIsPolytomous(tree.motherOfNode(node)))
			return;
		//	Debugg.errln("node " + node + " module.results " + module.results);
		if (module.results == null ||  node>= module.results.length ||  module.results[node] == null)
			return;
		double concordant, left, right;
		if (module.whatToShow == module.SHOWsCF){
			concordant = module.results[node].sCF;
			left = module.results[node].sDF1;
			right = module.results[node].sDF2;
		}
		else if (module.whatToShow == module.SHOWgCF){
			concordant = module.results[node].gCF;
			left = module.results[node].gDF1;
			right = module.results[node].gDF2;
		}
		else {
			left = module.results[node].gDF1_N;
			right = module.results[node].gDF2_N;
			concordant = module.results[node].gN - (left + right);
		}
		int leftDaughter = tree.firstDaughterOfNode(node);
		int rightDaughter = tree.nextSisterOfNode(leftDaughter);
		int cousin = tree.singleSisterOfNode(node);
		double leftThick = left/(left+right);
		double rightThick = right/(left+right);
		if (concordant >0){
			leftThick = left/(concordant);
			rightThick = right/(concordant);
		}
		Color c = g.getColor();
		g.setColor(colorLeft);
		ArcUtils.drawArcNodeToNode( g, treeDisplay,leftDaughter, cousin, 20*leftThick, 0.3F);
		g.setColor(colorRight);
		ArcUtils.drawArcNodeToNode( g, treeDisplay,rightDaughter, cousin, 20*rightThick, 0.3F);
		g.setColor(c);
		if (right>left){
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorRight, rightThick*1.5, g, true);
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorLeft, leftThick*1.5, g, true);
		}
		else {
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorLeft, leftThick*1.5, g, true);
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorRight, rightThick*1.5, g, true);

		}

	}

	ColorDistribution getPie(int node){
		//	Debugg.errln("node " + node + " module.results " + module.results);
		if (module.results == null ||  node>= module.results.length ||  module.results[node] == null)
			return null;
		double concordant, left, right;
		if (module.whatToShow == module.SHOWsCF){
			concordant = module.results[node].sCF;
			left = module.results[node].sDF1;
			right = module.results[node].sDF2;
		}
		else if (module.whatToShow == module.SHOWgCF){
			concordant = module.results[node].gCF;
			left = module.results[node].gDF1;
			right = module.results[node].gDF2;
		}
		else {
			left = module.results[node].gDF1_N;
			right = module.results[node].gDF2_N;
			concordant = module.results[node].gN - (left + right);
		}
		ColorDistribution pie = new ColorDistribution();
		pie.setColor(1, Color.black);
		pie.setWeight(1, concordant);
		pie.setColor(0, colorLeft);
		pie.setWeight(0, left);
		pie.setColor(2, colorRight);
		pie.setWeight(2, right);
		return pie;
	}
	/*----------------------------------------------------------------*/

	/* Possible highlights
	 * If concordant is in minority, colour by how bad it is, i.e. how unequal compared to highest of two discordant
	 * If concordant is in majority
	 *  -- add spot to show how strongly in majority, i.e. how unequal compared to highest of two discordant, as long as p<0.1, e.g.
	 *  -- colour to show how unequal are two discordant
	 * 
	 * */

	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		if (tree.nodeIsPolytomous(node))
			return;
		TreeDrawing drawing = treeDisplay.getTreeDrawing();
		//support inapplicable
		/*if (tree.getRoot() == node || tree.nodeIsTerminal(node) || 
				(tree.getRoot() == tree.motherOfNode(node) && 
				!tree.nodeIsPolytomous(tree.getRoot()) && 
				(tree.nodeIsTerminal(tree.previousSisterOfNode(node))||tree.nodeIsTerminal(tree.nextSisterOfNode(node))))){
			drawing.fillBranchWithColors(tree,  node, colorNeutral, g);

			return;
		}

		drawing.fillBranchWithColors(tree,  node, getColor(tree, node), g);			
		 */
		if (branchHighlighted == node){
			drawArcs( tree,  node,  g);
		}
		if (branchHighlighted <=0 || branchHighlighted == node){
			ColorDistribution pie = getPie(node);

			if (pie != null){
				double x = drawing.x[node];
				double y = drawing.y[node];
				double dia = module.preferredSpotSize;
				if (dia> treeDisplay.getTaxonSpacing()*1.2)
					dia = treeDisplay.getTaxonSpacing()-1;
				double edgeComp = drawing.useEdgeWidth()/2.0;
				double startAngle = 90;
				if (treeDisplay.isUp())
					startAngle = 90;
				else if (treeDisplay.isDown())
					startAngle = 270;
				else if (treeDisplay.isRight())
					startAngle = 0;
				else if (treeDisplay.isLeft())
					startAngle = 180;

				GraphicsUtil.drawPie( g, pie, x-dia/2+edgeComp, y-dia/2+edgeComp, dia, startAngle, true, false);
				Color c = g.getColor();
				g.setColor(Color.black);
				double lineThickness = 0.3; 
				if (treeDisplay.isUp()) 
					GraphicsUtil.drawLine((Graphics2D)g, x+edgeComp, y-dia/2+1+edgeComp, x+edgeComp, y+edgeComp-1, lineThickness);
				else if (treeDisplay.isDown())
					GraphicsUtil.drawLine((Graphics2D)g, x+edgeComp, y+dia/2-1+edgeComp, x+edgeComp, y+edgeComp+1, lineThickness);
				else if (treeDisplay.isRight()) 
					GraphicsUtil.drawLine((Graphics2D)g, x+dia/2-1+edgeComp, y+edgeComp, x+edgeComp+1, y+edgeComp, lineThickness);
				else if (treeDisplay.isLeft())
					GraphicsUtil.drawLine((Graphics2D)g, x-dia/2+1+edgeComp, y+edgeComp, x+edgeComp, y+edgeComp, lineThickness);
				g.setColor(Color.white);
				float cTh = 0.8F;
				GraphicsUtil.drawOval(g, x-dia/2+edgeComp-cTh, y-dia/2+edgeComp-cTh, dia+cTh+cTh, dia+cTh+cTh, cTh);
				g.setColor(c);

			}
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
	/**Add any desired menu items to the right click popup*/
	public void addToRightClickPopup(MesquitePopup popup, MesquiteTree tree, int node){
		double concordant, left, right;
		if (module.whatToShow == module.SHOWsCF){
			concordant = module.results[node].sCF;
			left = module.results[node].sDF1;
			right = module.results[node].sDF2;
			popup.addItem("IQ-TREE Site Concordant — " + MesquiteDouble.toString4(concordant) + "; Discordant 1 — " + MesquiteDouble.toString4(left) +  "; Discordant 2 — " + MesquiteDouble.toString4(right), ownerModule, new MesquiteCommand(null, null), "argument");
		}
		else if (module.whatToShow == module.SHOWgCF){
			concordant = module.results[node].gCF;
			left = module.results[node].gDF1;
			right = module.results[node].gDF2;
			popup.addItem("IQ-TREE Gene Tree Concordant — " + MesquiteDouble.toString4(concordant) + "; Discordant 1 — " + MesquiteDouble.toString4(left) +  "; Discordant 2 — " + MesquiteDouble.toString4(right), ownerModule, new MesquiteCommand(null, null), "argument");
		}
		else {
			left = module.results[node].gDF1_N;
			right = module.results[node].gDF2_N;
			concordant = module.results[node].gN - (left + right);
		}
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}

	public void turnOff() {
		super.turnOff();
	}


	public void setTree(Tree tree) {
		Debugg.errln("setTree operator");
		module.doCalcs(tree);
	}

	int branchHighlighted = 0;
	public void cursorEnterBranch(Tree tree, int N, Graphics g) {
		if (branchHighlighted != N){
			branchHighlighted = N;
			treeDisplay.repaint();
		}
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g) {
		if (branchHighlighted >0){
			branchHighlighted = 0;
			treeDisplay.repaint();
		}
	}
	/**to inform TreeDisplayExtra that cursor has just moved OUTSIDE of taxa or branches*/
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		if (branchHighlighted >0){
			branchHighlighted = 0;
			treeDisplay.repaint();
		}
	}

}
