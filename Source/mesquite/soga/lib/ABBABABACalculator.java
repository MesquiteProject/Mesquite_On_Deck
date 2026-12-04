/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.lib;

import java.awt.*;

import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.MCategoricalDistribution;
import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;


/* ======================================================================== */
/** This abstract class is for modules to calculate ABBA BABA comparisons */
public abstract class ABBABABACalculator extends MesquiteModule  {

	public Class getDutyClass() {
		return ABBABABACalculator.class;
	}
	public String getDutyName() {
		return "ABBA BABA Calculator";
	}
	public String[] getDefaultModule() {
		return new String[] {"#ABBABABAByGeneTrees", "#ABBABABAByNumGenesSNPs", "#ABBABABAByNumPartsSNPs"};
	}

	//Are M and N supported as together versus O and P?
	protected boolean quartetSupported(long M, long N, long O, long P){
		/* ((M & N) != 0L) =>  M and N share a state
			((O & P) != 0L) => O and P share a state
			 (((M | N) & (O | P)) == 0L) => neither M nor N have any state in common with either of O or P
		 * */
		return  ((M & N) != 0L) && ((O & P) != 0L) && (((M | N) & (O | P)) == 0L);
	}
	protected void surveySNPsABBABABA(MCategoricalDistribution matrix, Bits charsToConsider, int focalM, int focalN, int focalO, int focalP, MesquiteInteger miBBAA,  MesquiteInteger miABBA,  MesquiteInteger miBABA, MesquiteString resultMessage){
		int BBAA=0, ABBA=0, BABA = 0;
		
		
		int start = 0;
		int end = matrix.getNumChars()-1;
		if (charsToConsider != null){
			if (MesquiteInteger.isCombinable(charsToConsider.getRecordedStart()))
				start = charsToConsider.getRecordedStart();
			if (MesquiteInteger.isCombinable(charsToConsider.getRecordedEnd()))
				end = charsToConsider.getRecordedEnd();
		}
		for (int ic = start; ic<=end; ic++){
			if (charsToConsider == null || charsToConsider.isBitOn(ic)){
			long stateM = matrix.getState(ic, focalM) & CategoricalState.statesBitsMask;
			long stateN = matrix.getState(ic, focalN) & CategoricalState.statesBitsMask;
			long stateO = matrix.getState(ic, focalO) & CategoricalState.statesBitsMask;
			long stateP = matrix.getState(ic, focalP) & CategoricalState.statesBitsMask;
			if (stateM != 0L && stateN != 0L && stateO != 0L && stateP != 0L){  //if any were ? or -, no patterns counted
				if (CategoricalState.isCombinable(stateM) && CategoricalState.isCombinable(stateN) &&CategoricalState.isCombinable(stateO) && CategoricalState.isCombinable(stateP)){
					boolean supportedBBAA = quartetSupported(stateM, stateN, stateO, stateP);
					boolean supportedABBA = quartetSupported(stateM, stateP, stateN, stateO);
					boolean supportedBABA = quartetSupported(stateM, stateO, stateN, stateP);
					if ((supportedBBAA && supportedABBA) || (supportedBBAA && supportedBABA) || (supportedBABA && supportedABBA))
						resultMessage.setValue("Mistake in calculations: multiple distinctions assessed");
					else {
						if (supportedBBAA)
							BBAA++;
						else if (supportedABBA)
							ABBA++;
						else if (supportedBABA)
							BABA++;
					}
				}
			}
			}

		}
		miBBAA.setValue(BBAA);
		miABBA.setValue(ABBA);
		miBABA.setValue(BABA);
	}

	//must return a MesquiteNumber[3], 0 is the "support" for focalC and B together (ABBA), 1 for C and A (BABA), 2 for C and D (BBAA).
	public abstract MesquiteInteger[] getABBA_BABA_BBAA(Taxa taxa, int focalA, int focalB, int focalC, int focalD, MesquiteString resultMessage);

	//instruct calculator to select or deselect items that support 0 = focalC and B together (ABBA), 1 = C and A (BABA), 2 = C and D (BBAA); select = 0, don't select; =1 do select; =2 toggle
	//returns 0 if attempted, -1 if this modules doesn't do it
	public abstract int selectSupporting(Taxa taxa, int focalA, int focalB, int focalC, int focalD,  int selectPattern, int select);
}


