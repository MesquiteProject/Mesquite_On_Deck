/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.FlagTreeByOutlierValue;
/*~~  */




import java.awt.Checkbox;
import java.util.Vector;
import java.util.zip.CRC32;

import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.CommandRecord;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.Listable;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTimer;
import mesquite.lib.Notification;
import mesquite.lib.NumberArray;
import mesquite.lib.Snapshot;
import mesquite.lib.StatsUtil;
import mesquite.lib.duties.DependsOnlyOnTreeForm;
import mesquite.lib.duties.NumberForTree;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ListDialog;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.secateur.lib.TreeFlagger;
import mesquite.secateur.lib.TreeFlaggerBranches;
import mesquite.secateur.lib.TreeFlaggerWhole;
import mesquite.secateur.lib.TreeFlags;

/* ======================================================================== */
public class FlagTreeByOutlierValue extends TreeFlagger implements TreeFlaggerWhole {
	double alpha = 0.01;
	NumberForTree numberTask;
	TreeVector treesBlock;
	boolean calcsNeeded = true;
	//	MesquiteMenuItemSpec mmis;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (arguments !=null) {
			numberTask = (NumberForTree)hireNamedEmployee(NumberForTree.class, arguments);
			if (numberTask==null) {
				return sorry("Number for tree (for outlier assessment) can't start because the requested calculator module wasn't successfully hired");
			}
		}
		else {
			numberTask = (NumberForTree)hireEmployee(NumberForTree.class, "Value to calculate for trees (for outlier assessment)");
			if (numberTask==null) {
				return sorry("Number for tree (for outlier assessment) can't start because no calculator module was successfully hired");
			}
		}
		if (!MesquiteThread.isScripting()){
			if (!queryOptions())
				return false;
		}
		/*		addMenuSeparator();
		mmis = addMenuItem("(" + getVeryShortName() + ")", null);
		mmis.setEnabled(false); */
		addMenuItem("Outlier Options...", new MesquiteCommand("queryOptions", this));
		return true;
	}
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "Outlier";
	}

	public String explainFlag(){
		if (numberTask == null)
			return "Outlier";
		return "Outlier in " + numberTask.getName();
	}
	/*.................................................................................................................*
	public Class getHireSubchoice(){
		return NumberForTree.class;
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("setValueTask ", numberTask); 
		temp.addLine("alpha " + alpha);
		return temp;
	}

	/*.................................................................................................................*/
	public boolean queryOptions(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Flag by Outlier Value",buttonPressed);  
		DoubleField threshF = dialog.addDoubleField("Alpha", alpha, 6, 0, 1);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			alpha = threshF.getValue();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	/** Indicate what could be paused */
	public void addPausables(Vector pausables) {
		if (pausables != null)
			pausables.addElement(this);
	}
	/** to ask Pausable to pause*/
	public void pause() {
		paused = true;
	}
	/** to ask a Pausable to unpause (i.e. to resume regular activity)*/
	public void unpause() {
		paused = false;
		calcsNeeded = true;
		parametersChanged(null);
	}
	/*.................................................................................................................*/
	boolean paused = false;
	boolean okToCalc() {
		return  !paused;
	}
	public boolean isPaused(){
		return paused;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets module that calculates a number for a tree", "[name of module]", commandName, "setValueTask")) {
			NumberForTree temp= (NumberForTree)replaceEmployee(NumberForTree.class, arguments, "Number for a tree", numberTask);
			if (temp!=null) {
				numberTask = temp;
				/*			mmis.setName("(" + getVeryShortName() +")");
				resetContainingMenuBar(); */
				if (okToCalc()){
					calcsNeeded = true;
					parametersChanged();
				}
				return temp;
			}
		}
		else if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets alpha.", "[decimal number]", commandName, "alpha")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp != alpha && temp<= 1.0 && temp >= 0){
				alpha = temp; 
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (okToCalc()){
			outputInvalid();
			calcsNeeded = true;
			parametersChanged(notification);
		}
	}

	/*.................................................................................................................*/
	public void changed(Object caller, Object obj, Notification notification){
		if (Notification.appearsCosmetic(notification))
			return;
		if (okToCalc()){
			outputInvalid();
			calcsNeeded = true;
			parametersChanged(notification);
		}
	}


	/*.................................................................................................................*/
	double[] treeValues;
	boolean[] outliersKDE;
	long previousTreeFormsChecksum = 0;
	long previousTreeVersionsChecksum = 0;
	public void doCalcs(){
		if (!okToCalc() || numberTask==null || treesBlock == null)
			return;
		int numTrees = treesBlock.size();
		if (treeValues == null || treeValues.length != numTrees)
			treeValues = new double[numTrees];
		else
			DoubleArray.deassignArray(treeValues);
		MesquiteNumber mn = new MesquiteNumber();
		MesquiteString expl = new MesquiteString();
		for (int ic=0; ic<numTrees; ic++) {
			CommandRecord.tick("Number for tree; examining tree " + ic);
			Tree tree = treesBlock.getTree(ic);
			//	if (tree instanceof MesquiteTree)
			//		((MesquiteTree)tree).setAssignedNumber(ic);
			mn.setToUnassigned();
			numberTask.calculateNumber(tree, mn, expl);
			treeValues[ic] = mn.getDoubleValue();
		}
		outliersKDE = StatsUtil.getOutliersUsingKDE(treeValues, alpha);
		calcsNeeded = false;
	}
	/*======================================================*/
	/*======================================================*/
	long treesVersion = 0;
	boolean checkChecksum = true;
	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted) {
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		flags.clear();
		if (tree == null || context == null)
			return flags;
		boolean recalc = calcsNeeded || outliersKDE == null;
		recalc = recalc || treesBlock == null || context != treesBlock;
		long currentTreeFormsChecksum = 0;

		if (!recalc && numberTask instanceof DependsOnlyOnTreeForm){
				currentTreeFormsChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0);  //false for error checking; true for speed once confident
				if (currentTreeFormsChecksum != previousTreeFormsChecksum)
					recalc = true;
				previousTreeFormsChecksum = currentTreeFormsChecksum;
		}

		treesBlock = context;
		if (recalc) {
			if (currentTreeFormsChecksum == 0 && checkChecksum && numberTask instanceof DependsOnlyOnTreeForm){ //hadn't been calculated
				previousTreeFormsChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0); //false for error checking; true for speed once confident
			}
			doCalcs();
		}
		treesVersion = context.getVersionNumber();
		int whichTree = context.whichTreeByForm(tree);
		if (outliersKDE != null && whichTree>= 0 && whichTree<outliersKDE.length && outliersKDE[whichTree])
			flags.setTreeFlag(true);

		return flags;

	}

	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease() {
		return true;  
	}

	/*.................................................................................................................*/
	public boolean showCitation(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Flag Outlier Trees";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		if (numberTask == null)
			return "Outlier Value";
		return "Outlier:" + numberTask.getVeryShortName();
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags a tree if it has an outlier value." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}


}



