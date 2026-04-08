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

import java.util.StringTokenizer;

import mesquite.lib.Debugg;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;

/*====================================*/
public class DFOILResult {
	/*Columns 
chrom	coord	total	dtotal	T12	T34	T1234	
DFO_left	DFO_right	DFO_total	DFO_stat	DFO_chisq	DFO_Pvalue	
DIL_left	DIL_right	DIL_total	DIL_stat	DIL_chisq	DIL_Pvalue	
DFI_left	DFI_right	DFI_total	DFI_stat	DFI_chisq	DFI_Pvalue
DOL_left	DOL_right	DOL_total	DOL_stat	DOL_chisq	DOL_Pvalue
introgression	introgna 	intrognone	
introg13	introg14	introg23	introg24	introg31	introg41	introg32	introg42	introg123	introg124

	 */
	public double DFO_Pvalue, DIL_Pvalue, DFI_Pvalue, DOL_Pvalue;
	public double DFO_stat, DIL_stat, DFI_stat, DOL_stat;
	public double DFO_chisq, DIL_chisq, DFI_chisq, DOL_chisq;
	public int[] focalTaxa = new int[5];
	public int fromP = -1;
	public int toP = -1;
	public boolean bothWays = false;
	public boolean isResult = false;
	String components = "unprocessed";
	String DFOILConclusion = "";
	boolean significantByDFOIL = false;
	public DFOILResult(String[] row){
		if (row != null && row.length>30 && !row[0].startsWith("#")){
			String name = row[0];
			StringTokenizer t = new StringTokenizer(row[0], "_");
			int whichT = 0;
			while (t.hasMoreTokens()){
				String tok = t.nextToken();
				if (!tok.equals("q")){
					focalTaxa[whichT++] = MesquiteInteger.fromString(tok);
				}
			}
			DFO_stat = MesquiteDouble.fromString(row[10]);
			DIL_stat = MesquiteDouble.fromString(row[16]);
			DFI_stat = MesquiteDouble.fromString(row[22]);
			DOL_stat = MesquiteDouble.fromString(row[28]);
			DFO_chisq = MesquiteDouble.fromString(row[11]);
			DIL_chisq = MesquiteDouble.fromString(row[12]);
			DFI_chisq = MesquiteDouble.fromString(row[23]);
			DOL_chisq = MesquiteDouble.fromString(row[29]);
			DFO_Pvalue = MesquiteDouble.fromString(row[12]);
			DIL_Pvalue = MesquiteDouble.fromString(row[18]);
			DFI_Pvalue = MesquiteDouble.fromString(row[24]);
			DOL_Pvalue = MesquiteDouble.fromString(row[30]);
			DFOILConclusion = row[31];
			if (DFOILConclusion != null)
				significantByDFOIL = !DFOILConclusion.equalsIgnoreCase("none") &&  !DFOILConclusion.equalsIgnoreCase("na");
			components = "" + sig(DFO_stat, DFO_Pvalue) + sig(DIL_stat, DIL_Pvalue)+ sig(DFI_stat, DFI_Pvalue)+ sig(DOL_stat, DOL_Pvalue);
			if (hasSignalByDFOIL()){
				//silly way to do it, but makes it easy to compare to P&H chart
				if (components.equals("0000"))
						;
				else if (components.equals("+++0")){
					fromP = 1; toP = 3; //intr 1 to 3
				}
				else if (components.equals("+0++")){
					fromP = 3; toP = 1;//intr 3 to 1
				}
				else if (components.equals("--0+")){
					fromP = 1; toP = 4;//intr 1 to 4
				}
				else if (components.equals("-0++")){
					fromP = 4; toP = 1; //intr 4 to 1
				}
				else if (components.equals("++-0")){
					fromP = 2; toP = 3; //intr 2 to 3
				}
				else if (components.equals("0+--")){
					fromP = 3; toP = 1;//intr 3 to 2
				}
				else if (components.equals("--0-")){
					fromP = 2; toP = 4;//intr 2 to 4
				}
				else if (components.equals("0---")){
					fromP = 4; toP = 2;//intr 4 to 2
				}
				else if (components.equals("++00")){
					fromP = 3; toP = 12; //intr 3 to 12 or 12 to 3
					bothWays = true;
				}
				else if (components.equals("--00")){
					fromP = 4; toP = 12; //intr 4 to 12 or 12 to 4
					bothWays = true;
				}
				else if (components.equals("00++")){
					fromP = 1; toP = 34;//intr 34 to 1 or 1 to 34
					bothWays = true;
				}
				else if (components.equals("00--")){
					fromP = 2; toP = 34; //intr 34 to 2 or 2 to 34
					bothWays = true;
				}
			}
		/*	if (hasSignalByDFOIL() != hasSignalBySetAlpha())
				Debugg.errln("SIGNAL conflict DFOIL " + row[0] + " " + components + " DFOILConclusion " + DFOILConclusion);
		*/
			isResult = hasSignalByDFOIL();
		}
	}
	char sig(double stat, double pValue){
		if (pValue<basicThreshold){
			if (stat < 0)
				return '-';
			else
				return '+';
		}
		return '0';
	}
	
	
	/*Pease & Hahn interpretations
0000		None	
+++0		1		3
+0++		3		1
--0+		1		4
-0++		4		1
++-0		2		3
0+--		3		2
--0-		2		4
0---		4		2
++00		12		3
++00		3		12
--00		12		4
--00		4		12
0000		1		2
0000		3		4
extended for symmetry
00++		34		1
00++		1		34
00--		34		2
00--		2		34	 * */
	
	double basicThreshold = 0.01;
	public boolean hasSignalByDFOIL(){
		return significantByDFOIL;
	}
	public boolean hasSignalBySetAlpha(){
		return DFO_Pvalue < basicThreshold || DIL_Pvalue < basicThreshold || DFI_Pvalue < basicThreshold || DOL_Pvalue < basicThreshold; //correct for 4 comparisons?
	}
	public double lowestP(){
		return MesquiteDouble.minimum(MesquiteDouble.minimum(DFO_Pvalue, DIL_Pvalue), MesquiteDouble.minimum(DFI_Pvalue,DOL_Pvalue)); 	
		}
	public double highestChiSq(){
		return MesquiteDouble.maximum(MesquiteDouble.maximum(DFO_chisq, DIL_chisq), MesquiteDouble.maximum(DFI_chisq,DOL_chisq)); 	
		}

	public String toString(){
		String s = "D-FOIL ";
		String txStr = "";
		if (fromP<0)
			txStr += " FROM TO NOT DEFINED " + fromP + " " + toP;
		else {
			txStr += " (t " + focalTaxa[fromP] + ") to " + toP;
		if (toP>4){
			if (toP == 12)
				txStr += " (t " + focalTaxa[0] + " & "   + focalTaxa[1] + ")";
			else
				txStr += " (t " + focalTaxa[2] + " & "   + focalTaxa[3] + ")";
		}
		else
			txStr += " (t " + focalTaxa[toP] + ")";
		}
		s += "[" + components + "] from " + fromP + txStr;
		if (!bothWays)
			s += " [polarized] ";
		s += " hX " + MesquiteDouble.toString4(highestChiSq());
		s += " FO = " + MesquiteDouble.toString(DFO_Pvalue);
		s += " IL = " + MesquiteDouble.toString(DIL_Pvalue);
		s += " FI = " + MesquiteDouble.toString(DFI_Pvalue);
		s += " OL = " + MesquiteDouble.toString(DOL_Pvalue);
		return s;
	}
}
