/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.DeleteMarkedSequences;
/*~~  */

import mesquite.categ.lib.MolecularDataAlterer;
import mesquite.lib.Associable;
import mesquite.lib.AssociableWithSpecs;
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.MesquiteListener;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.ResultCodes;
import mesquite.lib.UndoReference;
import mesquite.lib.characters.AltererMetadata;
import mesquite.lib.characters.CharInclusionSet;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.DataAlterer;
import mesquite.lib.duties.DataAltererParallelizable;
import mesquite.lib.table.MesquiteTable;
import mesquite.lib.taxa.Taxa;

/* ======================================================================== */
public class DeleteMarkedSequences extends MolecularDataAlterer  implements DataAltererParallelizable {
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}


	NameReference markedNR = NameReference.getNameReference("marked");
	/*.................................................................................................................*/
	/** Called to alter data in those cells selected in table*/
	public int alterData(CharacterData data, MesquiteTable table,  UndoReference undoReference){
		boolean changed = false;
		Taxa taxa = data.getTaxa();
		Associable taxInfo = data.getTaxaInfo(false);
		if (taxInfo != null){
			Bits bits = taxInfo.getAssociatedBits(markedNR);
			if (bits != null){
				for (int it=0; it<taxa.getNumTaxa(); it++) {
					if (bits.isBitOn(it)) {
						data.setToInapplicable(it);
						bits.setBit(it, false);
						logln("Sequence deleted of " + taxa.getTaxonName(it) + " in matrix " + data.getName());
						changed = true;
					}
				}
			}
		}

		if (changed) {
			data.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));  //not quite kosher; HOW TO HAVE MODEL SET LISTENERS??? -- modelSource
			return ResultCodes.SUCCEEDED;
		}
		else
			return ResultCodes.NO_CHANGE;

	}
	/*.................................................................................................................*/
	public boolean showCitation() {
		return false;
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return true;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Delete Marked Sequences";
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Delete Marked Sequences";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Deletes marked sequences. Sequences can be marked using the menu item Alter>Metadata>Mark Selected Sequences or elsewhere, e.g. right clicking on branch of gene tree in the Multi-tree window." ;
	}

}


