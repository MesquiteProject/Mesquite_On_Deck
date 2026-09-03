/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.treeflagging.lib;

import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.Double2DArray;
import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.StatsUtil;
import mesquite.lib.StringUtil;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;

/*====================================*/
public class TreeShrinker {
	TreeVector trees;
	public TreeShrinker(TreeVector trees){
		this.trees = trees;
	}
	boolean verbose = false;

	double[] diameters; //[iRemoved=numTaxa+1
	boolean[][] diameterTips; //[iRemoved=numTaxa+1][numTaxa]
	double[] vi; //records diam ratio for each removal amount, from i = 1 to i = n-2
	double[] deltaVi; //records min diam for each removal amount, from i = 1 to i = n-2
	double[][] maxDeltaVi; //for each of the taxa, their maximum deltaVi, for each of the trees
	int[] iGuiltyEachTaxon; //for each of the taxa, the removal set size that accounts for their highest vi
	boolean[][] outliers; //for each of the taxa, in each of the trees, whether they are outliers
	int numTaxa = 0;
	int previousNumTaxa = -1;
	/*.................................................................................................................*/
	void resetMemory(int numTaxa, int numNodeSpaces, int numTrees){
		if (previousNumTaxa < numTaxa){
			diameters = new double[numTaxa+1]; //records diameter for each removal amount, from i = 1 to i = n-2
			vi = new double[numTaxa+1]; //records diam ratio for each removal amount, from i = 1 to i = n-2
			deltaVi = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			diameterTips = new boolean[numTaxa+1][numTaxa];
			iGuiltyEachTaxon = new int[numTaxa+1];
			nodeStats = new NodeStats[numNodeSpaces];
			for (int iNS =0; iNS<numNodeSpaces; iNS++)
				nodeStats[iNS] = new NodeStats(numTaxa);
			maxDeltaVi = new double[numTaxa+1][numTrees];
			outliers = new boolean[numTaxa][numTrees];

		}
		if (outliers[0].length < numTrees){
			maxDeltaVi = new double[numTaxa+1][numTrees];
			outliers = new boolean[numTaxa][numTrees];
		}
		if (nodeStats.length< numNodeSpaces){
			nodeStats = new NodeStats[numNodeSpaces];
			for (int iNS =0; iNS<numNodeSpaces; iNS++)
				nodeStats[iNS] = new NodeStats(numTaxa);
		}
		for (int iNS =0; iNS<numNodeSpaces; iNS++)
			nodeStats[iNS].resetNSMemory(numTaxa);

		Bits.allFalse(outliers);
		DoubleArray.zeroArray(vi);
		DoubleArray.deassignArray(diameters);
		Bits.allFalse(diameterTips);
		DoubleArray.zeroArray(deltaVi);
		DoubleArray.zeroArray(maxDeltaVi);
		IntegerArray.zeroArray(iGuiltyEachTaxon);
		previousNumTaxa = numTaxa;
		this.numTaxa = numTaxa;
	}

	double add(double d1, double d2){
		if (!MesquiteDouble.isCombinable(d1) || !MesquiteDouble.isCombinable(d2))
			return MesquiteDouble.unassigned;
		return d1+d2;
	}

	boolean isGreaterThanOrEqualTo(double d, double oldMin){
		if (!MesquiteDouble.isCombinable(d))
			return false;
		return !MesquiteDouble.isCombinable(oldMin) || d>=oldMin;
	}
	boolean isGreaterThan(double d, double oldMin){
		if (!MesquiteDouble.isCombinable(d))
			return false;
		return !MesquiteDouble.isCombinable(oldMin) || d>oldMin;
	}
	boolean isLessThanOrEqualTo(double d, double oldMin){
		if (!MesquiteDouble.isCombinable(d))
			return false;
		return !MesquiteDouble.isCombinable(oldMin) || d<=oldMin;
	}
	boolean isLessThan(double d, double oldMin){
		if (!MesquiteDouble.isCombinable(d))
			return false;
		return !MesquiteDouble.isCombinable(oldMin) || d<oldMin;
	}
	boolean isSameAs(double d, double oldMin){
		if (!MesquiteDouble.isCombinable(d))
			return false;
		return !MesquiteDouble.isCombinable(oldMin) && d==oldMin;
	}
	/*.................................................................................................................*/


	/*#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=#=*/
	int findLastMovable(int[] available, int[] fill, int length){
		for (int s= length-2; s>=0; s--){ 
			if (fill[s]>0){
				int nextAvail = findNextAvailable(available, fill, s+1, length);
				if (nextAvail>=0 && fill[nextAvail]<available[nextAvail])
					return s;
			}
		}
		return -1;
	}
	int findNextAvailable(int[] available, int[] fill, int start, int length){
		for (int s= start; s<length; s++){  
			if (available[s]>0 && fill[s]<available[s])
				return s;
		}
		return -1;
	}
	int totalFilledAndClean(int[] fill, int start, int length){
		int count = 0;
		for (int s= start; s<length; s++){  
			count += fill[s];
			fill[s] = 0;
		}
		return count;
	}
	/*.................................................................................................................*/
	boolean nextDistribution(int[] available, int[] fill, int total, int length){
		//looking for last one. If not at end, move it. 
		int lastMovable = findLastMovable(available, fill, length);
		if (lastMovable<0)
			return false;
		int nextAvail = findNextAvailable(available, fill, lastMovable+1, length);
		if (nextAvail<0)
			return false;

		fill[lastMovable]--;
		int remaining = 1+totalFilledAndClean(fill, lastMovable+1, length);
		for (int slot= lastMovable+1; slot<length && remaining>0; slot++){  //let's divide the toBeAllocated in different amounts
			if (remaining ==0)
				return true;
			if (remaining<= available[slot]){
				fill[slot] = remaining;
				return true;
			}
			fill[slot] = available[slot];
			remaining -= available[slot];
		}
		return remaining == 0;
	}

	/*.................................................................................................................*/
	boolean firstDistribution(int[] available, int[] fill, int total, int length){
		int remaining = total;
		IntegerArray.zeroArray(fill);
		for (int slot= 0; slot<length && remaining>0; slot++){  //let's divide the toBeAllocated in different amounts
			if (remaining ==0)
				return true;
			if (remaining<= available[slot]){
				fill[slot] = remaining;
				return true;
			}
			fill[slot] = available[slot];
			remaining -= available[slot];
		}
		return remaining ==0;
	}

	/*.................................................................................................................*/
	void replaceBooleans(boolean[] receiver, boolean[] source){
		for (int jj = 0; jj<receiver.length && jj<source.length; jj++)
			receiver[jj] = source[jj];
	}
	/*.................................................................................................................*/
	void orBooleans(boolean[] receiver, boolean[] source){
		for (int jj = 0; jj<receiver.length && jj<source.length; jj++)
			receiver[jj] = receiver[jj] || source[jj];
	}
	/*.................................................................................................................*/
	void subtractBooleans(boolean[] receiver, boolean[] source){
		for (int jj = 0; jj<receiver.length && jj<source.length; jj++)
			receiver[jj] = receiver[jj] && !source[jj];
	}
	/*.................................................................................................................*/



