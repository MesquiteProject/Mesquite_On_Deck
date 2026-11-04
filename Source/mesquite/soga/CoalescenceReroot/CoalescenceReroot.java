/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/


package mesquite.soga.CoalescenceReroot;

import mesquite.assoc.lib.ReconstructAssociation;
import mesquite.assoc.lib.TaxaAssociation;
import mesquite.lib.CommandRecord;
import mesquite.lib.Listened;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.duties.OneTreeSource;
import mesquite.lib.duties.TreeAltererMult;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.AdjustableTree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.soga.lib.RerootTreeToMatchTree;

/* ======================================================================== */
public class CoalescenceReroot extends RerootTreeToMatchTree {  
	ReconstructAssociation reconstructTask;
	TaxaAssociation association = null;
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return true;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		CommandRecord cr = MesquiteThread.getCurrentCommandRecord();
		CommandRecord scrRec = new CommandRecord(true);
		MesquiteThread.setCurrentCommandRecord(scrRec);
		reconstructTask = (ReconstructAssociation)hireNamedEmployee(ReconstructAssociation.class, "#RecCoalescenceHistory");
		MesquiteThread.setCurrentCommandRecord(cr);
		if (reconstructTask == null)
			return sorry(getName() + " couldn't start because module to reconstruct association histories obtained.");
		reconstructTask.doCommandAsScripting("toggleUnrooted", "on");
		reconstructTask.doCommandAsScripting("keepBrLengthsRerooting", "on");
		reconstructTask.doCommandAsScripting("toggleResolve", "on");
		reconstructTask.doCommandAsScripting("toggleUseLengths", "off");
		reconstructTask.setUseMenubar(false);		
		return true;
	}

	
	/*.................................................................................................................*/
	public String getName() {
		return "Root to Minimize Deep Coalescences (Same Taxa)";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
 		return "Roots tree to minimize deep coalescences implied by containing tree of the same set of taxa (e.g., a concatenated matrix tree)." ;
	}

	public boolean adjustTreeToMatch(MesquiteTree toBeAdjusted, MesquiteTree baseTree, MesquiteNumber strain, MesquiteDouble offset, MesquiteString resultMessage) {
		association = TaxaAssociation.getAutoAssociation(baseTree.getTaxa(), association);
		String name = toBeAdjusted.getName();
		reconstructTask.reconstructHistory(baseTree, (MesquiteTree)toBeAdjusted, association, null, resultMessage);
		toBeAdjusted.setName(name + " [" + toBeAdjusted.getName() + "]");
		return true;
	}

}

