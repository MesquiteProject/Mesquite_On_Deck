/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ClumpTreesDifferentSister;

import java.awt.*;

import mesquite.lib.*;
import mesquite.lib.duties.NumberForTree;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ColorDistribution;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.ThicketRenderingPackage;
import mesquite.soga.lib.TreeClumper;
import mesquite.soga.lib.TreeClumps;


/* ======================================================================== */
/** This  class is for modules to find clumps of trees for Thicket */
public class ClumpTreesDifferentSister extends TreeClumper  {

	/* @@@@@@@@@@@@@@ */
	public boolean loadModule(){
		return false;
	}
	/* @@@@@@@@@@@@@@ */

	double sisterCutoff = 1.0;
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		addMenuItem("For clumping, cutoff for sister clade match...", new MesquiteCommand("sisterCutoff", this)); 
		return true;
	}

	public String getName() {
		return "Same Sister to Blue Lineage versus Not";
	}
	public String getExplanation() {
		return "Divides trees into two clumps, whether or not the sister clade to the blue lineage is (approximately) the same as in the primary tree";
	}

	public String getNameForMenuItem() {
		return "Same Sister to Blue Lineage versus Not";
	}

	/*.................................................................................................................*/
	public boolean sensitiveToTreeSelection(){
		return false;
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("sisterCutoff " + sisterCutoff); 
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets the cutoff for similarity of sister clade", "[double]", commandName, "sisterCutoff")){
			Parser parser = new Parser(arguments);
			double temp= MesquiteDouble.fromString(parser);
			if (!MesquiteDouble.isCombinable(temp) && !MesquiteThread.isScripting())
				temp = MesquiteDouble.queryDouble(containerOfModule(), "Set sister similarity cutoff", "Cutoff similarity below which sister clade considered not matching:",  sisterCutoff, 0, 1.0);
			if (MesquiteDouble.isCombinable(temp)) {
				sisterCutoff=temp;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}

		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	public void getCladeMembership(MesquiteTree tree, int node, int targetNode, boolean inClade, int[] membership){
		if (targetNode == node)
			inClade = true;
		if (tree.nodeIsTerminal(node)){
			if (inClade)
				membership[tree.taxonNumberOfNode(node)] = 1;
			else
				membership[tree.taxonNumberOfNode(node)] = -1;

		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			getCladeMembership(tree, d, targetNode, inClade, membership);
		}
	}

	static int POS = 0;
	static int NEG = 1;

	public void downPass(MesquiteTree geneTree, int node, int[] speciesTreeMembership, int[][] downpassMatches){
		if (geneTree.nodeIsTerminal(node)){
			int taxon = geneTree.taxonNumberOfNode(node);
			if (speciesTreeMembership[taxon] == -1) //this is outside the clade in the species tree, but in the clade here: mismatch above!
				downpassMatches[node][NEG]++;
			else if (speciesTreeMembership[taxon] == 1) //this is inside the clade in the species tree
				downpassMatches[node][POS]++;

		}
		for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			downPass(geneTree, d, speciesTreeMembership, downpassMatches);
			downpassMatches[node][POS] +=  downpassMatches[d][POS];
			downpassMatches[node][NEG] +=  downpassMatches[d][NEG];
		}
		//	Debugg.errln("down at " + node + " pos " + downpassMatches[node][POS] + " neg " + downpassMatches[node][NEG]);
	}
	public void upPass(MesquiteTree geneTree, int node,  int[][] downpassMatches, int[][] uppassMatches){
		if (geneTree.getRoot() != node){
			int mother = geneTree.motherOfNode(node);
			for (int s = geneTree.firstDaughterOfNode(mother); geneTree.nodeExists(s); s = geneTree.nextSisterOfNode(s))
				if (s != node){
					uppassMatches[node][POS] +=  downpassMatches[s][POS]; //for now being in
					uppassMatches[node][NEG] +=  downpassMatches[s][NEG]; //for now being in
				}
			if (geneTree.getRoot() != mother){ //more than one above root, so add uppass
				uppassMatches[node][POS] +=  uppassMatches[mother][POS];
				uppassMatches[node][NEG] +=  uppassMatches[mother][NEG];
			}
		}
		//	Debugg.errln("up at " + node + " pos " + uppassMatches[node][POS] + " neg " + uppassMatches[node][NEG]);
		for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			upPass(geneTree, d, downpassMatches, uppassMatches);
		}
	}

	public void finalPass(MesquiteTree geneTree, int node, MesquiteTree speciesTree, int[][] downpassMatches, int[][] uppassMatches, MesquiteInteger minMismatch){
		int mismatch = downpassMatches[node][NEG];
		if (geneTree.getRoot() != node) {
			mismatch += uppassMatches[node][POS];
			//count this as possible mismatch only if this could be sister of blue, i.e. if mother's clade includes blue
			if (ArcUtils.anyDesignatedRecInSpeciesTree(geneTree, geneTree.motherOfNode(node), speciesTree, ThicketRenderingPackage.blueAncestryNR))
				minMismatch.setMeIfIAmMoreThan(mismatch);
		}
		//	Debugg.errln("  final in " + node + "= " + mismatch + " dNeg " + downpassMatches[node][NEG] +  " uPos " + uppassMatches[node][POS] + " " + minMismatch);
		for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			finalPass(geneTree, d, speciesTree, downpassMatches, uppassMatches, minMismatch);
		}
	}

	public TreeClumps findClumps(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree originalSpeciesTree, MesquiteTree speciesTree){
		if (clumps == null)
			clumps = new TreeClumps();
		int numTaxa = speciesTree.getTaxa().getNumTaxa();
		clumps.reset(geneTrees.size(), numTaxa);
		int[][] downpassMatches = new int[speciesTree.getNumNodeSpaces()][2];
		int[][] uppassMatches = new int[speciesTree.getNumNodeSpaces()][2];
		int[] cladeMembershipSpeciesTree = new int[numTaxa];
		int mrcaBlue = ArcUtils.mrcaDesignated(speciesTree, speciesTree.getRoot(), ThicketRenderingPackage.blueAncestryNR);
		if (mrcaBlue == speciesTree.getRoot()){
		}
		else {
			int sisterBlue = speciesTree.singleSisterOfNode(mrcaBlue);
			/*if (!speciesTree.nodeExists(sisterBlue)){
				Debugg.errln("OOOOOOOPs");
			}
			else
			 */
			//Debugg.errln("sisterBlue " + sisterBlue + " mrcaBlue " + mrcaBlue);
			getCladeMembership(speciesTree, speciesTree.getRoot(), sisterBlue, false, cladeMembershipSpeciesTree);
			//Debugg.errln("cladeMembership among taxa " + IntegerArray.toString(cladeMembershipSpeciesTree));
			MesquiteInteger minMismatch = new MesquiteInteger();
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
					IntegerArray.zeroArray(downpassMatches);
					IntegerArray.zeroArray(uppassMatches);
					//Debugg.errln("======= tree " + ig + " ========== ");
					downPass(geneTree, geneTree.getRoot(), cladeMembershipSpeciesTree, downpassMatches);
					upPass(geneTree, geneTree.getRoot(), downpassMatches, uppassMatches);
					minMismatch.setToUnassigned();
					finalPass(geneTree, geneTree.getRoot(), speciesTree, downpassMatches, uppassMatches, minMismatch);
					//Debugg.errln("  minMismatch " + minMismatch);
					int tipsInCommon = 0;
					for (int k = 0; k<downpassMatches.length; k++)
						if (geneTree.nodeIsTerminal(k) && (downpassMatches[k][POS] != 0 || downpassMatches[k][NEG] != 0)) tipsInCommon++;
					if (tipsInCommon != 0){
						double match = (tipsInCommon-minMismatch.getValue())*1.0/tipsInCommon;
						//Debugg.errln("     tree " + ig + " tipsInCommon " + tipsInCommon + " minMismatch " + minMismatch + " match " + match + " " + tipsInCommon);
						if (match >= sisterCutoff)
							clumps.assignments[ig] = 0;
						else 
							clumps.assignments[ig]= 1;
					}
					else clumps.assignments[ig] = -2; //too small

				}
				else clumps.assignments[ig] = -2; //too small
			}
			clumps.groupLabels[0] = "Mostly same sister to blue";
			clumps.labels[0] = "Mostly same sister clade to blue lineage";
			clumps.groupLabels[1] = "Different sister to blue";
			clumps.colors[0] = ColorDistribution.veryLightBlue;
			clumps.colors[1] = Color.white;
			clumps.labels[1] = "Different sister clade to lineage";
			clumps.explanation[0] = "" + clumps.numInClump((short)0) + " trees with yellow marked tip in sister to ancestral lineage of blue marked tips";
			clumps.explanation[1] = "" + clumps.numInClump((short)1) + " trees with yellow marked tip NOT in sister to ancestral lineage of blue marked tips";
		}
		return clumps;
	}



}


