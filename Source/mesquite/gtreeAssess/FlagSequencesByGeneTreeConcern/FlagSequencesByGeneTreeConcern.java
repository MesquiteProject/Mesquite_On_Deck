/* Mesquite source code.  Copyright 2024 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.gtreeAssess.FlagSequencesByGeneTreeConcern;
/*~~  */




import java.awt.Checkbox;

import mesquite.gtreeAssess.lib.TreeFlagger;
import mesquite.gtreeAssess.lib.TreeFlaggerBranches;
import mesquite.gtreeAssess.lib.TreeFlaggerTips;
import mesquite.gtreeAssess.lib.TreeFlaggerWhole;
import mesquite.gtreeAssess.lib.TreeFlags;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.Snapshot;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.MatrixFlags;
import mesquite.lib.duties.MatrixFlaggerForTrimming;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.RadioButtons;

/* ======================================================================== */
public class FlagSequencesByGeneTreeConcern extends MatrixFlaggerForTrimming  {


	TreeFlagger flaggerTask;
	int whichFlagging = -1;
	// To do:
// Better words
	// have user choice as to how to handle branch flagging (smaller partition?)

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (!MesquiteThread.isScripting()){
			flaggerTask = (TreeFlagger)hireEmployee(TreeFlagger.class, "Criterion to assess concern about tree or its branches");
			if (flaggerTask == null)
				return sorry("an assessment module is needed.");
			if (!queryOptions())
				return sorry("user cancelled");
			addMenuItem("Which Gene Tree Flag to Use?", new MesquiteCommand("queryWhich", this));
		}
		return true;
	}
	/*.................................................................................................................*/
	public boolean queryOptions(){
		int tips = (flaggerTask instanceof TreeFlaggerTips) ? 1: 0;
		int branches = (flaggerTask instanceof TreeFlaggerBranches) ? 1: 0;
		int whole = (flaggerTask instanceof TreeFlaggerWhole) ? 1: 0;
		if (tips + branches + whole == 1){
			if (tips ==1)
				whichFlagging = 0;
			else if (branches ==1)
				whichFlagging = 1;
			else if (whole ==1)
				whichFlagging = 2;
			return true;
		}
		else if (tips + branches + whole == 0){
			return false;
		}		
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "What to Flag or Trim?", buttonPressed);  
		int tempWhich = whichFlagging;
		Debugg.errln("tempWhich " + tempWhich);
		if (tempWhich < 0)
			tempWhich = 0;
		RadioButtons rb = dialog.addRadioButtons(new String[]{"Sequence of any flagged taxon", "Sequences of smaller partition of marked branch", "Whole matrix if tree is flagged"},tempWhich);
		rb.getCheckbox(0).setEnabled(flaggerTask instanceof TreeFlaggerTips);
		rb.getCheckbox(1).setEnabled(flaggerTask instanceof TreeFlaggerBranches);
		rb.getCheckbox(2).setEnabled(flaggerTask instanceof TreeFlaggerWhole);
		if (!rb.getCheckbox(tempWhich).isEnabled()){
			if (tips == 0) {
			if (branches == 1)
				rb.setValue(1);
			else
				rb.setValue(2);
		}
		}
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			whichFlagging = rb.getValue();
		}
		dialog.dispose();
		boolean ok =  (buttonPressed.getValue()==0);
		return ok;
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();

		temp.addLine("setFlagger", flaggerTask);
		temp.addLine("setWhichFlag " + whichFlagging);

		return temp;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets flagger", "[name of module]", commandName, "setFlagger")) {
			TreeFlagger temp = (TreeFlagger)replaceEmployee(TreeFlagger.class, arguments, "Flagger", flaggerTask);
			if (temp != null){
				flaggerTask = temp;
				if (!MesquiteThread.isScripting())
					parametersChanged();
				return flaggerTask;
			}
		}
		else if (checker.compare(this.getClass(), "Sets which flagging to follow.", "[0 = tips, 1 = branches, 2 = whole]", commandName, "queryWhich")) {
			
			if (queryOptions())
					parametersChanged();

		}
		else if (checker.compare(this.getClass(), "Sets which flagging to follow.", "[0 = tips, 1 = branches, 2 = whole]", commandName, "setWhichFlag")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp != whichFlagging){
				whichFlagging = temp; 
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}

		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/

	/*.................................................................................................................*/
	public String getVersion() {
		return "1.0";
	}

	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}
	/*.................................................................................................................*
	public void changed(Object caller, Object obj, Notification notification){
		if (Notification.appearsCosmetic(notification))
			return;
		if (obj == taxa)
			parametersChanged();
	}

	/*.................................................................................................................*/
	TreeVector linkedTrees;
	Tree findLinkedTree(CharacterData data, TreeVector vector){
		for (int itr = 0; itr<vector.size(); itr++){
			MesquiteTree tree = (MesquiteTree) vector.getTree(itr);
			CharacterData d = tree.findLinkedMatrix(getProject());
			if (d == data){
				return tree;
			}
		}
		return null;
	}
	public MesquiteBoolean userAborted = new MesquiteBoolean(false);

	TreeFlags treeFlags;
	static int warnings = 0;
	/*======================================================*/
	public MatrixFlags flagMatrix(CharacterData data, MatrixFlags flags) {

		if (data!=null){
			if (flags == null)
				flags = new MatrixFlags(data);
			else 
				flags.reset(data);
			if (flaggerTask == null)
				return flags;
			if (linkedTrees == null)
				linkedTrees = data.chooseLinkedTreeVector(containerOfModule(), getProject());
			if (linkedTrees == null) {
				if (warnings++ <20)
					MesquiteMessage.println("No tree block found that contains tree linked to matrix.");
				return flags;
			}
			Tree tree = findLinkedTree(data, linkedTrees);

			if (tree == null) {
				if (warnings++ <20)
					MesquiteMessage.println("No tree found that is linked to matrix.");
				return flags;
			}

			if (treeFlags != null)
				treeFlags.clear();
			userAborted.setValue(false);

			treeFlags = flaggerTask.flagTree(tree, linkedTrees, treeFlags, userAborted);
			if (userAborted.getValue())
				iQuit();   
			if (treeFlags.anyFlagsSet()){
				if (flaggerTask instanceof TreeFlaggerTips && (whichFlagging >=0 && whichFlagging == 0)){
					if (treeFlags.anyTaxonFlagsSet())
						for (int it = 0; it< data.getTaxa().getNumTaxa(); it++){
						if (treeFlags.isTaxonFlagOn(it)) {
							flags.setTaxonFlag(it, true);
						}
					}
				}
				else if (flaggerTask instanceof TreeFlaggerBranches && (whichFlagging >=0 && whichFlagging == 1)){  
					if (treeFlags.numBranchFlagsSet()==1) {
						int numTaxaInTree = tree.numberOfTerminalsInClade(tree.getRoot());
						int branchFlagged = firstBranchFlagged(treeFlags);
						int numTaxaInFlaggedClade = tree.numberOfTerminalsInClade(branchFlagged);
						boolean flagClade =  (numTaxaInFlaggedClade*2 <=numTaxaInTree); //flag not in clade
						flagRec(tree, tree.getRoot(), flags, branchFlagged, !flagClade);
					}
				}
				else {
					if (treeFlags.getTreeFlag() && (whichFlagging >=0 && whichFlagging == 2)){
						for (int it = 0; it< data.getTaxa().getNumTaxa(); it++)
							flags.setTaxonFlag(it, true);
					}
				}
			}
		}

		return flags;
	}
	/*=========================================================================================================*/
	private int firstBranchFlagged(TreeFlags treeFlags){
		for (int ib = 0; ib< treeFlags.size(); ib++){
		if (treeFlags.isBranchFlagOn(ib)) 
			return ib;
		}
		return -1;
	}
	/*_________________________________________________*/
	private void flagRec(Tree tree, int node, MatrixFlags flags, int target, boolean doIt) {

		if (node == target)
			doIt = ! doIt;
		if (tree.nodeIsTerminal(node)){
			if (doIt)
				flags.setTaxonFlag(tree.taxonNumberOfNode(node), true);

		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			flagRec(tree, d, flags, target, doIt);

	}	


	/*.................................................................................................................*/
	public String getName() {
		return "Flag Sequences Suspicious in Gene Tree";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags sequences using one of the methods that detects concerning sequences using the gene tree." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
}


