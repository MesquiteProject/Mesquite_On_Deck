/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.al.ColorByAlignMatch; 

import java.util.*;
import java.awt.*;

import mesquite.align.lib.AlignUtil;
import mesquite.align.lib.PairwiseAligner;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.categ.lib.RequiresAnyDNAData;
import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.table.*;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ColorRecord;


/* ======================================================================== */
public class ColorByAlignMatch extends DataWindowAssistantID implements CellColorer, CellColorerMatrixHighPriority {
	MesquiteTable table;
	DNAData data;
	boolean recalcWaiting = true;
	long[] target, targetRC;
	PairwiseAligner aligner;
	int[][] subs =null;
	MesquiteInteger gapOpen = new MesquiteInteger();
	MesquiteInteger gapExtend = new MesquiteInteger();
	MesquiteInteger gapOpenTerminal = new MesquiteInteger();
	MesquiteInteger gapExtendTerminal = new MesquiteInteger();
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
	/*	String a = "---a---a-";
		String b = "--aaaaa--";
		long[][] alignment = new long[a.length()][2];
		for (int i = 0; i< a.length(); i++){
			alignment[i][0] = DNAState.fromCharStatic(a.charAt(i));
			alignment[i][1] = DNAState.fromCharStatic(b.charAt(i));
		}

		long [] result = findFirstLast(alignment, null);
		Debugg.println("@first " + result[0] + " last " + result[1]);
*/
		AlignUtil.getDefaultGapCostsLowTerminal(gapOpen, gapExtend, gapOpenTerminal, gapExtendTerminal); 
		subs = AlignUtil.getDefaultSubstitutionCosts(4); 
		aligner = new PairwiseAligner(true,true, subs,gapOpen.getValue(), gapExtend.getValue(), gapOpenTerminal.getValue(), gapExtendTerminal.getValue(), 4);
		return true;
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
	public void setTableAndData(MesquiteTable table, CharacterData data){
		this.table = table;
		if (this.data != null && this.data != data)
			data.removeListener(this);
		if (!(data instanceof DNAData)){
			return;
		}
		this.data = (DNAData)data;
		this.data.addListener(this);
		recalcWaiting = true;
	}
	/** passes which object changed, along with optional code number (type of change) and integers (e.g. which character)*/
	public void changed(Object caller, Object obj, Notification notification){
		if (obj instanceof CharacterData){
			if (Notification.appearsCosmetic(notification) || notification.getCode() == MesquiteListener.SELECTION_CHANGED)
				return;
			calculateNums();
			if (table!=null)
				table.repaintAll();
		}
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Color By Align Match";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Align Match";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Colors by alignment matches.";
	}

	/*.................................................................................................................*/
	public void viewChanged(){
	}
	public boolean setActiveColors(boolean active){
		setActive(active);
		return true; 

	}
	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyDNAData();
	}
	int[][] firstLasts = null;
	boolean[] arrow = null;
	/*.................................................................................................................*/
	public void calculateNums(){
		if (!isActive())
			return;

		if (data == null || !(data instanceof DNAData)) {
			return;
		}

		if (!containerOfModule().isVisible()) {
			recalcWaiting = true;
			return;
		}
		String targetString = "ctcatatgttttttgcccaatctaaaaccggaaaacatgaagaaaatgcaag";
		target = new long[targetString.length()];
		targetRC = new long[targetString.length()];
		int len = target.length;
		for (int i = 0; i< len; i++) {
			target[i] = DNAState.fromCharStatic(targetString.charAt(i));
			targetRC[len-1-i] = DNAState.complement(target[i]);
		}
		
		Debugg.println("@#### calculate nums " + len);
		recalcWaiting = false;
		firstLasts = new int[data.getNumTaxa()][2];
		arrow = new boolean[data.getNumTaxa()];
		MesquiteNumber score = new MesquiteNumber();
		MesquiteNumber scoreRC = new MesquiteNumber();
		long[] sequence = new long[data.getNumChars()];
		long[] sequenceRC = new long[data.getNumChars()];
		int[] result = null;
		int[] resultRC = null;
		for (int it = 0; it<data.getNumTaxa(); it++){
			
			for (int ic = 0; ic<data.getNumChars(); ic++)
				sequence[ic] = data.getState(ic, it);
			long[][] alignment = aligner.alignSequences(target, sequence, true, score);
			
			long[][] alignmentRC = aligner.alignSequences(targetRC, sequence, true, scoreRC);
			//Debugg.println("@t " +it + " score " + score+ " scoreRC " + scoreRC);

			if (scoreRC.isLessThan(score)){
				resultRC = findFirstLast(alignmentRC, resultRC);
				firstLasts[it][0] = resultRC[0];
				firstLasts[it][1] = resultRC[1];
				arrow[it] = false;
			}
			else {
				result = findFirstLast(alignment, result);
				firstLasts[it][0] = result[0];
				firstLasts[it][1] = result[1];
				arrow[it] = true;
			}
		//	Debugg.println("@t " +it + " first " + result[0] + " last " + result[0]);
		}
		
		table.repaintAll();
	}

	int[] findFirstLast(long[][] alignment, int[] result){
		int first = MesquiteInteger.unassigned;
		int last = -1;
		int lastConfirmed = -1;
		int countS = -1;

		// String a = "---a-----";
		// String b = "--aaaaa--";
		
		for (int ik = 0; ik<alignment.length; ik++){
			boolean targetHasNuc = !DNAState.isInapplicable(alignment[ik][0]);
			boolean seqHasNuc = !DNAState.isInapplicable(alignment[ik][1]);

			if (targetHasNuc){ //target has a nucleotide
				if (seqHasNuc){
					countS++;
					last = countS;
				}
				if (first == MesquiteInteger.unassigned) // and it's first one, so remember where we are in the sequence 
					first = countS;
				lastConfirmed = last;
			}
			else if (seqHasNuc){ //sequence has a nucleotide; keep count of which one it is
				countS++;
				last = countS;
			}
		}
		if (result == null)
			result = new int[2];
		if (first <0)
			first =0;
		result[0] = first;
		result[1] = lastConfirmed;
		return result;
	}
	public ColorRecord[] getLegendColors(){
		return null;
		/*if (legend == null) {
   			legend = new ColorRecord[2];
   			legend[0] = new ColorRecord(Color.white, "Included");
   			legend[1] = new ColorRecord(Color.gray, "Excluded");
  		}
   		return legend;*/
	}
	public String getColorsExplanation(){
		return null;
	}
	public Color getCellColor(int ic, int it){
		if (data == null)
			return null;
		if (recalcWaiting)
			calculateNums();
		if (ic > firstLasts[it][0] && ic <firstLasts[it][1]){
			if (arrow[it])
				return Color.cyan;
			else
				return Color.orange;
		}
		return Color.lightGray;
	}
	public String getCellString(int ic, int it){
		if (ic<0 || it<0 || !isActive())
			return null;
		if (recalcWaiting)
			calculateNums();
		if (ic > it && ic < it+20)
			return "matches orange";
		return "matches gray";
	}
	public void setActive(boolean a){
   		if (a)
   			recalcWaiting = true;
   		super.setActive(a);
   		
   	}

	public String getParameters(){
		if (isActive())
			return getName();
		return null;
	}
}





