/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.xImportSequenceMarkings;
/*~~  */

import mesquite.lib.Associable;
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.ListableVector;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteString;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.Parser;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.table.MesquiteTable;
import mesquite.lib.taxa.Taxa;
import mesquite.lists.lib.CharMatricesListUtility;
import mesquite.lists.lib.CharMatricesListUtilitySecondary;

/* ======================================================================== */
public class xImportSequenceMarkings extends CharMatricesListUtilitySecondary { 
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
		MesquiteString directoryName = new MesquiteString();
		MesquiteString fileName = new MesquiteString();
		String path = MesquiteFile.openFileDialog("Choose file with list of marked sequences",  directoryName,  fileName);
		if (path == null)
			return false;
		String[] mLines = MesquiteFile.getFileContentsAsStrings(path);
		if (mLines == null)
			return false;
		Parser parser = new Parser();
		CharacterData data = null;
		boolean changed = false;
		ListableVector allDatasInProject = getProject().getCharacterMatrices();
		for (int i = 0; i<mLines.length; i++){
			parser.setString(mLines[i]);
			String kind = parser.getFirstToken();
			if ("Matrix".equalsIgnoreCase(kind)){
				if (changed && data != null)
					data.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));  
				data = null;
				changed = false;
				parser.getNextToken();
				String name = mLines[i].substring((int)parser.getPosition(), mLines[i].length());
				name = StringUtil.stripLeadingWhitespace(name);
				name = StringUtil.stripTrailingWhitespace(name);
				if (!StringUtil.blank(name)){
					data= getProject().getCharacterMatrixByReference(null, name);
				}
			}
			if ("Taxon".equalsIgnoreCase(kind)){
				if (data != null){
					parser.getNextToken();
					String name = mLines[i].substring((int)parser.getPosition(), mLines[i].length());
					name = StringUtil.stripLeadingWhitespace(name);
					name = StringUtil.stripTrailingWhitespace(name);
					int it = data.getTaxa().whichTaxonNumber(name);
					if (it>=0){
						Associable taxInfo = data.getTaxaInfo(true);
						taxInfo.setAssociatedBit(markedNR, it, true);
						logln("Sequence for taxon " + name + " in matrix " + data.getName() + " marked.");
						int whichData = allDatasInProject.indexOf(data);
						if (whichData>=0)
							allDatasInProject.setSelected(whichData, true);
						changed = true;
					}
				}
			}
		}
		if (changed && data != null)
			data.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));  
		if (changed && allDatasInProject != null)
			allDatasInProject.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));  
		//listeners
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
		return "Import List of Marked Sequences";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Import List of Marked Sequences...";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Import a list of marked sequences, e.g. to use to delete sequences.";
	}
}





