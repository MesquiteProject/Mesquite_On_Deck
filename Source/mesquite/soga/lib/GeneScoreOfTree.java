/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.lib;

import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.tree.Tree;




/* ======================================================================== */
/**Supplies a number of a score for a tree according to a gene, i.e. the number of SNPs that support the tree, or the number of shared partitions with the gene tree.*/

public interface GeneScoreOfTree   {

 	public static final int TREE = 0;
 	public static final int ALIGNMENT = 1;
 	public static final int SITEPARTITION = 2;
	public int getObjectUsed();

 	//gene is either a tree or a matrix
	public void calculateNumberForGene(Tree t1, Object gene, int focalNodeInTargetTree, MesquiteNumber result, MesquiteString resultString);
	
	public boolean usesFocalNode();
	public boolean largerIsBetter();
	public String getName();
}


