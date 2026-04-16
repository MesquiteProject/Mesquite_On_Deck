/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.lib;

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
	double[][] downMinLongestPathWithRemovals; //contribution of clade above node to diameter (called down because used in downPass)
	double[][] downMinDiamWithRemovals; //diam of clade above node to diameter (called down because used in downPass)
	int[] downTipCount; //count of total tips in each clade
	boolean[][] downTips; //set of tips in each clade
	int[] daughters; //sisters or daughter nodes, reusable to save memory
	boolean[] removableTipsSpanMax; //tips that might be removable among distributions, reusable to save memory
	boolean[] removableTipsSpanSecond; //tips that might be removable among distributions, reusable to save memory
	boolean[] removableTipsWithin; //tips that might be removable among distributions, reusable to save memory
	int[] numRemovedFromEachDaughter; //distribution among 
	int[] numTipsInEachDaughter; //distribution among 
	double[] di; //records min diam for each removal amount, from i = 1 to i = n-2
	boolean[][][] diamRemovalSets; //records, for each node, for each removal amount, the taxa in the most shrinking set
	boolean[][][] longestPathRemovalSets; //records, for each node, for each removal amount, the taxa in the most shrinking set
	double[] vi; //records diam ratio for each removal amount, from i = 1 to i = n-2
	double[] deltaVi; //records min diam for each removal amount, from i = 1 to i = n-2
	double[][] maxDeltaVi; //for each of the taxa, their maximum deltaVi, for each of the trees
	int[] iGuiltyEachTaxon; //for each of the taxa, the removal set size that accounts for their highest vi
	boolean[][] outliers; //for each of the taxa, in each of the trees, whether they are outliers
	int numTaxa = 0;
	/*.................................................................................................................*/
	void resetMemory(int numTaxa, int numNodeSpaces, int numTrees){
		if (di == null || di.length != numTaxa+1 || outliers[0].length != numTrees ){
			di = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			vi = new double[numTaxa+1]; //records diam ratio for each removal amount, from i = 1 to i = n-2
			deltaVi = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			maxDeltaVi = new double[numTaxa+1][numTrees];
			DoubleArray.deassignArray(di);
			outliers = new boolean[numTaxa][numTrees];
			iGuiltyEachTaxon = new int[numTaxa+1];
			daughters = new int[numTaxa];
			removableTipsSpanMax = new boolean[numTaxa];
			removableTipsSpanSecond = new boolean[numTaxa];
			removableTipsWithin = new boolean[numTaxa];
			numRemovedFromEachDaughter = new int[numTaxa];
			numTipsInEachDaughter = new int[numTaxa];
		}
		else {
			DoubleArray.deassignArray(di);
			Bits.allFalse(outliers);
			DoubleArray.zeroArray(vi);
			DoubleArray.zeroArray(deltaVi);
			IntegerArray.zeroArray(iGuiltyEachTaxon);
			IntegerArray.zeroArray(daughters);
			Bits.allFalse(removableTipsSpanMax);
			Bits.allFalse(removableTipsSpanSecond);
			Bits.allFalse(removableTipsWithin);
			IntegerArray.zeroArray(numRemovedFromEachDaughter);
			IntegerArray.zeroArray(numTipsInEachDaughter);

		}
		if (di == null || di.length != numTaxa+1 || downMinLongestPathWithRemovals == null || numNodeSpaces> downMinLongestPathWithRemovals.length){  //just in case need to expand
			downMinLongestPathWithRemovals = new double[numNodeSpaces][numTaxa]; //contribution of clade above node to diameter (called down because used in downPass)
			downMinDiamWithRemovals = new double[numNodeSpaces][numTaxa]; //diam of clade above node to diameter (called down because used in downPass)
			downTipCount = new int[numNodeSpaces]; //count of total tips in each clade
			downTips = new boolean[numNodeSpaces][numTaxa]; //set of tips in each clade
			diamRemovalSets = new boolean[numNodeSpaces][numTaxa+1][numTaxa]; //records, for each removal amount, the taxa in the most shrinking set
			longestPathRemovalSets = new boolean[numNodeSpaces][numTaxa+1][numTaxa]; //records, for each removal amount, the taxa on the longest path
		}
		else {
			IntegerArray.zeroArray(downTipCount);
			for (int jj = 0; jj<numNodeSpaces; jj++){
				DoubleArray.deassignArray(downMinLongestPathWithRemovals[jj]);
				DoubleArray.zeroArray(downMinDiamWithRemovals[jj]);
			}
			Bits.allFalse(diamRemovalSets);
			Bits.allFalse(longestPathRemovalSets);
			Bits.allFalse(downTips);
		}

	}

	void reportMemory(int jTree){
		if (verbose){
			Debugg.errln("tree " + jTree + " =============");
			Debugg.errln("         downDiamContrib " + Double2DArray.toString(downMinLongestPathWithRemovals));
			Debugg.errln("         downDiam " + Double2DArray.toString(downMinDiamWithRemovals));
			Debugg.errln("         downTipCount " + IntegerArray.toString(downTipCount));
			Debugg.errln("         minDiams (di) " + DoubleArray.toString(di));
			Debugg.errln("         vi ratios " + DoubleArray.toString(vi));
			Debugg.errln("         deltaVs " + DoubleArray.toString(deltaVi));
		}
	}
	double add(double d1, double d2){
		if (!MesquiteDouble.isCombinable(d1) || !MesquiteDouble.isCombinable(d2))
			return MesquiteDouble.unassigned;
		return d1+d2;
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

	void assessRemovalsAmongDaughters(Tree tree, int node, int numDaughters, int totalTipsAmongDaughters){
		//#### NOTE: arrays daughters, numTipsInEachDaughter, numRemovedFromEachDaughter are already set in the downpass or uppass that calls this. Not thread safe!

		/*/==================*/
		Debugg.errln(" NODE" + node + "================================================== ");
		//==================*/
		//####################################################################################################
		//####################################################################################################
		//############################################ i Removed ###############################################
		//#### Now, for each number of removable tips (i) in this clade, see what is the min longest path and minDownDiameters
		for (int iRemoved = 0; iRemoved< totalTipsAmongDaughters && iRemoved<=paramK ; iRemoved++){
			boolean verb = iRemoved ==2;
			/*/==================*/
			Debugg.errln("  i= " + iRemoved + "  ------------ for node " + node);
			//==================*/
			boolean distributionFound  = firstDistribution(numTipsInEachDaughter, numRemovedFromEachDaughter, iRemoved, numDaughters);
			double minimumLongestPathForI =MesquiteDouble.unassigned;
			double minimumDiamForI =MesquiteDouble.unassigned;
			Bits.allFalse(removableTipsWithin);
			Bits.allFalse(removableTipsSpanMax);
			Bits.allFalse(removableTipsSpanSecond);

			//####################################################################################################
			//####################################### Cycling through DISTRIBUTIONS #######################################
			//#### For each distribution, find the minimum diameter and minimum longest path
			while (distributionFound){ //>>>>>>>>>>> look at all viable distributions of the i across the daughters

				double tallestPathForDist = 0;
				double secondTallestPathForDist = 0;

				/*/==================*/
				Debugg.errln("    dist+ " + IntegerArray.toString(numRemovedFromEachDaughter, numDaughters));
				//==================*/

				//####################################################################################################
				//####################################### Cycling through DAUGHTERS #######################################
				double maxDiamWithinDaughterForDistribution =MesquiteDouble.unassigned;
				//####  visit all the relatives, and add their contributions to minima and maxima for this distribution of removals
				for (int iDaughter = 0; iDaughter<numDaughters; iDaughter++) { // which relative is being looked at
					int daughterNode = daughters[iDaughter];
					boolean[] thisDaughterLongestPathRemovalSet = longestPathRemovalSets[daughters[iDaughter]][numRemovedFromEachDaughter[iDaughter]];
					if (numRemovedFromEachDaughter[iDaughter]==numTipsInEachDaughter[iDaughter]){ //if removing all, doesn't contribute to tallest path
						orBooleans(removableTipsSpanMax, downTips[daughterNode]);
						orBooleans(removableTipsWithin, downTips[daughterNode]); 
						replaceBooleans(longestPathRemovalSets[daughters[iDaughter]][downTipCount[daughterNode]], downTips[daughterNode]);
						replaceBooleans(diamRemovalSets[daughters[iDaughter]][downTipCount[daughterNode]], downTips[daughterNode]);
						
						errln(verb, "       ** daughter " + daughterNode );
						errln(verb, "       ** removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
						/*/==================*
						Debugg.errln("      >>>>>d " + daughters[iDaughter] + " ALL REMOVED  lpath " + Bits.toString(longestPathRemovalSets[daughters[iDaughter]][numRemovedFromEachDaughter[iDaughter]]) );
						Debugg.errln("        > removal set " + Bits.toString(downTips[daughterNode]));
						double daughterPathPlusStem = add(tree.getBranchLength(daughterNode, 0) , downMinLongestPathWithRemovals[daughterNode][numRemovedFromEachDaughter[iDaughter]]);
						Debugg.errln("        > daughterPlusStem " + daughterPathPlusStem);
						Debugg.errln("        > removableTipsWithin " + Bits.toString(removableTipsWithin) +  " removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
						//==================*/
					}
					else {

						//####=========LONGEST PATHS==========####
						//#### minimum of longest path upward given this number of removals
						double daughterPathPlusStem = add(tree.getBranchLength(daughterNode, 0) , downMinLongestPathWithRemovals[daughterNode][numRemovedFromEachDaughter[iDaughter]]);
						/*/==================*
						Debugg.errln("      >>>>>d " + daughters[iDaughter] + " nr " + numRemovedFromEachDaughter[iDaughter] + " " + Bits.toString(thisDaughterRemovalSet));
						Debugg.errln("       >> removableTipsWithin " + Bits.toString(removableTipsWithin) +  " removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
						//==================*/
						/*/==================*/
						errln(verb, "       ** daughter " + daughterNode );
						errln(verb, "       ** before: daughterPathPlusStem " + MesquiteDouble.toString4(daughterPathPlusStem) + " tallestPathForDist " + MesquiteDouble.toString4(tallestPathForDist)  + " secondTallestPathForDist " + MesquiteDouble.toString4(secondTallestPathForDist) );
						errln(verb, "       ** removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
						//==================*/
						if (daughterPathPlusStem>tallestPathForDist){ //new max path!
							if (tallestPathForDist == secondTallestPathForDist) //max and second max had been equal; move max into second
								orBooleans(removableTipsSpanSecond, removableTipsSpanMax); //add
							else 
								replaceBooleans(removableTipsSpanSecond, removableTipsSpanMax); //transfer
							replaceBooleans(removableTipsSpanMax, thisDaughterLongestPathRemovalSet); //replace
							secondTallestPathForDist = tallestPathForDist; //second longest path used later for diameters
							tallestPathForDist = daughterPathPlusStem;
						}
						else if (daughterPathPlusStem == tallestPathForDist) {  //same as longest!
							orBooleans(removableTipsSpanMax, thisDaughterLongestPathRemovalSet); //add
							secondTallestPathForDist = tallestPathForDist;
						}
						else if (daughterPathPlusStem>=secondTallestPathForDist){
							if (daughterPathPlusStem > secondTallestPathForDist){
								secondTallestPathForDist = daughterPathPlusStem;
								replaceBooleans(removableTipsSpanSecond, thisDaughterLongestPathRemovalSet); //transfer
							}
							else if (daughterPathPlusStem == secondTallestPathForDist){
								orBooleans(removableTipsSpanSecond, thisDaughterLongestPathRemovalSet); //transfer
							}
						}
						/*/==================*/
						errln(verb, "       ** after: daughterPathPlusStem " + MesquiteDouble.toString4(daughterPathPlusStem) + " tallestPathForDist " + MesquiteDouble.toString4(tallestPathForDist)  + " secondTallestPathForDist " + MesquiteDouble.toString4(secondTallestPathForDist) );
						errln(verb, "       ** removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
						//==================*/

						//####=========DIAMETERS==========####
						//#### Diameter can be either spanning between daughters (which will use the longest and second longest paths) or within one of the daughters
						//Here we are updating diameter within a daughter.
						double diamWithinDaughter =   downMinDiamWithRemovals[daughterNode][numRemovedFromEachDaughter[iDaughter]];
						/*/==================*/
						errln(verb, "       ** diamWithinDaughter " + MesquiteDouble.toString4(diamWithinDaughter) + " maxDiamWithinDaughterForDistribution " + MesquiteDouble.toString4(maxDiamWithinDaughterForDistribution) );
						errln(verb, "       ** diamRemovalSets for daughter (before) " + Bits.toString(diamRemovalSets[daughterNode][numRemovedFromEachDaughter[iDaughter]]) );
						errln(verb, "       ** thisDaughterLongestPathRemovalSet " + Bits.toString(thisDaughterLongestPathRemovalSet) );
						//==================*/
						/**/
						if (!MesquiteDouble.isCombinable(maxDiamWithinDaughterForDistribution) || diamWithinDaughter >= maxDiamWithinDaughterForDistribution){
							if (!MesquiteDouble.isCombinable(maxDiamWithinDaughterForDistribution) && diamWithinDaughter > maxDiamWithinDaughterForDistribution){
								errln(verb, "       **>> maxDiamWithinDaughterForDistribution " + MesquiteDouble.toString4(maxDiamWithinDaughterForDistribution) + " removableTipsWithin " + Bits.toString(removableTipsWithin));
								maxDiamWithinDaughterForDistribution = diamWithinDaughter;
								Bits.allFalse(removableTipsWithin);
							}
							orBooleans(removableTipsWithin, diamRemovalSets[daughterNode][numRemovedFromEachDaughter[iDaughter] ]);
						}

						/*/==================*/
						errln(verb, "       ** daughterWithin "  + MesquiteDouble.toString4(diamWithinDaughter)+ " " 
								+ MesquiteDouble.toString4(daughterPathPlusStem)+  " tallestPathForDist "  + MesquiteDouble.toString4(tallestPathForDist)+  " secondTallestPathForDist "  + MesquiteDouble.toString4(secondTallestPathForDist));
						errln(verb, "       ** num removed " + numRemovedFromEachDaughter[iDaughter]);
						errln(verb, "       ** removableTipsWithin " + Bits.toString(removableTipsWithin));
						//==================*/
					}
					
					
				} 
				//####################################### daughters #######################################

				/*/==================*/
				errln(verb, "      % longestSpan " + MesquiteDouble.toString4(tallestPathForDist +secondTallestPathForDist));
				errln(verb, "      % maxDiamWithinDaughterForDistribution " + MesquiteDouble.toString4(maxDiamWithinDaughterForDistribution));
				errln(verb, "      % tallestPathForDist " + MesquiteDouble.toString4(tallestPathForDist) +  " secondTallestPathForDist " + MesquiteDouble.toString4(secondTallestPathForDist));
				errln(verb, "      % removableTipsWithin " + Bits.toString(removableTipsWithin) +  " removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
				//==================*/

				//#### update minimum longest path if this distribution's is shorter
				//If this is a new minimum for this i, set longestPathRemovalSets[node][iRemoved][all tips] to true
				//If this is equal to a minimum for this i, add all tips to   longestPathRemovalSets[node][iRemoved]
				int pathway = 0;
				if (MesquiteDouble.isCombinable(tallestPathForDist)){
					if (!MesquiteDouble.isCombinable(minimumLongestPathForI) || tallestPathForDist <= minimumLongestPathForI){
						pathway = 1;
						if (!MesquiteDouble.isCombinable(minimumLongestPathForI) || tallestPathForDist < minimumLongestPathForI){
							minimumLongestPathForI = tallestPathForDist;
							//Bits.allFalse(longestPathRemovalSets[node][iRemoved]);
							for (int iDaughter = 0; iDaughter<numTaxa; iDaughter++){
								if (numRemovedFromEachDaughter[iDaughter]>0) {
									if (Bits.anyBitsOn(removableTipsSpanMax))
										replaceBooleans(longestPathRemovalSets[node][iRemoved], removableTipsSpanMax);
									else
										replaceBooleans(longestPathRemovalSets[node][iRemoved], removableTipsSpanSecond);
									//orBooleans(longestPathRemovalSets[node][iRemoved], removableTipsSpanSecond);
								}
								//		longestPathRemovalSets[node][iRemoved][jj] |= longestPathRemovalSets[daughters[iDaughter]][iRemoved][jj];
							}
							pathway = 2;
						}
						else for (int iDaughter = 0; iDaughter<numTaxa; iDaughter++){
							if (numRemovedFromEachDaughter[iDaughter]>0) {
								orBooleans(longestPathRemovalSets[node][iRemoved], removableTipsSpanMax);
								orBooleans(longestPathRemovalSets[node][iRemoved], removableTipsSpanSecond);
							}
							//		longestPathRemovalSets[node][iRemoved][jj] |= longestPathRemovalSets[daughters[iDaughter]][iRemoved][jj];
						}
					}
				}
				/*/==================*
				Debugg.errln("      pathway " + pathway + " longestPathRemovalSets " + Bits.toString(longestPathRemovalSets[node][iRemoved]));
				/*==================*/

				
				/* $$$$$$$$$$$$$$$
				 * This is the problem. If the diameter arises from the span, then the removable tips span Max and Second are in play.
				 * But, if it arises from within a daughter, then the removableTipsWithin need to be removed within. Outside, that's the puzzle. */
				double maxSpanningDaughters = 0;
				double distributionDiameter = 0;
				int fromSpan = 0; //0 = from within; 1 from both; 2 = from span
				if (tallestPathForDist>0 && secondTallestPathForDist > 0){//#### If there is a second longest max path, we can use it to find diameter spanning the relatives
					maxSpanningDaughters = secondTallestPathForDist + tallestPathForDist;
					if (!MesquiteDouble.isCombinable(maxDiamWithinDaughterForDistribution) || maxSpanningDaughters>maxDiamWithinDaughterForDistribution){
						fromSpan = 2;
						distributionDiameter = maxSpanningDaughters;
					}
					else if (maxSpanningDaughters==maxDiamWithinDaughterForDistribution){
						fromSpan = 1;
						distributionDiameter = maxSpanningDaughters;
					}
					else {
						fromSpan = 0;
						distributionDiameter = maxDiamWithinDaughterForDistribution;
					}
				}
				else {
					distributionDiameter = maxDiamWithinDaughterForDistribution;
					fromSpan = 0;
				}
				/*/==================*/
				errln(verb, "      ! tallestPathForDist " + tallestPathForDist + " secondTallestPathForDist " + secondTallestPathForDist);
				errln(verb, "      ! maxSpanningDaughters " + maxSpanningDaughters + " maximumDiamWithinDaughterForDistribution " + maxDiamWithinDaughterForDistribution);
				errln(verb, "      ! distributionDiameter " + distributionDiameter + " minimumDiamForI " + minimumDiamForI);
				errln(verb, "      ! removableTipsWithin " + Bits.toString(removableTipsWithin) +  " removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
				/*==================*/

				//#### What tips to record, if this is a smaller diameter from the iRemoved, depends on where the diameter came from
				//If the diameters is better because of second+max, remember two longest tips. removableTipsMax, removableTipsSecond
				//If better because of diam within, remember diamRemovalSets within removableTipsWithin

				//#### update minimum diameter if this distribution's is shorter
				//If this is a new minimum for this i, set diamRemovalSets[node][iRemoved][all tips] to true
				//If this is equal to a minimum for this i, add all tips to   diamRemovalSets[node][iRemoved]
				if (MesquiteDouble.isCombinable(distributionDiameter)){
					if (!MesquiteDouble.isCombinable(minimumDiamForI) || distributionDiameter <= minimumDiamForI){ //this is a worthy diameter
						if (!MesquiteDouble.isCombinable(minimumDiamForI) || distributionDiameter < minimumDiamForI){ //this is a new minimum
							minimumDiamForI = distributionDiameter;
							Bits.allFalse(diamRemovalSets[node][iRemoved]);
						}
						for (int iDaughter = 0; iDaughter<numTaxa; iDaughter++){
							//if (numRemovedFromEachDaughter[iDaughter]>0){
							if (fromSpan<=1) //fromWithin included
								orBooleans(diamRemovalSets[node][iRemoved], removableTipsWithin);
							if (fromSpan>=1){ //fromSpan included
								orBooleans(diamRemovalSets[node][iRemoved], removableTipsSpanMax);
								orBooleans(diamRemovalSets[node][iRemoved], removableTipsSpanSecond);
							}
							//}
						}
					}
				}
				/*/==================*/
				errln(verb, "      ! diamRemovalSets " + Bits.toString(diamRemovalSets[node][iRemoved]) + "      fromSpan " + fromSpan);
				/*==================*/

				//#### get next distribution to examine
				distributionFound = nextDistribution(numTipsInEachDaughter, numRemovedFromEachDaughter, iRemoved, numDaughters);

			} 
			//###########################################Distributions#########################################################
			//####################################################################################################
			//Done all distributions for this number of removals

			//#### Now find minimum diameter for iRemoved by the maximum of the two ways to do it, either within a relative or spanning multiple relatives
			downMinLongestPathWithRemovals[node][iRemoved] = minimumLongestPathForI; // + branchLengthContribution;
			downMinDiamWithRemovals[node][iRemoved] = minimumDiamForI; // + branchLengthContribution;

			/*/==================*/
			errln(verb, "    After all distributions:::");
			//	Debugg.errln("    removableTipsWithin " + Bits.toString(removableTipsWithin) +  " removableTipsSpanMax " + Bits.toString(removableTipsSpanMax)  + " removableTipsSpanSecond " + Bits.toString(removableTipsSpanSecond) );
			errln(verb, "    longestPathRemovalSets " + Bits.toString(longestPathRemovalSets[node][iRemoved]));
			errln(verb, "    downMinLongestPathWith " + iRemoved + " removals " +  MesquiteDouble.toString(downMinLongestPathWithRemovals[node][iRemoved]));
			errln(verb, "    downMinDiamWith " + iRemoved + " removals " +  MesquiteDouble.toString(downMinDiamWithRemovals[node][iRemoved]));
			//==================*/
		}
		//############################################ i Removed ###############################################
		//####################################################################################################
		//####################################################################################################
		/*/==================*
		Debugg.errln("  minDDC == " + DoubleArray.toString(downMinFurthestPathWithRemovals[node]));
		//==================*/
	}
	
	void errln(boolean write, String s){
		if (write)
			Debugg.errln(s);
	}
	/*.................................................................................................................*/
	void downPassDiameters(Tree tree, int node){
		DoubleArray.zeroArray(downMinLongestPathWithRemovals[node]);
		DoubleArray.zeroArray(downMinDiamWithRemovals[node]);
		if (tree.nodeIsTerminal(node)){ //at terminal nodes, we just allow a single contributor
			downTips[node][tree.taxonNumberOfNode(node)] = true;
			downTipCount[node] = 1;
			longestPathRemovalSets[node][1][tree.taxonNumberOfNode(node)] = true;
			diamRemovalSets[node][1][tree.taxonNumberOfNode(node)] = true;
			//minDownDiameterWithRemovals[node][1] = tree.getBranchLength(node, 0);
			return;
		}

		downTipCount[node] = 0;
		Bits.allFalse(downTips[node]);

		//First, go through all the daughters and do broader recursion, and count tips. Don't do the minDiam calculations because allocation of removables is easier by recursion, done later
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			downPassDiameters(tree, daughter);
			downTipCount[node] += downTipCount[daughter];
			for (int i = 0; i< numTaxa; i++)
				downTips[node][i] = downTips[node][i] || downTips[daughter][i];
		}
		int totalTipsAmongRelatives = downTipCount[node];
		int numRelatives = tree.numberOfDaughtersOfNode(node);
		daughters = tree.daughtersOfNode(node, daughters);
		IntegerArray.zeroArray(numTipsInEachDaughter); 
		for (int id = 0; id<numRelatives; id++) 
			numTipsInEachDaughter[id] = downTipCount[daughters[id]];

		assessRemovalsAmongDaughters(tree, node, numRelatives, totalTipsAmongRelatives);

	}
	/*.................................................................................................................*/

	/*.................................................................................................................*/
	void reportDown(Tree tree, int node){
		if (tree.nodeIsTerminal(node)){ //at terminal nodes, we just allow a single contributor
			Debugg.err("n.");
		}
		else
			Debugg.err("n");
		Debugg.errln(node + " " + Bits.toString(downTips[node]) + " #v " + downTipCount[node]);
		Debugg.errln(" +v furthest " + DoubleArray.toString(downMinLongestPathWithRemovals[node]));
		Debugg.errln(" +v diam " + DoubleArray.toString(downMinDiamWithRemovals[node]));

		//First, go through all the daughters and do broader recursion, and count tips. Don't do the minDiam calculations because allocation of removables is easier by recursion, done later
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			reportDown(tree, daughter);
		}
	}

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

		for (int jTree=0; jTree<trees.size(); jTree++){
			Tree tree = trees.getTree(jTree);
			int nTerminals = tree.numberOfTerminalsInClade(tree.getRoot());
			paramK = getK(nTerminals);
			resetMemory(numTaxa, numNodeSpaces, numTrees);
			/*First, collect information for every branch: diameter contributed by parts above and below the branch.
			 * downDiamContribution is the contribution that would be added were the clade above included with the remaining (lower) part of the tree. 
			 * This is the longest path to a tip in the clade, including this branch. Similarly upDiamContribution is that for the unclade below.
			 * */
			//	Debugg.errln("=========DOWN TREE " + jTree + "========== " + tree.writeTree());
			downPassDiameters(tree, tree.getRoot());
			Debugg.errln(" +v diam " + DoubleArray.toString(downMinDiamWithRemovals[tree.getRoot()]));

			Debugg.errln(" longest paths ");
			for (int iRemoved = 0; iRemoved<paramK; iRemoved++)
				Debugg.errln(" +i " + iRemoved + " " + Bits.toString(longestPathRemovalSets[tree.getRoot()][iRemoved]));
			Debugg.errln(" diameters ");
			for (int iRemoved = 0; iRemoved<paramK; iRemoved++)
				Debugg.errln(" +i " + iRemoved + " " + Bits.toString(diamRemovalSets[tree.getRoot()][iRemoved]));
			//	reportDown(tree, tree.getRoot());
			//	Debugg.errln("=========UP==========");
			//	upPassDiameters(tree, tree.getRoot());
			//	reportUp(tree, tree.getRoot());
			//	Debugg.errln("===================");

			if (false){

				/*Now calculate min diameters at each number of tips removed. This goes through the tree, and sees each branch either as an 
				 * opportunity to snip out the clade above (thus removing m tips, and getting recorded under that i=m) or to snip out the unclade
				 * below (thus removing n-m tips, and getting recorded under i = n-m) */
				for (int jj = 0; jj<numTaxa; jj++){
					di[jj] = MesquiteDouble.unassigned;
					for (int jN = 0; jN<numNodeSpaces; jN++)
						Bits.allFalse(diamRemovalSets[jN][jj]);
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

				/* deltaVis have been found. Now calculate max deltaVi for each of the tips * */
				for (int iTip = 0; iTip<numTaxa; iTip++){
					//look at all vis involving taxon iTip
					double maxDelta = MesquiteDouble.unassigned;
					for (int i = 1; i <= paramK; i++){ //different removal amounts
						if (diamRemovalSets[0][i][iTip]){ // tip is in this removal set
							if (!MesquiteDouble.isCombinable(maxDelta) || deltaVi[i] > maxDelta) {
								maxDelta = deltaVi[i] ;
								iGuiltyEachTaxon[iTip] = i;
							}
						}
					}
					maxDeltaVi[iTip][jTree] = maxDelta;
				}
				//reportMemory
			}
		}
		if (true)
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
		}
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
