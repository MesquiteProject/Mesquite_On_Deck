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

import mesquite.lib.Bits;

import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.NameReference;
import mesquite.lib.ShortArray;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;

/* ======================================================================== */
/** A class for clumps of trees in Thicket **/
public class ThicketRenderingPackage {
	
	//for one thread
	public double[] gx, gy;
	public double[] sx, sy; //for flipped locations
	public int[] representingNodes;
	public MesquiteTree speciesTree;
	public int drawnRoot;
	public int[] blueAncestryTipsInSpeciesTree;
	public int[] blueDistance;
	public boolean[] yellowLine;
	public int left, top, right, bottom;
	public int[] originalFromLocalSpeciesNodes;
	//boolean hasYellowInSister;
	public static NameReference blueAncestryNR = NameReference.getNameReference("blueAncestryThicket");
	public static NameReference altSisterNR = NameReference.getNameReference("markedSisterThicket");

	public ThicketRenderingPackage cloneRP(){
		ThicketRenderingPackage rp = new ThicketRenderingPackage();
		rp.gx = DoubleArray.clone(gx);
		rp.gy = DoubleArray.clone(gy);
		rp.sx = DoubleArray.clone(sx);
		rp.sy = DoubleArray.clone(sy);
		rp.representingNodes = IntegerArray.clone(representingNodes);
		rp.blueAncestryTipsInSpeciesTree = IntegerArray.clone(blueAncestryTipsInSpeciesTree);
		rp.blueDistance = IntegerArray.clone(blueDistance);
		rp.originalFromLocalSpeciesNodes = IntegerArray.clone(originalFromLocalSpeciesNodes);
		rp.drawnRoot = drawnRoot;
		rp.speciesTree = SogaUtil.cloneCompact(speciesTree);
		rp.yellowLine = Bits.clone(yellowLine);
		rp.left = left;
		rp.top = top;
		rp.right = right;
		rp.bottom = bottom;
		//	rp.hasYellowInSister = hasYellowInSister;
		return rp;
	}

	/*.................................................................................................................*/
	public static boolean blueAncestralLineage(Tree geneTree, int node, Tree speciesTree, ThicketRenderingPackage rpkg){
		if (rpkg.blueAncestryTipsInSpeciesTree == null)
			return false;
		for (int i= 0; i<rpkg.blueAncestryTipsInSpeciesTree.length; i++){
			int taxon = speciesTree.taxonNumberOfNode(rpkg.blueAncestryTipsInSpeciesTree[i]);
			int nodeOfTaxonInGeneTree = geneTree.nodeOfTaxonNumber(taxon);
			if (node == nodeOfTaxonInGeneTree || geneTree.isAncestor(node, nodeOfTaxonInGeneTree))
				return true;
		}
		return false;
	}
	public static int inSister(MesquiteTree geneTree, int node, ThicketRenderingPackage rpkg, int mode){
		boolean inSister = false;
		boolean isYellow = false;
		if (mode == -1 || mode == 1 || mode == 3){ //don't bother to look if green mode or blue mode
			if (rpkg.yellowLine[node])
				isYellow = true;
			int mother = geneTree.motherOfNode(node);
			while (mother != geneTree.getRoot()){
				if (rpkg.blueDistance[mother] >=0){ //the mother has blue there or above
					if (rpkg.blueDistance[mother] == 1)
						inSister = true;
					break;
				}
				if (rpkg.yellowLine[mother])
					isYellow = true;
				mother = geneTree.motherOfNode(mother);
			}
		}
		if (inSister){
			if (isYellow)
				return 2;
			return 1;
		}
		return 0;
	}
	//Does the tree have the yellow spot in the sister?
	public static boolean isYellowInSister(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  ThicketRenderingPackage rpkg) {
		if (geneTree.nodeIsInternal(node)){
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				boolean yes = isYellowInSister(geneTree,d, speciesTree, rpkg);
				if (yes)
					return true;
				if (rpkg.representingNodes[node] == node && rpkg.representingNodes[d]>0) {
					int rD = rpkg.representingNodes[d];
					if (rpkg.blueAncestryTipsInSpeciesTree !=null){
						if (!ThicketRenderingPackage.blueAncestralLineage(geneTree, rD, speciesTree, rpkg)){
							int sh = ThicketRenderingPackage.inSister(geneTree, d, rpkg, -1);
							if (sh >1)// In yellow sister to blue
								return true;
						}
					}
				}
			}
		}
		return false;
	}
	public static void findRepresentingNodeAndMarkBlueYellow(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  int drawnSpeciesRoot, /*int[] numTreesWithTip, */ThicketRenderingPackage rpkg, NameReference yellowNR) {
		if (geneTree.nodeIsTerminal(node)){
			int taxon = geneTree.taxonNumberOfNode(node);
			if (speciesTree.taxonInClade(drawnSpeciesRoot, taxon))
				rpkg.representingNodes[node] = node;
			else 
				rpkg.representingNodes[node] = 0;
			if (ThicketRenderingPackage.blueAncestralLineage(geneTree, node, speciesTree, rpkg))  //a blue tip!
				rpkg.blueDistance[node] = 0;
			else
				rpkg.blueDistance[node] = -1;
			if (ArcUtils.isDesignatedNode(speciesTree, speciesTree.nodeOfTaxonNumber(taxon), yellowNR))
				rpkg.yellowLine[node]= true;
		//	if (numTreesWithTip != null && taxon < numTreesWithTip.length)
		//		numTreesWithTip[taxon]++;
		}
		else {

			int numFound = 0;
			int lastFound = 0;
			int toBlue = -1;
			boolean allDaughtersBlue = true;
			boolean anyBlue = false;
			boolean anyYellow = false;
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				findRepresentingNodeAndMarkBlueYellow(geneTree,d, speciesTree, drawnSpeciesRoot, /*numTreesWithTip,*/ rpkg, yellowNR);
				if (rpkg.blueDistance[d] != 0){ //the daughter isn't blue
					allDaughtersBlue = false;
				}
				if (rpkg.blueDistance[d] != -1)
					anyBlue = true;
				if (rpkg.yellowLine[d])
					anyYellow = true;

				if (rpkg.blueDistance[d]>-1){ //there is a daughter that has a blue descendant!
					int upD = rpkg.blueDistance[d] +1;
					if (toBlue == -1) //this is the first daughter found with blue, so use its
						toBlue = upD;
					else toBlue = MesquiteInteger.minimum(upD, toBlue); //or see if this has a closer blue
				}
				if (rpkg.representingNodes[d]>0){
					numFound++;
					lastFound= rpkg.representingNodes[d];
				}
			}
			if (allDaughtersBlue)
				rpkg.blueDistance[node] = 0;
			else
				rpkg.blueDistance[node] = toBlue;
			if (anyYellow && !anyBlue){
				rpkg.yellowLine[node] = true;
			}
			if (numFound == 0)
				rpkg.representingNodes[node] = 0;
			else if (numFound == 1)
				rpkg.representingNodes[node] = lastFound;
			else
				rpkg.representingNodes[node] = node;

		}
	}
}


