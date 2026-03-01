/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.SharedPartitionsWithGeneTree;

import mesquite.categ.lib.MolecularData;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.GeneScoreOfTree;
import mesquite.treefarm.SharedPartitions2Trees.SharedPartitions2Trees;




/* ======================================================================== */
/**A wrapper class for SharedPartitions2Trees to serve as a number for a tree and a gene.*/
public class SharedPartitionsWithGeneTree extends SharedPartitions2Trees implements GeneScoreOfTree {
   	
	public int getObjectUsed(){
		return TREE;
	}

	/*NOTE: This requires the tree t1 to be of the same taxa block as the gene tree or matrix, i.e. be a concat tree, NOT a containing species tree
	*/
	//gene is either a tree or a matrix
	public void calculateNumberForGene(Tree t1, Object gene, int focalNodeInTargetTree, MesquiteNumber result, MesquiteString resultString){
		calculateNumber(t1, (Tree)gene, result, resultString);
	}
	
	public boolean largerIsBetter(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return true;
	}
	public boolean usesFocalNode(){
	return false;
	}
	/*.................................................................................................................*/
	 public String getName() {
	return "Shared Partitions with Gene Tree";
	 }


}


