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
public abstract class ABBABABACalculator extends MesquiteModule  {
	
   	 public Class getDutyClass() {
   	 	return ABBABABACalculator.class;
   	 }
 	public String getDutyName() {
 		return "ABBA BABA Calculator";
   	 }
   	 public String[] getDefaultModule() {
   	 	return new String[] {"#ABBABABABySNPs", "#ABBABABAByNumGenesSNPs", "#ABBABABAByGeneTrees"};
   	 }

   	 //must return a MesquiteNumber[3], 0 is the "support" for focalC and B together (ABBA), 1 for C and A (BABA), 2 for C and D (BBAA).
 	public abstract MesquiteInteger[] getABBA_BABA_BBAA(Taxa taxa, int focalA, int focalB, int focalC, int focalD, MesquiteString resultMessage);
  	
  	 //instruct calculator to select or deselect items that support 0 = focalC and B together (ABBA), 1 = C and A (BABA), 2 = C and D (BBAA); select = 0, don't select; =1 do select; =2 toggle
	public abstract void selectSupporting(Taxa taxa, int focalA, int focalB, int focalC, int focalD,  int selectPattern, int select);
}


