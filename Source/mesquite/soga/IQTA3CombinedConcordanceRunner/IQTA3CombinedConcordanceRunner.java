/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.IQTA3CombinedConcordanceRunner;
/*~~  */


import java.util.zip.CRC32;

import mesquite.lib.CommandChecker;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteString;
import mesquite.lib.Snapshot;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.ASTRAL3ConcordanceRunner.ASTRAL3ConcordanceRunner;
import mesquite.soga.IQTREEConcordanceRunner.IQTREEConcordanceRunner;
import mesquite.soga.lib.ConcordanceSource;

/* ======================================================================== */
public class IQTA3CombinedConcordanceRunner extends ConcordanceSource {  
	IQTREEConcordanceRunner iqtRunner;
	ASTRAL3ConcordanceRunner a3Runner;
	TreeSource treeSourceTask;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (iqtRunner == null)
			iqtRunner = (IQTREEConcordanceRunner)hireNamedEmployee(IQTREEConcordanceRunner.class, "#IQTREEConcordanceRunner");
		if (a3Runner == null)
			a3Runner = (ASTRAL3ConcordanceRunner)hireNamedEmployee(ASTRAL3ConcordanceRunner.class, "#ASTRAL3ConcordanceRunner");

		if (iqtRunner == null || a3Runner == null) 
			return sorry(getName() + " couldn't start.");
		treeSourceTask= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		if (treeSourceTask == null)
			return false;
		return true;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Live IQ-TREE & ASTRAL3 Concordance Analysis";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Uses a tree and a block of gene trees to do a concordance analysis using both IQ-TREE and ASTRAL3";
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getTreeSource", treeSourceTask);
		temp.addLine("getIQTRunner", iqtRunner);
		temp.addLine("getA3Runner", a3Runner);
		return temp;
	}
	boolean suppressed = true;
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Returns the module that runs the IQ-TREE concordance analysis", null, commandName, "getIQTRunner")) {
			return iqtRunner;
		}
		else if (checker.compare(this.getClass(), "Returns the module that runs the ASTRAL-III concordance analysis", null, commandName, "getA3Runner")) {
			return a3Runner;
		}
		else if (checker.compare(this.getClass(), "Gets the tree source task", null, commandName, "getTreeSource")) {
			return treeSourceTask;
		}

		else
			return super.doCommand(commandName, arguments, checker);
	}
	/*.................................................................................................................*/
	long previousFormChecksum = 0;
	Object[] previousResults;
	/*.................................................................................................................*/
	public Object[] getConcordanceResults(Tree speciesTree, MesquiteString resultString){  //returns the annotated tree
		long checksum = ((MesquiteTree)speciesTree).getFormChecksum();
		boolean recalc = (previousResults == null) || (checksum != previousFormChecksum);
		previousFormChecksum = checksum;

		if (recalc){
			Object[] results = new Object[2];
			ProgressIndicator progIndicator = new ProgressIndicator(getProject(),"Concordance analysis via IQ-TREE and ASTRAL-III", "", 10, true);
			progIndicator.start();
			progIndicator.toFront();
			results[0] = iqtRunner.doIQTCA(speciesTree, treeSourceTask, progIndicator); //6 increments here
			progIndicator.toFront();
			results[1] = a3Runner.doASTRAL3(speciesTree, treeSourceTask, progIndicator); //4 increments here
			previousResults = results;
			progIndicator.goAway();
			progIndicator = null;
	}
		return previousResults;
	}
	/*.................................................................................................................*/
	public String getParametersText(){
		return iqtRunner.getParametersText();
	}
	/*.................................................................................................................*/

	public boolean OKToStampFactors(){
		return true;
	}





}


