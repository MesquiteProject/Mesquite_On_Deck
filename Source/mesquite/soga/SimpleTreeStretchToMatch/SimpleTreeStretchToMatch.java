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
			recordNodeLocsBase(tree, d, np, distanceFromRoot+tree.getBranchLength(d, 1));
		}
	}
	void recordNodeLocsAdjust(MesquiteTree tree, int node, NodePoints np, double distanceFromRoot, int[] nodeCorrespondences){
		np.nodePoints[nodeCorrespondences[node]] = distanceFromRoot;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			recordNodeLocsAdjust(tree, d, np, distanceFromRoot+tree.getBranchLength(d, 1), nodeCorrespondences);
		}
	}
	class NodePoints {
		double translate = 0;  //where zero should be offset from
		double stretch = 1;
		double center = 0; //distance from 0
		double[] nodePoints;
		int numSpaces;
		public NodePoints(int numNodeSpaces){
			nodePoints = new double[numNodeSpaces];
			numSpaces = numNodeSpaces;
			for (int i= 0; i<numSpaces; i++)
				nodePoints[i] = -1;
		}

		double stretchTranslate(double w){
			//w is the raw value. To convert to new stretched value, multiply by stretch and then translate
			return w*stretch + translate;
		}
		void setTranslate(NodePoints base){
			double avgPolarized = 0;
			int count = 0;
			for (int i= 0; i<numSpaces; i++){
				double whAdj = nodePoints[i];
				double whBase = base.nodePoints[i];
				if (whAdj>=0 &&whBase>=0){  //this is a node in the adjust tree and base tree
					avgPolarized += whAdj-whBase;
					count++;
				}
			}
			if (count == 0)
				return;
			avgPolarized = avgPolarized/count;
			translate = -avgPolarized;
		}
		Point2D.Double distanceToOther(NodePoints base, Point2D.Double point){
			if (point == null) point = new Point2D.Double(0.0, 0.0);
			point.x = 0; point.y = 0;
			double totalAbsDist = 0;
			double avgPolarized = 0;
			int count = 0;
			for (int i= 0; i<numSpaces; i++){
				double whAdj = nodePoints[i];
				double whBase = base.nodePoints[i];
				if (whAdj>=0 &&whBase>=0){  //this is a node in the adjust tree and base tree
					double whAdjusted = stretchTranslate(whAdj);
					totalAbsDist += Math.abs(whBase-whAdjusted);
					avgPolarized += whAdjusted-whBase;
					count++;
				}
			}
			if (count == 0)
				return point;
			avgPolarized = avgPolarized/count;
			point.x = totalAbsDist;
			point.y = avgPolarized;
			return point;
		}
		void minimizeDistanceToOther(NodePoints base){
			setTranslate(base);
			Debugg.errln("this AFTER " + this);
			Point2D.Double dist = distanceToOther(base, null);
			Debugg.errln("DISTANCE " + ts(dist.x) + " " +  ts(dist.y));


		}
		String ts(double d){
			return MesquiteDouble.toStringDigitsSpecified(d, 4);
		}
		public String toString(){
			String s = "NP translate " + ts(translate) + " stretch " + ts(stretch) + "\n  raw:"; 
			String s2 = "";
			for (int i= 0; i<numSpaces; i++){
				double whAdj = nodePoints[i];
				if (whAdj>=0){  //this is a node in the adjust tree and base tree
					s += " [" + i+ "] " + ts(whAdj);
					s2 += " [" + i+ "] " + ts(stretchTranslate(whAdj));
				}
			}
			s +="\n  stretched: " + s2;
			return s;
		}

	}


	public boolean adjustTreeToMatch(MesquiteTree toBeAdjusted, MesquiteTree baseTree, MesquiteNumber strain, MesquiteDouble offset, MesquiteString resultMessage) {
		nodeMatcher.setTargetTree(baseTree, baseTree.getRoot());
		int[] nodeCorrespondences = nodeMatcher.getNodesCorrespondingToTargetTree(toBeAdjusted,  baseTree.getRoot());
		int numNodeSpacesBase = baseTree.getNumNodeSpaces();
		NodePoints baseNP = new NodePoints(numNodeSpacesBase);
		recordNodeLocsBase(baseTree, baseTree.getRoot(), baseNP, 0);
		Debugg.errln("############ BASE " + baseNP);

		NodePoints adjustNP = new NodePoints(numNodeSpacesBase);
		recordNodeLocsAdjust(toBeAdjusted, toBeAdjusted.getRoot(), adjustNP, 0, nodeCorrespondences);
		Debugg.errln(">>>>>>>> ADJUST BEFORE " + adjustNP);
		adjustNP.minimizeDistanceToOther(baseNP);

		//if total mismatch, then 
		return true;
	}



}


