/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.FlagTreeByValueBoolean;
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
import mesquite.lib.duties.BooleanForTree;
import mesquite.lib.duties.DependsOnlyOnTreeForm;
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
public class FlagTreeByValueBoolean extends TreeFlagger implements TreeFlaggerWhole {
	BooleanForTree booleanTask;
	TreeVector treesBlock;
	boolean calcsNeeded = true;
	boolean inverseBoolean = false;
//	MesquiteMenuItemSpec mmis;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (arguments !=null) {
			booleanTask = (BooleanForTree)hireNamedEmployee(BooleanForTree.class, arguments);
			if (booleanTask==null) {
				return sorry(getName() + " can't start because the requested calculator module wasn't successfully hired");
			}
		}
		else {
			booleanTask = (BooleanForTree)hireEmployee(BooleanForTree.class, "Boolean to flag trees");
			if (booleanTask==null) {
				return sorry(getName() + " can't start because the requested calculator module wasn't successfully hired");
			}
		}
		if (!MesquiteThread.isScripting()){
			if (!queryOptions())
				return false;
		}
/*		addMenuSeparator();
		mmis = addMenuItem("(" + getVeryShortName() + ")", null);
		mmis.setEnabled(false); */
		
	//	should set!
		addMenuItem("Boolean Options...", new MesquiteCommand("queryOptions", this));
		return true;
	}
	
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "VBool";
	}
	public String explainFlag(){
		if (booleanTask == null)
			return "Boolean value";
		return "Boolean value (" + booleanTask.getName() + ")";
	}

	/*.................................................................................................................*/
	public Class getHireSubchoice(){
		return BooleanForTree.class;
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("setValueTask ", booleanTask); 
		temp.addLine("inverseBoolean " + inverseBoolean);
		return temp;
	}

	/*.................................................................................................................*/
	public boolean queryOptions(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Flag by Boolean",buttonPressed);  
		dialog.addLabel("Currently assessed whether " + booleanTask.getVeryShortName());
		Checkbox inverseBooleanCB = dialog.addCheckBox("Inverted sense (NOT " + booleanTask.getVeryShortName() + ")", inverseBoolean);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			inverseBoolean = inverseBooleanCB.getState();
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
			BooleanForTree temp= (BooleanForTree)replaceEmployee(BooleanForTree.class, arguments, "Number for a tree", booleanTask);
			if (temp!=null) {
				booleanTask = temp;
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
		else if (checker.compare(this.getClass(), "Sets whether to use the inverse of the boolean.", "[true or false]", commandName, "inverseBoolean")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != inverseBoolean){
				inverseBoolean = temp; 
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
	MesquiteBoolean[] treeValues;
	long previousChecksum = 0;
	public void doCalcs(){
		if (!okToCalc() || booleanTask==null || treesBlock == null)
			return;
		int numTrees = treesBlock.size();
		if (treeValues == null || treeValues.length != numTrees){
			treeValues = new MesquiteBoolean[numTrees];
			for (int i = 0; i<treeValues.length; i++)
				treeValues[i] = new MesquiteBoolean();
		}
		for (int i = 0; i<treeValues.length; i++)
			treeValues[i].setToUnassigned();
		MesquiteBoolean mn = new MesquiteBoolean();
		MesquiteString expl = new MesquiteString();
		for (int ic=0; ic<numTrees; ic++) {
			CommandRecord.tick("Boolean for tree; examining tree " + ic);
			Tree tree = treesBlock.getTree(ic);
			//	if (tree instanceof MesquiteTree)
			//		((MesquiteTree)tree).setAssignedNumber(ic);
			mn.setToUnassigned();
			booleanTask.calculateBoolean(tree, mn, expl);
			treeValues[ic].setValue(mn);
		}
		calcsNeeded = false;
	}
	/*======================================================*/
	/* Does any vector-wide calculations, and responses 0 = all ready; 1 = I didn't do it, because it might take a while, and so you should say doImmediately; -1 = sorry, something failed.
	 * The module should feel free to use checksums to determine that nothing that it cares about has changed.
	 * After the employer calls this, it is assumed that the requests to flagTree will happen on the same thread without any changes of data/trees intervening.
	 */
	   public int prepareCalculations(TreeVector context, boolean doImmediately){
			calcsNeeded = true;
	   return 0;
	   }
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
		boolean recalc = calcsNeeded;
		recalc = recalc || treesBlock == null || context != treesBlock;
		long currentChecksum = 0;
		
		if (!recalc && booleanTask instanceof DependsOnlyOnTreeForm){
			currentChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0); //false for error checking; true for speed once confident
			if (currentChecksum != previousChecksum)
				recalc = true;
			previousChecksum = currentChecksum;
		}
		treesBlock = context;
		if (recalc) {
			if (currentChecksum == 0 && checkChecksum && booleanTask instanceof DependsOnlyOnTreeForm) //hadn't been calculated
				previousChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0);//false for error checking; true for speed once confident
			
			doCalcs();
		}
		treesVersion = context.getVersionNumber();
		int wT = context.whichTreeByForm(tree);
		if ( wT>= 0 && wT<treeValues.length){
			if (!treeValues[wT].isUnassigned() && treeValues[wT].getValue() != inverseBoolean)
				flags.setTreeFlag(true);
		}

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
		return "Flag Trees by Boolean Value (True/False)";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		if (booleanTask == null)
			return "Boolean (True/False) Value";
		if (inverseBoolean)
			return "NOT " + booleanTask.getVeryShortName();
		return booleanTask.getVeryShortName();
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags a tree according to a boolean value." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}


}



