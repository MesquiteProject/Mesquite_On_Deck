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
import mesquite.lib.*;
import mesquite.lib.taxa.Taxa;


/* ======================================================================== */
/** This abstract class is for modules to calculate ABBA BABA comparisons */
public abstract class AB5Calculator extends MesquiteModule  {
	
   	 public Class getDutyClass() {
   	 	return AB5Calculator.class;
   	 }
 	public String getDutyName() {
 		return "Quintet A-B Calculator";
   	 }
   	 public String[] getDefaultModule() {
   	 	return new String[] {"#AB5BySNPs", "#AB5ByGeneTrees"};
   	 }

  	 /*tips is an int[5] of taxa numbers in sequence  P1, P2, P3, P4, P5, Out
  	  * must return a MesquiteNumber[16], with SNP or bipartition patterns in DFOIL sequence: 
  	  * AAAAA AAABA AABAA AABBA ABAAA ABABA ABBAA ABBBA, BAAAA BAABA BABAA BABBA BBAAA BBABA BBBAA BBBBA
  	*/
 	public abstract MesquiteInteger[] getAB5Counts(Taxa taxa, int[] tips, MesquiteString resultMessage);
  	
  	 //instruct calculator to select or deselect items that support different combinations in DFOIL sequence; select = 0, don't select; =1 do select; =2 toggle
	public abstract void selectSupporting(Taxa taxa, int[] tips,  int selectPattern, int select);
}


