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


/*====================================*/
public class ASTRAL3ConcordanceResult {
	public double q1;
	public double q2;
	public double q3;

	public ASTRAL3ConcordanceResult(){
	}

	static int idCount = 0;
	int id = -1;
	public int getID(){
		return id;
	}

	public String toString(){
		return "ASTRAL-III q1 " + q1 + " q2 " + q2 + " q3 " + q3;
	}
}
