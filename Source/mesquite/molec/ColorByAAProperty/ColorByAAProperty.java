/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.molec.ColorByAAProperty; 

import java.util.*;
import java.awt.*;

import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.duties.*;
import mesquite.lib.table.*;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ColorRecord;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.molec.lib.AAProperty;
import mesquite.categ.lib.*;


/* ======================================================================== */
public class ColorByAAProperty extends DataWindowAssistantID implements CellColorer, CellColorerMatrix {
	MesquiteTable table;
	protected DNAData data;
	AAProperty propertyTask;
	double minValue, maxValue;
	MesquiteString propertyTaskName;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
 		propertyTaskName = new MesquiteString();
		return true;
	}
	public boolean setActiveColors(boolean active){
		setActive(active);
		deleteAllMenuItems();
		if (active){
			if (propertyTask == null){
				propertyTask = (AAProperty)hireEmployee(AAProperty.class, "Property of Amino Acid");
			}
			resetProperty();
			if (numCompatibleModulesAvailable(AAProperty.class, null, this)>0) {
				addMenuSeparator();
				MesquiteSubmenuSpec mss = addSubmenu(null, "Amino Acid Property", makeCommand("setProperty", this), AAProperty.class);
	 			mss.setSelected(propertyTaskName);
			}		
		}
		resetContainingMenuBar();
		return true; //TODO: check success
	}

	void resetProperty(){
		propertyTaskName.setValue(propertyTask.getName());
		minValue = propertyTask.getMinimumValue();
		maxValue = propertyTask.getMaximumValue();
		minValue = minValue - 0.1*(maxValue-minValue);
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("setProperty ", propertyTask); 
		return temp;
	}
	MesquiteInteger pos = new MesquiteInteger(0);
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets the module calculating the property", "[name of module]", commandName, "setProperty")) {
			AAProperty temp =   (AAProperty)replaceEmployee(AAProperty.class, arguments, "Property of Amino Acid", propertyTask);
			if (temp!=null) {
				propertyTask = temp;
				//propertyTaskName.setValue(propertyTask.getName());
				resetProperty();
				resetContainingMenuBar();
				parametersChanged();
				return propertyTask;
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}


	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return false;
	}
	/*.................................................................................................................*/
	public void setTableAndData(MesquiteTable table, CharacterData data){
		this.table = table;
		if (data instanceof DNAData)
			this.data = (DNAData)data;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Color By AA Property";
	}
	public String getNameForMenuItem() {
		return "Color By AA Property";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Colors the cells of a DNA matrix by a propery of the amino acids for which they code.";
	}
	/*.................................................................................................................*/
	public void viewChanged(){
	}
	public String getCellExplanation(int ic, int it){
		if (ic<0 || !isActive())
			return null;
		if (data == null)
			return null;
		int i = data.getCodonPosition(ic);
		String s;
		if (!MesquiteInteger.isCombinable(i))
			s= "Codon position unassigned";
		if (i == 0)
			s= "Non-coding";
		else
			s= "Codon position: " + i;
		long aa = data.getAminoAcid(ic,it,true);
		if (aa!=CategoricalState.inapplicable){
			s += ", Amino acid: " + ProteinState.toString(aa, null, 0, false, false);
			int singleAA = CategoricalState.getOnlyElement(aa);
			if (singleAA>=0)
				s +=  "; " + propertyTask.getName() + ": " + propertyTask.getProperty(singleAA);
			else
				s += "; no clear property (ambiguous or polymorphic)";
		}
		return s;
	}
	public String getCellString(int ic, int it){

		if (!isActive())
			return null;
		if (ic<0 || it<0)
			return "Cells colored to show property of translated amino acids";
		if (data == null)
			return null;
		else if (!data.isCoding(ic)) {
			return "Cells colored to show property of translated amino acids";
		}
		else {
			long s = data.getAminoAcid(ic,it,true);
			if (!CategoricalState.isImpossible(s)) {
				String st = "Translated amino acid: " + ProteinState.toString(s, false) + " (followed by ";
				MesquiteInteger nextCharacter = new MesquiteInteger(ic);
				for (int i = 0; i<20; i++){
					s = data.getNextAminoAcid(nextCharacter, it, true);
					if (s!=CategoricalState.inapplicable)
						st += ProteinState.toString(s, false);
				}
				return st + ")";
			}
			else {
				return "Cells colored to show property of translated amino acids";
			}
		}
	}
	ColorRecord[] legend;
   	public ColorRecord[] getLegendColors(){
   		if (legend == null) 
   			legend = new ColorRecord[12];
   		if (minValue >= maxValue) {
	   		return null;
   		}
   		double interval = (maxValue-minValue)/10;
   		for (int i = 0; i< 10; i++){
   			double startInterval = interval*i + minValue;
   			legend[i] = new ColorRecord(MesquiteColorTable.getBlueScale(startInterval, minValue, maxValue, false), MesquiteDouble.toString(startInterval));
   		}
   		legend[10] = new ColorRecord(MesquiteColorTable.getBlueScale(maxValue, minValue, maxValue, false), MesquiteDouble.toString(maxValue));
   		legend[11] = new ColorRecord(ColorDistribution.straw, "Gap/Inapplicable/MultiState");
   		return legend;
   	}
	/*.................................................................................................................*/
	public String getColorsExplanation(){
		if (data == null)
			return null;
		/*  		if (data.getClass() == CategoricalData.class){
   			return "Colors of states may vary from character to character";
   		}
		 */
		return null;
	}
	/*.................................................................................................................*/

	public Color getCellColor(int ic, int it){

		if (ic<0 || it<0)
			return null;
		if (data == null)
			return null;
		else if (!data.isCoding(ic)) {
			Color color = data.getColorOfStates(ic, it);
			//return color;
			return ColorDistribution.brighter(color, 0.6);
		}
		else {
			long s = data.getAminoAcid(ic,it,true);
			if (!CategoricalState.isImpossible(s)) {
				Color color;
				int singleAA = CategoricalState.getOnlyElement(s);
				//ask AAProperty for max min among possible aa's!
				if (singleAA>=0){
					double property = propertyTask.getProperty(singleAA);
					color = MesquiteColorTable.getBlueScale(property, minValue, maxValue, false);
				}
				else
					color = ColorDistribution.straw;
				return color;
			}
			else {
				return data.getColorOfStates(ic, it);

			}
		}
	}
	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyDNAData();
	}
	public String getParameters(){
		if (isActive())
			return getName();
		return null;
	}
}





