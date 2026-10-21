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
import mesquite.lib.MesquiteInteger;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.ui.ColorDistribution;

/*====================================*/
public class SogaUtil {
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
	public static boolean rerootToMatch(MesquiteTree toBeRerooted, Tree targetTree, boolean acceptEqual, boolean notify){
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
