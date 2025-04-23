/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.stgt.QuartetPainter;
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
import mesquite.stgt.lib.Quartet;

/* ======================================================================== */
public class QuartetPainter extends TreeDisplayAssistantMA {
	public Vector extras;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		makeMenu("Quartets");
		addMenuItem( "Close Quartet Support", makeCommand("closeQuartet",  this));
		return true;
	} 
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		QuartetSupportExtra newPj = new QuartetSupportExtra(this, treeDisplay);
		extras.addElement(newPj);
		return newPj;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Show Quartet Support";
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
		if (checker.compare(this.getClass(), "Closes quarted support", "[on or off]", commandName, "closeQuartet")) {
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
		return false;
	}
}

/* ======================================================================== */
class QuartetSupportExtra extends TreeDisplayExtra   {
	QuartetPainter quartetModule;
	Quartet quartet;
	ColorDistribution colorYes = new ColorDistribution(Color.green);

	MesquiteTree myTree;
	public QuartetSupportExtra (QuartetPainter ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		quartet = new Quartet(0, 1, 2, 3);
		quartet.setPaired(1,2);
		quartetModule = ownerModule;
	}

	
	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int node, Graphics g) {
		if (quartet == null)
			return;
		if (tree.getRoot() == node){
			Quartet[] quartets = Quartet.getQuartets(tree);
			for (int i = 0; i<quartets.length; i++){
				Debugg.println("@ " + quartets[i]);
			}
		}
		if (tree.nodeIsTerminal(node) || tree.withinCollapsedClade(node))
			return;

			if (quartet != null){
				for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
					drawOnTree(tree, d, g);
				
				if (quartet.compatible(tree, node))
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorYes, g);
			}
		
	}
	/*.................................................................................................................*/
	public   void printOnTree(Tree tree, int node, Graphics g) {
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
		// TODO Auto-generated method stub
		
	}
}



