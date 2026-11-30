/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.ClumpTreesBySisterPopularity;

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
public class ClumpTreesBySisterPopularity extends TreeClumper  {
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	
 	public String getName() {
 		return "Clump Trees by Sisterhood Populairty";
   	 }
 	public String getExplanation() {
 		return "Divides trees sequentially into clumps by popularity of various other taxa to be in the blue lineages sisterhood";
   	 }
 
 	public String getNameForMenuItem() {
 		return "Most Popular Sisterhoods";
   	 }
	

	void countMoons(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  ThicketRenderingPackage rpkg, int[] sisterPopularity) {
		if (rpkg.blueAncestryTipsInSpeciesTree==null)
			return;
		if (geneTree.nodeIsInternal(node)){			
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				countMoons(geneTree,d, speciesTree, rpkg, sisterPopularity);
			}
		}
		else if (rpkg.blueAncestryTipsInSpeciesTree != null){  //terminal node; just count for sisterhoods
			int rNode = rpkg.representingNodes[node];
			if (!ThicketRenderingPackage.blueAncestralLineage(geneTree, rNode, speciesTree, rpkg)){
				int sh = ThicketRenderingPackage.inSister(geneTree, node, rpkg, -1);
				if (sh >0)
					sisterPopularity[geneTree.taxonNumberOfNode(node)]++;
			}

		}
	}
	void resetNodeLocStorage(int numNodeSpacesG, ThicketRenderingPackage rp){
		rp.blueDistance = IntegerArray.resetArrayAtLeast(rp.blueDistance, numNodeSpacesG);
		rp.yellowLine = Bits.resetArrayAtLeast(rp.yellowLine, numNodeSpacesG);
	}

	NameReference popularSisterNR = NameReference.getNameReference("popularSisterThicket");
	
	public TreeClumps findClumps(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree originalSpeciesTree, MesquiteTree speciesTree){
		Debugg.errln("findClumpsMostPopularSisters ============");
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(),speciesTree.getTaxa().getNumTaxa());
		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree = ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ArcUtils.highlightTipsNR);
		rpkg.speciesTree = speciesTree;
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, originalSpeciesTree);
		rpkg.drawnRoot = speciesTree.getRoot();
		int[] sisterPopularity = new int[speciesTree.getTaxa().getNumTaxa()];
		int atLeast3 = 0;
		//first, get count of number of trees with at least 3
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3)
				atLeast3++;
			else
				clumps.assignments[ig] = -2;

		}
		//loop for popularity
		short iClump = 0;
		int oldNumInAnyClump = 0;
		while (iClump == 0 || (clumps.numInAnyClump() > oldNumInAnyClump)){
			oldNumInAnyClump = clumps.numInAnyClump();
			Debugg.errln("iClump " + iClump + " in any " + clumps.numInAnyClump() + " " + atLeast3);
			IntegerArray.zeroArray(sisterPopularity);

			//first, count sisterhood in all tips in all gene trees
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3 && clumps.assignments[ig]<0){
					resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
					rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
					ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), null, rpkg, ThicketRenderingPackage.altSisterNR);
					countMoons(geneTree, geneTree.getRoot(), speciesTree, rpkg, sisterPopularity);
				}
			}
			int bestSister = IntegerArray.indexOfMaximum(sisterPopularity);
			clumps.notableSisterTaxon[iClump] = bestSister;
			Debugg.errln("bestsister taxn" + bestSister + " node " + speciesTree.nodeOfTaxonNumber(bestSister));
			speciesTree.setAssociatedBit(popularSisterNR, speciesTree.nodeOfTaxonNumber(bestSister), true);

			//second, find tip with greatest sisterhood, designate as marked yellow, then find clump of trees
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3 && clumps.assignments[ig]<0){
					resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
					rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
					ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), null, rpkg, popularSisterNR);
					if (ThicketRenderingPackage.isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg))
						clumps.assignments[ig] = iClump;
				}
			//	else clumps.assignments[ig] = -2; //too small
			}
			speciesTree.setAssociatedBit(popularSisterNR, bestSister, false);
			Debugg.errln("inAny " + clumps.numInAnyClump() + " >=3 " + clumps.numWithAtLeast3() + " atLeast3 " +  atLeast3 +"  vclump0  " + clumps.numInClump((short)0) + " clump1 " + clumps.numInClump((short)1) );
			iClump++;
		}
		//	}
		return clumps;
	}
  	
}


