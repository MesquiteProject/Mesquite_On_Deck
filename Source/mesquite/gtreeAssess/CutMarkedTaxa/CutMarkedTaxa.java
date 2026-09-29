/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */

/* December 2003  D.R. Maddison */

package mesquite.gtreeAssess.CutMarkedTaxa;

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
public class CutMarkedTaxa extends TreeAltererMult {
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
	boolean[] tipsToCut;
	/*-----------------------------------------*/
	void findMarkedTipsInClade(MesquiteTree tree,  int node, boolean[] tipsToCut) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			findMarkedTipsInClade(tree, d, tipsToCut);
		}
		if (tree.nodeIsTerminal(node)){
			if (tree.getAssociatedBit(markedNR, node)){
				tipsToCut[node] = true;
			}

		}
	}

	/*.................................................................................................................*/
	public  boolean transformTree(AdjustableTree tree, MesquiteString resultString, boolean notify){
		if (tree==null)
			return false;
		Taxa taxa = tree.getTaxa();
		if (tipsToCut == null || tipsToCut.length < tree.getNumNodeSpaces())
			tipsToCut = new boolean[tree.getNumNodeSpaces()];
		for (int i = 0; i<tipsToCut.length; i++)
			tipsToCut[i] = false;
		findMarkedTipsInClade((MesquiteTree)tree, tree.getRoot(), tipsToCut);
		boolean someCut = false;
		for (int i = 0; i<tipsToCut.length; i++){
		if (tipsToCut[i]) {
			tree.deleteClade(i, false);
			someCut = true;
		}
		}
		if (notify && someCut && tree instanceof Listened) {
			((Listened)tree).notifyListeners(this, new Notification(MesquiteListener.PARTS_DELETED));
		}
		return true;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Cut Marked Tips from Tree";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Cuts the marked tips from the tree." ;
	}
}

