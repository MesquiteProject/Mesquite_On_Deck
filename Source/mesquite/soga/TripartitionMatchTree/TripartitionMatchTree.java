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

import java.awt.Point;

import mesquite.categ.lib.CategoricalState;
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteBoolean;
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


	int stateInClade = 1<<0;
	int stateInSister = 1<<1;
	int stateInBelow = 1<<2;
	/*.................................................................................................................*/

	public void getTripartitionStatesFromTarget(Tree tree, int node, int focalNode, IntegerArray states, boolean inFocalClade, boolean inSisterClade, boolean report) {
		if (node == focalNode)
			inFocalClade = true;
		if (tree.nodeIsTerminal(node)){
			int taxon = tree.taxonNumberOfNode(node);
			if (inFocalClade)
				states.setValue(taxon, stateInClade);
			else if (inSisterClade)
				states.setValue(taxon, stateInSister);
			else
				states.setValue(taxon, stateInBelow);

		}
		boolean isAttachmentOfFocal = tree.motherOfNode(focalNode) == node;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			getTripartitionStatesFromTarget(tree, d, focalNode, states, inFocalClade, inSisterClade || ( isAttachmentOfFocal && d != focalNode), report);

	}
	int cardinality(int s){
		return CategoricalState.cardinality(s);
	}
	class StatesAbove {
		public int unionAbove = 0;
		public int collisionStates = 0;
		public int sideState = 0;
		public boolean problem = false;
		public StatesAbove(int a,int c,  int s, boolean p){
			unionAbove = a;
			collisionStates = c;
			sideState = s;
			problem = p;
		}
	}
	/*Union all the way down. 
	 * After going through daughters, if no collisions above, and multiple states among daughters, then lock that set as a collision
	 * If any collisions above, and there are two collisions or . 
	 * */
	public StatesAbove assessTriPartition(Tree tree, int node, IntegerArray states) {
		if (tree.nodeIsTerminal(node)){
			int stateInTaxon = states.getValue(tree.taxonNumberOfNode(node));
			return new StatesAbove(stateInTaxon, 0, 0, false);
		}
		int unionOfCollisions = 0;
		int unionOfSingletons = 0;
		boolean problem = false;
		int unionOfSideStates = 0;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			StatesAbove statesD = assessTriPartition(tree, d, states);
			problem = problem | statesD.problem;
			unionOfSideStates = unionOfSideStates | statesD.sideState;
			if (cardinality(statesD.unionAbove)>1){
				if (cardinality(unionOfCollisions) != 0) //two collisions! bad!
					problem = true;
				unionOfCollisions = unionOfCollisions | statesD.unionAbove;
			}
			else {
				unionOfSingletons = unionOfSingletons | statesD.unionAbove;
				unionOfCollisions = unionOfCollisions | statesD.collisionStates;
			}
		}
		if (!problem){  //following is to assess for problem
			if (unionOfCollisions != 0){ //at least one collision found but seems OK
				//if singletons have more than one state, bad (effectively, two collisions total)
				if (cardinality(unionOfSingletons)>1)
					problem = true;
				//if there are no singletons, OK
				else if (unionOfSingletons != 0){
					//Singletons have one state, side states are so far empty, so use singletons as side states
					if (unionOfSideStates == 0){
						unionOfSideStates = unionOfSingletons;
					}
					//Singletons have one state, and it's not the same as the side state from above, bad
					else if (unionOfSingletons != unionOfSideStates)
						problem = true;
					//singletons must have one state, and it's the same as side states, so continue!
					else {
					}
				}
			}
			else if (cardinality(unionOfSingletons)>1){ //collision here!
				unionOfCollisions = unionOfSingletons;
			}
		}
		return new StatesAbove((unionOfSingletons | unionOfCollisions), unionOfCollisions, unionOfSideStates, problem);

	}

	/*.................................................................................................................*/
	/*.................................................................................................................*/
	public boolean loadModule(){
		return false;
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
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

		IntegerArray states = new IntegerArray(numTaxa);
		states.resetSize(numTaxa);
		states.zeroArray();
		verbose = false;
		// The tripartition consistes of the three parts of the tree of the clade of hte focal node, and the upper and lower nodes of the branch to which it attaches.
		getTripartitionStatesFromTarget(targetTree, targetTree.getRoot(), focalNodeInTargetTree, states, focalNodeInTargetTree == targetTree.getRoot(), false, false);
		String matchString = "";
		String mismatchString = "";
		//Now, can we find this tripartition in the gene tree? If so, then the result is 1. If not, the result is -1;
		StatesAbove assessment = assessTriPartition(geneTree, geneTree.getRoot(), states);
		verbose = false;
		
		//outcomes are: no conflict, conflict. If statesSeen is all 3 and no conflict, then MATCH.
		int numStates = cardinality(assessment.unionAbove);
		if (assessment.problem){
			result.setValue(-1);
			if (verbose){
				Debugg.errln("vvvvvvvvvvvvvv MISMATCH ======== ");
				Debugg.errln("  TARGET: focal " + focalNodeInTargetTree + " targetTree " + targetTree.writeTreeSimpleByNames());
				Debugg.errln("  STATES " + states);
				Debugg.errln("  GENE TREE " + geneTree.writeTreeSimpleByNames());
				Debugg.errln(mismatchString);
			}
		}
		else if (numStates < 3){  // not enough taxa in gene tree to make tripartition
			if (verbose){Debugg.errln(".................. NOT ENOUGH ======== ");
			Debugg.errln("  TARGET: focal " + focalNodeInTargetTree + " targetTree " + targetTree.writeTreeSimpleByNames());
			Debugg.errln("  STATES " + states);
			Debugg.errln("  GENE TREE " + geneTree.writeTreeSimpleByNames());
			}
			//	Debugg.errln(" numStates " + numStates + " count " + count.getValue());
			result.setValue(0);
		}
		else  {
			result.setValue(1);
			if (verbose){
				Debugg.errln("!!!!!!!!!!!!!!!!!!!!!!!!! MATCH ======== ");
				Debugg.errln("  TARGET: focal " + focalNodeInTargetTree + " targetTree " + targetTree.writeTreeSimpleByNames());
				Debugg.errln("  STATES " + states);
				Debugg.errln("  GENE TREE " + geneTree.writeTreeSimpleByNames());
				//		Debugg.errln(" numStates " + numStates + " count " + count.getValue());
				//	Debugg.errln("  chunks in target inClade " +chunkInTargetTree[0] + " inSister " + chunkInTargetTree[1] + " inBelow " +chunkInTargetTree[2]);
				Debugg.errln(matchString);
			}
		}

		if (resultString!=null) {
			resultString.setValue("match: "+ result.toString());
		}
		saveLastResult(result);
		saveLastResultString(resultString);
	}

	boolean verbose = false;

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

