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

import java.awt.Point;
import java.util.Vector;

import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.tree.Tree;

/*====================================*/
// so far assumes only a single set of taxa. Eventually will need to match contained/containing taxa.
public class Quartet {
	int[] tips;
	int[] singletons = new int[]{1,2,4,8};
	int paired1, paired2, antiPaired1, antiPaired2;

	public Quartet(int A, int B, int C, int D){
		tips = new int[4];
		tips[0] = A;
		tips[1] = B;
		tips[2] = C;
		tips[3] = D;
	}
	/*---------------------------------------------*/
	public void setPaired(int t1, int t2){
		if (taxonInQuartet(t1) && taxonInQuartet(t2)){
			if (t1==t2)
				System.err.println("Can't set pair of same tip!");
			else {
				paired1 = t1;
				paired2 = t2;
				for (int k = 0; k<4; k++){
					if (tips[k]!= paired1 && tips[k] != paired2){
						antiPaired1 = tips[k];
						break;
					}
				}
				for (int k = 3; k>=0; k--){
					if (tips[k]!= paired1 && tips[k] != paired2){
						antiPaired2 = tips[k];
						break;
					}
				}

			}
		}
		else
			System.err.println("Taxon not in quartet!");
	}
	/*---------------------------------------------*/
	/*------- bitwise calculations of sets of taxa ----------*/

	int everybodyBitwise = 1+2+4+8;
	public boolean bitwiseMatchesPair(int wB){
		int currentPairBitwise = whichBitTaxonInQuartet(paired1) + whichBitTaxonInQuartet(paired2);
		return (wB == currentPairBitwise || wB == (everybodyBitwise-currentPairBitwise));
	}
	public boolean taxonInQuartet(int t){
		return IntegerArray.indexOf(tips, t)>=0;
	}
	public int numBitwise(int w){
		int count = 0;
		if ((w & 1) != 0)
			count++;
		if ((w & 2) != 0)
			count++;
		if ((w & 4) != 0)
			count++;
		if ((w & 8) != 0)
			count++;
		return count;
	}
	public boolean isSingletonBitwise(int w){
		return IntegerArray.indexOf(singletons, w)>=0;
	}
	//returns which taxon this is in the quartet. If in quartet, returns as bit value 
	public int whichBitTaxonInQuartet(int t){
		int w = IntegerArray.indexOf(tips, t);
		if (w == 0)
			return 1;
		else if (w == 1)
			return 2;
		else if (w == 2)
			return 4;
		else if (w == 3)
			return 8;
		return 0;
	}

	/*-------------------------------------------------------------*/
	/*---------------- methods to determine whether tree is compatible-----------------*/

	public int qTipsPresentUR(Tree tree, int anc, int node){
		if (tree.nodeIsTerminal(node)){
			int wq = whichBitTaxonInQuartet(tree.taxonNumberOfNode(node));
			return wq;
		}
		int present = 0;
		for (int d = tree.firstDaughterOfNodeUR(anc, node); tree.nodeExists(d); d = tree.nextSisterOfNodeUR(anc, node, d)){
			int wqs = qTipsPresentUR(tree, node, d);
			present += wqs;
		}
		return present;
	}

	public int twoSingleTipsPresentAmongConnectedUR(Tree tree, int anc, int node){
		if (tree.nodeIsTerminal(node)){
			return 0;
		}
		int present = 0;
		int numSingletonsFound = 0;
		for (int d = tree.firstDaughterOfNodeUR(anc, node); tree.nodeExists(d); d = tree.nextSisterOfNodeUR(anc, node, d)){
			int wqs = qTipsPresentUR(tree, node, d);
			if (wqs > 0) {
				if (isSingletonBitwise(wqs))
					numSingletonsFound++;
				else //multiple along a single line, so not two single tips
					return 0;
			}
			present += wqs;
		}
		if (numSingletonsFound!= 2) 
			return 0;
		return present;
	}
	public int twoTipsPresentAmongConnectedUR(Tree tree, int anc, int node){
		if (tree.nodeIsTerminal(node)){
			return 0;
		}
		int present = 0;
		int numFound = 0;
		for (int d = tree.firstDaughterOfNodeUR(anc, node); tree.nodeExists(d); d = tree.nextSisterOfNodeUR(anc, node, d)){
			int wqs = qTipsPresentUR(tree, node, d);
			if (wqs > 0)
				numFound += numBitwise(wqs);
			present += wqs;
		}
		if (numFound!= 2) 
			return 0;
		return present;
	}



