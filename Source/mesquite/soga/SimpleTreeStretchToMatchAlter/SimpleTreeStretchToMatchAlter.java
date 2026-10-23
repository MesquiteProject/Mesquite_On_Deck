/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/


package mesquite.soga.SimpleTreeStretchToMatchAlter;

import mesquite.assoc.lib.ReconstructAssociation;
import mesquite.assoc.lib.TaxaAssociation;
import mesquite.lib.CommandRecord;
import mesquite.lib.Listened;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.duties.BranchLengthsAltererMult;
import mesquite.lib.duties.OneTreeSource;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.AdjustableTree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.soga.lib.AdjustTreeToMatchTree;
import mesquite.soga.lib.StretchTreeToMatchTree;

/* ======================================================================== */
public class SimpleTreeStretchToMatchAlter extends BranchLengthsAltererMult {
	OneTreeSource oneTreeSourceTask;
	AdjustTreeToMatchTree adjustorTask;
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		oneTreeSourceTask = (OneTreeSource)hireEmployee(OneTreeSource.class, "Source of containing tree");
		if (oneTreeSourceTask == null)
			return sorry(getName() + " couldn't start because a current tree was not found.");
		adjustorTask = (AdjustTreeToMatchTree)hireNamedEmployee(StretchTreeToMatchTree.class, "#SimpleTreeStretchToMatch");
		return true;
  	 }
	/*.................................................................................................................*/
 	public void endJob() {
 		super.endJob();
   	 }

	/*.................................................................................................................*/
   	 public boolean isSubstantive(){
   	 	return true;
   	 }
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
   	public boolean requestPrimaryChoice(){
   		return true;  
   	}
	/*.................................................................................................................*/
	public  boolean transformTree(AdjustableTree tree, MesquiteString resultString, boolean notify){
		if (tree==null)
			return false;
		Taxa taxa = tree.getTaxa();
		Tree speciesTree = oneTreeSourceTask.getTree(taxa);
		adjustorTask.adjustTreeToMatch((MesquiteTree)tree, (MesquiteTree)speciesTree, null, null, resultString);
		if (tree instanceof Listened && notify) ((Listened)tree).notifyListeners(this, new Notification(MesquiteListener.BRANCHLENGTHS_CHANGED));
		return true;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true; //note in History
	}
	/*.................................................................................................................*/
    	 public String getName() {
		return "Simple Tree Stretcher to Match Current Tree";
   	 }
	/*.................................................................................................................*/
 	/** returns an explanation of what the module does.*/
 	public String getExplanation() {
 		return "Stretches a tree to match a current try by a simplistic criterion of minimizing depths of approximately equivalent nodes." ;
   	 }
 	
}

