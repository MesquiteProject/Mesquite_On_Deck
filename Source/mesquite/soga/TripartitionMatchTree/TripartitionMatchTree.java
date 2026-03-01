/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.TripartitionMatchTree;
/*~~  */

import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.StringArray;
import mesquite.lib.duties.DistanceBetween2Trees;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.GeneScoreOfTree;



/* ======================================================================== */
public class TripartitionMatchTree extends MesquiteModule implements GeneScoreOfTree {
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	public void employeeQuit(MesquiteModule m){
		iQuit();
	}
	public boolean largerIsFurther(){  
		return false;
	}


	/** Called to provoke any necessary initialization.  This helps prevent the module's intialization queries to the user from
   	happening at inopportune times (e.g., while a long chart calculation is in mid-progress)*/
	public void initialize(Tree t1, Tree t2) {

	}

	MesquiteTree tree1eq, tree2eq;
	public void calculateNumberForGene(Tree t1, Object gene, int focalNode, MesquiteNumber result, MesquiteString resultString){
		calculateNumber(t1, (Tree)gene,  focalNode, result, resultString);
	}
	public boolean largerIsBetter(){
		return true;
	}
	public boolean usesFocalNode(){
		return true;
	}

	/*.................................................................................................................*/
	public void findTripartition(Tree tree, int node, int focalNode, Bits inClade, Bits inSister, Bits inBelow, boolean inFocalClade, boolean inSisterClade, boolean report) {
		if (node == focalNode)
			inFocalClade = true;
		if (tree.nodeIsTerminal(node)){
			int taxon = tree.taxonNumberOfNode(node);
			if (inFocalClade)
				inClade.setBit(taxon, true);
			else if (inSisterClade)
				inSister.setBit(taxon, true);
			else
				inBelow.setBit(taxon, true);

		}
		boolean isAttachmentOfFocal = false;
		if (!inSisterClade  && !inFocalClade)
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
				if (d == focalNode)
					isAttachmentOfFocal = true;
		if (report)
		Debugg.errln("  node " + node + " inFocal " + inFocalClade + " inSister " + inSisterClade + " isAttachmentOfFocal " + isAttachmentOfFocal);
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			findTripartition(tree, d, focalNode, inClade,  inSister,  inBelow, inFocalClade, isAttachmentOfFocal && d != focalNode, report);

	}

