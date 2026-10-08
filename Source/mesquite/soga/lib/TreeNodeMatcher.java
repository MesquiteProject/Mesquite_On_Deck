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

import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;

/*====================================*/
public class TreeNodeMatcher {

	double[] bestCorrespondence;
	int[] nodeCorrespondences;
	double[][] nodeCorrespondencesScaled;
	boolean[][] seekingCladeMembership;
	boolean[][] targetCladeMembership;
	int[][] nodeCorrespondenceCandidates;
	MesquiteTree targetTree;
	
	public TreeNodeMatcher(){
	}
	
	public void setTargetTree(MesquiteTree targetTree, int drawnRoot){
		this.targetTree = targetTree;
		resettargetTreeStorage( targetTree.getNumNodeSpaces(), targetTree.getTaxa().getNumTaxa());
		countTargetCladeMembership((MesquiteTree)targetTree, drawnRoot);
	}
	
	public double[][] getNodeCorrespondencesToTargetTree(MesquiteTree seekingTree, int drawnRoot){
		Taxa taxa = seekingTree.getTaxa();
		resetSeekingTreeStorage( seekingTree.getNumNodeSpaces(), taxa.getNumTaxa());
		findCandidateCorrespondingNodes( seekingTree, seekingTree.getRoot(), (MesquiteTree)targetTree, drawnRoot);
		findCorrespondingNodes( seekingTree, seekingTree.getRoot(), (MesquiteTree)targetTree, drawnRoot);
		return nodeCorrespondencesScaled;
	}
	
	
	public int[] getNodesCorrespondingToTargetTree(MesquiteTree seekingTree, int drawnRoot){
		Taxa taxa = seekingTree.getTaxa();
		resetSeekingTreeStorage( seekingTree.getNumNodeSpaces(), taxa.getNumTaxa());
		findCandidateCorrespondingNodes( seekingTree, seekingTree.getRoot(), (MesquiteTree)targetTree, drawnRoot);
		findCorrespondingNodes( seekingTree, seekingTree.getRoot(), (MesquiteTree)targetTree, drawnRoot);
		return nodeCorrespondences;
	}
	

	void resetSeekingTreeStorage(int numNodeSpacesG, int numTaxa){
		if (bestCorrespondence == null || bestCorrespondence.length<numNodeSpacesG){
			bestCorrespondence = new double[numNodeSpacesG];
			nodeCorrespondences = new int[numNodeSpacesG];
			seekingCladeMembership = new boolean[numNodeSpacesG][numTaxa];
			nodeCorrespondenceCandidates = new int[numNodeSpacesG][numTaxa]; //actually second is all the nodes of the species tree, but they are lined up in order, and can't be more than numTaxa
		}
		else if (seekingCladeMembership[0].length<numTaxa){ //the two should be at same time
			seekingCladeMembership = new boolean[numNodeSpacesG][numTaxa];
			nodeCorrespondenceCandidates = new int[numNodeSpacesG][numTaxa]; //actually second is all the nodes of the species tree, but they are lined up in order, and can't be more than numTaxa
		}
		for (int i = 0; i<bestCorrespondence.length; i++){
			bestCorrespondence[i] = -1;
			nodeCorrespondences[i] = -1;
			for (int k = 0; k<seekingCladeMembership[i].length; k++){
				seekingCladeMembership[i][k] = false;
				nodeCorrespondenceCandidates[i][k]=-1;
			}
		}	
	}
	void resettargetTreeStorage(int numNodeSpacesS, int numTaxa){
		if (targetCladeMembership== null || targetCladeMembership.length < numNodeSpacesS){
			targetCladeMembership = new boolean[numNodeSpacesS][numTaxa];
		}
		else if (targetCladeMembership[0].length<numTaxa){ //the two should be at same time
			targetCladeMembership = new boolean[numNodeSpacesS][numTaxa];
		}
		for (int i = 0; i<targetCladeMembership.length; i++){
			for (int k = 0; k<targetCladeMembership[i].length; k++)
				targetCladeMembership[i][k] = false;
		}	
	}
	void mergeSeekingMembers(int collecting, int donating){
		for (int k = 0; k<seekingCladeMembership[donating].length; k++)
			seekingCladeMembership[collecting][k] = seekingCladeMembership[collecting][k] || seekingCladeMembership[donating][k];
	}
	void mergeTargetMembers(int collecting, int donating){
		for (int k = 0; k<targetCladeMembership[donating].length; k++)
			targetCladeMembership[collecting][k] = targetCladeMembership[collecting][k] || targetCladeMembership[donating][k];
	}
	double overlapOfTaxaMembership(boolean[] targetTaxa, boolean[] seekingTaxa){
		//Jaccard coefficient
		int countUnion =0;
		int countIntersection = 0;
		for (int i=0; i<targetTaxa.length && i<seekingTaxa.length; i++){
			if (targetTaxa[i] || seekingTaxa[i]){
				countUnion++;
				if (targetTaxa[i] && seekingTaxa[i])
					countIntersection++;
			}
		}
		if (countUnion == 0)
			return 0;
		else 
			return 1.0*countIntersection/countUnion;
	}

