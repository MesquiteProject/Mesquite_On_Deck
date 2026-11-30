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

import java.awt.Color;

import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.Integer2DArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.Short2DArray;
import mesquite.lib.ShortArray;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.ui.ColorDistribution;

/*====================================*/
public class SogaUtil {
	
	public static MesquiteTree cloneCompact(Tree tree){
		Taxa taxa = tree.getTaxa();
		MesquiteTree cloneTree = new MesquiteTree(taxa, taxa.getNumTaxa(), taxa.getNumTaxa()*2 + 10 , taxa.getVersionNumber());
		cloneTree.readTree(tree.writeTree());
		cloneTree.setName(tree.getName());
		return cloneTree;
	}

	/*======================================================*/
	/* This section reroots a base tree to match a target tree so as to minimize the sum of mrca clade sizes of taxon pairs.
	 * If, in the base rooted tree, the size of the clade of the MRCA of a taxon pair i and k has size Bik, and in the target rooted tree it's Tik
	 * then the TPCSS (taxon pair clade size sum) metric is the sum for all pairs i and k of abs(Bik - Tik).
	 * The node(s) in the base tree that minimize the STPCS, when the base tree is rerooted there, are considered best rootings.
	 * 
	 * This also offers an unrooted tree to tree metric that may be less sensitive than shared partitions to a single taxon moving broadly.
	 * */

