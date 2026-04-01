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
import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.StringArray;
import mesquite.lib.StringUtil;

/*====================================*/
public class GhostParserResult {
	//Columns 0-3 taxonCdonating, taxonA, taxonB, taxonOut;
	// Column 4-5 DCT_statistic, DCT_p_value
	//Columns 6-8 AB_count, BC_count, AC_count
	// Columns 9-10 THT_statistic	THT_p_value
	// Columns 11-12 AB_median, BC_median
	// Column 13 Test_conclusion
	public int Taxon_C, Taxon_B, Taxon_A, Taxon_out;
	public double DCT_statistic;
	public MesquiteBigDecimal DCT_p_value;
	public int AB_Count, BC_Count, AC_Count;
	public double THT_statistic;
	public MesquiteBigDecimal THT_p_value;
	public double AB_median, BC_median;

	public String Test_conclusion;
	public int conclusion;
	public static int headerRow = -2;
/*	public static int noEvidenceConclusion = 0;  //moved to ArcQuartetRecord
	public static int inflowConclusion = 1;
	public static int noInflowConclusion = 2;
	public static int unsampledIntrConclusion = 3;
	*/

	public static String[] conclusionStrings = new String[]{"No evidence of introgression",
			"Evidence of sampled introgression, possibly involving inflow.",
			"Evidence of sampled introgression, likely not involving inflow.",
	"Evidence of unsampled introgression."};

	public GhostParserResult(String[] row){
	if (row[0].contains("triplet"))
	System.err.println("oops in GhostParserResult");
		String[] tripletString = StringUtil.delimitedTokensToStrings(row[0], ',');
		Taxon_A = getTaxonNumber(tripletString[0]);
		Taxon_B = getTaxonNumber(tripletString[1]);
		Taxon_C = getTaxonNumber(tripletString[2]);
	//	Debugg.errln("triplet " + row[0] + " " taxon
		Taxon_out = getTaxonNumber(row[3]);
		DCT_statistic = MesquiteDouble.fromString(row[9]);
		DCT_p_value = new MesquiteBigDecimal(row[10]);
		//AB_Count = MesquiteInteger.fromString(row[6]);
		//BC_Count= MesquiteInteger.fromString(row[7]);
		//AC_Count= MesquiteInteger.fromString(row[8]);
		//THT_statistic = MesquiteDouble.fromString(row[9]);
		//THT_p_value = new MesquiteBigDecimal(row[10]);
		//AB_median = MesquiteDouble.fromString(row[11]);
		//BC_median = MesquiteDouble.fromString(row[12]);
		Test_conclusion = row[18];
		Debugg.errln(Test_conclusion);
		if (Test_conclusion.indexOf("no_introgression")>=0)
			conclusion = ArcQuartetRecord.noEvidenceConclusion;
		else if (Test_conclusion.indexOf("outflow_introgression")>=0)
			conclusion =ArcQuartetRecord.introgressionPolarizedIn;
		else if (Test_conclusion.indexOf("outflow_introgression")>=0)
			conclusion =ArcQuartetRecord.introgressionPolarizedIn;
		else if (Test_conclusion.indexOf("likely not involving inflow")>=0)
			conclusion = ArcQuartetRecord.introgressionUnpolarized;
		else if (Test_conclusion.indexOf("unsampled")>=0)
			conclusion = ArcQuartetRecord.ghostIntrConclusion;
		else if (Test_conclusion.indexOf("classification")>=0)
			conclusion = headerRow;
		if (conclusion == -1)
			System.err.println("GhostParser result conclusion not parsed properly: " + Test_conclusion);
	}
	public boolean hasSignal(){
		return conclusion != ArcQuartetRecord.noEvidenceConclusion;
	}
	int getTaxonNumber(String s){
		s = s.substring(1, s.length());
		return MesquiteInteger.fromString(s);
	}
	public String toString(){
		if (conclusion == -1)
			return "Problem parsing conclusion: [" + Test_conclusion + "]";
		String s = conclusionStrings[conclusion];
		if (conclusion == ArcQuartetRecord.introgressionPolarizedIn)
			s += " (From " + Taxon_C + " into " + Taxon_B + " [versus " + Taxon_A + "])";
		else if (conclusion == ArcQuartetRecord.introgressionUnpolarized)
			s += " (Between " + Taxon_C + " and " + Taxon_B + " [versus " + Taxon_A + "])";
		else if (conclusion == ArcQuartetRecord.ghostIntrConclusion)
			s += " (Between an unsampled taxon and " + Taxon_B + " [versus " + Taxon_A + "])";
		else if (conclusion == ArcQuartetRecord.noEvidenceConclusion)
			s += " (Between " + Taxon_C + " and either " + Taxon_B + " or " + Taxon_A + ")";
		s += " DCT p-value " + DCT_p_value + ", THT p-value " + THT_p_value;
		return s;
	}
}
