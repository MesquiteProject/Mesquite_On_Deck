/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.TaxonBoxesValues;

import java.awt.Color;
import java.awt.Graphics;
import java.util.Enumeration;
import java.util.Vector;

import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.categ.lib.ProteinData;
import mesquite.categ.lib.ProteinState;
import mesquite.lib.*;
import mesquite.lib.duties.NumberForTaxon;
import mesquite.lib.duties.TreeDisplayAssistantMA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TDLegendWithColors;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayExtraMW;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ColorRecord;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;

/* ======================================================================== */
public class TaxonBoxesValues extends TreeDisplayAssistantMA implements LegendHolder {
boolean legendShow = true;
	public String getName() {
		return "Taxon Values";
	}
	public String getExplanation() {
		return "Shows boxes colored to show values for taxa.";
	}
	/*.................................................................................................................*/
	NumberForTaxon numberTask;
	Vector traces;
	MesquiteString numberTaskName;
	MesquiteCommand nfntC;
	int initialOffsetX=MesquiteInteger.unassigned;
	int initialOffsetY= MesquiteInteger.unassigned;
	boolean suppress = false;

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (arguments !=null) {
			numberTask = (NumberForTaxon)hireNamedEmployee(NumberForTaxon.class, arguments);
			if (numberTask == null)
				return sorry(getName() + " cannot start because the requested module to calculate values was not obtained.");
		}
		else {
			numberTask = (NumberForTaxon)hireEmployee(NumberForTaxon.class, "Values for Taxa");
			if (numberTask == null) {
				return sorry(getName() + " cannot start because no appropriate module to calculate values was obtained.");
			}
		}
		nfntC = makeCommand("setNumForTaxa",  this);
		numberTask.setHiringCommand(nfntC);
		numberTaskName = new MesquiteString(numberTask.getName());

