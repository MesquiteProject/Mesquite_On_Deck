/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ASTRAL4FromGeneTrees;
/*~~  */

import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;
import mesquite.soga.lib.ASTRALFromGeneTrees;

/* ======================================================================== */
public class ASTRAL4FromGeneTrees extends ASTRALFromGeneTrees {  
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return super.startJob(arguments, condition, hiredByName);
	}

	protected  String getOfficialAppNameInAppInfo() {
		return "ASTRAL4";
	}
	protected  String getProgramNameForDisplay() {
		return "ASTRAL-IV";
	}
	/*.................................................................................................................*/
	public String getName() {
		return getProgramNameForDisplay() + " Tree (1 Gene Copy /Species)";
	}
	public String getNameForMenuItem() {
		return getProgramNameForDisplay() + " Tree (1 Gene Copy /Species)...";
	}
	protected String executionCommand(String ASTRALPath) {
		String command = StringUtil.protectFilePath(ASTRALPath);
		return command;
	}
	
	/*
	 * ASTER algorithm first performs R (4 by default) rounds of search and then repeatedly performs S (4 by default) rounds of subsampling and exploration until no improvement found.

bin/astral4 -r R -s S -o OUTPUT_FILE INPUT_FILE 2>LOG_FILE
	 * */
	protected String executionArguments(String geneTreesPath, String outputPath) {
		String command =  "  -u 2 -t " + getNumThreads() + " -o " + outputPath + " " + geneTreesPath;
		return command;
	}

	protected Taxa getGeneTaxa(Taxa speciesTaxa){
		return speciesTaxa;
	}

}


