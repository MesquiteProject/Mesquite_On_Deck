/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.TShrinkTesting;
/*~~  */

import mesquite.lib.ListableVector;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteModule;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.Parser;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lists.lib.TreeListUtility;

/* ======================================================================== */
public class TShrinkTesting extends TreeListUtility { 
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		return true;
	}
	/** if returns true, then requests to remain on even after operateData is called.  Default is false*/
	public boolean pleaseLeaveMeOn(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean isPrerelease(){
		return false;
	}
	public boolean requestPrimaryChoice(){
		return true;  
	}

	public void downPassDiameters(Tree tree, int node, double[] downDiamContrib, int[] downTipCount, boolean[] downTips){
		downDiamContrib[node]= tree.getBranchLength(node, 0);
		if (tree.nodeIsTerminal(node)){
			downTips[tree.taxonNumberOfNode(node)] = true;
			downTipCount[node] = 1;
			return;
		}
		downTipCount[node] = 0;
		double maxToTip = 0;
		for (int i = 0; i< downTips.length; i++)
			downTips[i] = false;
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			downPassDiameters(tree, daughter, downDiamContrib, downTipCount, downTips);
			if (downDiamContrib[daughter]>maxToTip)
				maxToTip = downDiamContrib[daughter];
			downTipCount[node] += downTipCount[daughter];
			for (int i = 0; i< downTips.length; i++)
				downTips[node] = downTips[node] || downTips[daughter];
		}
		downDiamContrib[node] = maxToTip;
	}
	public void upPassDiameters(Tree tree, int node, double[] upDiamContrib, int[] upTipCount, boolean[] upTips, double[] downDiamContrib, int[] downTipCount, boolean[] downTips){
		if (tree.getRoot() != node){//accumulate from ancestor
			upDiamContrib[node] =  tree.getBranchLength(node, 0);
			double maxToTip = upDiamContrib[tree.motherOfNode(node)];
			upTipCount[node] += upTipCount[tree.motherOfNode(node)];
			for (int i = 0; i< downTips.length; i++)
				upTips[node] =upTips[tree.motherOfNode(node)];
			for (int d = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) { //accumulate from sisters
				if (d!=node) {
					if (upDiamContrib[d]>maxToTip)
						maxToTip = downDiamContrib[d];
					upTipCount[node] += downTipCount[d];
					for (int i = 0; i< downTips.length; i++)
						upTips[node] = upTips[node] || downTips[d];
			}
			}
			upDiamContrib[node] =  maxToTip;
		}
		else {
			upDiamContrib[node] =  0;
			for (int i = 0; i< upTips.length; i++)
				upTips[i] = false;
		}
		
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			upPassDiameters(tree, daughter, upDiamContrib, upTipCount, upTips, downDiamContrib, downTipCount, downTips);
		}
	}
	public void minDiametersWithRemovalsPass(Tree tree, int node, double[] minDiametersWithRemovals, double[] downDiamContrib, int[] downTipCount, double[] upDiamContrib, int[] upTipCount){
		double nodeLength = tree.getBranchLength(node, 0);
		double diamAbove = downDiamContrib[node] - nodeLength;
		double diamBelow = upDiamContrib[node] - nodeLength;
		double diamTotal = diamAbove + diamBelow + nodeLength;
		if (minDiametersWithRemovals[downTipCount[node]] > diamAbove){
			minDiametersWithRemovals[downTipCount[node]] = diamAbove;
			//record the tips involved?
		}
		if (minDiametersWithRemovals[upTipCount[node]] > diamBelow) {
			minDiametersWithRemovals[upTipCount[node]] = diamBelow;
		}
		
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			minDiametersWithRemovalsPass(tree, daughter, minDiametersWithRemovals, downDiamContrib, downTipCount, upDiamContrib, upTipCount);
		}
	}

	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnTrees(TreeVector trees){
		if (trees == null)
			return false;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		int numNodeSpaces = MesquiteTree.standardNumNodeSpaces(taxa);
		double[] downDiamContrib = new double[numNodeSpaces];
		double[] upDiamContrib = new double[numNodeSpaces];
		int[] downTipCount = new int[numNodeSpaces];
		int[] upTipCount = new int[numNodeSpaces];
		boolean[] downTips = new boolean[numTaxa];
		boolean[] upTips = new boolean[numTaxa];
		double[] minDiametersWithRemovals = new double[numTaxa];
		for (int j=0; j<trees.size(); j++){
			Tree tree = trees.getTree(j);
			if (tree.getNumNodeSpaces()> downDiamContrib.length){
				numNodeSpaces = tree.getNumNodeSpaces();
				downDiamContrib = new double[numNodeSpaces];
				upDiamContrib = new double[numNodeSpaces];
				downTipCount = new int[numNodeSpaces];
				upTipCount = new int[numNodeSpaces];
			}
			//First, collect information for every branch: diameter of conclade 
			downPassDiameters(tree, tree.getRoot(), downDiamContrib, downTipCount, downTips);
			upPassDiameters(tree, tree.getRoot(), upDiamContrib, upTipCount, upTips, downDiamContrib, downTipCount, downTips);
			
			//now calculate min diameters at each number of tips removed
			for (int k = 0; k<numTaxa; k++)
				minDiametersWithRemovals[k] = 0;
			minDiametersWithRemovalsPass(tree, tree.getRoot(), minDiametersWithRemovals, downDiamContrib, downTipCount, upDiamContrib, upTipCount);
		
			
			}
		return true;

	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getName() {
		return "TShrink Test";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Development of approx Tree Shrink method.";
	}
}





