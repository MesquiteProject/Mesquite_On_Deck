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
import mesquite.lib.tree.Tree;


/* ======================================================================== */
/** This abstract class is for modules to indicate gene support for a clade or partition */
public abstract class GeneSupportEvaluator extends MesquiteModule  {
	
   	 public Class getDutyClass() {
   	 	return GeneSupportEvaluator.class;
   	 }
 	public String getDutyName() {
 		return "Gene support evaluator";
   	 }
   	/* public String[] getDefaultModule() {
   	 	return new String[] {"#ABBABABABySNPs", "#ABBABABAByNumGenesSNPs", "#ABBABABAByGeneTrees"};
   	 }
*/
 	
 	public abstract boolean calculateGeneSupport(Tree tree, MesquiteString responseString);


	/*Returns the support value (0 to 1) and the color code (blue, green, red, grey).
		This is called while drawing, and so it should cache calculated values for speed, and calculate only when detects not cached.
	*/
 	public abstract GeneSupportRecord getSupportValue(Tree tree, int node);
  	
}