	public boolean matches(Tree tree, int node){
		if (tree.getRoot() == node)
			return false;
		int up = twoSingleTipsPresentAmongConnectedUR(tree, tree.motherOfNode(node), node);
		int down = twoSingleTipsPresentAmongConnectedUR(tree, node, tree.motherOfNode(node));
		if (up == 0 || down == 0)
			return false;
		return bitwiseMatchesPair(up);
	}
	public boolean compatible(Tree tree, int node){ //this accepts compatibility even if terminal
		if (tree.getRoot() == node || tree.nodeIsTerminal(node))
			return true;
		if (tree.getRoot() == tree.motherOfNode(node) && !tree.nodeIsPolytomous(tree.getRoot()) && (tree.nodeIsTerminal(tree.previousSisterOfNode(node))||tree.nodeIsTerminal(tree.nextSisterOfNode(node))))
			return true;
		int up = twoTipsPresentAmongConnectedUR(tree, tree.motherOfNode(node), node);
		int down = twoTipsPresentAmongConnectedUR(tree, node, tree.motherOfNode(node));
		if (up == 0 || down == 0)
			return true;
		return bitwiseMatchesPair(up);
	}

	/*---------------------------------------------------------------*/
	/*---------------- methods to harvest quartets from a tree-----------------*/

	public static Point[] getDuetsPastNode(Tree tree, int anc, int node){
		int numDs = 0;
		for (int d = tree.firstDaughterOfNodeUR(anc, node); tree.nodeExists(d); d = tree.nextSisterOfNodeUR(anc, node, d))
			numDs++;
		int[][] terms = new int[numDs][];
		int countD =0;
		for (int d = tree.firstDaughterOfNodeUR(anc, node); tree.nodeExists(d); d = tree.nextSisterOfNodeUR(anc, node, d)){
			terms[countD++] = tree.getTerminalTaxaUR(node, d);
		}
		Vector duetsV = new Vector();
		for (int iDa = 0; iDa<numDs; iDa++){
			for (int iDb = iDa+1; iDb<numDs; iDb++){
				for (int ka = 0; ka < terms[iDa].length; ka++){
					for (int kb = 0; kb < terms[iDb].length; kb++){
						duetsV.addElement(new Point(terms[iDa][ka], terms[iDb][kb]));
					}
				}
			}
		}
		Point[] duets = new Point[duetsV.size()];
		for (int i = 0; i< duets.length; i++){
			duets[i] = (Point)duetsV.elementAt(i);
		}
		return duets;
	}

	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . */
	public static void getQuartetsRec(Tree tree, int node, Vector qV) {

		if (tree.nodeIsTerminal(node) || tree.withinCollapsedClade(node))
			return;
		if (tree.getRoot() == node){ //don't do root
		}
		else if (tree.motherOfNode(node) == tree.getRoot() && !tree.nodeIsPolytomous(tree.motherOfNode(node))) {
			//Just above dichotomous root; use special rules
			if (!tree.nodeIsFirstDaughter(node)){ //do only the right side; the left side would be the same 
				Point[] duetsRight = getDuetsPastNode(tree, tree.getRoot(), node);
				Point[] duetsLeft = getDuetsPastNode(tree, tree.getRoot(), tree.firstDaughterOfNode(tree.getRoot()));
				//generate quartets from duets
				for (int iR = 0; iR< duetsRight.length; iR++){
					for (int iL = 0; iL< duetsLeft.length; iL++){
						Quartet q = new Quartet(duetsRight[iR].x, duetsRight[iR].y, duetsLeft[iL].x, duetsLeft[iL].y);
						q.setPaired(duetsRight[iR].x, duetsRight[iR].y);
						qV.addElement(q);
					}
				}
			}
		}
		else {
			Point[] duetsRight = getDuetsPastNode(tree, tree.motherOfNode(node), node);
			Point[] duetsLeft = getDuetsPastNode(tree, node, tree.motherOfNode(node));
			//generate quartets from duets
			for (int iR = 0; iR< duetsRight.length; iR++){
				for (int iL = 0; iL< duetsLeft.length; iL++){
					Quartet q = new Quartet(duetsRight[iR].x, duetsRight[iR].y, duetsLeft[iL].x, duetsLeft[iL].y);
					q.setPaired(duetsRight[iR].x, duetsRight[iR].y);
					qV.addElement(q);
				}
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			getQuartetsRec(tree, d, qV);


	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . */
	public static Quartet[] getQuartets(Tree tree){
		Vector qV = new Vector();
		getQuartetsRec(tree, tree.getRoot(), qV);
		Quartet[] quartets = new Quartet[qV.size()];
		for (int i = 0; i< quartets.length; i++){
			quartets[i] = (Quartet)qV.elementAt(i);
		}

		return quartets;
	}

	public String toString(){
		return "Quartet (" + paired1 + ", " + paired2 + ")—(" + antiPaired1  + ", " + antiPaired2 + ")";

	}
	public static String toString(Quartet[] quartets){
		String s = "Quartets:";
		for (int i = 0; i<quartets.length; i++){
			s += "\t" + quartets[i] + "\n";
		}
		return s;
	}

}