		traces = new Vector();
		makeMenu("Taxon_Values");
		resetContainingMenuBar();
		if (numModulesAvailable(NumberForTaxon.class)>1){
			MesquiteSubmenuSpec mss = addSubmenu(null, "Value for Taxa", nfntC, NumberForTaxon.class);
			mss.setSelected(numberTaskName);
		}
		addMenuItem( "Toggle Legend", makeCommand("toggleLegend",  this));
		addMenuSeparator();
		addMenuItem( "Close Taxon Values", makeCommand("closeTrace",  this));
		addMenuSeparator();
		return true;
	}
	/*.................................................................................................................*/
	private void setDefaultsFromNumbersFoTaxa(){
	}
	/*.................................................................................................................*/


	public boolean showLegend(){
		return legendShow;
	}
	public int getInitialOffsetX(){
		return initialOffsetX;
	}
	public int getInitialOffsetY(){
		return initialOffsetY;
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return true;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return false;
	}
	public void employeeQuit(MesquiteModule m){
		//	if(m==displayTask)
		iQuit();
	}
	/*.................................................................................................................*/
	public  Class getHireSubchoice(){
		return NumberForTaxon.class;
	}
	
	
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		ValuesForTaxaOperator newTrace = new ValuesForTaxaOperator(this, treeDisplay, traces.size() == 0);
		traces.addElement(newTrace);
		return newTrace;
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("suppress");
		temp.addLine("setNumForTaxa", numberTask);
		if (!legendShow)
			temp.addLine("toggleLegend");
		if(traces != null){
			ValuesForTaxaOperator tco = (ValuesForTaxaOperator)traces.elementAt(0);
			if (tco!=null && tco.vLegend!=null) {
				temp.addLine("setInitialOffsetX " + tco.vLegend.getOffsetX()); //Should go operator by operator!!!
				temp.addLine("setInitialOffsetY " + tco.vLegend.getOffsetY());
			}
		}
		temp.addLine("desuppress");
		return temp;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets the module calculating the numbers for the taxa", "[name of module]", commandName, "setNumForTaxa")) {
			NumberForTaxon temp=  (NumberForTaxon)replaceEmployee(NumberForTaxon.class, arguments, "Value to calculate for taxa", numberTask);
			if (temp!=null) {
				numberTask= temp;
				numberTask.setHiringCommand(nfntC);
				numberTaskName.setValue(numberTask.getName());
				resetAllTraceOperators();
				recalculateAllTraceOperators();
				if (!suppress)
					parametersChanged();
			}
			return numberTask;
		}

		else if (checker.compare(this.getClass(), "Suppresses calculations", null, commandName, "suppress")) {
			suppress = true;
		}
		else if (checker.compare(this.getClass(), "Desuppresses calculations", null, commandName, "desuppress")) {
			suppress = false;
			recalculateAllTraceOperators();
			parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Changes whether legend shown or not", null, commandName, "toggleLegend")) {
			legendShow = !legendShow;
			if (!MesquiteThread.isScripting()){
				recalculateAllTraceOperators();
			parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets initial horizontal offset of legend from home position", "[offset in pixels]", commandName, "setInitialOffsetX")) {
			MesquiteInteger pos = new MesquiteInteger();
			int offset= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(offset)) {
				initialOffsetX = offset;

			}
		}
		else if (checker.compare(this.getClass(), "Sets initial vertical offset of legend from home position", "[offset in pixels]", commandName, "setInitialOffsetY")) {
			MesquiteInteger pos = new MesquiteInteger();
			int offset= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(offset)) {
				initialOffsetY = offset;
			}
		}
		else if (checker.compare(this.getClass(), "Turns off the values at nodes trace", null, commandName, "closeTrace")) {
			iQuit();
			resetContainingMenuBar();
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/*.................................................................................................................*/
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (employee == numberTask)
			recalculateAllTraceOperators();
		resetAllTraceOperators();
	}
	/*.................................................................................................................*/
	public void closeAllTraceOperators() {
		if (traces==null)
			return;
		Enumeration e = traces.elements();
		while (e.hasMoreElements()) {
			Object obj = e.nextElement();
			if (obj instanceof ValuesForTaxaOperator) {
				ValuesForTaxaOperator tCO = (ValuesForTaxaOperator)obj;
				tCO.turnOff();
			}
		}
	}
	/*.................................................................................................................*/
	public void resetAllTraceOperators() {
		if (traces==null)
			return;
		Enumeration e = traces.elements();
		while (e.hasMoreElements()) {
			Object obj = e.nextElement();
			if (obj instanceof ValuesForTaxaOperator) {
				ValuesForTaxaOperator tCO = (ValuesForTaxaOperator)obj;
				if (tCO.treeDisplay!=null)
					tCO.treeDisplay.pleaseUpdate(false);
				//tCO.traceLegend.characterScroll.setMaximumValue(characterSourceTask.getNumberOfCharacters());
				if (tCO.vLegend!=null)
					tCO.vLegend.repaint();
			}
		}
	}
	/*.................................................................................................................*/
	public void recalculateAllTraceOperators() {
		if (traces==null || suppress)
			return;
		Enumeration e = traces.elements();
		while (e.hasMoreElements()) {
			Object obj = e.nextElement();
			if (obj instanceof ValuesForTaxaOperator) {
				ValuesForTaxaOperator tCO = (ValuesForTaxaOperator)obj;
				tCO.doCalculations();
				//tCO.traceLegend.characterScroll.setMaximumValue(characterSourceTask.getNumberOfCharacters());
			}
		}
	}

	public TDLegendWithColors getMainLegend(){
		if (traces == null || traces.size() ==0)
		return null;
		ValuesForTaxaOperator extra = (ValuesForTaxaOperator)traces.elementAt(0);
		return extra.vLegend;
	}

	/*.................................................................................................................*/
	public void endJob() {
		closeAllTraceOperators();
		super.endJob();
	}
	/*.................................................................................................................*/
	/** returns current parameters, for logging etc..*/
	public String getParameters() {
		return "Values calculated for taxa: " + numberTask.getName();
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}

	/*.................................................................................................................*/
	public boolean showCitation(){
		return true;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}


}