	void errln(boolean write, String s){
		if (write)
			Debugg.errln(s);
	}

	/*.................................................................................................................*/
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//Shared by all nodes in tree
	int numTipsInTree;
	boolean[] allTipsInTree; //[tips=numTaxa]

	NodeStats[] nodeStats;

	class NodeStats {
		//This could be done more compactly, e.g. have an int[] relatives that is reused for different contexts, and also short circuiting calculations already done.
		//But it's done labouriously, for cognitive simplicity

		//Basic tree topology information
		int node = -1;
		boolean isTerminal = false;
		int[] daughters; //[nodes=numTaxa]
		int[] sisters; //[nodes=numTaxa]
		int[] daughtersAndMe; //[nodes=numTaxa]
		int mother = -1;
		int numDaughters;
		int numSisters;
		int numMes;
		int[] numTipsInEachDaughter ; //[nodes=numTaxa]
		int[] numTipsInEachSisterAndMother ; //[nodes=numTaxa]
		int[] numTipsInEachDaughterAndMe ; //[nodes=numTaxa]
		int numTipsInClade;
		int numTipsInUnclade;
		boolean[] allTipsAbove; //[tips = numTaxa]
		boolean[] allTipsBelow; //[tips = numTaxa]


		//Results of longest path calculations
		double[] furthestDistancesAbove; //[iRemoved=numTaxa+1]//max distance of path from node to tip above
		double[] furthestDistancesBelow; //[iRemoved=numTaxa+1]//max distance of path from node to tip below
		double[] diameterAtNode; //[iRemoved=numTaxa+1
		boolean[][] furthestTipsAbove;//[iRemoved=numTaxa+1][taxon=numTaxa]
		boolean[][] furthestTipsBelow;//[iRemoved=numTaxa+1][taxon=numTaxa]
		boolean[][] furthestTipsAround;//[iRemoved=numTaxa+1][taxon=numTaxa]
		boolean[][] diameterTipsAtNode;//[iRemoved=numTaxa+1][taxon=numTaxa]
		boolean[] calculatedDown;//[iRemoved=numTaxa+1]
		boolean[] calculatedUp;//[iRemoved=numTaxa+1]


		//Temp for calculations
		int[] numRemovedInDaughters;
		int[] numRemovedInSistersAndMother;
		int[] numRemovedInDaughtersAndMe;
		boolean[] furthestTipsAboveInDistrn;//[tips = numTaxa]
		boolean[] furthestTipsBelowInDistrn;//[tips = numTaxa]
		boolean[] furthestTipsAroundInDistrn;//[tips = numTaxa]
		boolean[] secondFurthestTipsAroundInDistrn;//[tips = numTaxa]

		public NodeStats(int numTaxa){
			resetNSMemory(numTaxa);
		}

		public String toString(){
			return toString("");
		}

