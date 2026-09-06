/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ShowConcordanceFactorsASTRAL;
/*~~  */

import java.util.*;

import org.apache.commons.math3.stat.inference.ChiSquareTest;

import java.awt.*;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.ColorDistribution;

/* ======================================================================== */
public class ShowConcordanceFactorsASTRAL extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public Vector extras;
	NameReference q1 =  NameReference.getNameReference("q1");
	NameReference q2 = NameReference.getNameReference("q2");
	NameReference q3 = NameReference.getNameReference("q3");
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		makeMenu("ASTRAL_Concordance");
		addMenuItem( "Close Show Concordance", makeCommand("closeConcordance",  this));
		return true;
	} 
	public double getDiscordantLeft(Tree tree, int node){
		return tree.getAssociatedDouble(q2, node);
	}
	public double getDiscordantRight(Tree tree, int node){
		return tree.getAssociatedDouble(q3, node);
	}
	public double getConcordant(Tree tree, int node){
		return  tree.getAssociatedDouble(q1, node);
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Show Concordance Factors from ASTRAL";
	}


	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows gene concordance factors from ASTRAL on the tree." ;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of concordance factors", "[on or off]", commandName, "closeConcordance")) {
			iQuit();
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		ConcordanceExtra newPj = new ConcordanceExtra(this, treeDisplay);
		extras.addElement(newPj);
		return newPj;
	}
	/*.................................................................................................................*/
	public void closeAllTraceOperators() {
		if (extras==null)
			return;
		Enumeration e = extras.elements();
		while (e.hasMoreElements()) {
			Object obj = e.nextElement();
			if (obj instanceof TreeDisplayExtra) {
				TreeDisplayExtra tCO = (TreeDisplayExtra)obj;
				tCO.turnOff();
			}
		}
	}
	/*.................................................................................................................*/
	public void endJob() {
		closeAllTraceOperators();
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
class ConcordanceExtra extends TreeDisplayExtra   {
	ShowConcordanceFactorsASTRAL module;
	ColorDistribution colorYes = new ColorDistribution(Color.green);
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);

	MesquiteTree myTree;
	public ConcordanceExtra (ShowConcordanceFactorsASTRAL ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;

	}
	double[] expEqual = new double[]{0.5, 0.5};
	ChiSquareTest chi2 = new ChiSquareTest();

	double chiSqEqualFreq(long[] obs){
		return chi2.chiSquareTest(expEqual, obs);
	}
	public boolean requestTraceMode(){
		return true;
	}
	/* 
	 * */
	int paleComponent(int c, double palenessMultiplier) {
		c = (int)(255 - palenessMultiplier*(255-c));
		if (c<0) {
			return 0;
		}
		if (c>255) {
			return 255;
		}
		return c;
	}
	Color baseRed = ColorDistribution.colorFromHex("#c80546");
	Color baseGreen = ColorDistribution.colorFromHex("#00c832");
	Color baseBlue= ColorDistribution.colorFromHex("#0000ff");
	ColorDistribution getColor(Tree tree, int node){
		double q2 = module.getDiscordantLeft(tree,node);
		double q3 = module.getDiscordantRight(tree,node);
		double q1 = module.getConcordant(tree,node);
		if (!MesquiteDouble.isCombinable(q1) || !MesquiteDouble.isCombinable(q2) || !MesquiteDouble.isCombinable(q3)){
			return colorNeutral;
		}
		double palenessMultiplier = 0;
		Color color = Color.white;
		/*double R = 1.0; //imbalance factor of q2, q3 to deserve colour; default 2
		//NOTE: Details here are temporary! Set green/blue/black, but then e.g. brDrWdMult for branch draw with multiplier, and drawPale to brighten the base colour
		double secondary = q2;
		if (q3>q2)
			secondary = q3;
		if (q2>q1 || q3>q1) 
			color = baseRed;
		else if (q2>q3*R && q2>=0.15)
			color = baseGreen;
		else	if (q3 > q2*R && q3 >=0.15)
			color = baseBlue;
		double palenessMultiplier = (q1-secondary)+0.1;
		if (q2>q1 || q3>q1) {
			if (q2>q3)
				palenessMultiplier = (q2-q1)+0.2;
			else 
				palenessMultiplier = (q3-q1)+0.2;
		}
		*/
		double propImbalance = (Math.abs(q2-q3)*2/(q2+q3));
		if (q2> q1 || q3>q1)
			color = baseRed;
		else if (propImbalance <0.1)
			color = Color.gray;
		else if (q3>q2)
			color = baseBlue;
		else if (q2>q3)
			color = baseGreen;
		double ceiling = 0.3;
		//System.err.println("@n " + node + " q1 " + q1 + " q2 " + q2 + " q3 " + q3 + " pale " + palenessMultiplier + " color " + color);
		if (palenessMultiplier<ceiling) {
			Color c = color;
			int red =paleComponent(c.getRed(), ceiling-palenessMultiplier);
			int green =paleComponent(c.getGreen(), ceiling-palenessMultiplier);
			int blue =paleComponent(c.getBlue(), ceiling-palenessMultiplier);
			color = new Color(red, green, blue);
		}
		return new ColorDistribution(color);

	}

	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;

		//support inapplicable
		if (tree.getRoot() == node || tree.nodeIsTerminal(node) || 
				(tree.getRoot() == tree.motherOfNode(node) && 
				!tree.nodeIsPolytomous(tree.getRoot()) && 
				(tree.nodeIsTerminal(tree.previousSisterOfNode(node))||tree.nodeIsTerminal(tree.nextSisterOfNode(node))))){
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			
			return;
		}

		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, getColor(tree, node), g);			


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
		module.extras.removeElement(this);
		super.turnOff();
	}


	public void setTree(Tree tree) {
	}
}


