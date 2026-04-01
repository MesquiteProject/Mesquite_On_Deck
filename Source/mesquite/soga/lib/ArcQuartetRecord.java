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

import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;

/*====================================*/
public class ArcQuartetRecord {
	public long ID = 0;
	public static long lastID = 0;
	public 	int[] focalTaxa = new int[4];  //taxa
	public 	int receivingNode = -1;
	public 	int donatingNode = -1;  
	public 	int sittingNode = -1;  
	public 	int outgroupNode = -1;  
	public 	int forkNode = -1;
	public 	int storedAtNode = -1;
	public int[] factors = new int[3];
	public 	boolean tipRecord = false; //is it for a donor/introgressed tip, or for an internal focalC/focalD fork?
	public int conclusion = -1;
	public static int noEvidenceConclusion = 0;
	public static int introgressionPolarizedIn = 1;
	public static int introgressionUnpolarized = 2;
	public static int ghostIntrConclusion = 3;
	public static int ABBABABASignal = 4;

	//MOVE TO ABBABABAQuartetRecord
	public static int SHOW_PVALUE = 0;
	public static int SHOW_ASYMMSCORE = 1;
	public static int SHOW_DISCORDDOM = 2;
	protected double pValueNegLog10  = MesquiteDouble.unassigned;
	private double asymmetryScore = MesquiteDouble.unassigned;  //not sure about calculations, but crude approx % intorgressed assuming all asymmetry is due to it. If ABBA is greater than BABA, then (ABBA-BABA)/(concordantBBAA-BABA + (ABBA-BABA))
	private double discordanceDominance = MesquiteDouble.unassigned;  //If ABBA is greater than BABA, then ABBA/concordantBBAA

	public ArcQuartetRecord(int mrcaCD, boolean tipRecord, int storedAtNode){
		this.forkNode = mrcaCD;
		this.tipRecord = true;
		this.storedAtNode = storedAtNode;
		lastID++;
		ID = lastID;
	}
	public ArcQuartetRecord getClone(){
		ArcQuartetRecord clone = new ArcQuartetRecord(forkNode, tipRecord, storedAtNode);
		clone.ID = ID; clone.receivingNode = receivingNode; clone.donatingNode = donatingNode; clone.outgroupNode = outgroupNode;
		clone.pValueNegLog10 = pValueNegLog10; clone.asymmetryScore = asymmetryScore; clone.discordanceDominance = discordanceDominance; clone.conclusion = conclusion; 
		for (int i = 0; i<3; i++)
			clone.factors[i] = factors[i];
		return clone;
		}

	//vvvvv  MOVE TO ABBABABAQuartetRecord

	public void setPValueNegLog10(double pValueNL){
		this.pValueNegLog10 = pValueNL;
	}
	public double getPValueNegLog10(){
		return pValueNegLog10;
	}
	public void setAsymmetryScore(double asymmetryScore){
		this.asymmetryScore = asymmetryScore;
	}
	public double getAsymmetryScore(){
		return pValueNegLog10;
	}
	public void setDiscordanceDominance(double discordanceDominance){
		this.discordanceDominance = discordanceDominance;
	}
	public double getDiscordanceDominance(){
		return discordanceDominance;
	}
	//vvvvv  MOVE TO ABBABABAQuartetRecord
	
	//Make abstract
	public double getAlarmLevel(int alarmToShow){
		double alarm = 0;
		if (alarmToShow == SHOW_PVALUE)
			alarm = pValueNegLog10;
		else if (alarmToShow == SHOW_ASYMMSCORE)
			alarm = asymmetryScore;
		else
			alarm =	discordanceDominance;
		if (!MesquiteDouble.isCombinable(alarm))
			alarm = 0;
		return alarm;
	}
	public String toString(){
		return "Quartet Record donating " + donatingNode + " receiving " + receivingNode +" storedAt " + storedAtNode + 	" -log " + MesquiteDouble.toStringDigitsSpecified(pValueNegLog10, 4) + " asym " + MesquiteDouble.toStringDigitsSpecified(asymmetryScore, 4) ;

	}
	
	public String getOrdinalMessage(int ordinalShown, int alarmToShow){
		String ordinalMessage = "Quartet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(getAlarmLevel(alarmToShow), 4) +", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown+1, true) + " highest.";
		//	ordinalMessage += "Discordance imbalance: " + qR.factors[0] +" vs " + qR.factors[1] + ".";
		//	ordinalMessage += "\nSignal of introgression is between " + qR.introgressedName()  + " and " + qR.donatingName() + "\n";
		return ordinalMessage;
	}
}