		String toString(String spacer){
			String s = spacer + "N=" + node;
			s += " calc-v" + Bits.toString(calculatedDown);
			s += " calc-^ " + Bits.toString(calculatedUp);
			s += " daughers " + IntegerArray.toString(daughters, numDaughters);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.toString(spacer+ "   ");
			}
			return s;
		}
		String furthestTipsAbove(String spacer, int numRemoved){
			String s = spacer + "N=" + node;
			s += " furthestAbove " + Bits.toStringAsList(furthestTipsAbove[numRemoved]);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.furthestTipsAbove(spacer+ "   ", numRemoved);
			}
			return s;
		}
		String furthestTipsBelow(String spacer, int numRemoved){
			String s = spacer + "N=" + node;
			s += " furthestBelow " + Bits.toStringAsList(furthestTipsBelow[numRemoved]);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.furthestTipsBelow(spacer+ "   ", numRemoved);
			}
			return s;
		}
		String diameters(String spacer){
			String s = spacer + "N=" + node;
			s += " diam " + DoubleArray.toString(diameterAtNode);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				if (!daughterStats.isTerminal)
					s += spacer + daughterStats.diameters(spacer+ "   ");
			}
			return s;
		}
		String diameterTips(String spacer, int numRemoved){
			String s = spacer + "N=" + node;
			s += " diam tips " + Bits.toStringAsList(diameterTipsAtNode[numRemoved]);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				if (!daughterStats.isTerminal)
					s += spacer + daughterStats.diameterTips(spacer+ "   ", numRemoved);
			}
			return s;
		}
		String heights(String spacer){
			String s = spacer + "N=" + node;
			s += " heights " + DoubleArray.toString(furthestDistancesAbove);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.heights(spacer+ "   ");
			}
			return s;
		}
		String unheights(String spacer){
			String s = spacer + "N=" + node;
			s += " unheights " + DoubleArray.toString(furthestDistancesBelow);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.unheights(spacer+ "   ");
			}
			return s;
		}
		String availNumSistersAndMotherTips(String spacer){
			String s = spacer + "N=" + node;
			s += " availTipsSistersAndMother " + IntegerArray.toString(numTipsInEachSisterAndMother, numSisters+1);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.availNumSistersAndMotherTips(spacer+ "   ");
			}
			return s;
		}
		String availNumDaughterTips(String spacer){
			String s = spacer + "N=" + node;
			s += " availTipsDaughters " + IntegerArray.toString(numTipsInEachDaughter, numDaughters);
			s += "\n";

			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.availNumDaughterTips(spacer+ "   ");
			}
			return s;
		}
		String tips(String spacer){
			String s = spacer + "N=" + node;
			s += " tips " + Bits.toString(allTipsAbove);
			s += "\n";
			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				s += spacer + daughterStats.tips(spacer+ "   ");
			}
			return s;
		}
		boolean entireConcladeRemoved(int iRemoved){
			return iRemoved == numTipsInClade;
		}
		/*.................................................................................................................*/
		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
		//#################################################################
		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
		void calculateDownStats(Tree tree, int node, int iRemovalsInClade, int totalTipsInTree, int totalRemovalsInTree, String spacer){

			if (!calculatedDown[iRemovalsInClade]){
				//calculate!
				Bits.allFalse(furthestTipsAbove[iRemovalsInClade]);

				if (tree.nodeIsTerminal(node)){ //at terminal nodes, we just allow a single contributor
					furthestTipsAbove[0][tree.taxonNumberOfNode(node)] = true;
					furthestDistancesAbove[iRemovalsInClade] = 0; 
					calculatedDown[iRemovalsInClade] = true;
					return;
				}

				if (entireConcladeRemoved(iRemovalsInClade)){
					orBooleans(furthestTipsAbove[iRemovalsInClade], allTipsAbove);
					calculatedDown[iRemovalsInClade] = true;
					for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which daughter is being looked at
						NodeStats daughterStats = nodeStats[daughters[iDaughter]];
						daughterStats.calculateDownStats(tree, daughters[iDaughter], daughterStats.numTipsInClade, totalTipsInTree, totalRemovalsInTree, spacer + "  ");
					}
					return;
				}

				double minimumDistanceForI =MesquiteDouble.unassigned;

				IntegerArray.zeroArray(numRemovedInDaughters);

				//###################### Cycling through DISTRIBUTIONS ###########################################
				boolean distributionFound  = firstDistribution(numTipsInEachDaughter, numRemovedInDaughters, iRemovalsInClade, numDaughters);
				while (distributionFound){ 	
					Bits.allFalse(furthestTipsAboveInDistrn);
					double furthestDistanceForDistrn = 0;

					//#################### Cycling through DAUGHTERS ###########################

					for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { //visit daughters, and add their contributions to longest paths for this distribution of removals

						int daughterNode = daughters[iDaughter];
						int numRemovedFromDaughter = numRemovedInDaughters[iDaughter];

						NodeStats daughterStats = nodeStats[daughterNode];
						daughterStats.calculateDownStats(tree, daughterNode, numRemovedFromDaughter, totalTipsInTree, totalRemovalsInTree, spacer + "  ");

						if (numRemovedFromDaughter < numTipsInEachDaughter[iDaughter]) {  // not all removed
							boolean[] heighestTips_daughter = daughterStats.furthestTipsAbove[numRemovedFromDaughter];
							double daughterPathPlusStem = daughterStats.furthestDistancesAbove[numRemovedFromDaughter] + tree.getBranchLength(daughterNode, 0);

							//#### updating furthest distances to tips. 
							if (daughterPathPlusStem>furthestDistanceForDistrn){ //new max path!
								replaceBooleans(furthestTipsAboveInDistrn, heighestTips_daughter); //replace
								furthestDistanceForDistrn = daughterPathPlusStem;
							}
							else if (daughterPathPlusStem == furthestDistanceForDistrn)  //same as longest!
								orBooleans(furthestTipsAboveInDistrn, heighestTips_daughter); //add to set of tips
						}

					}  //############### daughters ############################################

					//Update minimum among distributions of LONGEST PATHS TO TIPS FOR iREMOVED
					if (isLessThanOrEqualTo(furthestDistanceForDistrn, minimumDistanceForI)){ //at least as good as previous distributions
						if (isLessThan(furthestDistanceForDistrn, minimumDistanceForI)){ // this distribution has a new shortest tall path
							minimumDistanceForI = furthestDistanceForDistrn;
							replaceBooleans(furthestTipsAbove[iRemovalsInClade], furthestTipsAboveInDistrn);
						}
						else { //this distribution has tallest path that is at least as good as previous.
							orBooleans(furthestTipsAbove[iRemovalsInClade], furthestTipsAboveInDistrn);
						}
					}

					//#### get next distribution to examine
					distributionFound = nextDistribution(numTipsInEachDaughter, numRemovedInDaughters, iRemovalsInClade, numDaughters);

				}  //############### distributions ##############################################################

				furthestDistancesAbove[iRemovalsInClade] = minimumDistanceForI;  //This does not include stem of node itself! (up stats do!)
				calculatedDown[iRemovalsInClade] = true;
			}  //calculation had been needed
		}	

		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
		//#################################################################
		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/

		void calculateUpStats(Tree tree, int node, int iRemovedFromClade, int totalTipsInTree, int totalRemovalsInTree, String spacer){
			/* The is node is given iRemoved removals. This means that the sisters and mother have to be distributed totalRemovalsInTree-iRemoved
			 * */
			if (calculatedUp[iRemovedFromClade]){
				//this is never reached because never set true, so calculations are always done <shrug>. Keeping track of what was done wasn't working
			}
			else {
				//System.out.println(spacer + "CALCULATING");
				//calculate!

				int iRemovedBelow = totalRemovalsInTree - iRemovedFromClade;

				Bits.allFalse(furthestTipsBelow[iRemovedBelow]);
				double minimumDistanceForI =MesquiteDouble.unassigned;
				IntegerArray.zeroArray(numRemovedInSistersAndMother);

				//&&&&&&&&&&&&& AT ROOT. No calculations from below needed
				if (node == tree.getRoot()){
				}
				//&&&&&&&&&&&&& JUST ABOVE ROOT, which is bifurcating. Just pull information from sister, then go into daughters
				else if (tree.motherOfNode(node) == tree.getRoot() && !tree.nodeIsPolytomous(tree.getRoot())){
					int sister = tree.singleSisterOfNode(node);
					NodeStats sisterStats =nodeStats[sister]; //asking for down, which is default if null is passed
					double sisterFurthest = sisterStats.furthestDistancesAbove[iRemovedBelow];
					if (sisterFurthest >0 && MesquiteDouble.isCombinable(sisterFurthest)){
						furthestDistancesBelow[iRemovedBelow] = sisterFurthest + tree.getBranchLength(sister, 0) + tree.getBranchLength(node, 0);
						replaceBooleans(furthestTipsBelow[iRemovedBelow], sisterStats.furthestTipsAbove[iRemovedBelow]);//[iRemoved=numTaxa+1][taxon=numTaxa]
					}
				}
				//&&&&&&&&&&&&& HIGHER ABOVE, or Just above polytomous root
				else {
					boolean distributionBelowFound  = firstDistribution(numTipsInEachSisterAndMother, numRemovedInSistersAndMother, iRemovedBelow, numSisters+1);
					while (distributionBelowFound){ //################# Cycling through DISTRIBUTIONS #########################

						Bits.allFalse(furthestTipsBelowInDistrn);
						double furthestDistanceForDistrn = 0;

						//##################### Information from mother #####################
						if (tree.motherOfNode(node)!= tree.getRoot()){
							NodeStats motherStats = nodeStats[mother];
							int numRemovedMother =  numRemovedInSistersAndMother[numSisters];
							furthestDistanceForDistrn  = motherStats.furthestDistancesBelow[numRemovedMother]; // + tree.getBranchLength(mother, 0);
							boolean[] furthestTips_relative = motherStats.furthestTipsBelow[numRemovedMother];
							replaceBooleans(furthestTipsBelowInDistrn, furthestTips_relative); //replace
						}

						//##################### Cycling through Sisters #####################
						for (int iSister = 0; iSister<numSisters; iSister++) { //####  visit all the relatives, and add their contributions to longest paths
							int sisterNode = sisters[iSister];
							int numRemovedFromSister = numRemovedInSistersAndMother[iSister];
							if (numRemovedFromSister < numTipsInEachSisterAndMother[iSister]){ //no contribution if removing all
								NodeStats sisterStats = nodeStats[sisterNode]; 
								boolean[] furthestTips_sister = sisterStats.furthestTipsAbove[numRemovedFromSister];
								double sisterPathPlusStem  = sisterStats.furthestDistancesAbove[numRemovedFromSister] + tree.getBranchLength(sisterNode, 0);
								//#### updating distances 
								if (sisterPathPlusStem>furthestDistanceForDistrn){ //new max path!
									replaceBooleans(furthestTipsBelowInDistrn, furthestTips_sister); //replace
									furthestDistanceForDistrn = sisterPathPlusStem;
								}
								else if (sisterPathPlusStem == furthestDistanceForDistrn)  //same as longest!
									orBooleans(furthestTipsBelowInDistrn, furthestTips_sister); //add to set of tips
							}

						} //############# sisters ############

						//#### Update minimum of longest paths FOR iREMOVED ####
						if (isLessThanOrEqualTo(furthestDistanceForDistrn, minimumDistanceForI)){ //at least as good as previous distributions
							if (isLessThan(furthestDistanceForDistrn, minimumDistanceForI)){ // this distribution has a new shortest tall path
								minimumDistanceForI = furthestDistanceForDistrn;
								replaceBooleans(furthestTipsBelow[iRemovedBelow], furthestTipsBelowInDistrn);
							}
							else //this distribution has tallest path that is at least as good as previous.
								orBooleans(furthestTipsBelow[iRemovedBelow], furthestTipsBelowInDistrn);
						}



						//#### get next distribution to examine
						distributionBelowFound = nextDistribution(numTipsInEachSisterAndMother, numRemovedInSistersAndMother, iRemovedBelow, numSisters+1);
					}  //############### Distributions #################
					if (minimumDistanceForI>0 && MesquiteDouble.isCombinable(minimumDistanceForI)) {
						furthestDistancesBelow[iRemovedBelow] = minimumDistanceForI + tree.getBranchLength(node, 0);  //This DOES include stem of node itself! (down stats don't!)
					}

				} //not root or just above bifurcating root

			} //not calculated

			//&&&&&&&&&&&&& Terminal. No calculations needed, as done in memory reset
			if (tree.nodeIsInternal(node)){
				//now have to go into daughters, making sure to pass unclade numbers etc.
				boolean distributionFound  = firstDistribution(numTipsInEachDaughter, numRemovedInDaughters, iRemovedFromClade, numDaughters);
				while (distributionFound){ 
					for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { 
						int daughterNode = daughters[iDaughter];
						nodeStats[daughterNode].calculateUpStats(tree, daughterNode, numRemovedInDaughters[iDaughter], totalTipsInTree, totalRemovalsInTree, spacer + "  ");
					}
					distributionFound = nextDistribution(numTipsInEachDaughter, numRemovedInDaughters, iRemovedFromClade, numDaughters);
				}
			}

		}


		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
		//#################################################################
		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
		int numRemainingRelatives(int[] numTipsAvailable, int[] numTipsRemoved, int numRelatives){
			int count = 0;
			for (int jj = 0; jj<numRelatives && jj<numTipsAvailable.length; jj++){
				if (numTipsAvailable[jj]>numTipsRemoved[jj])
					count++;
			}
			return count;
		}
		void calculateFinalStats(Tree tree, int node, String spacer){
			if (tree.nodeIsTerminal(node))  //looking only at diameters passing through internals
				return;
			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { 
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				daughterStats.calculateFinalStats(tree, daughters[iDaughter], spacer + "    ");
			}
			Bits.allFalse(diameterTipsAtNode);
			DoubleArray.zeroArray(diameterAtNode);
			boolean verbOut = true;
			errln(verbOut, "\n" + spacer + "======\n" + spacer + "node " + node);

//PROBABLY HAVE TO GET FULL RESOLUTION OF REMOVAL
			//THESE ARE CONDITIONAL ON THE NODE EXSITING. 
			//In those removals where the node exists, there may be other nodes have higher diamters pass through them. Thus, this node is not actually recording the diameter of the overall removal,
			// but merely the diameter passign through the node.
			//Those could  
			//for all removals over the whole tree
			if (tree.getRoot() != node)
				for (int iRemovalsInTree= 0; iRemovalsInTree<= paramK &&  iRemovalsInTree< numTipsInTree-1; iRemovalsInTree++){
				boolean verbose = verbOut && iRemovalsInTree == 2;
				errln(verbose, "\n" + spacer + " >i " + iRemovalsInTree);
				IntegerArray.zeroArray(numRemovedInSistersAndMother);
				double minDiamForI = MesquiteDouble.unassigned;
				int iMe = numDaughters;

				/*If there is a distribution lacking the clade, the longest path can't possibly pass through the node, because the path could have been shortened by removing the clade
				//(WHAT ABOUT EQUAL PATHS?
				boolean cladeExistsInAllDistributions = true; 
				boolean uncladeExistsInAllDistributions = true; 
				 */

				//distribute them among the daughters (downstates) + self (upstats)
				boolean distributionFound  = firstDistribution(numTipsInEachDaughterAndMe, numRemovedInDaughtersAndMe, iRemovalsInTree, numDaughters + numMes);
				while (distributionFound){ 
					double maxPathInDistrn = 0;
					double secondMaxPathInDistrn = 0;
					errln(verbose, spacer + "  >> rem " + IntegerArray.toString(numRemovedInDaughtersAndMe, numDaughters + numMes) + " avail "  + IntegerArray.toString(numTipsInEachDaughterAndMe, numDaughters + numMes));
					Bits.allFalse(furthestTipsAroundInDistrn);
					Bits.allFalse(secondFurthestTipsAroundInDistrn);
					/**
					boolean pathRemainsThroughNode = true;
					if (node != tree.getRoot()){ //above the root
						int removalsBelow = numRemovedInDaughtersAndMe[iMe]; 
						int removalsAbove = iRemovalsInTree - removalsBelow; 
						if (removalsAbove == numTipsInClade)
							cladeExistsInAllDistributions = false;
					//	if (removalsBelow == numTipsInEachDaughterAndMe[iMe])
					//		uncladeExistsInAllDistributions = false;
						String comment = "";
						//There is no path through this node if removed all above or all below
						pathRemainsThroughNode = !(removalsAbove == numTipsInClade || removalsBelow == numTipsInEachDaughterAndMe[iMe]);
						pathRemainsThroughNode = !(removalsAbove == numTipsInClade);
						comment = "nothng above $";
						if (!pathRemainsThroughNode)
							errln(verbose, spacer + "   >*** " + comment);
					}
					else { //ROOT
						String comment = "";
						pathRemainsThroughNode = !(iRemovalsInTree == numTipsInClade); //not entirely removed
							comment = "nothign above";
						if (!pathRemainsThroughNode)
							cladeExistsInAllDistributions = false;
						if (!pathRemainsThroughNode)
							errln(verbose, spacer + "  >*:* " + comment);
					}
					 */
					
					//MUST DO a full resolution of the distribution, and find the 
					
					//Diameters = [ 19.4 16.65 14.25 6.4 2.0 ? ]
					// for two, should be 6.4, because t0 and t2 should be removed. 
					// #### relatives #####
					//if (pathRemainsThroughNode){
					int relativesNotRemoved = numRemainingRelatives(numTipsInEachDaughterAndMe, numRemovedInDaughtersAndMe, numDaughters + numMes);
					if (relativesNotRemoved>=3){
						for (int iRelative = 0; iRelative<numDaughters + numMes; iRelative++) { 
							int relativeNode = daughtersAndMe[iRelative];
							int numRemFromRelative = numRemovedInDaughtersAndMe[iRelative];
							//if this relative is the only remaining, then dont' count its stem;
						//	boolean relativeIsOnlyRemaining = (numTipsInTree-numTipsInEachDaughterAndMe[iRelative] == iRemovalsInTree-numRemFromRelative);

							if (numRemFromRelative<numTipsInEachDaughterAndMe[iRelative]){ //if daughter entirely removed, doesn't count
								NodeStats relativeStats = nodeStats[relativeNode];

								//get furthest path in this relative
								double furthestInRelative = 0;
								boolean[] tallestPathTips_relative;
								if (relativeNode == node){  //stem branch length included
									furthestInRelative = relativeStats.furthestDistancesBelow[numRemFromRelative]; //includes stem!
									tallestPathTips_relative = relativeStats.furthestTipsBelow[numRemFromRelative];
								//	if (relativeIsOnlyRemaining)
								//		furthestInRelative -= tree.getBranchLength(node, 0);
									//Debugg.errln(spacer + " >>>***  below " + MesquiteDouble.toString4(relativeStats.furthestDistancesBelow[numRemFromRelative]));
								}
								else {  //stem branch length not included
									furthestInRelative =  relativeStats.furthestDistancesAbove[numRemFromRelative] + tree.getBranchLength(relativeNode, 0);
									tallestPathTips_relative = relativeStats.furthestTipsAbove[numRemFromRelative];
									//Debugg.errln(spacer + " >>>***  above " + MesquiteDouble.toString4(relativeStats.furthestDistancesAbove[numRemFromRelative]));
								}
								String comment = "";
								//compare furthest path to those in previous distributions. Is this the longest or second longest?
								if (furthestInRelative == 0){ //no height; don't do anything
									comment = "";
								}
								else if (furthestInRelative>maxPathInDistrn){ //new max path!
									comment = "new max";
									if (maxPathInDistrn == 0) //first one; make sure second set of tips for this distribution are zeroed (prob not needed)
										Bits.allFalse(secondFurthestTipsAroundInDistrn); //add
									else if (maxPathInDistrn == secondMaxPathInDistrn) //max and second max had been equal; move max into second (prob not needed)
										orBooleans(secondFurthestTipsAroundInDistrn, furthestTipsAroundInDistrn); //add
									else 
										replaceBooleans(secondFurthestTipsAroundInDistrn, furthestTipsAroundInDistrn); //transfer old tallest to second tallest
									replaceBooleans(furthestTipsAroundInDistrn, tallestPathTips_relative); //replace
									secondMaxPathInDistrn = maxPathInDistrn; //second longest path used later for diameters
									maxPathInDistrn = furthestInRelative;
								}
								else if (furthestInRelative == maxPathInDistrn) {  //same as longest!
									comment = "equal max";
									orBooleans(furthestTipsAroundInDistrn, tallestPathTips_relative); //add to set of tips
									secondMaxPathInDistrn = maxPathInDistrn;
								}
								else if (furthestInRelative>=secondMaxPathInDistrn){ //this isn't longest, but it's at least as good as second longest
									if (furthestInRelative > secondMaxPathInDistrn){ // a new second longest!
										comment = "new 2nd max";
										secondMaxPathInDistrn = furthestInRelative;
										replaceBooleans(furthestTipsAroundInDistrn, tallestPathTips_relative); //replace
									}
									else if (furthestInRelative == secondMaxPathInDistrn){ // another second longest path
										comment = "equal 2nd max";
										orBooleans(secondFurthestTipsAroundInDistrn, tallestPathTips_relative); //add
									}
								}
								errln(verbose, spacer + "   >>> " + relativeNode + " " + MesquiteDouble.toString4(furthestInRelative) + " " + comment);
							}
						}// ###### Relatives ######

						//now we have our longest and second longest paths for this distribution. Their sum will be the diameter for this distribution
						double diameterForDistrn = maxPathInDistrn + secondMaxPathInDistrn;
						String comment = "";
						//is this smaller than for the previous distributions?
						if (isLessThanOrEqualTo(diameterForDistrn,minDiamForI)){
							if (isLessThan(diameterForDistrn,minDiamForI)){
								minDiamForI= diameterForDistrn;
								replaceBooleans(diameterTipsAtNode[iRemovalsInTree], furthestTipsAroundInDistrn);
								comment = " new min ";
							}
							else {
								orBooleans(diameterTipsAtNode[iRemovalsInTree], furthestTipsAroundInDistrn);
								comment = " equal min ";
							}
							orBooleans(diameterTipsAtNode[iRemovalsInTree], secondFurthestTipsAroundInDistrn);
						}
						errln(verbose, spacer + "   >>> forDistn " + MesquiteDouble.toString4(diameterForDistrn) + " " + comment);

						/*else {
						minDiamForI= 0;
						Bits.allFalse(diameterTipsAtNode[iRemovalsInTree]);
					}*/
					}

					distributionFound = nextDistribution(numTipsInEachDaughterAndMe, numRemovedInDaughtersAndMe, iRemovalsInTree, numDaughters + numMes);
				} // ###### Distributions ######
				diameterAtNode[iRemovalsInTree] = minDiamForI;

				/*
				//is this smaller than the previous for this node and number of removals in teh tree?
				diameterAtNode[iRemovalsInTree] = minDiamForI;
				String comment = "";
				//is this the largest diameter so  far among nodes?
				if (isGreaterThanOrEqualTo(minDiamForI,diameters[iRemovalsInTree])){
					if (isGreaterThan(minDiamForI,diameters[iRemovalsInTree])){
						if (cladeExistsInAllDistributions || !uncladeExistsInAllDistributions){
							diameters[iRemovalsInTree]= minDiamForI;
						replaceBooleans(diameterTips[iRemovalsInTree], diameterTipsAtNode[iRemovalsInTree]);
						comment = " new max ";
						}
					}
					else {
						orBooleans(diameterTips[iRemovalsInTree], diameterTipsAtNode[iRemovalsInTree]);
						comment = " equal max ";
					}
				}
				errln(verbose, spacer + " > for i : min diam this " + MesquiteDouble.toString4(minDiamForI) + " prior " + MesquiteDouble.toString4(diameters[iRemovalsInTree]) + " " + comment);
				errln(verbose, spacer + "     cladeExistsInAllDistributions " + cladeExistsInAllDistributions + " uncladeExistsInAllDistributions " + uncladeExistsInAllDistributions);
				 */
			}  //##### iRemovalsInTree


		}	

		void surveyFinalStats(Tree tree, int node, String spacer){
			if (tree.nodeIsTerminal(node))  //looking only at diameters passing through internals
				return;

			//for all removals over the whole tree
			for (int iRemovalsInTree= 0; iRemovalsInTree<= paramK; iRemovalsInTree++){

				//is this smaller than the previous for this node and number of removals in teh tree?
				String comment = "";
				//is this the largest diameter so  far among nodes?
				if (isGreaterThanOrEqualTo(diameterAtNode[iRemovalsInTree],diameters[iRemovalsInTree])){
					if (isGreaterThan(diameterAtNode[iRemovalsInTree],diameters[iRemovalsInTree])){
						diameters[iRemovalsInTree]= diameterAtNode[iRemovalsInTree];
						replaceBooleans(diameterTips[iRemovalsInTree], diameterTipsAtNode[iRemovalsInTree]);
						comment = " new max ";
					}
				}
				else {
					orBooleans(diameterTips[iRemovalsInTree], diameterTipsAtNode[iRemovalsInTree]);
					comment = " equal max ";
				}

				//	errln(verbose, spacer + " > for i : min diam this " + MesquiteDouble.toString4(minDiamForI) + " prior " + MesquiteDouble.toString4(diameters[iRemovalsInTree]) + " " + comment);
				//	errln(verbose, spacer + "     cladeExistsInAllDistributions " + cladeExistsInAllDistributions + " uncladeExistsInAllDistributions " + uncladeExistsInAllDistributions);

			}  //##### iRemovalsInTree


			for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { 
				NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				daughterStats.surveyFinalStats(tree, daughters[iDaughter], spacer + "    ");
			}
		}	
		/*
		 *
		void calculateFinalStats(Tree tree, int node, String spacer){
			 if (tree.nodeIsTerminal(node))  //looking only at diameters passing through internals
				 return;
			 Bits.allFalse(diameterTipsAtNode);
			 DoubleArray.zeroArray(diameterAtNode);
			 Debugg.errln(spacer + "node " + node);

			 if (node != tree.getRoot()){
				 for (int iRemovalsInTree= 0; iRemovalsInTree<= paramK; iRemovalsInTree++){
					 Debugg.errln(spacer + " >i " + iRemovalsInTree);
					 double minDiamSoFar = MesquiteDouble.unassigned;

					 for (int iRemovalsAbove= 0; iRemovalsAbove<= iRemovalsInTree; iRemovalsAbove++){ 
						 int iRemovalsBelow = iRemovalsInTree-iRemovalsAbove;
						 double diamDistributionPassingBelow = 0;
						 if (iRemovalsAbove<numTipsInClade && iRemovalsBelow < numTipsInUnclade){ //if all removed above or below, no paths through this node
							 diamDistributionPassingBelow = furthestDistancesBelow[iRemovalsBelow] + furthestDistancesAbove[iRemovalsAbove];
							 String t = "";
							 if (isLessThanOrEqualTo(diamDistributionPassingBelow, minDiamSoFar)){
								 if (isLessThan(diamDistributionPassingBelow, minDiamSoFar)){
									 minDiamSoFar= diamDistributionPassingBelow;
									 t = "^";
									 replaceBooleans(diameterTipsAtNode[iRemovalsInTree], furthestTipsBelow[iRemovalsBelow]);
								 }
								 else {
									 orBooleans(diameterTipsAtNode[iRemovalsInTree], furthestTipsBelow[iRemovalsBelow]);
									 t = "=";
								 }
								 orBooleans(diameterTipsAtNode[iRemovalsInTree], furthestTipsAbove[iRemovalsAbove]);
							 }
							 Debugg.errln(spacer + "  *" + iRemovalsAbove + "-" + iRemovalsBelow + " L "  + furthestDistancesAbove[iRemovalsAbove] + "-" + furthestDistancesBelow[iRemovalsBelow]);
						 }
					 }
					 Debugg.errln(spacer + "  *===" + MesquiteDouble.toString(minDiamSoFar));


					 if (MesquiteDouble.isCombinable(minDiamSoFar)){
						 diameterAtNode[iRemovalsInTree] = minDiamSoFar;
						 //is this the greatest diameter so  far among nodes?
						 if (isGreaterThanOrEqualTo(diameterAtNode[iRemovalsInTree],diameters[iRemovalsInTree])){
							 if (isGreaterThan(diameterAtNode[iRemovalsInTree],diameters[iRemovalsInTree])){
								 diameters[iRemovalsInTree]= diameterAtNode[iRemovalsInTree];
								 replaceBooleans(diameterTips[iRemovalsInTree], diameterTipsAtNode[iRemovalsInTree]);
							 }
							 else 
								 orBooleans(diameterTips[iRemovalsInTree], diameterTipsAtNode[iRemovalsInTree]);
						 }
					 }

				 }
			 }
			 for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { 
				 NodeStats daughterStats = nodeStats[daughters[iDaughter]];
				 daughterStats.calculateFinalStats(tree, daughters[iDaughter], spacer + "    ");
			 }
		 }	
		 /*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
		/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/

		/* ---------------------------------------------------------------------------------------------------------------------------------------------*/
		/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
		/* ---------------------------------------------------------------------------------------------------------------------------------------------*/


		void resetNSMemory(int numTaxa){
			if (furthestDistancesAbove == null || furthestDistancesAbove.length<numTaxa){
				sisters = new int[numTaxa];
				daughters = new int[numTaxa];
				daughtersAndMe = new int[numTaxa];
				numTipsInEachSisterAndMother = new int[numTaxa];
				numTipsInEachDaughter = new int[numTaxa];
				numTipsInEachDaughterAndMe = new int[numTaxa];
				numRemovedInDaughters = new int[numTaxa];
				numRemovedInSistersAndMother = new int[numTaxa];
				numRemovedInDaughtersAndMe = new int[numTaxa];

				furthestDistancesAbove = new double[numTaxa+1];//[iRemoved=numTaxa+1]
				furthestDistancesBelow = new double[numTaxa+1];//[iRemoved=numTaxa+1]
				diameterAtNode = new double[numTaxa+1];//[iRemoved=numTaxa+1]

				furthestTipsAbove = new boolean[numTaxa+1][numTaxa];//[iRemoved=numTaxa+1][taxon=numTaxa]
				furthestTipsBelow = new boolean[numTaxa+1][numTaxa];//[iRemoved=numTaxa+1][taxon=numTaxa]
				furthestTipsAround = new boolean[numTaxa+1][numTaxa];//[iRemoved=numTaxa+1][taxon=numTaxa]
				diameterTipsAtNode = new boolean[numTaxa+1][numTaxa];//[iRemoved=numTaxa+1][taxon=numTaxa]
				calculatedDown = new boolean[numTaxa+1];//[iRemoved=numTaxa+1]
				calculatedUp = new boolean[numTaxa+1];//[iRemoved=numTaxa+1]
				furthestTipsAboveInDistrn = new boolean[numTaxa];//[tips = numTaxa]
				furthestTipsBelowInDistrn = new boolean[numTaxa];//[tips = numTaxa]
				furthestTipsAroundInDistrn = new boolean[numTaxa];//[tips = numTaxa]
				secondFurthestTipsAroundInDistrn = new boolean[numTaxa];//[tips = numTaxa]
				allTipsAbove = new boolean[numTaxa];
				allTipsBelow = new boolean[numTaxa];
				allTipsInTree = new boolean[numTaxa];
			}
			else {
				IntegerArray.zeroArray(sisters);
				IntegerArray.zeroArray(daughters);
				IntegerArray.zeroArray(daughtersAndMe);
				IntegerArray.zeroArray(numRemovedInDaughters);
				IntegerArray.zeroArray(numRemovedInSistersAndMother);
				IntegerArray.zeroArray(numRemovedInDaughtersAndMe);
				IntegerArray.zeroArray(numTipsInEachSisterAndMother);
				IntegerArray.zeroArray(numTipsInEachDaughterAndMe);
				IntegerArray.zeroArray(numTipsInEachDaughter);
				DoubleArray.zeroArray(furthestDistancesAbove);
				DoubleArray.zeroArray(furthestDistancesBelow);
				Bits.allFalse(calculatedDown);
				Bits.allFalse(calculatedUp);
				Bits.allFalse(furthestTipsAboveInDistrn);
				Bits.allFalse(furthestTipsAroundInDistrn);
				Bits.allFalse(secondFurthestTipsAroundInDistrn);
				Bits.allFalse(furthestTipsAbove);
				Bits.allFalse(furthestTipsBelow);
				Bits.allFalse(furthestTipsAround);
				Bits.allFalse(allTipsAbove);
				Bits.allFalse(allTipsBelow);
				Bits.allFalse(allTipsInTree);
			}
		}

		private void resetForTreeAndNode(Tree tree, int node){
			//reset memory and node connections
			//reset node connections
			this.node = node;
			numTipsInTree = tree.numberOfTerminalsInClade(tree.getRoot());
			allTipsInTree = tree.setBitsTerminalTaxa(tree.getRoot(), allTipsInTree);
			numMes = 0;
			numTipsInClade = tree.numberOfTerminalsInClade(node);
			numTipsInUnclade = numTipsInTree - numTipsInClade;
			numDaughters = tree.numberOfDaughtersOfNode(node);
			numSisters = tree.numberOfSistersOfNode(node); //+1 for mother's upStats
			daughters = tree.daughtersOfNode(node, daughters);
			sisters = tree.sistersOfNode(node, sisters);
			mother = tree.motherOfNode(node);
			isTerminal = tree.nodeIsTerminal(node);
			for (int id = 0; id<numDaughters; id++) {
				int daughterNode = daughters[id];
				numTipsInEachDaughter[id] = tree.numberOfTerminalsInClade(daughterNode);
				nodeStats[daughterNode].resetForTreeAndNode(tree, daughterNode);
				numTipsInEachDaughterAndMe[id] = numTipsInEachDaughter[id];
				daughtersAndMe[id] = daughterNode;
			}
			for (int id = 0; id<numSisters; id++) {
				numTipsInEachSisterAndMother[id] = tree.numberOfTerminalsInClade(sisters[id]);
			}
			//mother's number of tips will added as the last element if it's not the root
			if (node != tree.getRoot()){ //not at root
				numMes = 1;
				numTipsInEachSisterAndMother[numSisters] = numTipsInTree-tree.numberOfTerminalsInClade(mother);
				numTipsInEachDaughterAndMe[numDaughters] = numTipsInUnclade; //this will be for self's up stats
				daughtersAndMe[numDaughters] = node;
			}
			//Debugg.errln("resetForTreeAndNode " + node + " numTipsInEachSisterAndMother " + IntegerArray.toString(numTipsInEachSisterAndMother));
			//Debugg.errln("  numTipsInTree " + numTipsInTree + " tree.numberOfTerminalsInClade(mother) " + tree.numberOfTerminalsInClade(mother));
			allTipsAbove = tree.setBitsTerminalTaxa(node, allTipsAbove);
			replaceBooleans(allTipsBelow, allTipsInTree);
			subtractBooleans(allTipsBelow, allTipsAbove);
		}
		void resetForTree(Tree tree){
			//reset memory and node connections
			//reset node connections
			resetNSMemory(tree.getTaxa().getNumTaxa());
			//numTipsInTree = tree.numberOfTerminalsInClade(tree.getRoot());
			//Debugg.errln("%%%%%%%%%%%%% numTipsInTree " + numTipsInTree);
			//allTipsInTree = tree.setBitsTerminalTaxa(tree.getRoot(), allTipsInTree);
			resetForTreeAndNode(tree, tree.getRoot());
		}
		/*.................................................................................................................*/
	}

	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	/*void downPass(Tree tree, int node){
	for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
		downPass(tree, d);
	}
	NodeStats downStatsNode = getNodeStats(node, true);
	downStatsNode.calculateDownStatsIfNeeded(tree, node, iRemoved, totalTipsInTree, iRemoved
	}
//	void calculateDownStatsIfNeeded(Tree tree, int node, int iRemoved, int totalTipsInTree, int totalRemovalsInTree, String spacer){
	 */
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
	//@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@





	int examineTaxon = -1; //for debugging
	int examineNode = -1; //for debugging
	int paramA = 5;
	int paramB = 2;
	int paramK; //the maximum removal number
	/*.................................................................................................................*/
	int getK(int nTerminals){
		return nTerminals-1;
		// min(n/5,2×sqrt(n))
		//	return (int)MesquiteDouble.minimum(nTerminals/paramA, paramB*Math.sqrt(nTerminals)); 
	}
	/*.................................................................................................................*/
	public boolean[][] shrink(double alpha){

		Taxa taxa = trees.getTaxa();


		numTaxa = taxa.getNumTaxa();
		int numNodeSpaces = MesquiteTree.standardNumNodeSpaces(taxa);
		int numTrees = trees.size();
		boolean verbose = false;
		boolean treeDetails = false;
		for (int jTree=0; jTree<trees.size(); jTree++){
			Tree tree = trees.getTree(jTree);
			int nTerminals = tree.numberOfTerminalsInClade(tree.getRoot());
			paramK = getK(nTerminals);
			resetMemory(numTaxa, numNodeSpaces, numTrees);
			NodeStats rootStats = nodeStats[tree.getRoot()];
			rootStats.resetForTree(tree);
			errln(verbose, "NODESTATS STRUCTURE\n" + rootStats.toString());
			//Debugg.errln("TIPS\n" + rootStats.tips(" "));
			errln(verbose, "===TREE  " + jTree + " =============");

			/*First, collect information for every branch: diameter contributed by parts above and below the branch.
			 * downDiamContribution is the contribution that would be added were the clade above included with the remaining (lower) part of the tree. 
			 * This is the longest path to a tip in the clade, including this branch. Similarly upDiamContribution is that for the unclade below.
			 * */
			errln(verbose, "=========DOWN TREE " + jTree + "========== " + tree.writeTree());
			for (int iRemovedTree = 0; iRemovedTree<paramK; iRemovedTree++)
				rootStats.calculateDownStats(tree, tree.getRoot(), iRemovedTree, nTerminals, iRemovedTree, ""); //iRemoved, int totalTipsInTree, int totalRemovalsInTree

			for (int iRemovedTree = paramK-1; iRemovedTree>=0; iRemovedTree--)
				rootStats.calculateUpStats(tree, tree.getRoot(), iRemovedTree, nTerminals, iRemovedTree, ""); //iRemoved, int totalTipsInTree, int totalRemovalsInTree

			rootStats.calculateFinalStats(tree, tree.getRoot(), ""); 
			rootStats.surveyFinalStats(tree, tree.getRoot(), ""); 

			errln(verbose, "HEIGHTS===========\n" + rootStats.heights(" "));
			errln(verbose, "FURTHEST ABOVE 0 ===========\n" + rootStats.furthestTipsAbove(" ", 0));
			errln(verbose, "FURTHEST ABOVE 1 ===========\n" + rootStats.furthestTipsAbove(" ", 1));
			errln(verbose, "FURTHEST ABOVE 2 ===========\n" + rootStats.furthestTipsAbove(" ", 2));
			errln(verbose, "UNHEIGHTS===========\n" + rootStats.unheights(" "));
			errln(true, "Diameters at nodes ===========\n" + rootStats.diameters(" "));
			errln(true, "Diameters = " + DoubleArray.toString(diameters));
			errln(true, "Diameter tips 0 = " + Bits.toStringAsList(diameterTips[0]));
			errln(true, "Diameter tips 1 = " + Bits.toStringAsList(diameterTips[1]));
			errln(true, "Diameter tips 2 = " + Bits.toStringAsList(diameterTips[2]));
			errln(verbose, "FURTHEST BELOW 0 ===========\n" + rootStats.furthestTipsBelow(" ", 0));
			errln(verbose, "FURTHEST BELOW 1 ===========\n" + rootStats.furthestTipsBelow(" ", 1));
			errln(verbose, "FURTHEST BELOW 2 ===========\n" + rootStats.furthestTipsBelow(" ", 2));
			errln(verbose, "###############################");

			if (false){

				/*Now calculate min diameters at each number of tips removed. This goes through the tree, and sees each branch either as an 
				 * opportunity to snip out the clade above (thus removing m tips, and getting recorded under that i=m) or to snip out the unclade
				 * below (thus removing n-m tips, and getting recorded under i = n-m) *
				for (int jj = 0; jj<numTaxa; jj++){
					di[jj] = MesquiteDouble.unassigned;
					for (int jN = 0; jN<numNodeSpaces; jN++)
						Bits.allFalse(longestDiametersTips[jN][jj]);
				}
				//	assessMinDiamsWithRemovals(tree, tree.getRoot());
				//min diams for each i have been found. Now find ratios (vi's)
				for (int i = 1; i<numTaxa; i++){
					if(!MesquiteDouble.isCombinable(di[i]) || !MesquiteDouble.isCombinable(di[i-1]) || di[i] == 0 || di[i-1] ==0){
						vi[i] = 0;
						deltaVi[i] = 0;
					}
					else {
						vi[i] = di[i-1]/di[i];
						deltaVi[i] = Math.log(vi[i]);
					}
				}

				/* deltaVis have been found. Now calculate max deltaVi for each of the tips * *
				for (int iTip = 0; iTip<numTaxa; iTip++){
					//look at all vis involving taxon iTip
					double maxDelta = MesquiteDouble.unassigned;
					for (int i = 1; i <= paramK; i++){ //different removal amounts
						if (longestDiametersTips[0][i][iTip]){ // tip is in this removal set
							if (!MesquiteDouble.isCombinable(maxDelta) || deltaVi[i] > maxDelta) {
								maxDelta = deltaVi[i] ;
								iGuiltyEachTaxon[iTip] = i;
							}
						}
					}
					maxDeltaVi[iTip][jTree] = maxDelta;
				}
				//reportMemory*/
			}
		}
		/**/	if (true)
			return null;
		int outlierMarked = 0;
		for (int iT = 0; iT<numTaxa; iT++){
			String taxonResultString = "taxon " + iT + "==>\n     ";
			int numCombinable = DoubleArray.numCombinable(maxDeltaVi[iT]);
			if (numCombinable >0){
				int[] correspondence = new int[numCombinable];
				double[] ncCollapsedMaxDeltaVi = new double[numCombinable];
				int count = 0;
				for (int jTree = 0; jTree<numTrees; jTree++){ //getting rid of unassigned values
					if (MesquiteDouble.isCombinable(maxDeltaVi[iT][jTree])){
						correspondence[count] = jTree;
						ncCollapsedMaxDeltaVi[count] = maxDeltaVi[iT][jTree];
						count++;
					}
				}
				//	Debugg.errln("ncCollapsedMaxDeltaVi " + DoubleArray.toString(ncCollapsedMaxDeltaVi));
				double[] outlierPsKDE = StatsUtil.getOutlierPValuesUsingKDE(ncCollapsedMaxDeltaVi);
				String oR = "";
				if (outlierPsKDE != null){
					for (int cTree=0; cTree<correspondence.length; cTree++){
						if (outlierPsKDE[cTree]<alpha){
							outliers[iT][correspondence[cTree]] = true;
							outlierMarked++;
						}
					}
					int cTree = 0;
					for (int jTree=0; jTree<numTrees; jTree++){
						oR += " " + MesquiteDouble.toStringDigitsSpecified(maxDeltaVi[iT][jTree], 2);

						if (cTree< correspondence.length && correspondence[cTree] == jTree){
							oR += " {" + MesquiteDouble.toStringDigitsSpecified(outlierPsKDE[cTree], 2);
							if (outlierPsKDE[cTree]<alpha)
								oR += "*";
							oR += "}";
							cTree++;
						}
					}
					taxonResultString += oR;
				}
				else
					taxonResultString += " NO OUTLIER RESULTS RETURNED";
				if (true || outlierMarked>0)
					Debugg.errln(taxonResultString);
			}
		} /**/
		return outliers;
	}
}


/*
void allDistributions(int[] available, int[] fill, int fillingAt, int toBeAllocated){
	if (toBeAllocated == 0){
		for (int jj=fillingAt; jj<fill.length; jj++)
			fill[jj] = 0;
		Debugg.errln(IntegerArray.toString(fill));
		allDistCount++;
		return;
	}
	else if ( fillingAt == fill.length){
		return;
	}
	for (int iD= 0; iD<=toBeAllocated && iD<=available[fillingAt]; iD++){  //let's divide the toBeAllocated in different amounts
		fill[fillingAt] = iD;
		allDistributions(available, fill, fillingAt+1, toBeAllocated-iD);
	}
}
 */
