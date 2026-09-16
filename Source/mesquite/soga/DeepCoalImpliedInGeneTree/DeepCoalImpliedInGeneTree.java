/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DeepCoalImpliedInGeneTree;

import mesquite.assoc.lib.ReconstructAssociation;
import mesquite.assoc.lib.TaxaAssociation;
import mesquite.lib.CommandChecker;
import mesquite.lib.CommandRecord;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.duties.DistanceBetween2Trees;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.GeneScoreOfTree;




/* ======================================================================== */
/**A wrapper class for SharedPartitions2Trees to serve as a number for a tree and a gene.*/
public class DeepCoalImpliedInGeneTree extends DistanceBetween2Trees implements GeneScoreOfTree {
	ReconstructAssociation reconstructTask;
	TaxaAssociation association = null;
	MesquiteTree tempGeneTree = null;
	MesquiteTree tempSpeciesTree = null;
	Taxon[] tempTaxonArray;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		CommandRecord cr = MesquiteThread.getCurrentCommandRecord();
		CommandRecord scrRec = new CommandRecord(true);
		MesquiteThread.setCurrentCommandRecord(scrRec);
		reconstructTask = (ReconstructAssociation)hireNamedEmployee(ReconstructAssociation.class, "#RecCoalescenceHistory");
		MesquiteThread.setCurrentCommandRecord(cr);
		if (reconstructTask == null)
			return sorry(getName() + " couldn't start because module to reconstruct association histories obtained.");
		reconstructTask.doCommandAsScripting("toggleUnrooted", "on");
		reconstructTask.doCommandAsScripting("toggleResolve", "on");
		reconstructTask.doCommandAsScripting("toggleUseLengths", "off");
		reconstructTask.setUseMenubar(false);
		return true;
	}
	public int getObjectUsed(){
		return TREE;
	}
	public void initialize(Tree t1, Tree t2) {
	}
/*	void updateTaxaAssociation(Taxa taxa){
		if (association != null && association.getContainingTaxa() == taxa && association.getContainedTaxa() == taxa){
			boolean matching = true;
			for (int it = 0; it<taxa.getNumTaxa() && matching; it++){
				if (!association.areAssociated(it, it) || association.getNumContained(it)!= 1 || association.getNumContaining(it) != 1)
					matching = false;
			}
			if (matching)
				return;
		}
		association = new TaxaAssociation();
		association.setTaxa(taxa, 0);
		association.setTaxa(taxa, 1);
		for (int it = 0; it<taxa.getNumTaxa(); it++)
			association.setAssociated(it, it, true);


	}*/

	/*NOTE: This requires the tree t1 to be of the same taxa block as the gene tree or matrix, i.e. be a concat tree, NOT a containing species tree
	 */
	//gene is either a tree or a matrix
	public void calculateNumberForGene(Tree t1, Object gene, int focalNodeInTargetTree, MesquiteNumber result, MesquiteString resultString){
		MesquiteTree geneTree = (MesquiteTree)gene;
		MesquiteTree speciesTree = (MesquiteTree)t1;
		clearResultAndLastResult(result);
		if (speciesTree.getTaxa() != geneTree.getTaxa())
			return;
		association = TaxaAssociation.getAutoAssociation(speciesTree.getTaxa(), association);
		//	Debugg.errln("BEFORE @@@@ " + t1.writeTreeSimpleByNames() + "   " + geneTree.writeTreeSimpleByNames());
		if (tempGeneTree == null || tempGeneTree.getTaxa()!= geneTree.getTaxa())
			tempGeneTree = new MesquiteTree(geneTree.getTaxa());
		tempGeneTree.setToClone(geneTree);
		if (tempSpeciesTree == null || tempSpeciesTree.getTaxa()!= tempSpeciesTree.getTaxa())
			tempSpeciesTree = new MesquiteTree(speciesTree.getTaxa());
		tempSpeciesTree.setToClone(speciesTree);
		//	Debugg.errln("\n##DCI##" + geneTree.getName() + " " + geneTree.writeTreeSimpleByNames(geneTree.getRoot(), false) ); 
		//	Debugg.errln("         temp = " +  tempTree.writeTreeSimpleByNames(tempTree.getRoot(), false));
		//	Debugg.errln("         species = " +  ((MesquiteTree)t1).writeTreeSimpleByNames(t1.getRoot(), false));
		MesquiteTree.pruneTaxaNotInCommon(tempSpeciesTree, tempGeneTree, false);
		/*int[] termInSpeciesTree = tempSpeciesTree.getTerminalTaxa(tempSpeciesTree.getRoot());
		int[] termInGeneTree = tempGeneTree.getTerminalTaxa(tempGeneTree.getRoot());
		for (int itg = 0; itg<termInGeneTree.length; itg++){ //prune so gene tree doesn't include extraneous, to speed process
			if (IntegerArray.indexOf(termInSpeciesTree, termInGeneTree[itg])<0)
				tempGeneTree.deleteClade(tempGeneTree.nodeOfTaxonNumber(termInGeneTree[itg]), false);
		}
		for (int its = 0; its<termInSpeciesTree.length; its++){ //prune so species tree doesn't include extraneous, to speed process and avoid counting unnec branches deep coalescing
			if (IntegerArray.indexOf(termInGeneTree, termInSpeciesTree[its])<0)
				tempSpeciesTree.deleteClade(tempSpeciesTree.nodeOfTaxonNumber(termInSpeciesTree[its]), false);
		}*/

		reconstructTask.calculateHistoryCost(tempSpeciesTree, tempGeneTree, association, result, resultString);
		//	Debugg.errln("result ##DCI##"  +  result + " " + ((MesquiteTree)tempTree).writeTreeSimpleByNames(tempTree.getRoot(), false));
	}

	public void calculateNumber(Tree t1, Tree t2, MesquiteNumber result, MesquiteString resultString){
		MesquiteTree geneTree = (MesquiteTree)t2;
		clearResultAndLastResult(result);
		if (t1.getTaxa() != geneTree.getTaxa())
			return;
		association = TaxaAssociation.getAutoAssociation(t1.getTaxa(), association);
		//	Debugg.errln("BEFORE @@@@ " + t1.writeTreeSimpleByNames() + "   " + geneTree.writeTreeSimpleByNames());
		if (tempGeneTree == null || tempGeneTree.getTaxa()!= geneTree.getTaxa())
			tempGeneTree = new MesquiteTree(geneTree.getTaxa());
		tempGeneTree.setToClone(geneTree);
		//Debugg.errln("\n##DCI##" + geneTree.getName() + " " + geneTree.writeTreeSimpleByNames(geneTree.getRoot(), false) ); 
		//	Debugg.errln("         temp = " +  tempTree.writeTreeSimpleByNames(tempTree.getRoot(), false));
		//	Debugg.errln("         species = " +  ((MesquiteTree)t1).writeTreeSimpleByNames(t1.getRoot(), false));

		reconstructTask.calculateHistoryCost(t1, tempGeneTree, association, result, resultString);
		//Debugg.errln("result ##DCI##"  +  result + " " + ((MesquiteTree)tempTree).writeTreeSimpleByNames(tempTree.getRoot(), false));
	}
	public boolean largerIsBetter(){
		return false;
	}
	public boolean isPrerelease(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return false;
	}
	public boolean usesFocalNode(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Deep Coalescences Implied in Gene Tree";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Counts the number of deep coalescent events required by a gene tree, for a concatenated (species) tree of the same taxa block.";
	}

}


