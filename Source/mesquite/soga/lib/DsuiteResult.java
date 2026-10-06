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
import mesquite.lib.Parser;
import mesquite.lib.duties.StringMatcher;
import mesquite.lib.taxa.Taxa;

/*====================================*/
public class DsuiteResult {
	/*Columns 
p1 p1 p3 Z p f4 BBAA ABBA BABA

	 */
	/*from Malinski et al.: "The
	site patterns are ordered such that the pattern BBAA refers to P1
	and P2 sharing the derived allele, ABBA to P2 and P3 sharing the
	derived allele, and BABA to P1 and P3 sharing the derived allele."*/
	double basicThreshold = 0.05;
	public double Dstatistic, ZScore, pValue, f4Ratio;
	public int BBAA, ABBA, BABA;
	public int p1, p2, p3;
	public int outgroup;
	String components = "unprocessed";
	String DsuiteConclusion = "";
	boolean significantByDsuite = false;
	public DsuiteResult(String[] row, Taxa taxa, int outgroup, boolean useT0Names){
		if (row != null && row.length>9 && !row[0].startsWith("#")){
			/*according to the note from Malinski:
			 * p1 = Taxa.taxonNumberFromT0(row[0]);
			p2 = Taxa.taxonNumberFromT0(row[1]);
			p3 = Taxa.taxonNumberFromT0(row[2]);*/
			
			//according to what gives the right results
			if (useT0Names){
				p1 = Taxa.taxonNumberFromT0(row[0]);
				p2 = Taxa.taxonNumberFromT0(row[1]);
				p3 = Taxa.taxonNumberFromT0(row[2]);
			}
			else {
				Parser parser = new Parser();
				p1 = taxa.whichTaxonNumber(StringMatcher.simplificationMatcher, parser.getFirstToken(row[0]), true, false);
				p2 = taxa.whichTaxonNumber(StringMatcher.simplificationMatcher, parser.getFirstToken(row[1]), true, false);
				p3 = taxa.whichTaxonNumber(StringMatcher.simplificationMatcher, parser.getFirstToken(row[2]), true, false);
				Debugg.errln(" p1 " + p1 +" p2 " + p2 + " p3 " + p3); 
			}
			this.outgroup = outgroup;
			Dstatistic = MesquiteDouble.fromString(row[3]);
			ZScore = MesquiteDouble.fromString(row[4]);
			pValue = MesquiteDouble.fromString(row[5]);
			f4Ratio = MesquiteDouble.fromString(row[6]);
			BBAA = MesquiteInteger.fromString(row[7]);
			ABBA = MesquiteInteger.fromString(row[8]);
			BABA = MesquiteInteger.fromString(row[9]);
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


	public boolean hasSignalByDsuite(){
		return hasSignalBySetAlpha();
	}
	public boolean hasSignalBySetAlpha(){
		return pValue < basicThreshold; 
	}


	public String toString(){
		String s = "Dsuite ";
		String txStr = "";
		if (p1<0 || p2<0 || p3<0)
			txStr += " taxa not properly recovered";
		else {
			txStr += "Taxa p1 = " + p1;
			txStr += " p2 = " + p2;
			txStr += " p3 = " + p3;
		}
		s += txStr;
		s += "; Results: D-statistic = " + MesquiteDouble.toString4(Dstatistic) + " Z-score = " + MesquiteDouble.toString4(ZScore);
		s += " p-value = " + MesquiteDouble.toString(pValue);
		s += " f4-ratio = " + MesquiteDouble.toString(f4Ratio);
		s += " BBAA = " + BBAA;
		s += " ABBA = " + ABBA;
		s += " BABA = " + BABA;
		return s;
	}
}