	Bits[] chunkInTargetTree;
	Bits[] chunkInGeneTree;
	/*.................................................................................................................*/
	public void calculateNumber(Tree targetTree, Tree geneTree, int focalNodeInTargetTree, MesquiteNumber result, MesquiteString resultString) {
		if (result==null)
			return;
		//Debugg.errln("focal " + focalNodeInTargetTree + " targetTree " + targetTree.writeTreeSimpleByNames() + " " + geneTree + " " + geneTree.writeTreeSimpleByNames());
		clearResultAndLastResult(result);
		if (targetTree == null)
			return;
		if (geneTree == null)
			return;
		int numTaxa = targetTree.getTaxa().getNumTaxa();
		if (chunkInTargetTree ==  null){
			chunkInTargetTree = new Bits[3];
			chunkInGeneTree = new Bits[3];
			for (int i= 0; i<3; i++){
				chunkInTargetTree[i] = new Bits(numTaxa);
				chunkInGeneTree[i] = new Bits(numTaxa);
			}
		}
		else if (chunkInTargetTree[0].getSize() != numTaxa){
			for (int i= 0; i<3; i++){
				chunkInTargetTree[i].resetSize(numTaxa);
				chunkInGeneTree[i].resetSize(numTaxa);
			}
		}
		for (int i= 0; i<3; i++){
			chunkInTargetTree[i].clearAllBits();
			chunkInGeneTree[i].clearAllBits();
		}

		// The tripartition consistes of the three parts of the tree of the clade of hte focal node, and the upper and lower nodes of the branch to which it attaches.
		findTripartition(targetTree, targetTree.getRoot(), focalNodeInTargetTree, chunkInTargetTree[0], chunkInTargetTree[1], chunkInTargetTree[2], focalNodeInTargetTree == targetTree.getRoot(), false, false);

		boolean atLeastOneMismatchFound = false;
		boolean matchFound = false;
		String matchString = "";
		String mismatchString = "";
		//Now, can we find this tripartition in the gene tree? If so, then the result is 1. If not, the result is -1;
		for (int gNode = 0; gNode < geneTree.getNumNodeSpaces(); gNode++){
			if (geneTree.nodeExists(gNode)){

				findTripartition(geneTree, geneTree.getRoot(), gNode, chunkInGeneTree[0], chunkInGeneTree[1], chunkInGeneTree[2], gNode == geneTree.getRoot(), false, false);
				//Find out if the partitions can be matched up.. They can be, if each overlaps with one and only one
				int match = matchFound();
				if (match == 1){
					matchFound = true;
					matchString = "  chunks in gene tree " + gNode + " inClade " +chunkInGeneTree[0] + " inSister " + chunkInGeneTree[1] + " inBelow " +chunkInGeneTree[2];
					break;
				}
				else if (match == -1){
					atLeastOneMismatchFound = true;
					mismatchString = "  chunks in gene tree " + gNode + " inClade " +chunkInGeneTree[0] + " inSister " + chunkInGeneTree[1] + " inBelow " +chunkInGeneTree[2];
				}

			}
			for (int i= 0; i<3; i++)
				chunkInGeneTree[i].clearAllBits();
		}

		if (matchFound){
			result.setValue(1);
			if (verbose){
			Debugg.printStackTrace("################ MATCH ======== ");
			Debugg.errln("  TARGET: focal " + focalNodeInTargetTree + " targetTree " + targetTree.writeTreeSimpleByNames());
			Debugg.errln("  GENE TREE " + geneTree.writeTreeSimpleByNames());
			Debugg.errln("  chunks in target inClade " +chunkInTargetTree[0] + " inSister " + chunkInTargetTree[1] + " inBelow " +chunkInTargetTree[2]);
			Debugg.errln(matchString);
			}
		}
		else if (atLeastOneMismatchFound){
			result.setValue(-1);
			if (verbose){
			Debugg.errln("vvvvvvvvvvvvvv MISMATCH ======== ");
			Debugg.errln("  TARGET: focal " + focalNodeInTargetTree + " targetTree " + targetTree.writeTreeSimpleByNames());
			Debugg.errln("  GENE TREE " + geneTree.writeTreeSimpleByNames());
			Debugg.errln("  chunks in target inClade " +chunkInTargetTree[0] + " inSister " + chunkInTargetTree[1] + " inBelow " +chunkInTargetTree[2]);
			Debugg.errln(mismatchString);
			}
		}
		else
		result.setValue(0);
		if (resultString!=null) {
			resultString.setValue("match: "+ result.toString());
		}
		saveLastResult(result);
		saveLastResultString(resultString);
	}
	boolean verbose = false;
	int matchFound(){
		int numT0 = numOverlaps(chunkInTargetTree[0], chunkInGeneTree);
		int numT1 = numOverlaps(chunkInTargetTree[1], chunkInGeneTree);
		int numT2 = numOverlaps(chunkInTargetTree[2], chunkInGeneTree);
		if (numT0 > 1 || numT1 > 1 || numT2 > 1)
			return -1;
		if (numT0 == 0 || numT1 == 0 || numT2 == 0)
			return 0;
		numT0 = numOverlaps(chunkInGeneTree[0], chunkInTargetTree);
		numT1 = numOverlaps(chunkInGeneTree[1], chunkInTargetTree);
		numT2 = numOverlaps(chunkInGeneTree[2], chunkInTargetTree);
		if (numT0 > 1 || numT1 > 1 || numT2 > 1)
			return -1;
		if (numT0 == 0 || numT1 == 0 || numT2 == 0)
			return 0;
		return 1;
	}
	int numOverlaps(Bits b, Bits[] arr){
		int num = 0;
		for (int i=0; i<3; i++)
			if (b.anyCommonBits(arr[i]))
				num++;
		return num;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}


	/*.................................................................................................................*/
	public String getName() {
		return "Tripartition Match for Focal Node";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Calculates whether the gene tree has the same tripartion at the focal node: the descendent clade, and the above and below parts of the branch to which it attached.";
	}
	/*.................................................................................................................*/
	public int getObjectUsed(){
		return TREE;
	}
	public Class getDutyClass() {
		return GeneScoreOfTree.class;
	}
}

