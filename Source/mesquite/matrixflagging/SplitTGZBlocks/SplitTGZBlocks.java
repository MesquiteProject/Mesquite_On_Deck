/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.SplitTGZBlocks;
/*~~  */

import java.awt.Point;
import java.util.Vector;

import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNADataAlterer;
import mesquite.lib.CommandChecker;
import mesquite.lib.EmployeeNeed;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.Notification;
import mesquite.lib.ResultCodes;
import mesquite.lib.Snapshot;
import mesquite.lib.UndoInstructions;
import mesquite.lib.UndoReference;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.MatrixFlags;
import mesquite.lib.duties.DataAltererParallelizable;
import mesquite.lib.duties.MatrixFlaggerForTrimming;
import mesquite.lib.table.MesquiteTable;

/* ======================================================================== */
public class SplitTGZBlocks extends DNADataAlterer implements DataAltererParallelizable {
	//	MolecularData data ;
	MatrixFlaggerForTrimming tgzTask;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		tgzTask = (MatrixFlaggerForTrimming)hireNamedEmployee(MatrixFlaggerForTrimming.class, "#FlagByTGZap", new MesquiteInteger(2));
		if (tgzTask == null)
			return sorry(getName() + " couldn't start because no sequence trimmer was obtained.");
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	/*.................................................................................................................*/
	public String reportStatus(){
		if (tgzTask == null)
			return "no tgz";
		return tgzTask.reportStatus();
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return true;
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getTGZ", tgzTask); 
		return temp;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets TGZ module", "[name of module]", commandName, "getTGZ")) {
			return tgzTask;
		}
		else
			return  super.doCommand(commandName, arguments, checker);
	}

	MatrixFlags flags = null;

	void splitBlock (DNAData data, int start, int end){
		int blockSize = end-start+1;
		data.addCharacters(end, blockSize, false);
		for (int ic = start; ic<=end; ic++){
			data.equalizeCharacter(data, ic, ic+blockSize);
		}
		for (int ic = start; ic<=end; ic++){
			//zap in selected
			for (int it = 0; it<data.getNumTaxa(); it++){
				if (data.getTaxa().getSelected(it))
					data.setToInapplicable(ic, it);
			}
		}
		for (int ic = end+1; ic<=end+blockSize; ic++){
			//zap in unselected
			for (int it = 0; it<data.getNumTaxa(); it++){
				if (!data.getTaxa().getSelected(it))
					data.setToInapplicable(ic, it);
			}
		}
	}
	/*.................................................................................................................*/
	/** Called to alter data in those cells selected in table*/
	public int alterData(CharacterData data, MesquiteTable table,  UndoReference undoReference){

		UndoInstructions undoInstructions = null;
		if (undoReference!=null)
			undoInstructions =data.getUndoInstructionsAllMatrixCells(new int[] {UndoInstructions.CHAR_ADDED});

		data.incrementNotifySuppress();
		Vector v = pauseAllPausables();
		if (getProject() != null)
			getProject().incrementProjectWindowSuppression();
		boolean changesMade = false;
		if (tgzTask!=null) {
			flags = tgzTask.flagMatrix( data, flags);
			if (flags != null && flags.getNumChars()>=data.getNumChars()){
				if (flags.anyFlagsSet()) {
					/* look for blocks of columns in which any flags are set. Duplicate those by adding characters after, and moving genomic block into new, and zap alternatives in each
					 * */
					Vector blocks = new Vector();
					int startOfBlock = -1;
					int endOfBlock = -1;
					for (int ic = 0; ic < data.getNumChars(); ic++){
						if (flags.anyFlagInCharacterSet(ic)){
							if (startOfBlock<0)
								startOfBlock = ic;
							else
								endOfBlock = ic;
						}
						else if (startOfBlock>=0){
							if (endOfBlock<0)
								endOfBlock = startOfBlock;
							//OK, we have found the limits of a block, from start to end. Split
							blocks.addElement(new Point(startOfBlock, endOfBlock));
							startOfBlock = -1;
							endOfBlock = -1;
						}
					}
					if (startOfBlock>=0){
						if (endOfBlock<0)
							endOfBlock = startOfBlock;
						//OK, we have found the limits of a block, from start to end. Split
						blocks.addElement(new Point(startOfBlock, endOfBlock));

					}
					if (blocks.size()>0){
						for (int ib = blocks.size()-1; ib>=0; ib--){
							Point p = (Point)blocks.elementAt(ib);
							splitBlock((DNAData)data, p.x , p.y);
							changesMade = true;
						}
						data.removeCharactersThatAreEntirelyGaps(false);

					}
				}
			}
		}


		if (changesMade) {
			if (table != null)
				table.repaintAll();
			data.notifyListeners(this, new Notification(MesquiteListener.DATA_CHANGED));
			data.notifyInLinked(new Notification(MesquiteListener.DATA_CHANGED));
		}

		if (getProject() != null)
			getProject().decrementProjectWindowSuppression();
		unpauseAllPausables(v);
		data.decrementNotifySuppress();

		data.notifyListeners(this, new Notification(MesquiteListener.PARTS_DELETED));


		if (undoReference!=null){
			if (undoInstructions!=null){
				undoInstructions.setNewData(data);
				undoReference.setUndoer(undoInstructions);
				undoReference.setResponsibleModule(this);
			}
		}
		return ResultCodes.SUCCEEDED;
	}
	/*.................................................................................................................*/
	public void alterCell(CharacterData ddata, int ic, int it){
	}


	/*.................................................................................................................*/
	public boolean showCitation() {
		return false;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Split (De-homologize) TGZ Blocks";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Splits blocks of TGZap flagged sites into transcriptome and non-transcriptome blocks, thus preserving neighboring exon (in transcriptomes) and flank regions (in genomes)." ;
	}


}

