/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */


package mesquite.soga.RerootToMatchAlter;

import mesquite.lib.Listened;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteString;
import mesquite.lib.Notification;
import mesquite.lib.duties.OneTreeSource;
import mesquite.lib.duties.TreeAltererMult;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.AdjustableTree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.RerootTreeToMatchTree;

/* ======================================================================== */
public class RerootToMatchAlter extends TreeAltererMult {
	OneTreeSource oneTreeSourceTask;
	RerootTreeToMatchTree adjustorTask;
	static final boolean VARIOUS = true;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		oneTreeSourceTask = (OneTreeSource)hireEmployee(OneTreeSource.class, "Source of containing tree");
		if (oneTreeSourceTask == null)
			return sorry(getName() + " couldn't start because a current tree was not found.");

		if (VARIOUS){
			//Following is code for the point at which there are other options
			if (arguments == null)
				adjustorTask = (RerootTreeToMatchTree)hireEmployee(RerootTreeToMatchTree.class, "Criterion for rerooting to match other tree");
			else {
				adjustorTask = (RerootTreeToMatchTree)hireNamedEmployee(RerootTreeToMatchTree.class, arguments);
				if (adjustorTask == null)
					adjustorTask = (RerootTreeToMatchTree)hireEmployee(RerootTreeToMatchTree.class, "Rerooter");
			}

		}
		else {
			adjustorTask = (RerootTreeToMatchTree)hireNamedEmployee(RerootTreeToMatchTree.class, "#RerootToMatchTPCSS");
		}
		if (adjustorTask == null)
			return sorry(getName() + " couldn't start because an adjustor task was not found.");
		return true;
	}
	/*.................................................................................................................*/
	public  Class getHireSubchoice(){
		if (VARIOUS)
			return RerootTreeToMatchTree.class;
		else
		return null;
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
		if (tree==null || adjustorTask == null || oneTreeSourceTask == null)
			return false;
		Taxa taxa = tree.getTaxa();
		Tree speciesTree = oneTreeSourceTask.getTree(taxa);
		if (speciesTree == null)
			return false;
		adjustorTask.adjustTreeToMatch((MesquiteTree)tree, (MesquiteTree)speciesTree, null, null, resultString);
		if (tree instanceof Listened && notify) ((Listened)tree).notifyListeners(this, new Notification(MesquiteListener.BRANCHES_REARRANGED));
		return true;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true; //note in History
	}
	/*.................................................................................................................*/
	public String getName() {
		if (VARIOUS)
			return "Root to Match Other Tree";
		else
			return "Root to Match Other Tree (Pair Depth)";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
	if (VARIOUS)
		return "Roots tree to match other tree as well as possible." ;
	else
		return "Roots tree to match other tree as well as possible, usign a simple criterion of matching the clade sizes of pairs of taxa." ;

	}
	public String getKeywords(){
		return "reroots";
	}
}

