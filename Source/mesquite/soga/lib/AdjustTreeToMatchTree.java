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

import mesquite.lib.*;
import mesquite.lib.duties.ParallelizableModule;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;


/* ======================================================================== */
/** This abstract class is for modules to rotate one tree to best match another, e.g. for TangleGrams */
public abstract class AdjustTreeToMatchTree extends MesquiteModule implements ParallelizableModule  {
	
   	 public Class getDutyClass() {
   	 	return AdjustTreeToMatchTree.class;
   	 }
 	public String getDutyName() {
 		return "Adjust tree to match other tree";
   	 }
   	 public String[] getDefaultModule() {
   	 	return new String[] {"#SimpleTreeRotateToMatch", "#JLODATanglegramRotator", "#CoalescenceReroot"};
   	 }

   	 //returns true if adjusted; caller must handle notifications
   	 public abstract boolean adjustTreeToMatch( MesquiteTree toBeAdjusted, MesquiteTree baseTree, MesquiteNumber strain, MesquiteDouble offset, MesquiteString resultMessage);
  	
}


