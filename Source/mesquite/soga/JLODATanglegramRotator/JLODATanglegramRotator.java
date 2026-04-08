/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.JLODATanglegramRotator;
/*~~  */

import java.io.IOException;

import jloda.phylo.PhyloTree;
import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.soga.lib.RotateTreeToMatchTree;

/* ======================================================================== */
public class JLODATanglegramRotator extends RotateTreeToMatchTree {  
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}

public boolean loadModule(){return false;}
	/*.................................................................................................................*/
	public String getName() {
		return "SplitsTree (JLODA) Tanglegram Rotator";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Rotates tree to match taxon sequence of other tree using the JLODA library of SplitsTree";
	}

	public boolean adjustTreeToMatch(MesquiteTree toBeAdjusted, MesquiteTree baseTree, MesquiteNumber strain, MesquiteDouble offset, MesquiteString resultMessage) {
		String newickBase = baseTree.writeTreeByT0Names(false);
		String newickTBR = toBeAdjusted.writeTreeByT0Names(false);
		PhyloTree ptBase = new PhyloTree();
		PhyloTree ptTBR = new PhyloTree();
		try {
			ptBase.parseBracketNotation(newickBase, true);
			ptTBR.parseBracketNotation(newickTBR, true);
		}
		catch (Exception e){
			System.err.println(e);
		}
		System.err.println("@ ptBase " + ptBase.toBracketString());
		System.err.println("@ ptTBR " + ptTBR.toBracketString());
		return TreeUtil.rotateToMatch(toBeAdjusted, baseTree, false);
	}



}


