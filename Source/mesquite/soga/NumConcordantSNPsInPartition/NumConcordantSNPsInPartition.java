/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.NumConcordantSNPsInPartition;

import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.lib.CommandChecker;
import mesquite.lib.CompatibilityTest;
import mesquite.lib.Debugg;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteModule;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.duties.NumberForMatrixAndTree;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.Snapshot;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.GeneScoreOfTree;
import mesquite.soga.lib.MatrixAndBits;




/* ======================================================================== */
/**A wrapper class for NumCharsInformativeConcordant to serve as a number for a matrix and a gene.*/

public class NumConcordantSNPsInPartition extends MesquiteModule implements GeneScoreOfTree {

	NumberForMatrixAndTree concordantSNPsTask;
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		concordantSNPsTask = (NumberForMatrixAndTree)hireNamedEmployee(NumberForMatrixAndTree.class, "#NumCharsInformativeConcordant");
		if (concordantSNPsTask == null)
		return sorry("Sorry, NumCharsInformativeConcordant module not found");
		return true;
	}

	public Class getDutyClass() {
		return NumConcordantSNPsInPartition.class;
	}
  	
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("concordantSNPsTask", concordantSNPsTask);
		return temp;
	}
	
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Gets employee", null, commandName, "concordantSNPsTask")) {
			return concordantSNPsTask;
		}
		else
			return  super.doCommand(commandName, arguments, checker);
	}
	public int getObjectUsed(){
		return SITEPARTITION;
	}

	/*.................................................................................................................*/
	/** Returns CompatibilityTest so other modules know if this is compatible with some object. */
	public CompatibilityTest getCompatibilityTest(){return new RequiresAnyMolecularData();}

int count = 0;
	//gene is either a tree or a matrix
	public void calculateNumberForGene(Tree t1, Object gene, int focalNodeInTargetTree, MesquiteNumber result, MesquiteString resultString){
		MatrixAndBits mg = (MatrixAndBits)gene;
		concordantSNPsTask.calculateNumber(t1, (MCharactersDistribution)mg.data.getMCharactersDistribution(), mg.charsToInclude, result, resultString);
		count++;
	}

	public boolean largerIsBetter(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return true;
	}
	public boolean usesFocalNode(){
		return false;
	}

	public boolean isPrerelease(){  //needs to be something other than just parsimony informative?!?!?
		return true;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Num. SNPs in Gene (Partitions) Concordant with Tree";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Counts how many SNPs in a group of characters (partition) in a concatenated matrix are concordant with the tree while also being unordered-parsimony informative";
	}

}


