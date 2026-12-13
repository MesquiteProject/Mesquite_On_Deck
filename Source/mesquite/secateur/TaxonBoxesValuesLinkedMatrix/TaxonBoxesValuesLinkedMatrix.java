/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.TaxonBoxesValuesLinkedMatrix;

import java.awt.Color;

import java.awt.Graphics;
import java.util.Enumeration;
import java.util.Vector;

import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.EmployeeNeed;
import mesquite.lib.LegendHolder;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.NumberArray;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.DisplayNumbersAtNodes;
import mesquite.lib.duties.NumberForTaxonAndMatrix;
import mesquite.lib.duties.TreeDisplayAssistantMA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TDLegendWithColors;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDecorator;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayExtraMW;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ColorRecord;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;

/* ======================================================================== */
public class TaxonBoxesValuesLinkedMatrix extends TreeDisplayAssistantMA implements LegendHolder {
	boolean legendShow = true;
	public String getName() {
		return "Taxon Values with Linked Matrix";
	}
	public String getExplanation() {
		return "Shows boxes colored to show values for taxa with a linked matrix.";
	}
	/*.................................................................................................................*/
	NumberForTaxonAndMatrix numberTask;
	Vector traces;
	MesquiteString numberTaskName;
	MesquiteCommand nfntC;
	MesquiteMenuItemSpec infoMenuItem;
	int initialOffsetX=MesquiteInteger.unassigned;
	int initialOffsetY= MesquiteInteger.unassigned;
	boolean suppress = false;

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (arguments !=null) {
			numberTask = (NumberForTaxonAndMatrix)hireNamedEmployee(NumberForTaxonAndMatrix.class, arguments);
			if (numberTask == null)
				return sorry(getName() + " cannot start because the requested module to calculate values was not obtained.");
		}
		else {
			numberTask = (NumberForTaxonAndMatrix)hireEmployee(NumberForTaxonAndMatrix.class, "Values for Taxa with Linked Matrix");
			if (numberTask == null) {
				return sorry(getName() + " cannot start because no appropriate module to calculate values was obtained.");
			}
		}
		nfntC = makeCommand("setNumForTaxa",  this);
		numberTask.setHiringCommand(nfntC);
		numberTaskName = new MesquiteString(numberTask.getName());

