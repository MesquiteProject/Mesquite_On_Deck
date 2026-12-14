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
 		return "Most Popular Sisterhoods";
   	 }
 	public String getExplanation() {
 		return "Divides trees sequentially into clumps by popularity of various other taxa to be in the sister clade to the blue lineages.";
   	 }
 
 	public String getNameForMenuItem() {
 		return "Most Popular Sisterhoods";
   	 }
	
	/*.................................................................................................................*/
	public boolean sensitiveToTreeSelection(){
		return false;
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
		if (clumps == null)
			clumps = new TreeClumps();
		Taxa taxa = speciesTree.getTaxa();
		clumps.reset(geneTrees.size(),taxa.getNumTaxa());
		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree = ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ThicketRenderingPackage.blueAncestryNR);
		Debugg.errln("rpkg.blueAncestryTipsInSpeciesTree " + IntegerArray.toString(rpkg.blueAncestryTipsInSpeciesTree));
		rpkg.speciesTree = speciesTree;
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, originalSpeciesTree);
		rpkg.drawnRoot = speciesTree.getRoot();
		int[] sisterPopularity = new int[taxa.getNumTaxa()];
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
		int highestClumpAssigned = -1;
		boolean done = false;
		while (!done && (iClump == 0 || (clumps.numInAnyClump() > oldNumInAnyClump))){
			oldNumInAnyClump = clumps.numInAnyClump();
			IntegerArray.zeroArray(sisterPopularity);
			boolean clumpMemberFound = false;

			
			//first, count sisterhood in all tips in all gene trees
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3 && clumps.assignments[ig]<0){
					resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
					rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
					ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), /*null,*/ rpkg, ThicketRenderingPackage.altSisterNR);
					//Debugg.errln("representingNodes " + IntegerArray.toString(rpkg.representingNodes));
					countMoons(geneTree, geneTree.getRoot(), speciesTree, rpkg, sisterPopularity);
				}
			}
			int bestSister = IntegerArray.indexOfMaximum(sisterPopularity);
			clumps.notableSisterTaxon[iClump] = bestSister;
			speciesTree.setAssociatedBit(popularSisterNR, speciesTree.nodeOfTaxonNumber(bestSister), true);
			//second, find tip with greatest sisterhood, designate as marked yellow, then find clump of trees
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3 && clumps.assignments[ig]<0){
					resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
					rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());  ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), /*null,*/ rpkg, popularSisterNR);
					if (ThicketRenderingPackage.isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg)){
						clumps.assignments[ig] = iClump;
						if (iClump>highestClumpAssigned) {
							highestClumpAssigned = iClump;
						}
						clumpMemberFound = true;
					}
				}
			//	else clumps.assignments[ig] = -2; //too small
			}
			speciesTree.setAssociatedBit(popularSisterNR, bestSister, false);
			if (iClump == 0){
				clumps.groupLabels[iClump] = "With most popular sister";
				clumps.labels[0] = "Trees with MOST popular taxon placed in sister to blue ancestral lineage";
				clumps.explanation[0] = "" + clumps.numInClump((short)0) + " trees including the taxon (" +taxa.getTaxonName(bestSister) +") most commonly seen (in " + sisterPopularity[bestSister] + " trees) in the sister to the ancestral lineage of blue marked tips";
			}
			else {
				clumps.groupLabels[iClump] = "With " + MesquiteInteger.toStringOrdinal(iClump+1, false) + " most popular sister";
				clumps.labels[iClump] = "Trees with " + MesquiteInteger.toStringOrdinal(iClump+1, false) + " most popular taxon placed in sister to blue ancestral lineage";
				clumps.explanation[iClump] = "" + clumps.numInClump((short)iClump) + " trees including the taxon (" +taxa.getTaxonName(bestSister) +") " + MesquiteInteger.toStringOrdinal(iClump+1, false) + "° commonly seen (in " + sisterPopularity[bestSister] + " trees) in the sister to the ancestral lineage of blue marked tips";
			}
			clumps.colors[iClump] = new Color(255,255-255/(iClump+1), 255) ;
			if (clumpMemberFound)
				iClump++;
			else done = true;
		}
		//second, find tip with greatest sisterhood, designate as marked yellow, then find clump of trees
		for (int ig = 0; ig< geneTrees.size(); ig++){
			
			if (clumps.assignments[ig]==-1){
					clumps.groupLabels[iClump] = "Unplaced";
					clumps.colors[iClump] = Color.lightGray;
					clumps.assignments[ig] = iClump;
					clumps.labels[iClump] = "Unplaced trees";
					clumps.explanation[iClump] = "" + clumps.numInClump((short)iClump) + " trees not placed in any clump";
			}
		//	else clumps.assignments[ig] = -2; //too small
		}
		return clumps;
	}
  	
}


