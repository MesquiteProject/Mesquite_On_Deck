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
	double[][] downMinFurthestPathWithRemovals; //contribution of clade above node to diameter (called down because used in downPass)
	double[][] upMinFurthestPathWithRemovals; //contribution of unclade below node to diameter (called up because used in upPass)
	double[][] downMinDiamWithRemovals; //diam of clade above node to diameter (called down because used in downPass)
	double[][] upMinDiamWithRemovals; //diam of unclade below node to diameter (called up because used in upPass)
	int[] downTipCount; //count of total tips in each clade
	int[] upTipCount;//count of total tips in each unclade
	boolean[][] downTips; //set of tips in each clade
	boolean[][] upTips;//set of tips in each unclade
	int[] relatives; //sisters or daughter nodes, reusable to save memory
	int[] numRemovedFromEachRelative; //distribution among 
	int[] numTipsInEachRelative; //distribution among 
	double[] di; //records min diam for each removal amount, from i = 1 to i = n-2
	boolean[][][] diRemovalSets; //records, for each node, for each removal amount, the taxa in the most shrinking set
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
			relatives = new int[numTaxa];
			numRemovedFromEachRelative = new int[numTaxa];
			numTipsInEachRelative = new int[numTaxa];
		}
		else {
			DoubleArray.deassignArray(di);
			for (int jj = 0; jj<numTaxa; jj++) {
				Bits.allFalse(outliers[jj]);
			}
			DoubleArray.zeroArray(vi);
			DoubleArray.zeroArray(deltaVi);
			IntegerArray.zeroArray(iGuiltyEachTaxon);
			IntegerArray.zeroArray(relatives);
			IntegerArray.zeroArray(numRemovedFromEachRelative);
			IntegerArray.zeroArray(numTipsInEachRelative);

		}
		if (di == null || di.length != numTaxa+1 || downMinFurthestPathWithRemovals == null || numNodeSpaces> downMinFurthestPathWithRemovals.length){  //just in case need to expand
			downMinFurthestPathWithRemovals = new double[numNodeSpaces][numTaxa]; //contribution of clade above node to diameter (called down because used in downPass)
			upMinFurthestPathWithRemovals = new double[numNodeSpaces][numTaxa]; //contribution of unclade below node to diameter (called up because used in upPass)
			downMinDiamWithRemovals = new double[numNodeSpaces][numTaxa]; //diam of clade above node to diameter (called down because used in downPass)
			upMinDiamWithRemovals = new double[numNodeSpaces][numTaxa]; //diam of unclade below node to diameter (called up because used in upPass)
			downTipCount = new int[numNodeSpaces]; //count of total tips in each clade
			upTipCount = new int[numNodeSpaces];//count of total tips in each unclade
			downTips = new boolean[numNodeSpaces][numTaxa]; //set of tips in each clade
			upTips =  new boolean[numNodeSpaces][numTaxa];//set of tips in each unclade
			diRemovalSets = new boolean[numNodeSpaces][numTaxa+1][numTaxa]; //records, for each removal amount, the taxa in the most shrinking set
		}
		else {
			IntegerArray.zeroArray(downTipCount);
			IntegerArray.zeroArray(upTipCount);
			for (int jj = 0; jj<numNodeSpaces; jj++){
				DoubleArray.deassignArray(downMinFurthestPathWithRemovals[jj]);
				DoubleArray.deassignArray(upMinFurthestPathWithRemovals[jj]);
				DoubleArray.zeroArray(downMinDiamWithRemovals[jj]);
				DoubleArray.zeroArray(upMinDiamWithRemovals[jj]);
				for (int jT = 0; jT<numTaxa; jT++)
					Bits.allFalse(diRemovalSets[jj][jT]);
				Bits.allFalse(downTips[jj]);
				Bits.allFalse(upTips[jj]);
			}
		}

	}

	void reportMemory(int jTree){
		if (verbose){
			Debugg.errln("tree " + jTree + " =============");
			Debugg.errln("         downDiamContrib " + Double2DArray.toString(downMinFurthestPathWithRemovals));
			Debugg.errln("         upDiamContrib " + Double2DArray.toString(upMinFurthestPathWithRemovals));
			Debugg.errln("         downDiam " + Double2DArray.toString(downMinDiamWithRemovals));
			Debugg.errln("         upDiam " + Double2DArray.toString(upMinDiamWithRemovals));
			Debugg.errln("         downTipCount " + IntegerArray.toString(downTipCount));
			Debugg.errln("         upTipCount " + IntegerArray.toString(upTipCount));
			Debugg.errln("         minDiams (di) " + DoubleArray.toString(di));
			Debugg.errln("         vi ratios " + DoubleArray.toString(vi));
			Debugg.errln("         deltaVs " + DoubleArray.toString(deltaVi));
			/*Debugg.errln("         removal set 0 " + Bits.toString(diRemovalSets[0]));
			Debugg.errln("         removal set 1 " + Bits.toString(diRemovalSets[1]));
			Debugg.errln("         removal set 2 " + Bits.toString(diRemovalSets[2]));
			Debugg.errln("         removal set 3 " + Bits.toString(diRemovalSets[3]));
			Debugg.errln("         removal set 4 " + Bits.toString(diRemovalSets[4]));
			Debugg.errln("         removal set 5 " + Bits.toString(diRemovalSets[5]));
	*/
			//Debugg.errln("         maxDeltas " + DoubleArray.toString(maxDeltaVi[jTree]));
		}
	}
	double add(double d1, double d2){
		if (!MesquiteDouble.isCombinable(d1) || !MesquiteDouble.isCombinable(d2))
			return MesquiteDouble.unassigned;
		return d1+d2;
	}
	double subtract(double d1, double d2){
		if (!MesquiteDouble.isCombinable(d1) || !MesquiteDouble.isCombinable(d2))
			return MesquiteDouble.unassigned;
		return d1-d2;
	}
	/*.................................................................................................................*/


	double minDiamContribOfSiblings(Tree tree, int daughter, int butNotThisDaughter, int iN){
		//None left to count
		if (iN == 0)
			return MesquiteDouble.unassigned;
		//Are there enough opportunities for removals among remaining siblings?
		int remainingTips = 0;
		for (int d = daughter; tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			if (d != butNotThisDaughter)
				remainingTips += downTipCount[d];
		if (remainingTips < iN)
			return MesquiteDouble.unassigned;

		int nextSister =tree.nextSisterOfNode(daughter);
		while (nextSister == butNotThisDaughter && tree.nodeExists(nextSister))
			nextSister =tree.nextSisterOfNode(nextSister);
		if (!tree.nodeExists(nextSister)){ //There is no sister, so all of the remaining burden is on me
			return downMinFurthestPathWithRemovals[daughter][iN];
		}
		double minDiam = MesquiteDouble.unassigned;
		for (int iD= 0; iD<=iN; iD++){  //let's divide the iN in different amounts
			double minThisDaughter = downMinFurthestPathWithRemovals[daughter][iD];
			if (MesquiteDouble.isCombinable(minThisDaughter) && tree.nodeExists(nextSister)) {
				double minRemainingSibs = minDiamContribOfSiblings(tree, nextSister, butNotThisDaughter, iN - iD);
				if (MesquiteDouble.isCombinable(minRemainingSibs)){
					if (minRemainingSibs + minThisDaughter < minDiam)
						minDiam = minRemainingSibs + minThisDaughter;
				}
			}
		}
		return minDiam;
	}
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
	/*
	 * 		boolean firstfound  = firstDistribution(available, fill, 3, 2);
		while (nextDistribution(available, fill, 5, 2)){
		}
	 */
	
	void assessRemovalsAmongRelatives(boolean isDownPass, Tree tree, int node, int numRelatives, int totalTipsAmongRelatives){
		//#### NOTE: arrays relatives, numTipsInEachRelative, numRemovedFromEachRelative are already set in the downpass or uppass that calls this. Not thread safe!
		int mother = tree.motherOfNode(node); //used to detect if relative is the mother; only for upPass.
		if (node == 6 && !isDownPass)
			Debugg.errln("up relatives of 6 " + IntegerArray.toString(relatives));

		//#### Now, for each number of removable tips (i) in this clade, see what is the minDownDiameters
		for (int iRemoved = 0; iRemoved< totalTipsAmongRelatives && iRemoved<=paramK ; iRemoved++){
			/*/==================*
			Debugg.errln("  i= " + iRemoved + "  ------------ ");
			//==================*/
			boolean distributionFound  = firstDistribution(numTipsInEachRelative, numRemovedFromEachRelative, iRemoved, numRelatives);
			double minimumLongestPathForI =MesquiteDouble.unassigned;
			double minimumDiamSpanningForI =MesquiteDouble.unassigned;
			double minimumDiamWithinRelativeForI =MesquiteDouble.unassigned;
			while (distributionFound){ //look at all viable distributins of the i across the daughters
				double maxPath = 0;
				double secondMaxPath = 0;
				/*/==================*
				Debugg.errln("    dist+ " + IntegerArray.toString(numRemovedFromEachRelative));
				//==================*/
				
				//####  visit all the relatives, and add their contributions to minima and maxima for this distribution of removals
				for (int iRelative = 0; iRelative<numRelatives; iRelative++) { 
					if (numRemovedFromEachRelative[iRelative]<numTipsInEachRelative[iRelative]){ //not removing all for this relative; if removing all, doesn't contribute
						//####  have all other relatives been removed entirely? i.e. # removed from others = total number others 
						boolean allOtherRelativesRemovedEntirely = iRemoved - numRemovedFromEachRelative[iRelative]== totalTipsAmongRelatives - numTipsInEachRelative[iRelative];
						int relative = relatives[iRelative];
						double relativesPathWithRemovals = 0;
						double stemAdditionForAuntUp = 0;
						if (relative == mother && tree.motherOfNode(mother)== tree.getRoot() && !tree.nodeIsPolytomous(tree.getRoot())){
							//#### if upMin coming from daughter of root, and root is dichotomous,, the stem of the sister needs to be added as if length wraps around the root
							int aunt = tree.singleSisterOfNode(mother);
							if (aunt>0)
								stemAdditionForAuntUp = tree.getBranchLength(aunt, 0);
						}
						
						//#### minimum of longest path upward given this number of removals
						if (relative != mother)
							relativesPathWithRemovals = downMinFurthestPathWithRemovals[relative][numRemovedFromEachRelative[iRelative]];
						else {
							relativesPathWithRemovals = upMinFurthestPathWithRemovals[relative][numRemovedFromEachRelative[iRelative]];
						}
						
						double relativePlusStem = add(tree.getBranchLength(relative, 0) + stemAdditionForAuntUp, relativesPathWithRemovals);
						
						if (relativePlusStem>maxPath){
							secondMaxPath = maxPath; //second longest path used later for diameters
							maxPath = relativePlusStem;
						}
						else if (relativePlusStem == maxPath)
							secondMaxPath = maxPath;
						else if (relativePlusStem > secondMaxPath)
							secondMaxPath = relativePlusStem;
						maxPath = MesquiteDouble.maximum(maxPath, relativePlusStem);
						
						//#### for minimum of diameters, can be counted either as spanning between relatives (which will use the longest and second longest paths) or as within one of the relatives (if all other relatives removed)
						//Here we are updating diameter within a relative. Do so only if all other relatives entirely removed, i.e. # removed from others = total number others 
						if (allOtherRelativesRemovedEntirely){
							if (relative != mother)
								minimumDiamWithinRelativeForI = MesquiteDouble.minimum(minimumDiamWithinRelativeForI, downMinDiamWithRemovals[relative][numRemovedFromEachRelative[iRelative]]);
							else
								minimumDiamWithinRelativeForI = MesquiteDouble.minimum(minimumDiamWithinRelativeForI, upMinDiamWithRemovals[relative][numRemovedFromEachRelative[iRelative]]);
						}
						/*/==================*
						Debugg.errln("      relative " + relative +  " "  + MesquiteDouble.toString4(daughterDiamWithRemovals)+ " " 
								+ MesquiteDouble.toString4(daughterPlusStem)+  " maxP "  + MesquiteDouble.toString4(maxPath)+  " secMaxp "  + MesquiteDouble.toString4(secondMaxPath));
						//==================*/
					}
				}
				/*/==================*
				Debugg.errln("      maxPath " + MesquiteDouble.toString4(maxPath) +  " secondMaxPath " + MesquiteDouble.toString4(secondMaxPath));
				Debugg.errln("      minSpaningDiam " + MesquiteDouble.toString4(secondMaxPath + maxPath) + " minDiam within " + MesquiteDouble.toString4(minimumDiamWithinDaughterForI));
				//==================*/
				
				//#### update minimum longest path if this distribution's is shorter
				minimumLongestPathForI = MesquiteDouble.minimum(minimumLongestPathForI, maxPath);
				
				//#### If there is a second longest max path, we can use it to find diameter spanning the relatives
				if (secondMaxPath > 0) 
					minimumDiamSpanningForI = MesquiteDouble.minimum(minimumDiamSpanningForI, secondMaxPath + maxPath);
				
				//#### get next distribution to examine
				distributionFound = nextDistribution(numTipsInEachRelative, numRemovedFromEachRelative, iRemoved, numRelatives);
			}
			//Done all distributions for this number of removals
			
			//#### Now find minimum diameter for iRemoved by the minimum of the two ways to do it, either within a relative or spanning multiple relatives
			double minimumDiamForI = minimumDiamSpanningForI;
			if (iRemoved > 0)
				minimumDiamForI =  MesquiteDouble.minimum(minimumDiamWithinRelativeForI, minimumDiamForI); 
			if (isDownPass){
				downMinFurthestPathWithRemovals[node][iRemoved] = minimumLongestPathForI; // + branchLengthContribution;
				downMinDiamWithRemovals[node][iRemoved] = minimumDiamForI; // + branchLengthContribution;
			}
			else {
				upMinFurthestPathWithRemovals[node][iRemoved] = minimumLongestPathForI; // + branchLengthContribution;
				upMinDiamWithRemovals[node][iRemoved] = minimumDiamForI; // + branchLengthContribution;
			}
			/*/==================*
			Debugg.errln("    downMinFurthestPathWith " + iRemoved + " removals " +  MesquiteDouble.toString(downMinFurthestPathWithRemovals[node][iRemoved]));
			Debugg.errln("    downMinDiamWith " + iRemoved + " removals " +  MesquiteDouble.toString(downMinDiamWithRemovals[node][iRemoved]));
			//==================*/
		}
		/*/==================*
		Debugg.errln("  minDDC == " + DoubleArray.toString(downMinFurthestPathWithRemovals[node]));
		//==================*/
	}
	/*.................................................................................................................*/
	void downPassDiameters(Tree tree, int node){
		DoubleArray.zeroArray(downMinFurthestPathWithRemovals[node]);
		DoubleArray.zeroArray(downMinDiamWithRemovals[node]);
		if (tree.nodeIsTerminal(node)){ //at terminal nodes, we just allow a single contributor
			downTips[node][tree.taxonNumberOfNode(node)] = true;
			downTipCount[node] = 1;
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
		relatives = tree.daughtersOfNode(node, relatives);
		IntegerArray.zeroArray(numTipsInEachRelative); 
		for (int id = 0; id<numRelatives; id++) 
			numTipsInEachRelative[id] = downTipCount[relatives[id]];

		assessRemovalsAmongRelatives(true, tree, node, numRelatives, totalTipsAmongRelatives);
	
	}
	/*.................................................................................................................*/
	void upPassDiameters(Tree tree, int node){
		DoubleArray.zeroArray(upMinFurthestPathWithRemovals[node]);
		DoubleArray.zeroArray(upMinDiamWithRemovals[node]);
		if (tree.getRoot() != node){//accumulate from ancestor & sisters

			//if this is just above root, and root is dichotomous, just pull from sister
			if (tree.getRoot() == tree.motherOfNode(node) && !tree.nodeIsPolytomous(tree.getRoot())){
				int sister = tree.singleSisterOfNode(node);
				if (sister != 0){ //This is the single sister of the node
					for (int i = 0; i<paramK; i++) 
						upMinFurthestPathWithRemovals[node][i] = downMinFurthestPathWithRemovals[sister][i];
					upTipCount[node] = downTipCount[sister];
					upMinDiamWithRemovals[node] = downMinDiamWithRemovals[sister];
					for (int i = 0; i< numTaxa; i++)
						upTips[node][i] = downTips[sister][i];
				}

			}
			else {	//Otherwise this node is above the root
				//First, count tips
				upTipCount[node] = upTipCount[tree.motherOfNode(node)];
				for (int i = 0; i< numTaxa; i++)
					upTips[node][i] =upTips[tree.motherOfNode(node)][i];
				for (int d = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) { //accumulate from sisters
					if (d!=node) {
						upTipCount[node] += downTipCount[d];
						for (int i = 0; i< numTaxa; i++)
							upTips[node][i] = upTips[node][i] || downTips[d][i];
					}
				}
				int totalTipsAmongRelatives = upTipCount[node];
				int numRelatives = tree.numberOfDaughtersOfNode(tree.motherOfNode(node));
				int numSisters = numRelatives-1;
				int mother = tree.motherOfNode(node);
				relatives = tree.sistersOfNode(node, relatives);	
				relatives[numSisters] = mother;
				IntegerArray.zeroArray(numTipsInEachRelative); 

				for (int id = 0; id<numSisters; id++) 
					numTipsInEachRelative[id] = downTipCount[relatives[id]];
				numTipsInEachRelative[numSisters] = upTipCount[mother];
				assessRemovalsAmongRelatives(false, tree, node, numRelatives, totalTipsAmongRelatives);
			}
		}
		else {  //if the root, zero its upstorage
			DoubleArray.zeroArray(upMinDiamWithRemovals[node]);
			DoubleArray.deassignArray(upMinFurthestPathWithRemovals[node]);
			Bits.allFalse(upTips[node]);
		}

		//Continue on the up pass
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			upPassDiameters(tree, daughter);
		}
	}
	/*.................................................................................................................*
	void assessMinDiamsWithRemovals(Tree tree, int node){
		if (node != tree.getRoot()){
			double diamAbove = downMinDiamWithRemovals[node][0];
			double diamBelow = upMinDiamWithRemovals[node][0];
			int numTipsAbove = downTipCount[node];
			int numTipsBelow = upTipCount[node];
			if (!MesquiteDouble.isCombinable( di[numTipsAbove]) || di[numTipsAbove] > diamBelow){ 
				di[numTipsAbove] = diamBelow;
				diRemovalSets[numTipsAbove] = downTips[node];
			}
			else if (di[numTipsAbove] == diamBelow){
				Bits.unionInto(diRemovalSets[numTipsAbove], downTips[node]);
			}
			if (!MesquiteDouble.isCombinable( di[numTipsBelow]) || di[numTipsBelow] > diamAbove) {
				di[numTipsBelow] = diamAbove;
				diRemovalSets[numTipsBelow] = upTips[node];
			}
			else
				Bits.unionInto(diRemovalSets[numTipsBelow], upTips[node]);

		}
		else {
			di[0] = downMinDiamWithRemovals[node][0];
		}

		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			assessMinDiamsWithRemovals(tree, daughter);
		}
	}
	/*.................................................................................................................*/
	void reportDown(Tree tree, int node){
		if (tree.nodeIsTerminal(node)){ //at terminal nodes, we just allow a single contributor
			Debugg.err("n.");
		}
		else
			Debugg.err("n");
		Debugg.errln(node + " " + Bits.toString(downTips[node]) + " #v " + downTipCount[node]);
		Debugg.errln(" +v furthest " + DoubleArray.toString(downMinFurthestPathWithRemovals[node]));
		Debugg.errln(" +v diam " + DoubleArray.toString(downMinDiamWithRemovals[node]));

		//First, go through all the daughters and do broader recursion, and count tips. Don't do the minDiam calculations because allocation of removables is easier by recursion, done later
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			reportDown(tree, daughter);
		}
	}
	/*.................................................................................................................*/
	void reportUp(Tree tree, int node){

		//First, go through all the daughters and do broader recursion, and count tips. Don't do the minDiam calculations because allocation of removables is easier by recursion, done later
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			reportUp(tree, daughter);
		}
		if (tree.nodeIsTerminal(node)){ //at terminal nodes, we just allow a single contributor
			Debugg.err("n.");
		}
		else
			Debugg.err("n");
		Debugg.errln(node + " " + Bits.toString(upTips[node]) + " #^ " + upTipCount[node]);
		Debugg.errln(" +^ furthest " + DoubleArray.toString(upMinFurthestPathWithRemovals[node]));
		Debugg.errln(" +^ diam " + DoubleArray.toString(upMinDiamWithRemovals[node]));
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
			Debugg.errln("=========DOWN TREE " + jTree + "========== " + tree.writeTree());
			downPassDiameters(tree, tree.getRoot());
			reportDown(tree, tree.getRoot());
			Debugg.errln("=========UP==========");
			upPassDiameters(tree, tree.getRoot());
			reportUp(tree, tree.getRoot());
			Debugg.errln("===================");

			if (false){

				/*Now calculate min diameters at each number of tips removed. This goes through the tree, and sees each branch either as an 
				 * opportunity to snip out the clade above (thus removing m tips, and getting recorded under that i=m) or to snip out the unclade
				 * below (thus removing n-m tips, and getting recorded under i = n-m) */
				for (int jj = 0; jj<numTaxa; jj++){
					di[jj] = MesquiteDouble.unassigned;
					for (int jN = 0; jN<numNodeSpaces; jN++)
						Bits.allFalse(diRemovalSets[jN][jj]);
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
						if (diRemovalSets[0][i][iTip]){ // tip is in this removal set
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
