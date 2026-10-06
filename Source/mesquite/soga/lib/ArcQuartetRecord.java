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

import java.awt.Color;

import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.ui.ColorDistribution;

/*====================================*/
public abstract class ArcQuartetRecord {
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
	public Color arcUnpolarizedOverflow = Color.blue;
	public Color arcUnpolarizedColor = ColorDistribution.aquamarine;
	public Color arcPolarizedOverflow = Color.red;
	public Color arcPolarizedColor = Color.red;
	public Color arcBidirectionalOverflow = ColorDistribution.strongGreen;
	public Color arcBidirectionalColor = ColorDistribution.strongGreen;
	public Color ghostColor = Color.yellow;
	public Color collapseColor = ColorDistribution.strongGreen;

	public static int noEvidenceConclusion = 0;
	public static int introgressionUnpolarized = 1;
	public static int introgressionPolarized = 2;
	public static int introgressionBidirectional = 3;
	public static int ghostIntrogression = 4;
	public static int ABBABABASignal = 5;

	//MOVE TO ABBABABAQuartetRecord

	public ArcQuartetRecord(int mrcaCD, boolean tipRecord, int storedAtNode){
		this.forkNode = mrcaCD;
		this.tipRecord = true;
		this.storedAtNode = storedAtNode;
		lastID++;
		ID = lastID;
	}
	public abstract ArcQuartetRecord getClone(); /*{
		ArcQuartetRecord clone = new ArcQuartetRecord(forkNode, tipRecord, storedAtNode);
		clone.ID = ID; clone.receivingNode = receivingNode; clone.donatingNode = donatingNode; clone.outgroupNode = outgroupNode;
		for (int i = 0; i<3; i++)
			clone.factors[i] = factors[i];
		return clone;
		}*/

	public boolean isUnpolarized(){
		return conclusion == introgressionUnpolarized;
	}
	public boolean isPolarized(){
		return conclusion == introgressionPolarized;
	}
	public boolean isBidirectional(){
		return conclusion == introgressionBidirectional;
	}
	public boolean isGhostl(){
		return conclusion == ghostIntrogression;
	}
	public Color getColor(){
		if (conclusion == introgressionUnpolarized)
			return arcUnpolarizedColor;
		else if (conclusion == introgressionPolarized)
			return arcPolarizedColor;
		else if (conclusion == introgressionBidirectional)
			return arcBidirectionalColor;
		else if (conclusion == ghostIntrogression)
			return arcBidirectionalColor;
		else if (conclusion == ABBABABASignal)
			return arcUnpolarizedColor;
		return Color.gray;
	}
	public Color getOverflowColor(){
		if (conclusion == introgressionUnpolarized)
			return arcUnpolarizedOverflow;
		else if (conclusion == introgressionPolarized)
			return arcPolarizedOverflow;
		else if (conclusion == introgressionBidirectional)
			return arcBidirectionalOverflow;
		else if (conclusion == ghostIntrogression)
			return arcBidirectionalOverflow;
		else if (conclusion == ABBABABASignal)
			return arcUnpolarizedColor;
		return Color.gray;
	}
	public abstract double getSignalLevel();

	public abstract String toString(); /*{
		return "Quartet Record donating " + donatingNode + " receiving " + receivingNode +" storedAt " + storedAtNode + 	" signal " + MesquiteDouble.toStringDigitsSpecified(getSignalLevel(0), 4) ;

	}*/
	public abstract String getOrdinalMessage(int ordinalShown);

	/*	public String getOrdinalMessage(int ordinalShown, int alarmToShow){
		String ordinalMessage = "Quartet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(getSignalLevel(), 4) +", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown+1, true) + " highest.";
		//	ordinalMessage += "Discordance imbalance: " + qR.factors[0] +" vs " + qR.factors[1] + ".";
		//	ordinalMessage += "\nSignal of introgression is between " + qR.introgressedName()  + " and " + qR.donatingName() + "\n";
		return ordinalMessage;
	}*/
}
