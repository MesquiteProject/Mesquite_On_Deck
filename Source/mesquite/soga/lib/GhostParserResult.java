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
	//VERSION 2025
	//Columns 0-3 taxonCdonating, taxonA, taxonB, taxonOut;
	// Column 4-5 DCT_statistic, DCT_p_value
	//Columns 6-8 AB_count, BC_count, AC_count
	// Columns 9-10 THT_statistic	THT_p_value
	// Columns 11-12 AB_median, BC_median
	// Column 13 Test_conclusion
	//Columns 0-3 taxonCdonating, taxonA, taxonB, taxonOut;
	// Column 4-5 DCT_statistic, DCT_p_value
	//Columns 6-8 AB_count, BC_count, AC_coount
	// Columns 9-10 THT_statistic	THT_p_value
	// Columns 11-12 AB_median, BC_median
	// Column 13 Test_conclusion


	//NEW version (April 2026)
	//Columns 0 triplet;
	//Column 1 species tree
	//Columns 2, 3 discordant topologies
	//Column 4 highest freq topologies
	//5, 6, 7 = counts
	//8 = most frequent is concordant
	//9 dct chi sq
	//10 dct p value
	//11 dcd significant
	//12 ks stat
	//13 ks p value
	//14 ks signficiant
	//15, 16, 17 summary things
	//18 classification
	//19 analyzed trees

	//NEW version (October 2026)
	static int TRIPLET, ABC_MAPPING, SPECIES_TREE, N_CONC, N_DISC1, N_DISC2,  DIS1TOP;
	static int DCTSTAT, DCTP, CLASSIFICATION, INFERENCE;
	static {TRIPLET = 0; ABC_MAPPING=1; SPECIES_TREE=2; N_CONC=3; N_DISC1=4; N_DISC2=5; DIS1TOP=6; 
	DCTSTAT=8; DCTP=9; CLASSIFICATION = 30; INFERENCE= 31;}

	public int Taxon_C, Taxon_B, Taxon_A, Taxon_out;
	public double DCT_statistic;
	public MesquiteBigDecimal DCT_p_value;
	public int AB_Count, BC_Count, AC_Count;
	public double AB_median, BC_median;

	public String Test_conclusion, inference;
	public int conclusion;
	public boolean outflow = false;
	public static int headerRow = -2;

	public static String[] conclusionStrings = new String[]{"No evidence of introgression",
			"Evidence of introgression, without direction.",
			"Evidence of introgression, with one direction.",
			"Evidence of introgression, both directions.",
	"Evidence of ghost (unsampled) introgression."};

	public GhostParserResult(String[] cells){
		if (cells[0].contains("triplet"))
			System.err.println("Header row mistakenly read in GhostParserResult");
		String[] abcMapping = StringUtil.delimitedTokensToStrings(cells[ABC_MAPPING], ',');
		String[] Avalue = StringUtil.delimitedTokensToStrings(abcMapping[0], '=');
		String[] tripletString = StringUtil.delimitedTokensToStrings(cells[TRIPLET], ',');
		boolean Bmoves = cells[DIS1TOP].charAt(0)=='B';
		boolean firstInTripletIsA = Avalue[1].equals(tripletString[0]);
		Taxon_A = getTaxonNumber(tripletString[0]);
		Taxon_B = getTaxonNumber(tripletString[1]);
		if (firstInTripletIsA == Bmoves){
			int temp = Taxon_A;
			Taxon_A = Taxon_B;
			Taxon_B = temp;
		}
		
		Taxon_C = getTaxonNumber(tripletString[2]);
		DCT_statistic = MesquiteDouble.fromString(cells[DCTSTAT]);
		DCT_p_value = new MesquiteBigDecimal(cells[DCTP]);
		Test_conclusion = cells[CLASSIFICATION];
		inference = cells[INFERENCE];

		if (Test_conclusion.indexOf("no_introgression")>=0)
			conclusion = ArcQuartetRecord.noIntrogressionFound;
		else if (Test_conclusion.indexOf("outflow_introgression")>=0){
			conclusion =ArcQuartetRecord.introgressionPolarized; //B to C
			outflow = true;
		}
		else if (Test_conclusion.indexOf("inflow_introgression")>=0)
			conclusion =ArcQuartetRecord.introgressionPolarized;  //C to B
		else if (Test_conclusion.indexOf("unresolved")>=0)
			conclusion = ArcQuartetRecord.introgressionUnpolarized;
		else if (Test_conclusion.indexOf("ghost_introgression")>=0)
			conclusion = ArcQuartetRecord.ghostIntrogression;
		else if (Test_conclusion.indexOf("classification")>=0)
			conclusion = headerRow;
		Debugg.errln("Test_conclusion " + Test_conclusion + " conclusion " + conclusion + " DCT_p_value " + DCT_p_value);
		if (conclusion == -1)
			System.err.println("GhostParser result conclusion not parsed properly: " + Test_conclusion);
	}
	public boolean hasSignal(){
		return conclusion != ArcQuartetRecord.noIntrogressionFound;
	}
	int getTaxonNumber(String s){
		s = s.substring(1, s.length());
		return MesquiteInteger.fromString(s);
	}
	public String toString(){
		if (conclusion == -1)
			return "Problem parsing conclusion: [" + Test_conclusion + "]";
		String s = conclusionStrings[conclusion];
		if (conclusion == ArcQuartetRecord.introgressionPolarized)
			s += " (From " + Taxon_C + " into " + Taxon_B + " [versus " + Taxon_A + "])";
		else if (conclusion == ArcQuartetRecord.introgressionUnpolarized)
			s += " (Between " + Taxon_C + " and " + Taxon_B + " [versus " + Taxon_A + "])";
		else if (conclusion == ArcQuartetRecord.ghostIntrogression)
			s += " (Between an unsampled taxon and " + Taxon_B + " [versus " + Taxon_A + "])";
		else if (conclusion == ArcQuartetRecord.noIntrogressionFound)
			s += " (Between " + Taxon_C + " and either " + Taxon_B + " or " + Taxon_A + ")";
		s += " DCT p-value " + DCT_p_value;
		return s;
	}
}
