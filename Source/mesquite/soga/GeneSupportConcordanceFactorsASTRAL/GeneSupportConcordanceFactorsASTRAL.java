/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.GeneSupportConcordanceFactorsASTRAL;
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
public class GeneSupportConcordanceFactorsASTRAL extends GeneSupportEvaluator { 
	NameReference q1 =  NameReference.getNameReference("q1");
	NameReference q2 = NameReference.getNameReference("q2");
	NameReference q3 = NameReference.getNameReference("q3");

	// OPTIONS OF WHAT TO SHOW
	static int SHOWq1 = 0;
	static int SHOWasymm = 1;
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
		showOptions.setValue(0, "q1");
		showOptions.setValue(1, "Imbalance q2, q3");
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

	public double getDiscordantLeft(Tree tree, int node){
		return tree.getAssociatedDouble(q2, node);
	}
	public double getDiscordantRight(Tree tree, int node){
		return tree.getAssociatedDouble(q3, node);
	}
	public double getConcordant(Tree tree, int node){
		return  tree.getAssociatedDouble(q1, node);
	}
	
 	public boolean calculateGeneSupport(Tree tree, MesquiteString responseString){
 		boolean OK =  tree.getAssociatedDoubles(q1)!= null && tree.getAssociatedDoubles(q2)!= null && tree.getAssociatedDoubles(q3)!= null;
		if (responseString != null){
			if (!OK)
			responseString.setValue("There are no ASTRAL concordance factor results attached to the tree.");
			else {
				String s ="";
				if (whatToShow == SHOWq1){
					s = "Showing q1";
				}
				else if (whatToShow == SHOWasymm)
					s = "Showing asymmetry between q2 and q3. Blue if q3 (right) greater, green if q2 (left) greater.";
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
		double q2 = getDiscordantLeft(tree,node);
		double q3 = getDiscordantRight(tree,node);
		double q1 = getConcordant(tree,node);
		if (!MesquiteDouble.isCombinable(q1))
			return record;
		
		if (whatToShow == SHOWq1){
			if (q2+q3 == 0)
				record.value= 1.0;
			else
				record.value =  (q1/(q2+q3));
		}
		else if (whatToShow == SHOWasymm){
			double propImbalance = (Math.abs(q2-q3)*2/(q2+q3));
			if (q2>q3)
				record.colorCode = GeneSupportRecord.GREEN;
			record.value = propImbalance;
			
		/*	double propImbalance = (Math.abs(q2-q3)*2/(q2+q3));
			if (q2> q1 || q3>q1)
				color = baseRed;
			else if (propImbalance <0.1)
				color = Color.gray;
			else if (q3>q2)
				color = baseBlue;
			else if (q2>q3)
				color = baseGreen;
			double ceiling = 0.3;
			//System.err.println("@n " + node + " q1 " + q1 + " q2 " + q2 + " q3 " + q3 + " pale " + palenessMultiplier + " color " + color);
			if (palenessMultiplier<ceiling) {
				Color c = color;
				int red =paleComponent(c.getRed(), ceiling-palenessMultiplier);
				int green =paleComponent(c.getGreen(), ceiling-palenessMultiplier);
				int blue =paleComponent(c.getBlue(), ceiling-palenessMultiplier);
				color = new Color(red, green, blue);
			}
			*/

		}
		return record;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Concordance Factors from ASTRAL";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Supplies gene concordance factors from ASTRAL on the tree." ;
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
