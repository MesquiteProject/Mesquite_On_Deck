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

import mesquite.lib.Debugg;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.StringArray;

/*====================================*/
public class IQTConcordanceResult {
	public int gCF_N;
	public int gDF1_N;
	public int gDF2_N;
	public int gDFP_N;
	public int gN;
	public double gCF;
	public double gDF1;
	public double gDF2;
	public double gDFP;
	public double length;
	public double sCF;
	public double sCF_N;
	public double sDF1;
	public double sDF1_N;
	public double sDF2;
	public double sDF2_N;
	public double sN;

	public IQTConcordanceResult(String[] row, String[] headings){
		for (int column = 0; column<headings.length; column++){
			String heading = headings[column];
			String cell = row[column];
			if (heading.equalsIgnoreCase("gCF_N")) gCF_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gDF1_N")) gDF1_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gDF2_N")) gDF2_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gDFP_N")) gDFP_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gN")) gN= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gCF")) gCF= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("gDF1")) gDF1= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("gDF2")) gDF2= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("gDFP")) gDFP= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("length")) length= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sCF")) sCF= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sCF_N")) sCF_N= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF1")) sDF1= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF1_N")) sDF1_N= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF2")) sDF2= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF2_N")) sDF2_N= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sN")) sN= MesquiteDouble.fromString(cell, false, true);
		}
	}

	static int idCount = 0;
	int id = -1;
	public int getID(){
		return id;
	}
boolean breakLines = false;

	public String toString(){
		String s = "IQ-TREE Concordance Analysis result ";
		s += " gCF_N = " + gCF_N;
		s += " gDF1_N = " + gDF1_N;
		s += " gDF2_N = " + gDF2_N;
		s += " gDFP_N = " + gDFP_N;
		s += " gN = " + gN;
		if (breakLines) s += "\n";
		s += " gCF = " + MesquiteDouble.toString4(gCF);
		s += " gDF1 = " + MesquiteDouble.toString4(gDF1);
		s += " gDF2 = " + MesquiteDouble.toString4(gDF2);
		s += " gDFP = " + MesquiteDouble.toString4(gDFP);
		s += " length = " + MesquiteDouble.toString4(length);
		if (breakLines) s += "\n";
		s += " sCF = " + MesquiteDouble.toString4(sCF);
		s += " sCF_N = " + MesquiteDouble.toString4(sCF_N);
		s += " sDF1 = " + MesquiteDouble.toString4(sDF1);
		s += " sDF1_N = " + MesquiteDouble.toString4(sDF1_N);
		s += " sDF2 = " + MesquiteDouble.toString4(sDF2);
		s += " sDF2_N = " + MesquiteDouble.toString4(sDF2_N);
		s += " sN = " + MesquiteDouble.toString4(sN);
		return s;
	}
}
