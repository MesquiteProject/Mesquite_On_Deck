/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.paleo.RespectFossilAges;

import java.util.*;
import java.awt.*;
import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.AdjustableTree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.paleo.lib.PaleoUtil;

/* ======================================================================== */
public class RespectFossilAges extends BranchLengthsAltererMult {
	double rootDepth = 0;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		rootDepth = MesquiteDouble.queryDouble(containerOfModule(), "Root depth", "Depth of root of tree", 0.0);
		if (rootDepth ==0 || !MesquiteDouble.isCombinable(rootDepth))
			return false;
		return true;
	}

	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return true;
	}


	void scaleDouble(AdjustableTree tree, NameReference nr, double scale){
		DoubleArray lengths = tree.getAssociatedDoubles(nr);
		if (lengths != null)
			for (int i = 0;  i<lengths.getSize(); i++)
				if (MesquiteDouble.isCombinable(lengths.getValue(i)))
					lengths.setValue(i, lengths.getValue(i)*scale);
	}
	void scaleDoubleVector(AdjustableTree tree, NameReference nr, double scale){
		ObjectArray objs = tree.getAssociatedObjects(nr);
		if (objs != null) {
			for (int i = 0;  i<objs.getSize(); i++){
				Object obj = objs.getValue(i);
				if (obj != null && obj instanceof DoubleArray){
					DoubleArray lengths = (DoubleArray)obj;
					for (int k = 0; k<lengths.getSize(); k++)
						if (MesquiteDouble.isCombinable(lengths.getValue(k)))
							lengths.setValue(k, lengths.getValue(k)*scale);
				}
			}
		}
	}
	/*.................................................................................................................*/
	public  boolean transformTree(AdjustableTree tree, MesquiteString resultString, boolean notify){
		if (tree instanceof MesquiteTree) {
			//First step is to extend tip of any fossil that is too deep to put it at its right depth

			
			/* Now find each taxon that is a fossil, and see whether its terminal branch length allows
			it to sink to a great enough age. If not, calculate how much its terminal branch would need to stretch.
			Don't stretch, but keep going to find maximum stretch needed.
			Then stretch that much. Then sink the fossils.
			 * */
			Taxa taxa = tree.getTaxa();
			double maxStretch = MesquiteDouble.unassigned;
			for (int it = 0; it<taxa.getNumTaxa(); it++){
				Object obj = taxa.getAssociatedObject(PaleoUtil.minMaxNameRef, it);
				if (obj != null && obj instanceof DoubleArray){
					DoubleArray d = (DoubleArray)obj;
					double maxAge = MesquiteDouble.unassigned;
					if (d.getSize()>1)
						maxAge = d.getValue(1);
					else if (d.getSize()==1)
						maxAge = d.getValue(0);
					if (MesquiteDouble.isCombinable(maxAge)){
						int node = tree.nodeOfTaxonNumber(it);
						if (tree.nodeExists(node) && tree.getBranchLength(node)<maxAge){
							maxStretch = MesquiteDouble.maximum(maxStretch, (maxAge/tree.getBranchLength(node)));
							// protect against 0
						}
					}
				}

			}
			if (MesquiteDouble.isCombinable(maxStretch)) {
				((MesquiteTree)tree).scaleAllBranchLengths(maxStretch, false);

			}
			for (int it = 0; it<taxa.getNumTaxa(); it++){
				Object obj = taxa.getAssociatedObject(PaleoUtil.minMaxNameRef, it);
				if (obj != null && obj instanceof DoubleArray){
					DoubleArray d = (DoubleArray)obj;
					double maxAge = MesquiteDouble.unassigned;
					if (d.getSize()>1)
						maxAge = d.getValue(1);
					else if (d.getSize()==1)
						maxAge = d.getValue(0);
					if (MesquiteDouble.isCombinable(maxAge)){
						int node = tree.nodeOfTaxonNumber(it);
						if (tree.nodeExists(node)){
							tree.setBranchLength(node, tree.getBranchLength(node)-maxAge, false);
						}
					}
				}

			}
			if (notify)
				((MesquiteTree)tree).notifyListeners(this, new Notification(MesquiteListener.BRANCHLENGTHS_CHANGED));
			return true;
		}
		return false;
	}
	/*.................................................................................................................*
	 * The first arbitrary version
	 
	public  boolean transformTree(AdjustableTree tree, MesquiteString resultString, boolean notify){
		if (tree instanceof MesquiteTree) {
			tree.arbitrarilyUltrametricize(); //Debugg.println change name to stretch tips to ultram
			/* Now find each taxon that is a fossil, and see whether its terminal branch length allows
			it to sink to a great enough age. If not, calculate how much its terminal branch would need to stretch.
			Don't stretch, but keep going to find maximum stretch needed.
			Then stretch that much. Then sink the fossils.
			 * *
			Taxa taxa = tree.getTaxa();
			double maxStretch = MesquiteDouble.unassigned;
			for (int it = 0; it<taxa.getNumTaxa(); it++){
				Object obj = taxa.getAssociatedObject(PaleoUtil.minMaxNameRef, it);
				if (obj != null && obj instanceof DoubleArray){
					DoubleArray d = (DoubleArray)obj;
					double maxAge = MesquiteDouble.unassigned;
					if (d.getSize()>1)
						maxAge = d.getValue(1);
					else if (d.getSize()==1)
						maxAge = d.getValue(0);
					if (MesquiteDouble.isCombinable(maxAge)){
						int node = tree.nodeOfTaxonNumber(it);
						if (tree.nodeExists(node) && tree.getBranchLength(node)<maxAge){
							maxStretch = MesquiteDouble.maximum(maxStretch, (maxAge/tree.getBranchLength(node)));
							// protect against 0
						}
					}
				}

			}
			if (MesquiteDouble.isCombinable(maxStretch)) {
				((MesquiteTree)tree).scaleAllBranchLengths(maxStretch, false);

			}
			for (int it = 0; it<taxa.getNumTaxa(); it++){
				Object obj = taxa.getAssociatedObject(PaleoUtil.minMaxNameRef, it);
				if (obj != null && obj instanceof DoubleArray){
					DoubleArray d = (DoubleArray)obj;
					double maxAge = MesquiteDouble.unassigned;
					if (d.getSize()>1)
						maxAge = d.getValue(1);
					else if (d.getSize()==1)
						maxAge = d.getValue(0);
					if (MesquiteDouble.isCombinable(maxAge)){
						int node = tree.nodeOfTaxonNumber(it);
						if (tree.nodeExists(node)){
							tree.setBranchLength(node, tree.getBranchLength(node)-maxAge, false);
						}
					}
				}

			}
			if (notify)
				((MesquiteTree)tree).notifyListeners(this, new Notification(MesquiteListener.BRANCHLENGTHS_CHANGED));
			return true;
		}
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Respect Fossil Ages";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Respect Fossil Ages";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Adjusts a tree's branch lengths to respect fossil ages." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
}

