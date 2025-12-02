/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
*/
package mesquite.soga.ConcordanceFactorChi2;
/*~~  */

import org.apache.commons.math3.stat.inference.ChiSquareTest;

import mesquite.lib.MesquiteString;
import mesquite.lib.NameReference;
import mesquite.lib.NumberArray;
import mesquite.lib.duties.NumbersForNodes;
import mesquite.lib.tree.Tree;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteLong;



/* ======================================================================== */
public class ConcordanceFactorChi2 extends NumbersForNodes {
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
  		return true;
  	 }
   	/** Called to provoke any necessary initialization.  This helps prevent the module's intialization queries to the user from
   	happening at inopportune times (e.g., while a long chart calculation is in mid-progress)*/
   	public void initialize(Tree tree){
    	}
	/*.................................................................................................................*/
	double[] exp = new double[]{0.5, 0.5};
	ChiSquareTest chi2 = new ChiSquareTest();

	double chiSqEqualFreq(long[] obs){
		 return chi2.chiSquare(exp, obs);
	}
	NameReference nrGDF1 =  NameReference.getNameReference("gDF1_N");
	NameReference nrGDF2 = NameReference.getNameReference("gDF2_N");
	NameReference nrSDF1 = NameReference.getNameReference("sDF1_N");
	NameReference nrSDF2 = NameReference.getNameReference("sDF2_N");
	NameReference nr1 = nrGDF1;
	NameReference nr2 = nrGDF2;
	/*.................................................................................................................*/
	public   void visitNodes(int node, Tree tree, NumberArray result) {
		long DF1 = tree.getAssociatedLong(nr1, node);
		long DF2 = tree.getAssociatedLong(nr2, node);
		double ch2 = MesquiteDouble.unassigned;
		if (MesquiteLong.isCombinable(DF1) && MesquiteLong.isCombinable(DF1) && DF1>0 && DF2>0){
			ch2 = chiSqEqualFreq(new long[]{DF1, DF2});
		}
		result.setValue(node,ch2);
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			visitNodes(d, tree, result);
	}
	/*
	 * gDF1, gDF2

also
sDF1, sDF2
*/
	
	/*.................................................................................................................*/
	public void calculateNumbers(Tree tree, NumberArray result, MesquiteString resultString) {
    	 	if (result==null)
    	 		return;
    	clearResultAndLastResult(result);
		if (resultString!=null)
			resultString.setValue("");
		if (tree == null )
			return;
		if (tree.getAssociatedLongs(nr1)== null)
			return;
		visitNodes(tree.getRoot(), tree, result);
		saveLastResult(result);
		saveLastResultString(resultString);

	}
	
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	
	/*.................................................................................................................*/
    	 public String getName() {
		return "Chi2 Test of Discordance Equality";
   	 }
	/*.................................................................................................................*/
  	 public String getExplanation() {
		return "Calculates the chi-square for gene tree discordance equality.";
   	 }
   	public boolean isPrerelease(){
   		return true;
   	}
}

