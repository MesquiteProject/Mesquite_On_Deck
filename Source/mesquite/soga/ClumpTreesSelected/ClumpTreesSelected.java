/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.ClumpTreesSelected;

import java.awt.*;
import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ColorDistribution;
import mesquite.soga.lib.TreeClumper;
import mesquite.soga.lib.TreeClumps;


/* ======================================================================== */
/** This  class is for modules to find clumps of trees for Thicket */
public class ClumpTreesSelected extends TreeClumper  {
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	
 	public String getName() {
 		return "Trees Selected versus Not";
   	 }
 	public String getExplanation() {
 		return "Divides trees into two clumps, selected versus not selected";
   	 }
 
 	public String getNameForMenuItem() {
 		return "Trees Selected vs. Not";
   	 }
	
	/*.................................................................................................................*/
	public boolean sensitiveToTreeSelection(){
		return true;
	}
	public TreeClumps findClumps(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree originalSpeciesTree, MesquiteTree speciesTree){
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(),  speciesTree.getTaxa().getNumTaxa());
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
				if (originalTreeVector.isSelected(ig))
					clumps.assignments[ig] = 0;
				else 
					clumps.assignments[ig]= 1;
			}
			else
				clumps.assignments[ig] = -2; //too small
		}
		clumps.labels[0] = "Selected trees";
		clumps.labels[1] = "Unselected trees";
		clumps.colors[0] = ColorDistribution.lightBlue;
		clumps.colors[1] = Color.lightGray;
		clumps.explanation[0] = "" + clumps.numInClump((short)0) + " trees that are currently selected (see List of Trees window)";
		clumps.explanation[1] = "" + clumps.numInClump((short)1) + " trees that are NOT currently selected (see List of Trees window)";
		return clumps;
	}


  	
}


