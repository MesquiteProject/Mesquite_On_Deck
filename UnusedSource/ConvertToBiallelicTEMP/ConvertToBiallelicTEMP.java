/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.ConvertToBiallelicTEMP;
/*~~  */

import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNADataAlterer;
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
public class ConvertToBiallelicTEMP extends DNADataAlterer  implements DataAltererParallelizable {
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}


	/*.................................................................................................................*/
	/** Called to alter data in those cells selected in table*/
	public int alterData(CharacterData data, MesquiteTable table,  UndoReference undoReference){
		boolean changed = false;
		DNAData dData = (DNAData)data;
		for (int ic = 0; ic<dData.getNumChars(); ic++){
			long accumStates = 0L;
			for (int it = 0; it<dData.getNumTaxa(); it++)
				accumStates = accumStates | dData.getState(ic, it);
			if (CategoricalState.isElement(accumStates, 0)){ //a is a state; convert all the rest to g
				for (int it = 0; it<dData.getNumTaxa(); it++){
					long stateIcIt = dData.getState(ic, it);
					if (CategoricalState.isElement(stateIcIt, 1)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 1);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 2);
					}
					if (CategoricalState.isElement(stateIcIt, 3)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 3);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 2);
					}
					dData.setState(ic, it, stateIcIt);
				}
			}
			else if (CategoricalState.isElement(accumStates, 2)){ //g is a state; convert all the rest to a
				for (int it = 0; it<dData.getNumTaxa(); it++){
					long stateIcIt = dData.getState(ic, it);
					if (CategoricalState.isElement(stateIcIt, 1)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 1);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 0);
					}
					if (CategoricalState.isElement(stateIcIt, 3)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 3);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 0);
					}
					dData.setState(ic, it, stateIcIt);
				}
			}
			else if (CategoricalState.isElement(accumStates, 1)){ //neither a nor g is a state, but c is.  Convert c to a and t to g;
				for (int it = 0; it<dData.getNumTaxa(); it++){
					long stateIcIt = dData.getState(ic, it);
					if (CategoricalState.isElement(stateIcIt, 1)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 1);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 0);
					}
					if (CategoricalState.isElement(stateIcIt, 3)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 3);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 2);
					}
					dData.setState(ic, it, stateIcIt);
				}
			}
			else if (CategoricalState.isElement(accumStates, 3)){ //neither a nor g nor c is a state.  Convert t to g;
				for (int it = 0; it<dData.getNumTaxa(); it++){
					long stateIcIt = dData.getState(ic, it);
					if (CategoricalState.isElement(stateIcIt, 3)){
						stateIcIt = CategoricalState.clearFromSet(stateIcIt, 3);
						stateIcIt = CategoricalState.addToSet(stateIcIt, 2);
					}
					dData.setState(ic, it, stateIcIt);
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
		return "Convert to Biallelic";
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Convert to Biallelic";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Converts DNA data to biallelic. FOR DEVELOPMENT ONLY." ;
	}

}


