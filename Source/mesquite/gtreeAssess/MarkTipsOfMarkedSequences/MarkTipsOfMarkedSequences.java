/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */


package mesquite.gtreeAssess.MarkTipsOfMarkedSequences;

import mesquite.lib.Associable;
import mesquite.lib.Bits;
import mesquite.lib.Listened;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteString;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.duties.TreeAltererMult;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.AdjustableTree;
import mesquite.lib.tree.MesquiteTree;

/* ======================================================================== */
public class MarkTipsOfMarkedSequences extends TreeAltererMult {
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	/*.................................................................................................................*/
	public void endJob() {
		super.endJob();
	}

	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}

	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	NameReference markedNR = NameReference.getNameReference("marked");
	/*-----------------------------------------*/
	boolean markTips(MesquiteTree tree,  int node, Bits bits) {
		if (tree.nodeIsTerminal(node)){
			if (bits.isBitOn(tree.taxonNumberOfNode(node)))
					tree.setAssociatedBit(markedNR, node, true);
		}
		boolean found = false;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			boolean dFound = markTips(tree, d, bits);
			found = found || dFound;
		}
		return found;
	}

	/*.................................................................................................................*/
	public  boolean transformTree(AdjustableTree tree, MesquiteString resultString, boolean notify){
		if (tree==null)
			return false;
		Taxa taxa = tree.getTaxa();
		MesquiteTree mTree = (MesquiteTree)tree;
		mesquite.lib.characters.CharacterData data = mTree.findLinkedMatrix(getProject());
		if (data == null)
			return false;
		Associable tInfo = data.getTaxaInfo(false);
		if (tInfo == null)
			return false;
		Bits bits = tInfo.getAssociatedBits(markedNR);
		if (bits == null)
			return false;
		
		boolean someMarked = markTips((MesquiteTree)tree, tree.getRoot(), bits);
		if (notify && someMarked && mTree instanceof Listened) {
			mTree.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		}
		return someMarked;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Mark Tips of Marked Sequences";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Marks tips of the tree if their linked sequences are marked." ;
	}
}

