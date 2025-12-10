/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.QuartetPainter;
/*~~  */

import java.util.*;
import java.awt.*;
import java.awt.image.*;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.TaxaGroup;
import mesquite.lib.taxa.TaxaGroupVector;
import mesquite.lib.taxa.TaxaPartition;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayEarlyExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.MesquiteMenu;
import mesquite.lib.ui.MesquiteMenuItem;
import mesquite.lib.ui.MesquiteMenuSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.soga.lib.Quartet;

/* ======================================================================== */
public class QuartetPainter extends TreeWindowAssistantSGA {  //SHOULD BE ONE TREE ONLY
	public Vector extras;
	OneTreeSource geneTreeSource;
	QuartetSupportExtra qSExtra;
	
	
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		makeMenu("Quartets");
		addMenuItem( "Close Quartet Support", makeCommand("closeQuartet",  this));
		geneTreeSource = (OneTreeSource)hireEmployee(OneTreeSource.class, "Source of gene trees");
		return true;
	} 
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		qSExtra = new QuartetSupportExtra(this, treeDisplay, geneTreeSource);
		extras.addElement(qSExtra);
		return qSExtra;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "[Show Quartet Support]";
	}

	/*.................................................................................................................*
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("colorByPartition " + colorByQuartedSupport.toOffOnString());
		return temp;
	}
	MesquiteInteger pos = new MesquiteInteger();
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of quartet support", "[on or off]", commandName, "closeQuartet")) {
			iQuit();
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows quartet support on the tree." ;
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
class QuartetSupportExtra extends TreeDisplayExtra   {
	QuartetPainter quartetModule;
	//Quartet quartet;
	ColorDistribution colorYes = new ColorDistribution(Color.green);
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	OneTreeSource geneTreeSource;

	MesquiteTree myTree, geneTree;
	Quartet[] geneTreeQuartets;
	public QuartetSupportExtra (QuartetPainter ownerModule, TreeDisplay treeDisplay, OneTreeSource geneTreeSource) {
		super(ownerModule, treeDisplay);
		//	quartet = new Quartet(0, 1, 2, 3);
		//	quartet.setPaired(1,2);
		quartetModule = ownerModule;
		this.geneTreeSource =  geneTreeSource;

	}

	boolean compatible(Tree tree, int node, Quartet[] quartets){
		for (int i = 0; i<quartets.length; i++){
			if (!quartets[i].compatible(tree, node)){
				//Debugg.println("@" + quartets[i] + " incomp with node " + node);
				return false;
			}
		}
		return true;
	}
	
	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {
		if (geneTreeQuartets == null)
			return;

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		if (tree.getRoot() == node || tree.nodeIsTerminal(node) || 
				(tree.getRoot() == tree.motherOfNode(node) && 
				!tree.nodeIsPolytomous(tree.getRoot()) && 
				(tree.nodeIsTerminal(tree.previousSisterOfNode(node))||tree.nodeIsTerminal(tree.nextSisterOfNode(node))))){
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			
			return;
		}
		if (compatible(tree, node, geneTreeQuartets))
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorYes, g);			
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
		quartetModule.extras.removeElement(this);
		super.turnOff();
	}


	public void setTree(Tree tree) {
		Debugg.println("@set tree");
		geneTree = (MesquiteTree)geneTreeSource.getTree(tree.getTaxa());
		geneTreeQuartets = Quartet.getQuartets(geneTree);
	//	Debugg.println("@~~~~~~~~~~~~Gene tree " + Quartet.toString(geneTreeQuartets) + "~~~~~~~~~~~~~~~~");

	}
}