		traces = new Vector();
		makeMenu("Taxon_w_Matrix");
		resetContainingMenuBar();
		if (numModulesAvailable(NumberForTaxonAndMatrix.class)>1){
			MesquiteSubmenuSpec mss = addSubmenu(null, "Value for Taxa", nfntC, NumberForTaxonAndMatrix.class);
			mss.setSelected(numberTaskName);
		}
		addMenuItem( "Toggle Legend", makeCommand("toggleLegend",  this));
		addMenuSeparator();
		addMenuItem( "Close Taxon Values with Linked Matrix", makeCommand("closeTrace",  this));
		addMenuSeparator();
		infoMenuItem = addMenuItem("Value: " + numberTask.getName(), null);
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
		return true;  //doesn't show legend or have toggle; doesn't complain if no linked matrix
	}
	public void employeeQuit(MesquiteModule m){
		//	if(m==displayTask)
		iQuit();
	}
	/*.................................................................................................................*/
	public  Class getHireSubchoice(){
		return NumberForTaxonAndMatrix.class;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		ValuesForTaxaWMatrixOperator newTrace = new ValuesForTaxaWMatrixOperator(this, treeDisplay, traces.size() == 0);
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
			ValuesForTaxaWMatrixOperator tco = (ValuesForTaxaWMatrixOperator)traces.elementAt(0);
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
			NumberForTaxonAndMatrix temp=  (NumberForTaxonAndMatrix)replaceEmployee(NumberForTaxonAndMatrix.class, arguments, "Value to calculate for taxa", numberTask);
			if (temp!=null) {
				numberTask= temp;
				numberTask.setHiringCommand(nfntC);
				numberTaskName.setValue(numberTask.getName());
				infoMenuItem.setName("Value: " + numberTask.getName());
				resetContainingMenuBar();
				resetAllTraceOperators();
				recalculateAllTraceOperators();
				if (!suppress)
					parametersChanged();
			}
			return numberTask;
		}

		else if (checker.compare(this.getClass(), "Changes whether legend shown or not", null, commandName, "toggleLegend")) {
			legendShow = !legendShow;
			if (!MesquiteThread.isScripting()){
				recalculateAllTraceOperators();
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Suppresses calculations", null, commandName, "suppress")) {
			suppress = true;
		}
		else if (checker.compare(this.getClass(), "Desuppresses calculations", null, commandName, "desuppress")) {
			suppress = false;
			recalculateAllTraceOperators();
			parametersChanged();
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
			if (obj instanceof ValuesForTaxaWMatrixOperator) {
				ValuesForTaxaWMatrixOperator tCO = (ValuesForTaxaWMatrixOperator)obj;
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
			if (obj instanceof ValuesForTaxaWMatrixOperator) {
				ValuesForTaxaWMatrixOperator tCO = (ValuesForTaxaWMatrixOperator)obj;
				if (tCO.treeDisplay!=null)
					tCO.treeDisplay.pleaseUpdate(false);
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
			if (obj instanceof ValuesForTaxaWMatrixOperator) {
				ValuesForTaxaWMatrixOperator tCO = (ValuesForTaxaWMatrixOperator)obj;
				tCO.doCalculations();
			}
		}
	}
	public TDLegendWithColors getMainLegend(){
		if (traces == null || traces.size() ==0)
		return null;
		ValuesForTaxaWMatrixOperator extra = (ValuesForTaxaWMatrixOperator)traces.elementAt(0);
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

class ValuesForTaxaWMatrixOperator extends TreeDisplayDrawnExtra implements TreeDisplayExtraMW{
	private MesquiteTree myTree;
	TaxonBoxesValuesLinkedMatrix module;
	public TDLegendWithColors vLegend;
	private boolean holding = false;
	NumberArray numArray;
	double minValue, maxValue;
	static Color lilac;
	int boxSize = 10;
	TreeDrawing oldTreeDrawing = null;
	boolean firstTreeDisplay = false;
	static {
		lilac = new Color(210, 170, 255);
	}
	public ValuesForTaxaWMatrixOperator (TaxonBoxesValuesLinkedMatrix ownerModule, TreeDisplay treeDisplay, boolean firstTreeDisplay) {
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
	boolean linkedMatrixExists = false;
	public void doCalculations() {
		holding = true;
		linkedMatrixExists = false;
		if (myTree == null) {
			//System.out.println("tree null in Values for Taxa with Matrix calculations");
		}
		else {
			CharacterData data = myTree.findLinkedMatrix(module.getProject());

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

			if (data != null) {
				linkedMatrixExists = true;
				MCharactersDistribution matrix = data.getMCharactersDistribution();
				MesquiteNumber num = new MesquiteNumber();
				for (int it = 0; it<numTaxa; it++) {
					if (myTree.taxonInTree(it)){
						num.deassignAllValues();
						module.numberTask.calculateNumber(taxa.getTaxon(it), matrix, num, null);
						min.setMeIfIAmMoreThan(num);
						max.setMeIfIAmLessThan(num);
						numArray.setValue(it, num);
					}
				}
				minValue = min.getDoubleValue();
				maxValue = max.getDoubleValue();			
			}
			else {
				module.logln("No linked matrix found for Taxon Values display");
			}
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

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		if (numArray== null)
			return "?";
		else {
			String s = numArray.toString(node);
			if (StringUtil.blank(s))
				return "?";
			else
				return s;
		}
	}

	ColorRecord[] legendColors;

	public ColorRecord[] getLegendColors(){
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
		boolean toShow = false;
		if (!holding) {
			treeDisplay.setMinimumTaxonNameDistanceFromTip(12, -1);
			if (oldTreeDrawing != treeDisplay.getTreeDrawing()){
				treeDisplay.getTreeDrawing().incrementEnableTerminalBoxes();
				oldTreeDrawing = treeDisplay.getTreeDrawing();
			}
			/*if (vModule.showLegend() && vLegend==null) {
				vLegend = new TDLegendWithColors(vModule, treeDisplay, new ParamString(this), vModule.numberTask.getName(), Color.black);
				addPanelPlease(vLegend);
				toShow = true;
			}*/
			//decorator or vLegend being set to null; MUST PROTECT
			try {
				if (module.numberTask!=null && vLegend != null) {
					//vLegend.setValues(numArray);
					vLegend.adjustLocation();
					//vLegend.setColorRecords(decorator.getLegendColorRecords());
					if (toShow || !vLegend.isVisible())
						vLegend.setVisible(true);
				}
			}
			catch (Exception e){
			}
			if (linkedMatrixExists)
				for (int it = 0; it< tree.getTaxa().getNumTaxa(); it++){
					int node = tree.nodeOfTaxonNumber(it);
					if (tree.nodeExists(node)){
						ColorDistribution colors = new ColorDistribution(MesquiteColorTable.getBlueScale(numArray.getDouble(it), minValue, maxValue, false));
						treeDisplay.getTreeDrawing().fillTerminalBoxWithColorsMinSize(tree,  node, colors, g, boxSize, 3);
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
	ValuesForTaxaWMatrixOperator vANO;
	public ParamString (ValuesForTaxaWMatrixOperator vANO){
		super();
		this.vANO = vANO;
	}
	public String getValue(){
		return vANO.getNote();
	}
}


