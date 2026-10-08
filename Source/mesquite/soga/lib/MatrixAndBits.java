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

import mesquite.lib.Bits;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.CharactersGroup;


/* ======================================================================== */
/** This class contains a matrix and a Bits representing list of characters, initially for use in gene support */
public class MatrixAndBits  {
	public CharacterData data;
	public Bits charsToInclude;
	
	public MatrixAndBits(CharacterData data, Bits charsToInclude){
	this.data = data;
	this.charsToInclude = charsToInclude;
	}

}


