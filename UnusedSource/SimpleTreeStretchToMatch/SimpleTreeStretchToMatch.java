/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.SimpleTreeStretchToMatch;
/*~~  */

import java.awt.geom.Point2D;

import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.soga.lib.StretchTreeToMatchTree;
import mesquite.soga.lib.TreeNodeMatcher;

/* ======================================================================== */
public class SimpleTreeStretchToMatch extends StretchTreeToMatchTree {  
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	boolean totalMismatch = true;
	TreeNodeMatcher nodeMatcher = new TreeNodeMatcher();
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}


	/*.................................................................................................................*/
	public String getName() {
		return "Simple Tree Stretcher";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Stretches tree to match branch lengths of other tree as well as it can, using a basic criterion of difference of ordering sequence";
	}

	void recordNodeLocsBase(MesquiteTree tree, int node, NodePoints np, double distanceFromRoot){
		np.nodePoints[node] = distanceFromRoot;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			recordNodeLocsBase(tree, d, np, distanceFromRoot+tree.getBranchLength(d, 0));
		}
	}
	void recordNodeLocsAdjust(MesquiteTree tree, int node, NodePoints np, double distanceFromRoot, int[] nodeCorrespondences){
		if (nodeCorrespondences[node]>=0)
			np.nodePoints[nodeCorrespondences[node]] = distanceFromRoot;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			recordNodeLocsAdjust(tree, d, np, distanceFromRoot+tree.getBranchLength(d, 0), nodeCorrespondences);
		}
	}
	void setNewBranchLengths(MesquiteTree tree, int node, NodePoints np, double distanceFromRootToMother, int[] nodeCorrespondences){
		double stretchedDistFromRoot = distanceFromRootToMother;
		if (nodeCorrespondences[node]>=0){
			 stretchedDistFromRoot = np.stretchedValue(nodeCorrespondences[node]);
		tree.setBranchLength(node, stretchedDistFromRoot-distanceFromRootToMother, false);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			setNewBranchLengths(tree, d, np, stretchedDistFromRoot, nodeCorrespondences);
		}
	}

	public boolean adjustTreeToMatch(MesquiteTree toBeAdjusted, MesquiteTree baseTree, MesquiteNumber strain, MesquiteDouble offset, MesquiteString resultMessage) {
		nodeMatcher.setTargetTree(baseTree, baseTree.getRoot());
		int[] nodeCorrespondences = nodeMatcher.getNodesCorrespondingToTargetTree(toBeAdjusted,  baseTree.getRoot());
		int numNodeSpacesBase = baseTree.getNumNodeSpaces();
		NodePoints baseNP = new NodePoints(numNodeSpacesBase);
		recordNodeLocsBase(baseTree, baseTree.getRoot(), baseNP, 0);
		baseNP.process();

		NodePoints adjustNP = new NodePoints(numNodeSpacesBase);
		recordNodeLocsAdjust(toBeAdjusted, toBeAdjusted.getRoot(), adjustNP, 0, nodeCorrespondences);
		adjustNP.process();
		adjustNP.minimizeDistanceToOther(baseNP);
		setNewBranchLengths(toBeAdjusted, toBeAdjusted.getRoot(), adjustNP, 0, nodeCorrespondences);
		if (strain != null)
			strain.setValue(adjustNP.distanceToOther(baseNP));
		if (offset != null)
			offset.setValue(adjustNP.center-baseNP.center);
		return true;
	}



}

/*===================================================*/
class NodePoints {
	//double translate = 0;  //where zero should be offset from
	double stretch = 1;
	double center = 0; //distance from 0
	double[] nodePoints; //index is base tree nodes regardless of tree examined!
	int numSpaces;
	public NodePoints(int numNodeSpaces){
		nodePoints = new double[numNodeSpaces];
		numSpaces = numNodeSpaces;
		for (int i= 0; i<numSpaces; i++)
			nodePoints[i] = -1;
	}

	double stretchedValue(int baseNode){
		//w is the raw value. To convert to new stretched value, multiply by stretch and then translate
		return nodePoints[baseNode]*stretch;
	}
	void process(){
		center = avg();
	}
	double avg(){
		double sum = 0;
		int count = 0;
		for (int i= 0; i<numSpaces; i++){
			double p = nodePoints[i];
			if (p>=0){  //this is a node in the adjust tree and base tree
				sum += p*stretch;
				count++;
			}
		}
		if (count == 0)
			return 0;
		return sum/count;
	}
	double distanceToOther(NodePoints target){
		double totalAbsDist = 0;
		int count = 0;
		for (int i= 0; i<numSpaces; i++){
			double pThis = nodePoints[i];
			double pTarget = target.nodePoints[i];
			if (pThis>=0 &&pTarget>=0){  //this is a node in the adjust tree and base tree
				double pThisTranslateStretched = stretch*(pThis-center);
				double pTargetTranslateStretched = target.stretch*(pTarget-target.center);
				totalAbsDist += Math.abs(pTargetTranslateStretched-pThisTranslateStretched);
				count++;
			}
		}
		if (count == 0)
			return 0;
		return totalAbsDist;
	}
	double[] tenPoints = new double[10];
	void minimizeDistanceToOther(NodePoints base){
		center = avg();
		if (center == 0)
			return;
		base.center = base.avg();
		double prevDist = distanceToOther(base);
		double initStretch = base.center/center;
		stretch = initStretch;
		double dist = distanceToOther(base);

		while (prevDist>dist){
			stretch *= 1.1;
			prevDist = dist;
			dist = distanceToOther(base); 
		}
		double maxStretch = stretch; //now stretch is a bit too big
		double distAtMax = dist;

		stretch = initStretch;
		while (prevDist>dist){
			stretch *= 0.9;
			prevDist = dist;
			dist = distanceToOther(base); 
		}
		double minStretch = stretch; //now stretch is a bit too small
		double distAtMin = dist;

		while (Math.abs(maxStretch-minStretch)>0.0001){
			int lowestOf10 = -1;
			double minOf10 = distAtMin;
			for (int i= 0; i<10; i++){
				stretch = minStretch + i*(maxStretch-minStretch)/10.0;
				double tempDist = distanceToOther(base); 
				if (tempDist<minOf10) {
					minOf10 = tempDist;
					lowestOf10 = i;
				}
			}
			dist = minOf10;
			stretch = minStretch +lowestOf10*(maxStretch-minStretch)/10.0;
			double newMin = minStretch + (lowestOf10-2)*(maxStretch-minStretch)/10.0;
			double newMax = minStretch + (lowestOf10+2)*(maxStretch-minStretch)/10.0;
			if (newMin>minStretch) minStretch = newMin;
			if (newMax<maxStretch) maxStretch = newMax;
		}
		center = avg();
	}
	String ts(double d){
		return MesquiteDouble.toStringDigitsSpecified(d, 4);
	}
	public String toString(){
		String s = "NP center " + ts(center) + " stretch " + ts(stretch) + "\nstretched:"; 
		String s2 = "";
		for (int i= 0; i<numSpaces; i++){
			double whAdj = nodePoints[i];
			if (whAdj>=0){  //this is a node in the adjust tree and base tree
			//	s += " [" + i+ "] " + ts(whAdj);
				s += " [" + i+ "] " + ts(stretchedValue(i));
			}
		}
	//	s +="\n  stretched: " + s2;
		return s;
	}

}

