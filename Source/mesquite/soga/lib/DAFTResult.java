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
public class DAFTResult {
	public int focal, test, uncle, sibling;
	public int focalL, testL, uncleL, siblingL;
	public int donorNode, receiverNode;
	public double zUncle, zSibling;
	public double zUncleCorrected, zSiblingCorrected;
	public boolean directional = false;
//	public boolean directionalCorrected = false;
	public boolean confirmed = false;
	public boolean confirmedCorrected = false;
	static MesquiteInteger pos = new MesquiteInteger(0);
	public String[] originalRow;
	public int whereFrom = -1;

	public static String[] conclusionStrings = new String[]{"No evidence of introgression",
			"Evidence of sampled introgression, possibly involving inflow.",
			"Evidence of sampled introgression, likely not involving inflow.",
	"Evidence of unsampled introgression."};

	public DAFTResult(String[] row, int focal){
		this.focalL = focal;
		originalRow = row;
		String testPart = row[0];
		int NNI_Sp = MesquiteInteger.fromFirstToken(testPart, pos);
		testL = MesquiteInteger.fromString(testPart, pos);
		int Test_count = MesquiteInteger.fromString(testPart, pos);
		String unclePart = row[5];
		int comparison_uncle = MesquiteInteger.fromFirstToken(unclePart, pos);
		if (MesquiteInteger.isCombinable(comparison_uncle)){
			uncleL = comparison_uncle;
			int uncle_count = MesquiteInteger.fromString(unclePart, pos);
			double zU = MesquiteDouble.fromString(unclePart, pos);
			if (MesquiteDouble.isCombinable(zU ))
				zUncle = zU;
		}
		String siblingPart = row[10];
		int comparison_sibling = MesquiteInteger.fromFirstToken(siblingPart, pos);
		if (MesquiteInteger.isCombinable(comparison_sibling)){
			siblingL = comparison_sibling;
			int sibling_count = MesquiteInteger.fromString(siblingPart, pos);
			double zS = MesquiteDouble.fromString(siblingPart, pos);
			if (MesquiteDouble.isCombinable(zS ))
				zSibling = zS;
		}
		zUncleCorrected = MesquiteDouble.unassigned;  //to be set later
		zSiblingCorrected = MesquiteDouble.unassigned;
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
		return confirmed && confirmedCorrected && (hasSignalOKUnconfirmed());
	}
	int getTaxonNumber(String s){
		s = s.substring(1, s.length());
		return MesquiteInteger.fromString(s);
	}
	public String toString(){
		String s = "DAFT result ";
		s += "\tfocal\t" + focal+ "\ttest\t" + test+ "\tunc\t" + uncle+ "\tsib\t" + sibling;
		s += "\tdonor\t" + donorNode+ "\treceiver\t" + receiverNode + "\tdirectional\t" + directional;
		s += "\tzUncle\t" + zUncle+ "\tzSibling\t" + zSibling;
		s += "\tfocalL\t" + focalL+ "\ttestL\t" + testL+ "\tuncL\t" + uncleL+ "\tsibL\t" + siblingL;
		return s;
	}
}
