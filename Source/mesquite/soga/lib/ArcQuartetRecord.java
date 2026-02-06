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
public class ArcQuartetRecord {
	public int ID = 0;
	public 	int[] focalTaxa = new int[4];  //taxa
	public 	int receivingNode = -1;
	public 	int donatingNode = -1;  
	public 	int sittingNode = -1;  
	public 	int outgroupNode = -1;  
	public 	int forkNode = -1;
	public 	int storedAtNode = -1;
	public 	boolean tipRecord = false; //is it for a donor/introgressed tip, or for an internal focalC/focalD fork?
	public 	double alarmLevel = 0;
	public boolean polarized = false;

	public ArcQuartetRecord(int mrcaCD, boolean tipRecord, int storedAtNode){
		this.forkNode = mrcaCD;
		this.tipRecord = true;
		this.storedAtNode = storedAtNode;
	}

	public double getDouble(){
		return alarmLevel;
	}

}
