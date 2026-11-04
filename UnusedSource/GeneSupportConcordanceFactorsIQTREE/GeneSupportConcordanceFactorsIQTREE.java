/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.GeneSupportConcordanceFactorsIQTREE;
/*~~  */

import java.util.*;

import org.apache.commons.math3.stat.inference.ChiSquareTest;

import java.awt.*;
import java.awt.image.*;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.soga.lib.GeneSupportEvaluator;
import mesquite.soga.lib.GeneSupportRecord;
import mesquite.soga.lib.Quartet;

/* ======================================================================== */
public class GeneSupportConcordanceFactorsIQTREE extends GeneSupportEvaluator { 
	NameReference sCFnr = NameReference.getNameReference("sCF");
	NameReference gCFnr = NameReference.getNameReference("gCF");
	NameReference gDF1nr =  NameReference.getNameReference("gDF1_N");
	NameReference gDF2nr = NameReference.getNameReference("gDF2_N");
	NameReference gDFPnr = NameReference.getNameReference("gDFP_N");
	NameReference gNnr = NameReference.getNameReference("gN");

	// OPTIONS OF WHAT TO SHOW
	static int SHOWsCF = 0;
	static int SHOWgCF = 1;
	static int SHOWgDF = 2;
	StringArray showOptions;
	int whatToShow = 0;
	MesquiteString optionShown = new MesquiteString();
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		showOptions = new StringArray(3);
		showOptions.setValue(0, "Site Concordance Factor (sCF)");
		showOptions.setValue(1, "Gene Concordance Factor (gCF)");
		showOptions.setValue(2, "Discordance Asymmetry (gDFs)");
		MesquiteSubmenuSpec mss = addSubmenu(null, "Show", new MesquiteCommand("setShow", this));
		mss.setList(showOptions);
		mss.setSelected(optionShown);
		optionShown.setValue(showOptions.getValue(whatToShow));
		return true;
	} 


	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("setShow " + ParseUtil.tokenize(optionShown.getValue()));
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets option of what to show", "[item number]", commandName, "setShow")) {
			String option = ParseUtil.getFirstToken(arguments, new MesquiteInteger(0));
			int which = showOptions.indexOf(option);
			if (MesquiteInteger.isCombinable(which)){
				whatToShow = which;
				optionShown.setValue(option);
				parametersChanged();
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	public double getSiteConcordanceFactor(Tree tree, int node){
		return tree.getAssociatedDouble(sCFnr, node);
	}
	public double getGeneConcordanceFactor(Tree tree, int node){
		return tree.getAssociatedDouble(gCFnr, node);
	}
	public long getDiscordantCountLeft(Tree tree, int node){
		return tree.getAssociatedLong(gDF1nr, node);
	}
	public long getDiscordantCountRight(Tree tree, int node){
		return tree.getAssociatedLong(gDF2nr, node);
	}
	public long getConcordantCount(Tree tree, int node){
		long left = getDiscordantCountLeft(tree, node);
		long right = getDiscordantCountRight(tree, node);
		long poly = tree.getAssociatedLong(gDFPnr, node);
		long total = getTotalDecisiveCount(tree, node);
		if (MesquiteLong.isCombinable(total) && MesquiteLong.isCombinable(left) && MesquiteLong.isCombinable(right) && MesquiteLong.isCombinable(poly))
			return total - left - right - poly;
		return MesquiteLong.unassigned;
	}
	public long getTotalDecisiveCount(Tree tree, int node){
		return tree.getAssociatedLong(gNnr, node);
	}

	double[] expEqual = new double[]{0.5, 0.5};
	ChiSquareTest chi2 = new ChiSquareTest();

	double chiSqEqualFreq(long[] obs){
		return chi2.chiSquareTest(expEqual, obs);
	}
	public boolean calculateGeneSupport(Tree tree, MesquiteString responseString){
		boolean OK = false;
		if (whatToShow == SHOWsCF){
			OK = tree.getAssociatedDoubles(sCFnr)!= null;

		}
		else if (whatToShow == SHOWgCF){
			OK = tree.getAssociatedDoubles(gCFnr)!= null;
		}
		else {
			OK =  tree.getAssociatedLongs(gDF1nr)!= null 
					&& tree.getAssociatedLongs(gDF2nr)!= null && tree.getAssociatedLongs(gNnr)!= null;
		}
		if (responseString != null){
			if (!OK)
				responseString.setValue("There are no IQ-TREE concordance factor results attached to the tree. "
						+"One way to obtain them is to have the gene trees and concatenated matrix in the file, "
						+"and run IQ-TREE Concordance Analysis");
			else {
				Debugg.errln("OK3 " + OK);
				String s ="";
				if (whatToShow == SHOWsCF){
					s = "Showing site concordance factors (sCF)";
				}
				else if (whatToShow == SHOWgCF){
					s = "Showing gene concordance factors (gCF)";
				}
				else 
					s = "Showing asymmetry between gene discordant factors, either left dominant (green) or right (blue).";
				responseString.setValue(s);
			}
		}
		return OK;
	}
	 /*Returns the support value (0 to 1) and the color code (blue, green, red, grey).
		This is called while drawing, and so it should cache calculated values for speed, and calculate only when detects not cached.
	*/
	public GeneSupportRecord getSupportValue(Tree tree, int node){
		GeneSupportRecord record = new GeneSupportRecord();
		if (whatToShow == SHOWsCF){
			double sCF = getSiteConcordanceFactor(tree,node);
			if (MesquiteDouble.isCombinable(sCF)){

				record.value = 1.5*((sCF/100.0)-0.33);
				record.colorCode =  GeneSupportRecord.BLUE;
			}
			record.message = "sCF: " + MesquiteDouble.toStringDigitsSpecified(sCF, 4);

		}
		else if (whatToShow == SHOWgCF){
			double gCF = getGeneConcordanceFactor(tree,node);
			if (MesquiteDouble.isCombinable(gCF)){
				record.value = gCF/100.0;
				record.colorCode =  GeneSupportRecord.BLUE;
			}
			record.message = "gCF: " + MesquiteDouble.toStringDigitsSpecified(gCF, 4);

		}
		else {
			long gLeft = getDiscordantCountLeft(tree,node);
			long gRight = getDiscordantCountRight(tree,node);
			long gN = getTotalDecisiveCount(tree,node);
			//System.err.println("@n " + node + " gLeft " + gLeft + " gRight " + gRight + " gTotal " + gN);
			if (!MesquiteLong.isCombinable(gLeft) || !MesquiteLong.isCombinable(gLeft) || !MesquiteLong.isCombinable(gN)){
				record.value = MesquiteDouble.unassigned;
				record.colorCode =  GeneSupportRecord.GREY;
				record.message = "?";
				return record;
			}

			float ch2pDiscordantUnequal = 1.0F;  //highlight these if unequal (suggests introgression)
			if (gLeft>0 || gRight>0){
				if (gLeft == gRight)
					record.value = 0;
				else {
					ch2pDiscordantUnequal = (float)chiSqEqualFreq(new long[]{gLeft, gRight});
					//System.err.println("@n " + node + " p " + ch2pDiscordantUnequal +  " gLeft " + gLeft + " gRight " + gRight);
					double whiteCutoff = 0.3;
					if (ch2pDiscordantUnequal>whiteCutoff)
						record.value = 0;
					else {
						float scaled = (float)(1.0F - Math.pow((whiteCutoff-ch2pDiscordantUnequal)/whiteCutoff, 2));
						record.value =  scaled;
						record.message = "Left " + gLeft + " right " + gRight;
						if (gRight>gLeft) //
							record.colorCode =  GeneSupportRecord.BLUE;

						else 
							record.colorCode =  GeneSupportRecord.GREEN;
					}
				}
			}
		}

		return record;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Concordance Factors from IQ-TREE";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Supplies gene concordance factors from IQ-TREE on the tree." ;
	}

	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}


}
