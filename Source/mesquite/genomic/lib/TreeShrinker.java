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
	double[] downDiamContrib; //contribution of clade above node to diameter (called down because used in downPass)
	double[] upDiamContrib; //contribution of unclade below node to diameter (called up because used in upPass)
	double[] downDiam; //diam of clade above node to diameter (called down because used in downPass)
	double[] upDiam; //diam of unclade below node to diameter (called up because used in upPass)
	int[] downTipCount; //count of total tips in each clade
	int[] upTipCount;//count of total tips in each unclade
	boolean[][] downTips; //set of tips in each clade
	boolean[][] upTips;//set of tips in each unclade
	double[] di; //records min diam for each removal amount, from i = 1 to i = n-2
	boolean[][] diRemovalSets; //records, for each removal amount, the taxa in the most shrinking set
	double[] vi; //records diam ratio for each removal amount, from i = 1 to i = n-2
	double[] deltaVi; //records min diam for each removal amount, from i = 1 to i = n-2
	double[][] maxDeltaVi; //for each of the taxa, their maximum deltaVi, for each of the trees
	int[] iGuiltyEachTaxon; //for each of the taxa, the removal set size that accounts for their highest vi
	boolean[][] outliers; //for each of the taxa, in each of the trees, whether they are outliers
	/*.................................................................................................................*/
	void resetMemory(int numTaxa, int numNodeSpaces, int numTrees){
		if (di == null || di.length != numTaxa+1 || outliers[0].length != numTrees ){
			di = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			diRemovalSets = new boolean[numTaxa+1][numTaxa]; //records, for each removal amount, the taxa in the most shrinking set
			vi = new double[numTaxa+1]; //records diam ratio for each removal amount, from i = 1 to i = n-2
			deltaVi = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			maxDeltaVi = new double[numTaxa+1][numTrees];
			DoubleArray.deassignArray(di);
			outliers = new boolean[numTaxa][numTrees];
			iGuiltyEachTaxon = new int[numTaxa+1];
		}
		else {
			DoubleArray.deassignArray(di);
			for (int jj = 0; jj<numTaxa; jj++) {
				Bits.allFalse(diRemovalSets[jj]);
				Bits.allFalse(outliers[jj]);
			}
			DoubleArray.zeroArray(vi);
			DoubleArray.zeroArray(deltaVi);
			IntegerArray.zeroArray(iGuiltyEachTaxon);

		}
		if (di == null || di.length != numTaxa+1 || downDiamContrib == null || numNodeSpaces> downDiamContrib.length){  //just in case need to expand
			downDiamContrib = new double[numNodeSpaces]; //contribution of clade above node to diameter (called down because used in downPass)
			upDiamContrib = new double[numNodeSpaces]; //contribution of unclade below node to diameter (called up because used in upPass)
			downDiam = new double[numNodeSpaces]; //diam of clade above node to diameter (called down because used in downPass)
			upDiam = new double[numNodeSpaces]; //diam of unclade below node to diameter (called up because used in upPass)
			downTipCount = new int[numNodeSpaces]; //count of total tips in each clade
			upTipCount = new int[numNodeSpaces];//count of total tips in each unclade
			downTips = new boolean[numNodeSpaces][numTaxa]; //set of tips in each clade
			upTips =  new boolean[numNodeSpaces][numTaxa];//set of tips in each unclade
		}
		else {
			DoubleArray.zeroArray(downDiamContrib);
			DoubleArray.zeroArray(upDiamContrib);
			DoubleArray.zeroArray(downDiam);
			DoubleArray.zeroArray(upDiam);
			IntegerArray.zeroArray(downTipCount);
			IntegerArray.zeroArray(upTipCount);
			for (int jj = 0; jj<numNodeSpaces; jj++){
				Bits.allFalse(downTips[jj]);
				Bits.allFalse(upTips[jj]);
			}
		}

	}

	void reportMemory(int jTree){
		if (verbose){
			Debugg.errln("tree " + jTree + " =============");
			Debugg.errln("         downDiamContrib " + DoubleArray.toString(downDiamContrib));
			Debugg.errln("         upDiamContrib " + DoubleArray.toString(upDiamContrib));
			Debugg.errln("         downDiam " + DoubleArray.toString(downDiam));
			Debugg.errln("         upDiam " + DoubleArray.toString(upDiam));
			Debugg.errln("         downTipCount " + IntegerArray.toString(downTipCount));
			Debugg.errln("         upTipCount " + IntegerArray.toString(upTipCount));
			Debugg.errln("         minDiams (di) " + DoubleArray.toString(di));
			Debugg.errln("         vi ratios " + DoubleArray.toString(vi));
			Debugg.errln("         deltaVs " + DoubleArray.toString(deltaVi));
			Debugg.errln("         removal set 0 " + Bits.toString(diRemovalSets[0]));
			Debugg.errln("         removal set 1 " + Bits.toString(diRemovalSets[1]));
			Debugg.errln("         removal set 2 " + Bits.toString(diRemovalSets[2]));
			Debugg.errln("         removal set 3 " + Bits.toString(diRemovalSets[3]));
			Debugg.errln("         removal set 4 " + Bits.toString(diRemovalSets[4]));
			Debugg.errln("         removal set 5 " + Bits.toString(diRemovalSets[5]));

			//Debugg.errln("         maxDeltas " + DoubleArray.toString(maxDeltaVi[jTree]));
		}
	}
	/*.................................................................................................................*/
	void downPassDiameters(Tree tree, int node){
		downDiamContrib[node]= 0;
		downDiam[node] = 0;
		if (node != tree.getRoot())
			downDiamContrib[node] = tree.getBranchLength(node, 0);
		if (tree.nodeIsTerminal(node)){
			downTips[node][tree.taxonNumberOfNode(node)] = true;
			downTipCount[node] = 1;
			return;
		}
		downTipCount[node] = 0;
		double maxToTip = 0;
		double secondMaxToTip = 0;
		for (int i = 0; i< downTips[node].length; i++)
			downTips[node][i] = false;
		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			downPassDiameters(tree, daughter);
			double ddCd = downDiamContrib[daughter];
			if (ddCd>maxToTip){
				secondMaxToTip = maxToTip;
				maxToTip = ddCd;
			}
			else if (ddCd == maxToTip)
				secondMaxToTip = maxToTip;
			else if (ddCd > secondMaxToTip)
				secondMaxToTip = ddCd;
			downTipCount[node] += downTipCount[daughter];
			for (int i = 0; i< downTips[node].length; i++)
				downTips[node][i] = downTips[node][i] || downTips[daughter][i];
		}
		downDiam[node] = maxToTip + secondMaxToTip;
		downDiamContrib[node] += maxToTip;
	}
	/*.................................................................................................................*/
	void upPassDiameters(Tree tree, int node){
		if (tree.getRoot() != node){//accumulate from ancestor
			upDiamContrib[node] =  tree.getBranchLength(node, 0);
			double maxToTip = 0;
			double secondMaxToTip = 0;
			if (tree.getRoot() == tree.motherOfNode(node) && !tree.nodeIsPolytomous(tree.getRoot())){
				int sister = tree.nextSisterOfNode(node);
				if (sister == 0)
					sister = tree.previousSisterOfNode(node);
				if (sister != 0){
					upDiamContrib[node] +=  downDiamContrib[sister];
					upTipCount[node] = downTipCount[sister];
					upDiam[node] = downDiam[sister];
					for (int i = 0; i< downTips[node].length; i++)
						upTips[node][i] = downTips[sister][i];
				}

			}
			else {
				maxToTip = upDiamContrib[tree.motherOfNode(node)];

				upTipCount[node] += upTipCount[tree.motherOfNode(node)];
				for (int i = 0; i< downTips[node].length; i++)
					upTips[node][i] =upTips[tree.motherOfNode(node)][i];
				int sisterCount = 0;
				for (int d = tree.firstDaughterOfNode(tree.motherOfNode(node)); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) { //accumulate from sisters
					if (d!=node) {
						sisterCount++;
						double ddCd = downDiamContrib[d];
						if (ddCd>maxToTip){
							secondMaxToTip = maxToTip;
							maxToTip = ddCd;
						}
						else if (ddCd == maxToTip)
							secondMaxToTip = maxToTip;
						else if (ddCd > secondMaxToTip)
							secondMaxToTip = ddCd;
						upTipCount[node] += downTipCount[d];
						for (int i = 0; i< downTips[node].length; i++)
							upTips[node][i] = upTips[node][i] || downTips[d][i];
					}
				}
				upDiam[node] = maxToTip + secondMaxToTip;
				upDiamContrib[node] +=  maxToTip;
			}
		}
		else {
			upDiam[node] =  0;
			upDiamContrib[node] =  0;
			for (int i = 0; i< upTips[node].length; i++)
				upTips[node][i] = false;
		}

		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			upPassDiameters(tree, daughter);
		}
	}
	/*.................................................................................................................*/
	void assessMinDiamsWithRemovals(Tree tree, int node){
		if (node != tree.getRoot()){
			double diamAbove = downDiam[node];
			double diamBelow = upDiam[node];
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
			di[0] = downDiam[node];
		}

		for (int daughter = tree.firstDaughterOfNode(node); tree.nodeExists(daughter); daughter = tree.nextSisterOfNode(daughter)) {
			assessMinDiamsWithRemovals(tree, daughter);
		}
	}

	int examineTaxon = -1; //for debugging
	int examineNode = -1; //for debugging
	int paramA = 5;
	int paramB = 2;
	int paramK; //the maximum removal number
	/*.................................................................................................................*/
	int getK(int nTerminals){
		// min(n/5,2×sqrt(n))
		return (int)MesquiteDouble.minimum(nTerminals/paramA, paramB*Math.sqrt(nTerminals)); 
	}
	/*.................................................................................................................*/
	public boolean[][] shrink(double alpha){
		Taxa taxa = trees.getTaxa();


		int numTaxa = taxa.getNumTaxa();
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
			downPassDiameters(tree, tree.getRoot());
			upPassDiameters(tree, tree.getRoot());

			/*Now calculate min diameters at each number of tips removed. This goes through the tree, and sees each branch either as an 
			 * opportunity to snip out the clade above (thus removing m tips, and getting recorded under that i=m) or to snip out the unclade
			 * below (thus removing n-m tips, and getting recorded under i = n-m) */
			for (int jj = 0; jj<numTaxa; jj++){
				di[jj] = MesquiteDouble.unassigned;
				Bits.allFalse(diRemovalSets[jj]);
			}
			assessMinDiamsWithRemovals(tree, tree.getRoot());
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
					if (diRemovalSets[i][iTip]){ // tip is in this removal set
						if (!MesquiteDouble.isCombinable(maxDelta) || deltaVi[i] > maxDelta) {
							maxDelta = deltaVi[i] ;
							iGuiltyEachTaxon[iTip] = i;
						}
					}
				}
				maxDeltaVi[iTip][jTree] = maxDelta;
			}
			//reportMemory
			/*if (jTree == 0){
				Debugg.errln("n62 downDiam[66] " + downDiam[66] + " upDiam[66] " + upDiam[66]);
				Debugg.errln(" \n" + MesquiteDouble.toString4(deltaVi[31]) + " " + MesquiteDouble.toString4(deltaVi[32]));
				Debugg.errln(" \ndiRemovalSets[31] " + Bits.toString(diRemovalSets[31]));
				Debugg.errln(" \ndiRemovalSets[32] " + Bits.toString(diRemovalSets[32]));
				Debugg.errln(" iGuiltyEachTaxon ]" + IntegerArray.toString(iGuiltyEachTaxon));
			}*/
		}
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
