/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.xExportMarkedSequences;
/*~~  */

import mesquite.lib.Associable;
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.ListableVector;
import mesquite.lib.MesquiteFile;
import mesquite.lib.NameReference;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.table.MesquiteTable;
import mesquite.lib.taxa.Taxa;
import mesquite.lists.lib.CharMatricesListUtility;
import mesquite.lists.lib.CharMatricesListUtilitySecondary;

/* ======================================================================== */
public class xExportMarkedSequences extends CharMatricesListUtilitySecondary { 
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		return true;
	}
	/** if returns true, then requests to remain on even after operateData is called.  Default is false*/
	public boolean pleaseLeaveMeOn(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean isPrerelease(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return false;  
	}
	NameReference markedNR = NameReference.getNameReference("marked");

	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnDatas(ListableVector datas, MesquiteTable table){
		if (datas == null)
			return false;
		StringBuffer buffer = new StringBuffer();
		for (int k = 0; k< datas.size(); k++){
			CharacterData data = (CharacterData)datas.elementAt(k);
			boolean found = false;
			Taxa taxa = data.getTaxa();
			Associable taxInfo = data.getTaxaInfo(false);
			if (taxInfo != null){
				Bits bits = taxInfo.getAssociatedBits(markedNR);
				if (bits != null){
					for (int it=0; it<taxa.getNumTaxa(); it++) {
						if (bits.isBitOn(it)) {
							if (!found){
								buffer.append("Matrix = " + data.getName() + StringUtil.lineEnding());
								found = true;
							}
							buffer.append("Taxon = " + taxa.getTaxonName(it) + StringUtil.lineEnding());
						}
					}
				}
			}
			if (found)
				buffer.append(StringUtil.lineEnding());
		}
		if (buffer.length() > 0)
			MesquiteFile.putFileContentsQuery("Where to save list of marked sequences?", buffer.toString(),false);

		return true;

	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Export List of Marked Sequences";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Export List of Marked Sequences...";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Exports a list of marked sequences, e.g. to import into another project.";
	}
}





