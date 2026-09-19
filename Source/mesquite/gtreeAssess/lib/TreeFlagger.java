/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.gtreeAssess.lib;

import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteModule;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;


/* ======================================================================== */
/**Flags branches, tips, or whole gene tree, e.g. for trimming*/

public abstract class TreeFlagger extends MesquiteModule  {

	public Class getDutyClass() {
		return TreeFlagger.class;
	}
	public String getDutyName() {
		return "Tree Flagger";
	}
	public String[] getDefaultModule() {
		return new String[] {"#FlagTreeByPhyloPyPruner", "#FlagTreeByTreeShrink", "#FlagTreeByRatioLongestBranches"};
	}

	
	public void deassignCalculations(){
	}

	public abstract TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted); //if input flags is null, make one and return it. Otherwise, adjust the one input.

	public abstract String flagToken(); //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";

	public abstract String explainFlag();
	
	/*protected boolean forTrimming(){
		return getHiredAs() == MatrixFlaggerForTrimming.class;
	}
	*/
	/*.................................................................................................................*
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		if (exporter != null)
			temp.addLine("getInterpreter", exporter);
		return temp;
	}
	/*.................................................................................................................*
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets the option.", "[integer]", commandName, "getInterpreter")) {
			if (exporter == null)
				exporter = (FileInterpreterI)hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaDNA");
			return exporter;
		}
		else
			return super.doCommand(commandName, arguments, checker);
	}

*/

}


