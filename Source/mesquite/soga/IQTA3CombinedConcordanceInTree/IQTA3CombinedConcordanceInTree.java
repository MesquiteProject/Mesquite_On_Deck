/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.IQTA3CombinedConcordanceInTree;
/*~~  */


import mesquite.lib.Debugg;
import mesquite.lib.MesquiteLong;
import mesquite.lib.MesquiteString;
import mesquite.lib.NameReference;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.soga.lib.ASTRAL3ConcordanceResult;
import mesquite.soga.lib.ASTRALLiaison;
import mesquite.soga.lib.ConcordanceSource;
import mesquite.soga.lib.IQTConcordanceResult;

/* ======================================================================== */
public class IQTA3CombinedConcordanceInTree extends ConcordanceSource {  

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Concordance Factors Attached to Tree";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Extracts concordance analysis results already attached (stapled) to the tree";
	}
	/*.................................................................................................................*/
	long previousFormChecksum = 0;
	/*.................................................................................................................*/
	public Object[] getConcordanceResults(Tree speciesTree, MesquiteString resultString){  //returns the annotated tree
		//if tree has changed topology since read, should be treated as no longer good
		MesquiteLong storedChecksum = (MesquiteLong)((MesquiteTree)speciesTree).getAttachment("formChecksumIQTA3", MesquiteLong.class);
		long treeChecksum = ((MesquiteTree)speciesTree).getFormChecksum();
		
		if (storedChecksum != null && storedChecksum.getValue() != treeChecksum){
			if (resultString!= null)
				resultString.setValue("Concordance analysis results out of date, because tree has changed since they were calculated or stored.");
			return null;
		}
		if (IQTConcordanceResult.anyUpsideDown((MesquiteTree)speciesTree) || ASTRALLiaison.anyUpsideDown((MesquiteTree)speciesTree)){
			if (resultString!= null)
			resultString.setValue("WARNING: The tree has been rerooted, and so the previous concordance results no longer apply");
			return null;
		}
		if (!IQTConcordanceResult.anyConcordanceInfo((MesquiteTree)speciesTree) && !ASTRALLiaison.anyASTRALInfo((MesquiteTree)speciesTree)){
			if (resultString!= null)
			resultString.setValue("No IQ-TREE or ASTRAL concordance information is attached to this tree.");
			return null;
		}

		if (storedChecksum == null){
			if (resultString!= null)
				resultString.setValue("Warning: The tree does not have IQTA3 checksum stored. This puts the concordance analysis results at risk of being out of date, because the tree may have changed since they were calculated or stored.");
		}
		else
			if (resultString!= null)
				resultString.setValue("");
		Object[] results = new Object[2];
		results[0] = IQTConcordanceResult.retrieveFromTree((MesquiteTree)speciesTree);
		results[1] = ASTRAL3ConcordanceResult.retrieveFromTree((MesquiteTree)speciesTree);
		return results;
	}
	/*.................................................................................................................*/

	public boolean OKToStampFactors(){
		return false;
	}





}


