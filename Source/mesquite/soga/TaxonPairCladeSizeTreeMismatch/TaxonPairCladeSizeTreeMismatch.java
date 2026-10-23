/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.TaxonPairCladeSizeTreeMismatch;

import mesquite.categ.lib.MolecularData;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.duties.DistanceBetween2Trees;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.GeneScoreOfTree;
import mesquite.soga.lib.SogaUtil;
import mesquite.treefarm.SharedPartitions2Trees.SharedPartitions2Trees;




/* ======================================================================== */
/**A wrapper class for SharedPartitions2Trees to serve as a number for a tree and a gene.*/
public class TaxonPairCladeSizeTreeMismatch extends DistanceBetween2Trees implements GeneScoreOfTree {
   	
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	public int getObjectUsed(){
		return TREE;
	}

	/*NOTE: This requires the tree t1 to be of the same taxa block as the gene tree or matrix, i.e. be a concat tree, NOT a containing species tree
	*/
	public void calculateNumber(Tree t1, Tree t2, MesquiteNumber result, MesquiteString resultString) {
	 	if (result==null)
	 		return;
		clearResultAndLastResult(result);
		
		int mismatch = SogaUtil.getTreeDistanceByTPCSS((MesquiteTree)t2, t1);
		result.setValue(mismatch);
	}


	public void calculateNumberForGene(Tree t1, Object gene, int focalNodeInTargetTree, MesquiteNumber result, MesquiteString resultString){
		calculateNumber(t1, (Tree)gene, result, resultString);
	}
	
	public boolean largerIsBetter(){
		return false;
	}
	public boolean requestPrimaryChoice(){
		return true;
	}
	public boolean usesFocalNode(){
	return false;
	}
	/*.................................................................................................................*/
	 public String getName() {
		return "Gene Tree Mismatch by Taxon Pair Clade Sizes";
	 }

	public void initialize(Tree t1, Tree t2) {
	}


}


