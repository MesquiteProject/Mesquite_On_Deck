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
/** This class contains information to color gene support */
public class GeneSupportRecord  {
	public static final int GREY = 0;
	public static final int BLUE = 1;
	public static final int GREEN = 2;
	public static final int RED = 2;
	
   	public double value = MesquiteDouble.unassigned;
   	public int colorCode = 1;
  	public String message = "";
}


