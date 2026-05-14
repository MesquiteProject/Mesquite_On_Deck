/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ASTRAL3FromGeneTrees;
/*~~  */


import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.soga.lib.ASTRALFromGeneTrees;

/* ======================================================================== */
public class ASTRAL3FromGeneTrees extends ASTRALFromGeneTrees {  
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return super.startJob(arguments, condition, hiredByName);
	}
	public boolean loadModule(){
		return true;
	}
	protected  String getOfficialAppNameInAppInfo() {
		return "ASTRAL3";
	}
	protected  String getProgramNameForDisplay() {
		return "ASTRAL-III";
	}
	protected String executionCommand(String ASTRALPath) {
		String command = "java -jar " +StringUtil.protectFilePath(ASTRALPath);
		return command;
	}
	protected String executionArguments(String geneTreesPath, String outputPath) {
		String command = "  -i " + geneTreesPath+ " -t 8 " + " -o " + outputPath;
		return command;
	}
	/*.................................................................................................................*/
	protected boolean multiThreaded(){
		return false;
	}

	protected Taxa getGeneTaxa(Taxa speciesTaxa){
		return speciesTaxa;
	}


}


