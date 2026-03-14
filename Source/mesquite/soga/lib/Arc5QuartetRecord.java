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

import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;

/*====================================*/
public class Arc5QuartetRecord extends ArcQuartetRecord {

	public Arc5QuartetRecord(int mrcaCD, boolean tipRecord, int storedAtNode){
		super(mrcaCD, tipRecord, storedAtNode);
		factors = new int[16];
		focalTaxa = new int[5];
	}
	public Arc5QuartetRecord getClone(){
		Arc5QuartetRecord clone = new Arc5QuartetRecord(forkNode, tipRecord, storedAtNode);
		clone.ID = ID; clone.receivingNode = receivingNode; clone.donatingNode = donatingNode; clone.outgroupNode = outgroupNode;
		clone.pValueNegLog10 = pValueNegLog10; clone.conclusion = conclusion; 
		for (int i = 0; i<16; i++)
			clone.factors[i] = factors[i];
		return clone;
		}

	
	//Make abstract
	public double getAlarmLevel(int alarmToShow){
		double alarm = 0;
		if (alarmToShow == SHOW_PVALUE)
			alarm = pValueNegLog10;
		if (!MesquiteDouble.isCombinable(alarm))
			alarm = 0;
		return alarm;
	}
	public String toString(){
		return "Quintet Record donating " + donatingNode + " receiving " + receivingNode +" storedAt " + storedAtNode + 	" -log " + MesquiteDouble.toStringDigitsSpecified(pValueNegLog10, 4) ;

	}
	
	public String getOrdinalMessage(int ordinalShown, int alarmToShow){
		String ordinalMessage = "Quintet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(getAlarmLevel(alarmToShow), 4) +", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown+1, true) + " highest.";
		//	ordinalMessage += "Discordance imbalance: " + qR.factors[0] +" vs " + qR.factors[1] + ".";
		//	ordinalMessage += "\nSignal of introgression is between " + qR.introgressedName()  + " and " + qR.donatingName() + "\n";
		return ordinalMessage;
	}
}