	static short pairAlreadyFoundDescendants(Tree tree, int node, short[][][] taxonPairCladeSizesDown, int i, int k){
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			if (taxonPairCladeSizesDown[daughter][i][k]>0)
				return taxonPairCladeSizesDown[daughter][i][k];
		}
		return 0;
	}
	static short pairAlreadyFoundRelatives(Tree tree, int node, short[][][] taxonPairCladeSizesDown, short[][][] taxonPairCladeSizesUp, int i, int k){
		for (int sister = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(sister); sister = tree.nextSisterOfNode(sister)) {
			if (sister != node){
				if (taxonPairCladeSizesDown[sister][i][k]>0)
					return taxonPairCladeSizesDown[sister][i][k];
			}
		}
		if (node != tree.getRoot()){ 
			int mother = tree.motherOfNode(node);
			if (taxonPairCladeSizesUp[mother][i][k]>0)
				return taxonPairCladeSizesUp[mother][i][k];
		}
		return 0;
	}
	/*.............................................................................................................*/
	static void taxonPairsDownPass(Tree tree, int node, int[] cladeSizeDown, boolean[][] taxonPresenceDown, short[][][] taxonPairCladeSizesDown){
		if (tree.nodeIsTerminal(node)){
			int taxon = tree.taxonNumberOfNode(node);
			taxonPresenceDown[node][taxon] = true;
			taxonPairCladeSizesDown[node][taxon][taxon]=1;
			cladeSizeDown[node] = 1;
		}
		else  {
			Bits.allFalse(taxonPresenceDown[node]); //just in case somewhat forgot to zero it in advance
			ShortArray.zeroArray(taxonPairCladeSizesDown[node]); //just in case somewhat forgot to zero it in advance
			cladeSizeDown[node] = 0;
			for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
				taxonPairsDownPass(tree, daughter, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);
				cladeSizeDown[node] +=  cladeSizeDown[daughter];
				Bits.unionInto(taxonPresenceDown[node], taxonPresenceDown[daughter]);
			}
			//taxonPairCladeSizesDown is at each node, the clade size attributed to the mrca of ti and tk in the downpass.
			//A pair colliding here for the first time will be visible by (1) both pairs being present and (2) taxonPairCladeSizesDown being zero for all of the descendents. 
			int numTaxa = tree.getTaxa().getNumTaxa();
			for (int i = 0; i< numTaxa; i++){
				if (taxonPresenceDown[node][i]) //ti is present
					for (int k = 0; k < numTaxa; k++){  //USE TRIANGLE INSTEAD
						if (taxonPresenceDown[node][k]){ //tk is present
							//both ti and tk are present. 
							short cS = pairAlreadyFoundDescendants(tree, node, taxonPairCladeSizesDown, i, k);
							if (cS == 0)
								cS = (short)cladeSizeDown[node];
							taxonPairCladeSizesDown[node][i][k] = cS;

						}
					}
			}
		}
	}

	/*.............................................................................................................*/
	static void taxonPairsUpPass(Tree tree, int node, int[] cladeSizeUp, boolean[][] taxonPresenceUp, short[][][] taxonPairCladeSizesUp, int[] cladeSizeDown, boolean[][] taxonPresenceDown, short[][][] taxonPairCladeSizesDown){
		Bits.allFalse(taxonPresenceUp[node]); //just in case somewhat forgot to zero it in advance
		ShortArray.zeroArray(taxonPairCladeSizesUp[node]); //just in case somewhat forgot to zero it in advance
		cladeSizeUp[node] = 0;
		// accumulate down information from sisters
		for (int sister = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(sister); sister = tree.nextSisterOfNode(sister)) {
			if (sister != node){
				cladeSizeUp[node] += cladeSizeDown[sister];
				Bits.unionInto(taxonPresenceUp[node], taxonPresenceDown[sister]);
			}
		}

		//get up information from ancestor
		if (node != tree.getRoot()){ 
			int mother = tree.motherOfNode(node);
			if (mother!=tree.getRoot()) {
				cladeSizeUp[node] += cladeSizeUp[mother];
				Bits.unionInto(taxonPresenceUp[node], taxonPresenceUp[mother]);
			}
		}
		//taxonPairCladeSizesUp is at each node, the unclade size attributed to the mrca of ti and tk in the uppass.
		//A pair colliding here for the first time will be visible by (1) both pairs being present and (2) taxonPairCladeSizesUp being zero for all of the relatives. 
		int numTaxa = tree.getTaxa().getNumTaxa();
		for (int i = 0; i< numTaxa; i++){
			if (taxonPresenceUp[node][i]) //ti is present
				for (int k = 0; k < numTaxa; k++){  //USE TRIANGLE INSTEAD
					if (taxonPresenceUp[node][k]){ //tk is present
						//both ti and tk are present. 
						short cS = pairAlreadyFoundRelatives(tree, node, taxonPairCladeSizesDown, taxonPairCladeSizesUp, i, k);
						//if (node == 10) Debugg.errln("cS up " + cS);
						if (cS == 0)
							cS = (short)cladeSizeUp[node];
						taxonPairCladeSizesUp[node][i][k] = cS;

					}
				}
		}

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			taxonPairsUpPass(tree, d, cladeSizeUp, taxonPresenceUp, taxonPairCladeSizesUp, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);

	}

	static boolean[] findBestRerootings(Tree baseTree, short[][][] taxonPairCladeSizesDownBASE, short[][][] taxonPairCladeSizesUpBASE, short[][] taxonPairCladeSizesDownTARGET, MesquiteInteger score){
		//TARGET is just down at root
		int bestCount = MesquiteInteger.unassigned;
		boolean[] bestNodes = new boolean[baseTree.getNumNodeSpaces()];
		int numTaxaInBase = baseTree.numberOfTerminalsInClade(baseTree.getRoot());
		int numTaxa = baseTree.getTaxa().getNumTaxa();

		int rerootNode = baseTree.getRoot();
		while (rerootNode>0){  
			int sumDifferencesMRCACladeSizes = 0;
			for (int i = 0; i< numTaxa; i++){
				for (int k = 0; k < numTaxa; k++){  //USE TRIANGLE INSTEAD
					int cladeSizeIKBASE = 0;
					if (taxonPairCladeSizesDownBASE[rerootNode][i][k]>0)
						cladeSizeIKBASE = taxonPairCladeSizesDownBASE[rerootNode][i][k];
					else if (taxonPairCladeSizesUpBASE[rerootNode][i][k]>0)
						cladeSizeIKBASE = taxonPairCladeSizesUpBASE[rerootNode][i][k];
					else
						cladeSizeIKBASE = numTaxaInBase; //collide right here

					int cladeSizeIKTARGET = taxonPairCladeSizesDownTARGET[i][k];
					sumDifferencesMRCACladeSizes += Math.abs(cladeSizeIKBASE - cladeSizeIKTARGET);

				}
			}
			//	Debugg.errln(">>>> reroot tBR at " + rerootNode + " sumDiff " + sumDifferencesMRCACladeSizes);
			if (!MesquiteInteger.isCombinable(bestCount) || sumDifferencesMRCACladeSizes<bestCount){
				bestCount = sumDifferencesMRCACladeSizes;
				Bits.allFalse(bestNodes);
				bestNodes[rerootNode] = true;
			}
			else if (sumDifferencesMRCACladeSizes==bestCount)
				bestNodes[rerootNode] = true;

			rerootNode = baseTree.nextInPreorder(rerootNode);
		}
		if (score != null)
			score.setValue(bestCount);
		return bestNodes;

	}

	int[] cladeSizeDown, cladeSizeUp, cladeSizeDownTARGET;
	boolean[][] taxonPresenceDown, taxonPresenceUp, taxonPresenceDownTARGET;
	short[][][] taxonPairCladeSizesDown, taxonPairCladeSizesUp, taxonPairCladeSizesDownTARGET;

	public int getTreeDistanceByTPCSS(MesquiteTree toBeRerooted, Tree targetTree){
		int numTaxa = toBeRerooted.getTaxa().getNumTaxa();
		int numNodesBase = toBeRerooted.getNumNodeSpaces();
		int baseRoot = toBeRerooted.getRoot();
		int numNodesTarget = targetTree.getNumNodeSpaces();
		int targetRoot = targetTree.getRoot();

		if (cladeSizeDown == null || cladeSizeDown.length < numNodesBase){
			cladeSizeDown = new int[numNodesBase];
			cladeSizeUp = new int[numNodesBase];
			cladeSizeDownTARGET = new int[numNodesBase];
		}
		else {
			IntegerArray.zeroArray(cladeSizeDown);
			IntegerArray.zeroArray(cladeSizeUp);
			IntegerArray.zeroArray(cladeSizeDownTARGET);
		}
		if (taxonPresenceDown == null || taxonPresenceDown.length < numNodesBase || taxonPresenceDown[0].length < numTaxa){
			taxonPresenceDown = new boolean[numNodesBase][numTaxa];
			taxonPresenceUp = new boolean[numNodesBase][numTaxa];
			taxonPresenceDownTARGET = new boolean[numNodesTarget][numTaxa];
			taxonPairCladeSizesDown = new short[numNodesBase][numTaxa][numTaxa];
			taxonPairCladeSizesUp = new short[numNodesBase][numTaxa][numTaxa];
			taxonPairCladeSizesDownTARGET = new short[numNodesTarget][numTaxa][numTaxa];
		}
		else {
			Bits.allFalse(taxonPresenceDown);
			Bits.allFalse(taxonPresenceUp);
			Bits.allFalse(taxonPresenceDownTARGET);
			ShortArray.zeroArray(taxonPairCladeSizesDown);
			ShortArray.zeroArray(taxonPairCladeSizesUp);
			ShortArray.zeroArray(taxonPairCladeSizesDownTARGET);
		}
		

		taxonPairsDownPass(toBeRerooted, baseRoot, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);


		taxonPairsUpPass(toBeRerooted, baseRoot, cladeSizeUp, taxonPresenceUp, taxonPairCladeSizesUp, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);


		taxonPairsDownPass(targetTree, targetRoot, cladeSizeDownTARGET, taxonPresenceDownTARGET, taxonPairCladeSizesDownTARGET);

		MesquiteInteger score = new MesquiteInteger();
		boolean[] rerootingNodes = findBestRerootings(toBeRerooted, taxonPairCladeSizesDown, taxonPairCladeSizesUp, taxonPairCladeSizesDownTARGET[targetRoot], score);	
		return score.getValue();
	}

	public boolean rerootToMatchByTPCSS(MesquiteTree toBeRerooted, Tree targetTree, boolean acceptEqual, boolean notify){
		int numTaxa = toBeRerooted.getTaxa().getNumTaxa();
		int numNodesBase = toBeRerooted.getNumNodeSpaces();
		int baseRoot = toBeRerooted.getRoot();
		int numNodesTarget = targetTree.getNumNodeSpaces();
		int targetRoot = targetTree.getRoot();
		if (cladeSizeDown == null || cladeSizeDown.length < numNodesBase){
			cladeSizeDown = new int[numNodesBase];
			cladeSizeUp = new int[numNodesBase];
			cladeSizeDownTARGET = new int[numNodesBase];
		}
		else {
			IntegerArray.zeroArray(cladeSizeDown);
			IntegerArray.zeroArray(cladeSizeUp);
			IntegerArray.zeroArray(cladeSizeDownTARGET);
		}
		if (taxonPresenceDown == null || taxonPresenceDown.length < numNodesBase || taxonPresenceDown[0].length < numTaxa){
			taxonPresenceDown = new boolean[numNodesBase][numTaxa];
			taxonPresenceUp = new boolean[numNodesBase][numTaxa];
			taxonPresenceDownTARGET = new boolean[numNodesTarget][numTaxa];
			taxonPairCladeSizesDown = new short[numNodesBase][numTaxa][numTaxa];
			taxonPairCladeSizesUp = new short[numNodesBase][numTaxa][numTaxa];
			taxonPairCladeSizesDownTARGET = new short[numNodesTarget][numTaxa][numTaxa];
	}
		else {
			Bits.allFalse(taxonPresenceDown);
			Bits.allFalse(taxonPresenceUp);
			Bits.allFalse(taxonPresenceDownTARGET);
			ShortArray.zeroArray(taxonPairCladeSizesDown);
			ShortArray.zeroArray(taxonPairCladeSizesUp);
			ShortArray.zeroArray(taxonPairCladeSizesDownTARGET);
		}
		//Debugg.errln("taxonPairCladeSizesDownREADY " + taxonPairCladeSizesDown + "  numNodesBase " + numNodesBase);
		taxonPairsDownPass(toBeRerooted, baseRoot, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);


		taxonPairsUpPass(toBeRerooted, baseRoot, cladeSizeUp, taxonPresenceUp, taxonPairCladeSizesUp, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);

		taxonPairsDownPass(targetTree, targetRoot, cladeSizeDownTARGET, taxonPresenceDownTARGET, taxonPairCladeSizesDownTARGET);

		MesquiteInteger score = new MesquiteInteger();
		boolean[] rerootingNodes = findBestRerootings(toBeRerooted, taxonPairCladeSizesDown, taxonPairCladeSizesUp, taxonPairCladeSizesDownTARGET[targetRoot], score);
		if (rerootingNodes == null)
			return false;
		//Debugg.println NOTE THIS CURRENTLY JUST CHOOSES THE FIRST ROOTING FOUND

		for (int i = 0; i<rerootingNodes.length; i++){
			if (rerootingNodes[i]){
				//	Debugg.errln("rerooting at " + i);
				int best = i;
				if (best != toBeRerooted.getRoot() && (toBeRerooted.motherOfNode(best)!= toBeRerooted.getRoot())){
					toBeRerooted.reroot(best, toBeRerooted.getRoot(), notify);  
					return true;
				}
				else
					return false;
			}

		}
		return false;
	}


	public static void diagnoseTree(Tree baseTree){
		int numTaxa = baseTree.getTaxa().getNumTaxa();
		int numNodes = baseTree.getNumNodeSpaces();
		int baseRoot = baseTree.getRoot();
		int[] cladeSizeDown = new int[numNodes];
		boolean[][] taxonPresenceDown = new boolean[numNodes][numTaxa];
		short[][][] taxonPairCladeSizesDown = new short[numNodes][numTaxa][numTaxa];
		taxonPairsDownPass(baseTree, baseTree.getRoot(), cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);

		Debugg.errln("============");
		Debugg.errln("total taxa " + cladeSizeDown[baseRoot]);
		Debugg.errln("Down Taxon presence " + Bits.toString(taxonPresenceDown[baseRoot]));
		Debugg.errln("taxonPairCladeSizesDown " + Short2DArray.toString(taxonPairCladeSizesDown[baseRoot]));

		int[] cladeSizeUp = new int[numNodes];
		boolean[][] taxonPresenceUp = new boolean[numNodes][numTaxa];
		short[][][] taxonPairCladeSizesUp = new short[numNodes][numTaxa][numTaxa];

		taxonPairsUpPass(baseTree, baseTree.getRoot(), cladeSizeUp, taxonPresenceUp, taxonPairCladeSizesUp, cladeSizeDown, taxonPresenceDown, taxonPairCladeSizesDown);
		Debugg.errln("total relatives " + cladeSizeUp[10]);
		Debugg.errln("Up Taxon presence 10 " + Bits.toString(taxonPresenceUp[10]));
		Debugg.errln("taxonPairCladeSizesUp 10 " + Short2DArray.toString(taxonPairCladeSizesUp[10]));


	}


	/*======================================================*/


	/*======================================================*/
	static int stateHasntBranch = 1<<0;
	static int stateHasBranch = 1<<1;
	static int stateHasBoth = 1<<2;
	//passed the to be rerooted tree

	static void setBranchStates(Tree tree, int node, int[][] branchStates, int[][] taxonStates){
		int root = tree.getRoot() ;
		if (node != root){
			//This node inherits all of the states of its ancestor
			int motherOfNode = tree.motherOfNode(node);
			for (int k = 0; k< branchStates[node].length; k++)
				branchStates[node][k] = branchStates[motherOfNode][k];
			//and it adds a state of its own, unless it is the first daughter of the root
			if (motherOfNode != root || tree.firstDaughterOfNode(root) != node)
				branchStates[node][node] = stateHasBranch;
		}
		if (tree.nodeIsTerminal(node)) {
			int taxon = tree.taxonNumberOfNode(node);
			for (int k = 0; k< taxonStates[taxon].length; k++)
				branchStates[taxon][k] = branchStates[node][k];
		}
		else {
			for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
				setBranchStates(tree, daughter, branchStates, taxonStates);
			}
		}
	}
	//passed the target tree
	static void inferAncestralBranchStatesDownpass(Tree tree, int node, int[][] branchStates, int[][] taxonStates, int[] tempSingleDouble){
		if (tree.nodeIsTerminal(node)){
			int taxon = tree.taxonNumberOfNode(node);
			for (int k = 0; k< branchStates[node].length; k++) // on the way down, zap all internals to leave states only at tips
				branchStates[node][k] = taxonStates[taxon][k];
		}
		else  { 
			for (int k = 0; k< branchStates[node].length; k++)
				tempSingleDouble[k] = 0;

			for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
				inferAncestralBranchStatesDownpass(tree, daughter, branchStates, taxonStates, tempSingleDouble);
				for (int k = 0; k< branchStates[daughter].length; k++)
					tempSingleDouble[k] = tempSingleDouble[k] | branchStates[daughter][k];  //accumulating all statesets
			}
			for (int k = 0; k< branchStates[node].length; k++) {
				int statesSeen = tempSingleDouble[k];
				if ((statesSeen & stateHasBranch) != 0 && (statesSeen & stateHasntBranch) != 0) //both seen; return both
					branchStates[node][k] = stateHasBoth;
				else if ((statesSeen & stateHasBranch) != 0) //hasbranch included; resolves to that
					branchStates[node][k] = stateHasBranch;
				else if ((statesSeen & stateHasntBranch) != 0) //hasntbranch included; resolves to that
					branchStates[node][k] = stateHasntBranch;
				else if ((statesSeen & stateHasBoth) != 0) //has both returned
					branchStates[node][k] = stateHasBoth;
			}

		}
	}

	/*.............................................................................................................*/
	static void inferAncestralBranchStatesUppass(Tree tree, int node, int[][] branchStatesDown, int[][] branchStatesUp, int[] tempSingleDouble){
		if (tree.nodeIsInternal(node)){
			for (int k = 0; k< branchStatesUp[node].length; k++)
				tempSingleDouble[k] = 0;

			// accumulate downstates from sisters
			for (int daughter = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
				if (daughter != node){
					for (int k = 0; k< branchStatesDown[daughter].length; k++)
						tempSingleDouble[k] = tempSingleDouble[k] | branchStatesDown[daughter][k];  //accumulating all statesets
				}
			}
			//get upstate from ancestor
			if (tree.motherOfNode(node)!=tree.getRoot()) {
				for (int k = 0; k< branchStatesUp[node].length; k++)
					tempSingleDouble[k] = tempSingleDouble[k] | branchStatesUp[tree.motherOfNode(node)][k];  //accumulating all statesets
			}
			else {
				for (int k = 0; k< branchStatesDown[node].length; k++) {
					if (tree.motherOfNode(k) == tree.getRoot())
						tempSingleDouble[k] = tempSingleDouble[k] | stateHasntBranch;  //for the root daughters, treats as if there is an outgroup, so as not to reroot if unneeded
				}
			}

			for (int k = 0; k< branchStatesUp[node].length; k++) {
				int statesSeen = tempSingleDouble[k];
				if ((statesSeen & stateHasBranch) != 0 && (statesSeen & stateHasntBranch) != 0) //both seen; return both
					branchStatesUp[node][k] = stateHasBoth;
				else if ((statesSeen & stateHasBranch) != 0) //hasbranch included; resolves to that
					branchStatesUp[node][k] = stateHasBranch;
				else if ((statesSeen & stateHasntBranch) != 0) //hasntbranch included; resolves to that
					branchStatesUp[node][k] = stateHasntBranch;
				else if ((statesSeen & stateHasBoth) != 0) //has both returned
					branchStatesUp[node][k] = stateHasBoth;
			}

			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
				inferAncestralBranchStatesUppass(tree, d, branchStatesDown, branchStatesUp, tempSingleDouble);
		}
	}

	//final pass: if node is polytomous, is intersection /uinion of up anad downpass at node
	static void inferAncestralBranchStatesFinalpass(Tree tree, int node, int[][] branchStatesDown, int[][] branchStatesUp, int[][] branchStatesFinal, int[] tempSingleDouble){
		if (tree.nodeIsTerminal(node)){
			for (int k = 0; k< branchStatesFinal[node].length; k++)
				branchStatesFinal[node][k] = branchStatesDown[node][k];
		}
		else {
			for (int k = 0; k< branchStatesUp[node].length; k++)
				tempSingleDouble[k] = 0;

			// accumulate downstates from sisters
			for (int daughter = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
				for (int k = 0; k< branchStatesDown[daughter].length; k++)
					tempSingleDouble[k] = tempSingleDouble[k] | branchStatesDown[daughter][k];  //accumulating all statesets
			}
			//get upstate from node
			for (int k = 0; k< branchStatesDown[node].length; k++)
				tempSingleDouble[k] = tempSingleDouble[k] | branchStatesUp[node][k];  //accumulating all statesets

			for (int k = 0; k< branchStatesUp[node].length; k++) {
				int statesSeen = tempSingleDouble[k];
				if (node == tree.getRoot() && tree.motherOfNode(k) == tree.getRoot())
					branchStatesFinal[node][k] =stateHasntBranch;

				else if ((statesSeen & stateHasBranch) != 0 && (statesSeen & stateHasntBranch) != 0) //both seen; return both
					branchStatesFinal[node][k] = stateHasBoth;
				else if ((statesSeen & stateHasBranch) != 0) //hasbranch included; resolves to that
					branchStatesFinal[node][k] = stateHasBranch;
				else if ((statesSeen & stateHasntBranch) != 0) //hasntbranch included; resolves to that
					branchStatesFinal[node][k] = stateHasntBranch;
				else if ((statesSeen & stateHasBoth) != 0) //has both returned
					branchStatesFinal[node][k] = stateHasBoth;
			}
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
				inferAncestralBranchStatesFinalpass(tree, d, branchStatesDown, branchStatesUp, branchStatesFinal, tempSingleDouble);

		}
	}

	static void findBestMatches(Tree tree, int node, int[][] branchStates, int[] targetAncSt, int[] ancStMatch){
		int countMatches = 0;
		for (int k = 0; k< branchStates[node].length; k++) {
			if (branchStates[node][k] == targetAncSt[k])
				countMatches++;
		}
		ancStMatch[node] = countMatches;

		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			findBestMatches(tree, daughter, branchStates, targetAncSt, ancStMatch);
		}

	}

	/*reroots one tree to match other as well as possible. Returns whether a reroot was done. 
	This is a quick heuristic for visualization purposes */
	public static boolean rerootToMatchByMRParsimony(MesquiteTree toBeRerooted, Tree targetTree, boolean acceptEqual, boolean notify){
		int targetRoot = targetTree.getRoot();
		if (!targetTree.nodeIsPolytomous(targetRoot)){
			int firstDaughter = targetTree.firstDaughterOfNode(targetRoot);
			int numLeft = targetTree.numberOfTerminalsInClade(firstDaughter);
			int numRight= targetTree.numberOfTerminalsInClade(targetRoot) - numLeft;
			Bits outgroups;
			if (numLeft>numRight)
				outgroups = targetTree.getTerminalTaxaAsBits(targetTree.firstDaughterOfNode(targetRoot));

			else
				outgroups = targetTree.getTerminalTaxaAsBits(targetTree.nextSisterOfNode(firstDaughter));
			int result = toBeRerooted.rerootWithOutgroups(outgroups, false);
			Debugg.errln("rerooted L " + numLeft + " R " + numRight + " result " + result + "  " + outgroups);
		}
		//get bipartition characters from toBeRerooted
		int numTaxa = toBeRerooted.getTaxa().getNumTaxa();
		int numNodeSpaces = MesquiteInteger.maximum(toBeRerooted.getNumNodeSpaces(), targetTree.getNumNodeSpaces());
		int[][] branchStatesTBR = new int[numNodeSpaces][numNodeSpaces];
		int[][] taxonStates = new int[numTaxa][numNodeSpaces];
		setBranchStates(toBeRerooted, toBeRerooted.getRoot(), branchStatesTBR, taxonStates);
		//map bipartition characters on target to find parsimony ancestral states
		int[] tempStatesDouble = new int[numNodeSpaces];
		int[][] branchStatesDown = new int[numNodeSpaces][numNodeSpaces];
		inferAncestralBranchStatesDownpass(targetTree, targetTree.getRoot(), branchStatesDown, taxonStates, tempStatesDouble);
		int[][] branchStatesUp = new int[numNodeSpaces][numNodeSpaces];
		inferAncestralBranchStatesUppass(targetTree, targetTree.getRoot(), branchStatesDown, branchStatesUp, tempStatesDouble);
		int[][] branchStatesFinal = new int[numNodeSpaces][numNodeSpaces];
		inferAncestralBranchStatesFinalpass(targetTree, targetTree.getRoot(), branchStatesDown, branchStatesUp, branchStatesFinal, tempStatesDouble);

		//now find branch in toBeRerooted whose bipartition states matches reconstructed ancestral as closely as possible
		int[] targetAncestralStates = branchStatesFinal[targetTree.getRoot()];
		int[] ancestralStateMatch = new int[numNodeSpaces];
		findBestMatches(toBeRerooted, toBeRerooted.getRoot(), branchStatesTBR, targetAncestralStates, ancestralStateMatch);

		int max = 0;
		int best = -1;
		for (int k = 0; k<ancestralStateMatch.length; k++){  //should look for multiple matches and go toward middle-ish one!
			if (ancestralStateMatch[k]>max){ 
				max =ancestralStateMatch[k];
				best = k;
			}
		}
		if (best != toBeRerooted.getRoot() || max > ancestralStateMatch[toBeRerooted.getRoot()])
			toBeRerooted.reroot(best, toBeRerooted.getRoot(), notify);  
		return best != toBeRerooted.getRoot();
	}

}