	/*.................................................................................................................*/
	void addCandidate(int[] ncc, int candidate){
		for (int i = 0; i<ncc.length; i++){
			if (ncc[i]<=0) {
				ncc[i] = candidate;
				return;
			}
		}
	}
	void deleteCandidates(int[] ncc){
		for (int i = 0; i<ncc.length; i++)
			ncc[i] = -1;
	}
	boolean anyCandidates(int[] ncc){
		return ncc[0]>0;
	}
	void countTargetCladeMembership(MesquiteTree targetTree, int node) {
		if (targetTree.nodeIsTerminal(node)){
			int taxon = targetTree.taxonNumberOfNode(node);
			targetCladeMembership[node][taxon] = true;
		}
		else {
			for (int d = targetTree.firstDaughterOfNode(node); targetTree.nodeExists(d); d = targetTree.nextSisterOfNode(d)){
				countTargetCladeMembership(targetTree, d);
				mergeTargetMembers(node, d);
			}
		}
	}	
	/*.................................................................................................................*/
	double findBestMatchesCladetargetTree(MesquiteTree targetTree, int node, boolean[] taxaToMatch, int seekingNode) {
		if (targetTree.nodeIsInternal(node)){
			double bestMatchDaughterClade = 0;
			for (int d = targetTree.firstDaughterOfNode(node); targetTree.nodeExists(d); d = targetTree.nextSisterOfNode(d)){
				double dM = findBestMatchesCladetargetTree(targetTree, d, taxaToMatch, seekingNode);
				if (dM > bestMatchDaughterClade)
					bestMatchDaughterClade = dM;
			}
			//need to pass down # gene clade tips in species clade and # tips in species clade
			double cladeOverlap = overlapOfTaxaMembership(taxaToMatch, targetCladeMembership[node]);
			if (cladeOverlap> 0){
				//if greater than previous best, then choose it. If equal, then choose among equals based on which has better overlap from 
				if (cladeOverlap > bestCorrespondence[seekingNode]) { 
					deleteCandidates(nodeCorrespondenceCandidates[seekingNode]);
					addCandidate(nodeCorrespondenceCandidates[seekingNode], node);
					bestCorrespondence[seekingNode] = cladeOverlap;
					return cladeOverlap;
				}
				else if (cladeOverlap == bestCorrespondence[seekingNode]){
					//if equal to previous best, then choose among equals based on which has better overlap between mother clade in gene tree, and this node in species tree 
					addCandidate(nodeCorrespondenceCandidates[seekingNode], node);
				}

			}
			else
				return bestMatchDaughterClade;
		}
		return 0;
	}	
	/*.................................................................................................................*/
	void findCandidateCorrespondingNodes(MesquiteTree seekingTree, int seekingNode, MesquiteTree targetTree, int drawnRoot) {
		if (seekingTree.nodeIsTerminal(seekingNode)){
			int taxon = seekingTree.taxonNumberOfNode(seekingNode);
			int nodeIntargetTree = targetTree.nodeOfTaxonNumber(taxon);
			if (nodeIntargetTree > 0 && targetTree.isAncestor(drawnRoot, nodeIntargetTree))
				nodeCorrespondences[seekingNode] = nodeIntargetTree;
			else
				nodeCorrespondences[seekingNode] = -1;
			seekingCladeMembership[seekingNode][taxon] = true;
		}
		else {
			for (int d = seekingTree.firstDaughterOfNode(seekingNode); seekingTree.nodeExists(d); d = seekingTree.nextSisterOfNode(d)){
				findCandidateCorrespondingNodes(seekingTree, d, targetTree, drawnRoot);
				mergeSeekingMembers(seekingNode, d);
			}
			//At this point we have the terminal taxa membership at node. Ask which species node correspondes most closely, and then get it x, y
			deleteCandidates(nodeCorrespondenceCandidates[seekingNode]);
			findBestMatchesCladetargetTree(targetTree, targetTree.getRoot(), seekingCladeMembership[seekingNode], seekingNode);
		}
	}	
	/*.................................................................................................................*/
	void findCorrespondingNodes(MesquiteTree seekingTree, int seekingNode, MesquiteTree targetTree, int drawnRoot) {
		if (seekingTree.nodeIsInternal(seekingNode)){
			for (int d = seekingTree.firstDaughterOfNode(seekingNode); seekingTree.nodeExists(d); d = seekingTree.nextSisterOfNode(d)){
				findCorrespondingNodes(seekingTree, d, targetTree, drawnRoot);
			}
			if (anyCandidates(nodeCorrespondenceCandidates[seekingNode])){
				//now, in nodeCorrespondenceCandidates[node], should be the best species node matches
				double bestMotherMatch = 0;
				int bestCandidate = -1;
				int gMother = seekingTree.motherOfNode(seekingNode);
				for (int i = 0; i<nodeCorrespondenceCandidates[seekingNode].length && nodeCorrespondenceCandidates[seekingNode][i]>=0; i++){
					int candidate = nodeCorrespondenceCandidates[seekingNode][i];
					if (candidate == targetTree.getRoot()){
						bestCandidate = candidate;
						break;
					}
					double cladeOverlap = overlapOfTaxaMembership(seekingCladeMembership[gMother], targetCladeMembership[candidate]);

					if (cladeOverlap > 0 && cladeOverlap >= bestMotherMatch){
						bestCandidate = candidate;
						bestMotherMatch = cladeOverlap;
					}
				}

				if (drawnRoot == bestCandidate || targetTree.isAncestor(drawnRoot, bestCandidate))
					nodeCorrespondences[seekingNode] = bestCandidate;
				else
					nodeCorrespondences[seekingNode] = -1;
			}
			else
				nodeCorrespondences[seekingNode] = -1;
			//	Debugg.errln(" found at species  node" + nodeCorrespondences[geneNode]);

		}
	}	
}