/* ======================================================================== */

class ValuesForTaxaOperator extends TreeDisplayDrawnExtra  implements TreeDisplayExtraMW {
	private MesquiteTree myTree;
	TaxonBoxesValues module;
	public TDLegendWithColors vLegend;
	private boolean holding = false;
	NumberArray numArray;
	double minValue, maxValue;
	long categStates;
	int representsCategoricalStates = 0;
	static Color lilac;
	int boxSize = 10;
	boolean firstTreeDisplay = false;
	TreeDrawing oldTreeDrawing = null;
	static {
		lilac = new Color(210, 170, 255);
	}
	public ValuesForTaxaOperator (TaxonBoxesValues ownerModule, TreeDisplay treeDisplay, boolean firstTreeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		this.firstTreeDisplay = firstTreeDisplay;
		if (treeDisplay != null) {
			treeDisplay.setMinimumTaxonNameDistanceFromTip(12, -1);
			treeDisplay.getTreeDrawing().incrementEnableTerminalBoxes();
			oldTreeDrawing = treeDisplay.getTreeDrawing();
		}
	}
	/*.................................................................................................................*/
	public   void setTree(Tree tree){

		myTree = (MesquiteTree)tree;

		if (module.isInStartup() && MesquiteThread.isScripting()) //don't do the calculations if starting in script, because numForNodeTasks will be reset anyways
			return;
		if (module.numberTask!=null) {

			doCalculations();
		}
	}
	/*.................................................................................................................*/
	public   Tree getTree(){
		return myTree;
	}
	/*.................................................................................................................*/
	public   Taxa getTaxa(){
		if (myTree !=null)
			return myTree.getTaxa();
		else
			return null;
	}
	/*.................................................................................................................*/
	public void doCalculations() {
		holding = true;
		if (myTree == null) {
			//System.out.println("tree null in Values for Taxa calculations");
		}
		else {

			if (vLegend!=null) {
				vLegend.onHold();
				vLegend.setTitle(module.numberTask.getName());
			}
			Taxa taxa = myTree.getTaxa();
			int numTaxa = taxa.getNumTaxa();
			if (numArray == null || numArray.getSize() < numTaxa) 
				numArray = new NumberArray(numTaxa);
			else
				numArray.deassignArray();
			MesquiteNumber min = new MesquiteNumber();
			MesquiteNumber max = new MesquiteNumber();
			categStates = 0L;
			representsCategoricalStates = 0;
			MesquiteNumber num = new MesquiteNumber();
			for (int it = 0; it<numTaxa; it++) {
				if (myTree.taxonInTree(it)){
				num.deassignAllValues();
				module.numberTask.calculateNumber(taxa.getTaxon(it), num, null);
				if (num.representsCategoricalState()==0){
					min.setMeIfIAmMoreThan(num);
					max.setMeIfIAmLessThan(num);
				}
				else{
					categStates = categStates | num.getLongValue();  //Debugg.println what is this?
					representsCategoricalStates = num.representsCategoricalState();
				};
				numArray.setValue(it, num);
				}
			}
			minValue = min.getDoubleValue();
			maxValue = max.getDoubleValue();			


			holding = false;
			if (module.showLegend() && vLegend==null && firstTreeDisplay) {
				vLegend = new TDLegendWithColors(module, treeDisplay, new ParamString(this), module.numberTask.getName(), Color.black);
				if (module.traces.size()>1)
					vLegend.setSuppressSpecsBox(true);
				vLegend.setMessage("Hover over taxon to see value");
				addPanelPlease(vLegend);
			}
			else if (!module.showLegend() && vLegend != null){
				removePanelPlease(vLegend);
				vLegend = null;
			}
			treeDisplay.pleaseUpdate(false);
			if (vLegend!=null) {
				if (module.traces.size()==1){
					vLegend.setSuppressSpecsBox(false);
					ColorRecord[] boxes = getLegendColors();
					vLegend.setColorRecords(boxes);
				}
				else {
					vLegend.setSuppressSpecsBox(true);
				vLegend.setColorRecords(null);
				}
				vLegend.offHold();
				vLegend.repaint();
			}
		}
	}
	MesquiteString resultString = new MesquiteString();

