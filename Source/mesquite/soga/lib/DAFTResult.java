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
public class DAFTResult {
	//These have suffix DAFT to indicate they are in DAFT's numbering scheme
	public int focalLDAFT=-1, testLDAFT = -1, uncleLDAFT = -1, siblingLDAFT = -1;

	//In Mesquite's node and taxon numbering
	public int focal, test, uncle, sibling;
	public int donorNode, receiverNode;

	public double zUncle, zSibling;
	public double zUncleCorrected, zSiblingCorrected;
	public int conclusion = -1;

	public boolean confirmed = false;
	public boolean confirmedCorrected = false;
	static MesquiteInteger pos = new MesquiteInteger(0);
	public String[] originalRow;
	public int numNNI = -1;

	public static String[] conclusionStrings = new String[]{"No evidence of introgression",
			"Evidence of sampled introgression, possibly involving inflow.",
			"Evidence of sampled introgression, likely not involving inflow.",
	"Evidence of unsampled introgression."};

	public DAFTResult(String[] row, int focal){
		this.focalLDAFT = focal;
		//	Debugg.errln("FOCAL " + focal + StringArray.toString(row));
		originalRow = row;
		id = idCount++;
		String testPart = row[0];
		MesquiteInteger.fromFirstToken(testPart, pos); //NNI sp
		testLDAFT = MesquiteInteger.fromString(testPart, pos);
		MesquiteInteger.fromString(testPart, pos); //test count
		String unclePart = row[5];
		int comparison_uncle = MesquiteInteger.fromFirstToken(unclePart, pos);
		if (MesquiteInteger.isCombinable(comparison_uncle)){
			uncleLDAFT = comparison_uncle;
			MesquiteInteger.fromString(unclePart, pos); //uncle count
			double zU = MesquiteDouble.fromString(unclePart, pos);
			if (MesquiteDouble.isCombinable(zU ))
				zUncle = zU;
		}
		String siblingPart = row[10];
		int comparison_sibling = MesquiteInteger.fromFirstToken(siblingPart, pos);
		if (MesquiteInteger.isCombinable(comparison_sibling)){
			siblingLDAFT = comparison_sibling;
			MesquiteInteger.fromString(siblingPart, pos); //sibling count
			double zS = MesquiteDouble.fromString(siblingPart, pos);
			if (MesquiteDouble.isCombinable(zS ))
				zSibling = zS;
		}
		zUncleCorrected = MesquiteDouble.unassigned;  //to be set later
		zSiblingCorrected = MesquiteDouble.unassigned;
	}

	static int idCount = 0;
	int id = -1;
	public int getID(){
		return id;
	}
	//-3 blank -2 interstitial -1 result line; otherwise focal lineage line and return focal lineage label
	public static int checkLine(String[] row){
		if (row.length == 0)
			return -3;
		String first = row[0];
		if (first.startsWith("Focal")){
			int label = MesquiteInteger.fromString(first.substring(first.indexOf("= ")+2, first.length()));
			return label;
		}
		else {
			int label = MesquiteInteger.fromFirstToken(first, pos);
			if (MesquiteInteger.isCombinable(label))
				return -1;
			return -2;
		}
	}
	public boolean keepResult(){
		return true;
	}
	double Zcutoff = -1.96;
	public boolean hasSignalOKUnconfirmed(){
		double minZuncle = MesquiteDouble.minimum(zUncle, zUncleCorrected);
		double minZsibling = MesquiteDouble.minimum(zSibling, zSiblingCorrected);
		return (MesquiteDouble.isCombinable(minZuncle)&& minZuncle< Zcutoff) || (MesquiteDouble.isCombinable(minZsibling)&& minZsibling< Zcutoff);
	}
	public boolean hasSignal(){
		if (confirmed != confirmedCorrected) Debugg.errln("ccc " + focalLDAFT + " " + testLDAFT + " " + getID());
		return confirmed && confirmedCorrected && (hasSignalOKUnconfirmed());
	}
	int getTaxonNumber(String s){
		s = s.substring(1, s.length());
		return MesquiteInteger.fromString(s);
	}
	public String toString(){
		String s = "DAFT result ";
		s += "\t[Mesquite taxa:] focal\t" + focal+ "\ttest\t" + test+ "\tunc\t" + uncle+ "\tsib\t" + sibling;
		s += "\t[Mesquite node numbers:] donor\t" + donorNode+ "\treceiver\t" + receiverNode + "\tconclusion\t" + conclusion;
		s += "\tzUncle\t" + zUncle+ "\tzSibling\t" + zSibling;
		//	s += "\t[DAFT taxa:] focal\t" + focalDAFT+ "\ttest\t" + testDAFT+ "\tunc\t" + uncleDAFT+ "\tsib\t" + siblingDAFT;
		s += "\t[DAFT node labels]focalL\t" + focalLDAFT+ "\ttestL\t" + testLDAFT+ "\tuncL\t" + uncleLDAFT+ "\tsibL\t" + siblingLDAFT;
		return s;
	}
}
