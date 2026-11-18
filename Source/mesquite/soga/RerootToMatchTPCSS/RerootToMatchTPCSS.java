/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/


package mesquite.soga.RerootToMatchTPCSS;

import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeUtil;
import mesquite.soga.lib.RerootTreeToMatchTree;
import mesquite.soga.lib.SogaUtil;

/* ======================================================================== */
public class RerootToMatchTPCSS extends RerootTreeToMatchTree {  
	SogaUtil sogaUtil;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		sogaUtil = new SogaUtil();
		return true;
	}

	
	/*.................................................................................................................*/
	public String getName() {
		return "Reroot to Match Pair Depths (Taxon Pair Clade Sizes)";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
 		return "Roots tree to match another tree by an ad-hoc method to maximize matches between proximity of relationship of pairs of taxa, as judged by the size of the clade of their MRCA." ;
	}

	public boolean adjustTreeToMatch(MesquiteTree toBeAdjusted, MesquiteTree baseTree, MesquiteNumber strain, MesquiteDouble offset, MesquiteString resultMessage) {
		String name = toBeAdjusted.getName();
		if (toBeAdjusted == null || baseTree == null)
		return false;
		sogaUtil.rerootToMatchByTPCSS(toBeAdjusted, baseTree, false, false);
		toBeAdjusted.setName(name + " [rerooted to match " + baseTree.getName() + "]");
		return true;
	}

}