	String getResultString(){ //not used currently
		if (StringUtil.blank(resultString.getValue()))
			return "";
		else
			return " [" + resultString + "]";
	}
	public void cursorEnterBranch(Tree tree, int N, Graphics g) {
		if (module.getMainLegend()!=null)
			module.getMainLegend().setMessage(textAtNode(tree, N));
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g) {
		if (module.getMainLegend()!=null)
			module.getMainLegend().setMessage("");
	}
	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		if (tree.nodeIsInternal(node))
			return "";
		if (numArray== null)
			return "?";
		else {
			String s = numArray.toString(tree.taxonNumberOfNode(node));
			if (StringUtil.blank(s))
				return "?";
			else
				return s;
		}
	}
	/**return a text version of information at node*/
	public String textAtTaxon(Tree tree, int taxon){
		if (taxon<0)
			return "";
		if (numArray== null)
			return "?";
		else {
			String s = numArray.toString(taxon);
			if (StringUtil.blank(s))
				return "?";
			else
				return s;
		}
	}
	/**to inform TreeDisplayExtra that cursor has just moved OUTSIDE of taxa or branches*/
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		int M = treeDisplay.getTreeDrawing().findTerminalBox(tree, x, y, boxSize);
		if (M>=0 && numArray != null){
			String s = numArray.toString(M) + " — " +  module.numberTask.getName() + " in " + tree.getTaxa().getTaxonName(M);
			module.containerOfModule().setAnnotation("", s );
			
			if (module.getMainLegend()!=null)
				module.getMainLegend().setMessage(s);
		}
	}
	/**to inform TreeDisplayExtra that cursor has just entered name of terminal taxon M*/
	public void cursorEnterTaxon(Tree tree, int M, Graphics g){
		if (M>=0 && numArray != null){
			String s = numArray.toString(M) + " — " +  module.numberTask.getName() + " in " + tree.getTaxa().getTaxonName(M);
			module.containerOfModule().setAnnotation("", s );
			if (module.getMainLegend()!=null)
				module.getMainLegend().setMessage(s);
		}
	}
	/**to inform TreeDisplayExtra that cursor has just exited name of terminal taxon M*/
	public void cursorExitTaxon(Tree tree, int M, Graphics g){
		if (M>=0 && numArray != null)
			module.containerOfModule().setAnnotation("", "");
	}
	ColorRecord[] legendColors;

