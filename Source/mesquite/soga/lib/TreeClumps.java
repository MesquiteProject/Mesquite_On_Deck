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

import mesquite.lib.IntegerArray;
import mesquite.lib.StringArray;

/* ======================================================================== */
/** A class for clumps of trees in Thicket **/
public class TreeClumps {
	
		public int[] assignments;
		public int[] notableSisterTaxon;
		public String[] labels, explanation, groupLabels;
		public Color[] colors;

		public int getHighestClumpValue(){
			if (assignments == null)
				return 0;
			int max = -1;
			for (int i =0; i<assignments.length; i++)
				if (assignments[i]>max)
					max = assignments[i];
			return max;
		}
		public int getNumberInCommonestClump(){
			int highest = getHighestClumpValue();
			int[] counts = new int[highest+1];
			for (int i =0; i<assignments.length; i++) {
				int a = assignments[i];
				if (a>=0)
					counts[a]++;
			}
			int max = -1;
			for (int i =0; i<counts.length; i++)
				if (counts[i] >max)
					max = counts[i];
			return max;
		}
		public int numWithAtLeast3(){
			if (assignments == null)
				return 0;
			int count = 0;
			for (int i =0; i<assignments.length; i++)
				if (assignments[i] >-1)
					count++;
			return count;
		}
		public void reset(int numGeneTrees, int numTaxa){
			assignments = IntegerArray.resetArrayAtLeast(assignments, numGeneTrees );
			IntegerArray.assignAll(assignments, -1);
			notableSisterTaxon = IntegerArray.resetArrayAtLeast(notableSisterTaxon, numTaxa);
			IntegerArray.assignAll(notableSisterTaxon, -1);
			labels = StringArray.resetArrayAtLeast(labels, numGeneTrees);
			groupLabels = StringArray.resetArrayAtLeast(groupLabels, numGeneTrees);
			explanation = StringArray.resetArrayAtLeast(explanation, numGeneTrees);
			colors = new Color[numGeneTrees];
		}

		public boolean anyClumps() {
			return getHighestClumpValue() == 0;
		}

		public int numInClump(int clumpNumber){
			int count = 0;
			for (int i =0; i<assignments.length; i++)
				if (assignments[i] == clumpNumber)
					count++;
			return count;
		}
		public int numInAnyClump(){
			int count = 0;
			for (int i =0; i<assignments.length; i++)
				if (assignments[i] >= 0)
					count++;
			return count;
		}
		public String toString(){
			if (numInAnyClump() == 0)
				return "Clumps: none";
			String s = "Clumps:";
			int highest = getHighestClumpValue();
			for (int i = 0; i<=highest; i++){
				int num = numInClump(i);
				if (num>0)
					s += " [" + i + ": " + num + "]";

			}
			return s;
		}
	

}


