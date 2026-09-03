/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.treeflagging.TShrinkTesting;
/*~~  */

import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteListener;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.StatsUtil;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lists.lib.TreeListUtility;
import mesquite.treeflagging.lib.TreeShrinker;

/* ======================================================================== */
public class TShrinkTesting extends TreeListUtility { 
	/*.................................................................................................................
	 * @@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule() {
		return false;  
	}
	/* @@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@*/
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		return true;
	}
	/** if returns true, then requests to remain on even after operateData is called.  Default is false*/
	public boolean pleaseLeaveMeOn(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean isPrerelease(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return true;  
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
	double[][] maxDeltaVi;
	int kParam; //the maximum removal number
	/*.................................................................................................................*/
	void resetMemory(int numTaxa, int numNodeSpaces, int numTrees){
		if (di == null || di.length != numTaxa+1){
			di = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			diRemovalSets = new boolean[numTaxa+1][numTaxa]; //records, for each removal amount, the taxa in the most shrinking set
			vi = new double[numTaxa+1]; //records diam ratio for each removal amount, from i = 1 to i = n-2
			deltaVi = new double[numTaxa+1]; //records min diam for each removal amount, from i = 1 to i = n-2
			maxDeltaVi = new double[numTaxa+1][numTrees];
			DoubleArray.deassignArray(di);
		}
		else {
			DoubleArray.deassignArray(di);
			for (int jj = 0; jj<numTaxa; jj++)
				Bits.allFalse(diRemovalSets[jj]);
			DoubleArray.zeroArray(vi);
			DoubleArray.zeroArray(deltaVi);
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
	/*.................................................................................................................*/
	public void downPassDiameters(Tree tree, int node){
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
	public void upPassDiameters(Tree tree, int node){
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
	public void assessMinDiamsWithRemovals(Tree tree, int node){
		if (node != tree.getRoot()){
			double diamAbove = downDiam[node];
			double diamBelow = upDiam[node];
			int numTipsAbove = downTipCount[node];
			int numTipsBelow = upTipCount[node];
			if (!MesquiteDouble.isCombinable( di[numTipsAbove]) || di[numTipsAbove] > diamBelow){ //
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
	NameReference spotTypeNR = NameReference.getNameReference("spotType");
	NameReference spotSizeNR = NameReference.getNameReference("spotSize");
	NameReference spotColorNR = NameReference.getNameReference("spotColor");
	

	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnTrees(TreeVector trees){
		if (trees == null)
			return false;
		TreeShrinker shrinker = new TreeShrinker(trees);
		boolean[][] outlierTaxaInTrees = shrinker.shrink(0.15);
		
		/*&&&&&&&&&&&&&&&&&&&&*/
		
		int outlierMarked = 0;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		int numNodeSpaces = MesquiteTree.standardNumNodeSpaces(taxa);
		int numTrees = trees.size();

		for (int iT = 0; iT<numTaxa; iT++){
	/*
			for (int jTree = 0; jTree<numTrees; jTree++)
				if (!MesquiteDouble.isCombinable(maxDeltaVi[iT][jTree]))
					maxDeltaVi[iT][jTree]= 0;
			boolean[] outliers = StatsUtil.getOutliersUsingKDE(maxDeltaVi[iT], 0.05);
		//	Debugg.errln(" out " + iT + "=== " + Bits.toString(outliers));
 */
			if (outlierTaxaInTrees != null){
				for (int cTree=0; cTree<numTrees; cTree++){
					if (outlierTaxaInTrees[iT][cTree]){
						MesquiteTree tree = (MesquiteTree)trees.getTree(cTree);
						int branchFound = tree.nodeOfTaxonNumber(iT);
						tree.setAssociatedLong(spotTypeNR, branchFound, 0);
						tree.setAssociatedLong(spotSizeNR, branchFound, 32);
						tree.setAssociatedString(spotColorNR, branchFound, "#ff0000");
						tree.notifyListeners(this, new Notification(MesquiteListener.ANNOTATION_CHANGED));
						outlierMarked++;
					}
				}
			}
		}
		if (outlierMarked>0) {
			logln(""  + outlierMarked + " outliers found");
			trees.notifyListeners(this, new Notification(MesquiteListener.ELEMENT_CHANGED));
		}
		else
			
			logln("No outliers found");

		/*

		int[] correspondence = new int[numTrees];
		for (int iT = 0; iT<numTaxa; iT++){
			String s = "t" + iT;
			for (int jTree=0; jTree<numTrees; jTree++){
				s += " " + MesquiteDouble.toString4(maxDeltaVi[iT][jTree]);
				if (!MesquiteDouble.isCombinable(maxDeltaVi[iT][jTree]))
					maxDeltaVi[iT][jTree] = 0;
			}
			for (int it = 0; it<numTrees; it++) correspondence[it] = it;
			DoubleArray.sortByFirst(maxDeltaVi[iT], correspondence);
			boolean[] outliers = StatsUtil.getOutliersUsingKDE(maxDeltaVi[iT], 0.05);

			if (outliers != null){
			for (int cTree=0; cTree<correspondence.length; cTree++){
				if (outliers[cTree]){
					MesquiteTree tree = (MesquiteTree)trees.getTree(correspondence[cTree]);
					int branchFound = tree.nodeOfTaxonNumber(iT);
					 tree.setAssociatedLong(spotTypeNR, branchFound, 0);
						tree.setAssociatedLong(spotSizeNR, branchFound, 32);
						tree.setAssociatedString(spotColorNR, branchFound, "#ff0000");
						tree.notifyListeners(this, new Notification(MesquiteListener.ANNOTATION_CHANGED));
					Debugg.errln("found " + iT + " in tree " + correspondence[cTree]);
				}
			}
			}
			 		}

		/*
		 tree.setAssociatedLong(spotTypeNR, branchFound, currentSpotType);
		tree.setAssociatedLong(spotSizeNR, branchFound, currentSpotSize);
		tree.setAssociatedString(spotColorNR, branchFound, currentColorHex);
		 */
		return true;

	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Approx. TreeShrink Test";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Approx. TreeShrink Test.";
	}
}





