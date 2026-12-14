/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.ClumpTreesYellowInSister;

import java.awt.*;

import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.ThicketRenderingPackage;
import mesquite.soga.lib.TreeClumper;
import mesquite.soga.lib.TreeClumps;


/* ======================================================================== */
/** This  class is for modules to find clumps of trees for Thicket */
public class ClumpTreesYellowInSister extends TreeClumper  {
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	
 	public String getName() {
 		return "Marked Yellow is In Sister To Blue versus Not";
   	 }
 	public String getExplanation() {
 		return "Divides trees into two clumps, "
 				+ "the first clump showing trees in which the yellow marked tip is in the "
 				+"sister clade to the blue-marked lineage, "
 				+"the second in which the yellow tip is not in the sister clade";
   	 }
 
 	public String getNameForMenuItem() {
 		return "Whether Marked Yellow is In Sister To Blue";
   	 }
	/*.................................................................................................................*/
	public boolean sensitiveToTreeSelection(){
		return false;
	}
	void resetNodeLocStorage(int numNodeSpacesG, ThicketRenderingPackage rp){
		rp.blueDistance = IntegerArray.resetArrayAtLeast(rp.blueDistance, numNodeSpacesG);
		rp.yellowLine = Bits.resetArrayAtLeast(rp.yellowLine, numNodeSpacesG);
	}
	
	public TreeClumps findClumps(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree originalSpeciesTree, MesquiteTree speciesTree){
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(), speciesTree.getTaxa().getNumTaxa());
		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree = ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ThicketRenderingPackage.blueAncestryNR);
		rpkg.speciesTree = speciesTree;
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, originalSpeciesTree);
		rpkg.drawnRoot = speciesTree.getRoot();
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
				resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
				rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
				ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), /*null,*/ rpkg, ThicketRenderingPackage.altSisterNR);
				if (ThicketRenderingPackage.isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg))
					clumps.assignments[ig] = 0;
				else 
					clumps.assignments[ig]= 1;
			}
			else clumps.assignments[ig] = -2; //too small
		}
		clumps.labels[0] = "Trees with yellow marked tip in sister clade of blue lineage";
		clumps.labels[1] = "Trees with yellow marked tip NOT in sister clade of blue lineage";
		clumps.colors[0] = Color.yellow;
		clumps.colors[1] = Color.lightGray;
		clumps.groupLabels[0] = "Yellow in sister to blue";
		clumps.groupLabels[1] = "Yellow not in sister to blue";
		clumps.explanation[0] = "" + clumps.numInClump((short)0) + " trees with yellow marked tip in sister to ancestral lineage of blue marked tips";
		clumps.explanation[1] = "" + clumps.numInClump((short)1) + " trees with yellow marked tip NOT in sister to ancestral lineage of blue marked tips";
		return clumps;
	}


  	
}