/*	public ColorRecord[] getLegendColors(){
		if (legendColors == null) 
			legendColors = new ColorRecord[11];
		if (minValue >= maxValue) {
			return null;
		}
		double interval = (maxValue-minValue)/10;
		for (int i = 0; i< 10; i++){
			double startInterval = interval*i + minValue;
			legendColors[i] = new ColorRecord(MesquiteColorTable.getBlueScale(startInterval, minValue, maxValue, false), MesquiteDouble.toString(startInterval));
		}
		legendColors[10] = new ColorRecord(MesquiteColorTable.getBlueScale(maxValue, minValue, maxValue, false), MesquiteDouble.toString(maxValue));
		return legendColors;
	}

*/

	public ColorRecord[] getLegendColors(){

		if (representsCategoricalStates>0){
		if ((categStates & CategoricalState.statesBitsMask) != 0L) {
			long states = (categStates & CategoricalState.statesBitsMask);
			int maxState = CategoricalState.maximum(states);
			ColorRecord[] legendColors = new ColorRecord[CategoricalState.cardinality(states)];
			int count = 0;
			for (int i=0; i<CategoricalState.maxCategoricalState; i++){
				if (CategoricalState.isElement(states, i)){
					if (representsCategoricalStates == 1)
						legendColors[count] = new ColorRecord(CategoricalData.getCategColorOfState(i, maxState, null), Integer.toString(i));
					else if (representsCategoricalStates == 2)
						legendColors[count] = new ColorRecord(DNAData.getDNAColorOfState(i), DNAState.toString(i));
					else if (representsCategoricalStates == 3)
						legendColors[count] = new ColorRecord(ProteinData.getProteinColorOfState(i), ProteinState.toString(i));

					count++;
				}
			}
			return legendColors;

		}
		}

		if (minValue >= maxValue) {
			return null;
		}
		ColorRecord[] legendColors = new ColorRecord[11];
		double interval = (maxValue-minValue)/10;
		for (int i = 0; i< 10; i++){
			double startInterval = interval*i + minValue;
			legendColors[i] = new ColorRecord(MesquiteColorTable.getBlueScale(startInterval, minValue, maxValue, false), MesquiteDouble.toString(startInterval));
		}
		legendColors[10] = new ColorRecord(MesquiteColorTable.getBlueScale(maxValue, minValue, maxValue, false), MesquiteDouble.toString(maxValue));
		return legendColors;
	}

	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return "Values for taxa: "  + module.numberTask.getName();
	}
	public String getNote(){
		return module.numberTask.getNameAndParameters();
	}

	//	treeDisplay.getTreeDrawing().fillTerminalBoxWithColors(tree,  N, colors, g);
	//treeDrawing.treeDisplay.setMinimumTaxonNameDistanceFromTip(newWidth, 6); 

	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		if (!holding) {
			treeDisplay.setMinimumTaxonNameDistanceFromTip(12, -1);
			if (oldTreeDrawing != treeDisplay.getTreeDrawing()){
				treeDisplay.getTreeDrawing().incrementEnableTerminalBoxes();
				oldTreeDrawing = treeDisplay.getTreeDrawing();
			}
			//decorator or vLegend being set to null; MUST PROTECT
			try {
				if (module.numberTask!=null && vLegend != null) {
					//vLegend.setValues(numArray);
					vLegend.adjustLocation();
					//vLegend.setColorRecords(decorator.getLegendColorRecords());
					if (!vLegend.isVisible())
						vLegend.setVisible(true);
				}
			}
			catch (Exception e){
			}
			for (int it = 0; it< tree.getTaxa().getNumTaxa(); it++){
				int node = tree.nodeOfTaxonNumber(it);
				if (tree.nodeExists(node)){
					Color color = null;
					if (representsCategoricalStates>0){
						long states = numArray.getLong(it);
						if (CategoricalState.isCombinable(states)){
							int card = CategoricalState.cardinality(states);
							if (card > 1){
								color = Color.lightGray;
							}
							else {
								int oneState = CategoricalState.maximum(states);
								if (representsCategoricalStates == 1){
									long allstates = (categStates & CategoricalState.statesBitsMask);
									int maxState = CategoricalState.maximum(allstates);
									color = CategoricalData.getCategColorOfState(oneState, maxState, null);
								}
								else if (representsCategoricalStates == 2)
									color = DNAData.getDNAColorOfState(oneState);
								else if (representsCategoricalStates == 3)
									color = ProteinData.getProteinColorOfState(oneState);

							}
						}
					}
					else
						color = MesquiteColorTable.getBlueScale(numArray.getDouble(it), minValue, maxValue, false);
					if (color != null){
						ColorDistribution colors = new ColorDistribution(color);

						treeDisplay.getTreeDrawing().fillTerminalBoxWithColorsMinSize(tree,  node, colors, g, boxSize, 3);
					}
				}
			}
		}
	}
	public   void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
		//vLegend.print(g);
	}
	public void turnOff(){
		if (vLegend!=null && treeDisplay!=null)
			removePanelPlease(vLegend);
		if (treeDisplay != null)
			treeDisplay.getTreeDrawing().decrementEnableTerminalBoxes();

		super.turnOff();
	}
}
class ParamString extends MesquiteString {
	ValuesForTaxaOperator vANO;
	public ParamString (ValuesForTaxaOperator vANO){
		super();
		this.vANO = vANO;
	}
	public String getValue(){
		return vANO.getNote();
	}
}


