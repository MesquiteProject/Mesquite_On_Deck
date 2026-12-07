/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.gtreeAssess.TreeConcernsTreesList;
/*~~  */

import java.awt.Color;
import java.util.Vector;

import mesquite.gtreeAssess.lib.TreeFlagger;
import mesquite.gtreeAssess.lib.TreeFlags;
import mesquite.lib.Associable;
import mesquite.lib.CommandChecker;
import mesquite.lib.CommandRecord;
import mesquite.lib.Debugg;
import mesquite.lib.EmployeeNeed;
import mesquite.lib.ListableVector;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteFlag;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTimer;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.NumberArray;
import mesquite.lib.ObjectArray;
import mesquite.lib.Pausable;
import mesquite.lib.Snapshot;
import mesquite.lib.StringArray;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.NumberForTree;
import mesquite.lib.misc.MesquiteCollator;
import mesquite.lib.table.MesquiteTable;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lists.lib.ListModule;
import mesquite.lists.lib.ListWindow;
import mesquite.lists.lib.TreeListAssistant;

/* ======================================================================== */
public class TreeConcernsTreesList extends TreeListAssistant implements MesquiteListener, Pausable {
	/*.................................................................................................................*/
	public String getName() {
		return "Tree Concerns (in List of Trees window)";
	}
	public String getNameForMenuItem() {
		return "Tree Concerns";
	}

	public String getExplanation() {
		return "Shows information about concerns about the tree, e.g. for possible paralogy." ;
	}
	public void getEmployeeNeeds(){  //This gets called on startup to harvest information; override this and inside, call registerEmployeeNeed
		EmployeeNeed e = registerEmployeeNeed(TreeFlagger.class, getName() + " needs a method to assess branches for each of the trees.",
				"");
		e.setPriority(1);
	}
	/*.................................................................................................................*/
	TreeFlagger flaggerTask;
	MesquiteString flaggerName = new MesquiteString();
	TreeVector treesBlock;
	boolean suppressedByScript = false;
	MesquiteBoolean shadeCells = new MesquiteBoolean(false);
	MesquiteMenuItemSpec mmis;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (arguments !=null) {
			flaggerTask = (TreeFlagger)hireNamedEmployee(TreeFlagger.class, arguments);
			if (flaggerTask==null) {
				return sorry("Tree Concerns (for list) can't start because the requested calculator module wasn't successfully hired");
			}
		}
		else {
			flaggerTask = (TreeFlagger)hireEmployee(TreeFlagger.class, "Assessment of concerning branches (for tree list)");
			if (flaggerTask==null) {
				return sorry("Number for tree (for list) can't start because no calculator module was successfully hired");
			}
		}
		flaggerName = new MesquiteString();
		if (flaggerTask!= null) {
			flaggerName.setValue(flaggerTask.getName());
		}
		if (numModulesAvailable(TreeFlagger.class)>1){
			MesquiteSubmenuSpec mss = addSubmenu(null, "Assessment of concern", makeCommand("setFlagger",  this), TreeFlagger.class);
			mss.setSelected(flaggerName);
		}
		addMenuSeparator();
		addMenuItem("Sort Trees with Concerns to Top", makeCommand("sortConcernsToTop", this));
		
		//HERE COULD have menu items to delete tips and linked sequences
	//	addMenuItem("Embed Concerns in Saved Trees", makeCommand("markConcerns", this));  //Debugg.println allw this?

		addMenuSeparator();
		mmis = addMenuItem("(" + flaggerTask.getVeryShortName() + ")", null);
		mmis.setEnabled(false);
		//	addCheckMenuItem(null, "Color Cells", makeCommand("toggleShadeCells",  this), shadeCells); 
		return true;
	}
	/** Returns whether or not it's appropriate for an employer to hire more than one instance of this module.  
 	If false then is hired only once; second attempt fails.*/
	public boolean canHireMoreThanOnce(){
		return true;
	}
	public void employeeQuit(MesquiteModule m){
		iQuit();
	}
	/*.................................................................................................................*/
	public Class getHireSubchoice(){
		return TreeFlagger.class;
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("suppress"); 
		temp.addLine("setFlagger ", flaggerTask); 
		//	temp.addLine("toggleShadeCells " + shadeCells.toOffOnString());
		temp.addLine("desuppress"); 
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets module that calculates a number for a tree", "[name of module]", commandName, "setFlagger")) {
			TreeFlagger temp= (TreeFlagger)replaceEmployee(TreeFlagger.class, arguments, "Assessment of concern", flaggerTask);
			if (temp!=null) {
				flaggerTask = temp;
				flaggerName.setValue(flaggerTask.getName());
				mmis.setName("(" + flaggerTask.getVeryShortName() +")");
				resetContainingMenuBar();
				if (okToCalc()){
					doCalcs(false);
					parametersChanged();
				}
				return temp;
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether or not to color cells", "[on or off]", commandName, "toggleShadeCells")) {
			boolean current = shadeCells.getValue();
			shadeCells.toggleValue(parser.getFirstToken(arguments));
			if (current!=shadeCells.getValue()) {
				outputInvalid();
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sorts concerns to top", "[]", commandName, "sortConcernsToTop")) {
			sortByConcern();
		}
		else if (checker.compare(this.getClass(), "Attaches concerns to trees", "[]", commandName, "markConcerns")) {
			//here could mark tips???
		}
		else if (checker.compare(this.getClass(), "Suppresses calculation", null, commandName, "suppress")) {
			suppressedByScript = true;
		}
		else if (checker.compare(this.getClass(), "Releases suppression of calculation", null, commandName, "desuppress")) {
			if (suppressedByScript){
				suppressedByScript = false;
				outputInvalid();
				doCalcs(false);
				parametersChanged();
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

/* ------------------- SORTING =====================*/
	boolean compare(boolean greaterThan, String one, String two, MesquiteCollator collator){
		if (one == null || two == null)
			return false;
		double dOne = MesquiteDouble.fromString(one);
		double dTwo = MesquiteDouble.fromString(two);
		if (MesquiteDouble.isCombinable(dOne) && MesquiteDouble.isCombinable(dTwo)) {
			if (greaterThan && (dTwo<dOne))
				return true;
			if (!greaterThan && (dTwo>dOne))
				return true;
			return false;
		}
		int order = collator.compare(one, two);
		if ((order == 1 && greaterThan) ||(order == -1 && !greaterThan))
			return true;
		return false;
	}
	/*.................................................................................................................*/
	/** Swaps parts first and second*/
	void swapParts(Associable assoc, int first, int second, StringArray text){  
		String temp = text.getValue(first);
		text.setValue(first, text.getValue(second)); //text[first] = text[second];
		text.setValue(second, temp); //text[second] = temp;
		assoc.swapParts(first, second, false); 
	}
	void sortByConcern(){
		if (!(getEmployer() instanceof ListModule)){
			return;
		}
		ListModule listModule = (ListModule)getEmployer();
		Object obj = listModule.getMainObject();
		if (!(obj instanceof TreeVector))
			return;
		Vector v = pauseAllPausables();
		paused = true;
		TreeVector trees = (TreeVector)obj;

		MesquiteCollator collator = new MesquiteCollator();
		boolean sortUp = false;

		boolean changed = false;
		for (int i=1; i<trees.getNumberOfParts(); i++) {
			for (int j= i-1; j>=0 && compare(sortUp, resultsArray.getValue(j), resultsArray.getValue(j+1), collator); j--) {

				swapParts(trees, j, j+1, resultsArray);
				changed = true;

			}
		}
		localResort = true;
		paused = false;
		unpauseAllPausables(v);
		if (changed)
			trees.notifyListeners(this, new Notification(MesquiteListener.PARTS_MOVED));
		localResort = false;
		((ListWindow)listModule.getModuleWindow()).pleaseUpdate();
	}
	String cloudColor = "#ff0000";
	long previousChecksum = 0;
	public void setTableAndTreeBlock(MesquiteTable table, TreeVector trees){
		
		if (trees == treesBlock){
			long currentChecksum = trees.getTreeFormsChecksum(true); //false for error checking; true for speed once confident
			if (currentChecksum == previousChecksum)
				return;
			previousChecksum = currentChecksum;
		}
		
		treesBlock = trees;

		if (okToCalc() && !MesquiteThread.isScripting())
			doCalcs(false);
	}
	public String getTitle() {
		if (flaggerTask==null)
			return "";
		return "Concerns:" + flaggerTask.getVeryShortName();
	}
	/*.................................................................................................................*/
	boolean localResort = false;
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
		if (!localResort){	
			doCalcs(false);
			parametersChanged(null);
		}
	}
	/*.................................................................................................................*/
	boolean paused = false;
	boolean okToCalc() {
		return !suppressedByScript && !paused && !localResort;
	}
	public boolean isPaused(){
		return paused;
	}
	/*.................................................................................................................*/
	/** passes which object is being disposed (from MesquiteListener interface)*/
	public void disposing(Object obj){
		if (obj == treesBlock)
			treesBlock=null;
	}
	/*.................................................................................................................*/
	/** passes which object is being disposed (from MesquiteListener interface)*/
	public boolean okToDispose(Object obj, int queryUser){
		return true;  //TODO: respond
	}
	public void changed(Object caller, Object obj, Notification notification){
		if (Notification.appearsCosmetic(notification))
			return;
		if (okToCalc()){
			outputInvalid();
			doCalcs(false);
			parametersChanged(notification);
		}
	}
	/*.................................................................................................................*/
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (okToCalc()){
			outputInvalid();
			doCalcs(false);
			parametersChanged(notification);
		}
	}
	/** Gets background color for cell for row ic.  Override it if you want to change the color from the default. *
	public Color getBackgroundColorOfCell(int ic, boolean selected){
		if (!shadeCells.getValue())
			return null;
		if (min.isCombinable() && max.isCombinable() && na != null && na.isCombinable(ic)){
			return MesquiteColorTable.getGreenScale(na.getDouble(ic), min.getDoubleValue(), max.getDoubleValue(), false);
		}
		return null;
	}
	/*.................................................................................................................*/
	NumberArray na = new NumberArray(0);
	StringArray resultsArray = new StringArray(0); //explanation array
	StringArray explArray = new StringArray(0); //explanation array
	MesquiteNumber min = new MesquiteNumber();
	MesquiteNumber max = new MesquiteNumber();
	TreeFlags treeFlags;

	boolean anyTreesWithSuffixMark(String flagName, int suffix){
		int numTrees = treesBlock.size();
		for (int ic=0; ic<numTrees; ic++) {
			MesquiteTree tree = (MesquiteTree)treesBlock.getTree(ic);
			if (tree.getAttachment(flagName + "." + suffix, MesquiteFlag.class) != null)
				return true;

			ObjectArray flagMarkings = tree.getAssociatedObjects(NameReference.getNameReference(flagName + "." + suffix));
			if (flagMarkings != null)
				return true;
		}
		return false;
	}

	/*.................................................................................................................*/
	public void doCalcs(boolean markTrees){
		if (!okToCalc() || flaggerTask==null || treesBlock == null)
			return;
		outputInvalid();
		int numTrees = treesBlock.size();
		na.deassignArrayToInteger();
		na.resetSize(numTrees);
		explArray.resetSize(numTrees);
		resultsArray.resetSize(numTrees);
		explArray.deassignArray();
		resultsArray.deassignArray();
		String flagName = "flag." + flaggerTask.flagToken();
		int suffix = 1;
		while (anyTreesWithSuffixMark(flagName, suffix)){
			suffix++;
		}
		flagName += "." + suffix;
		MesquiteNumber mn = new MesquiteNumber();
		MesquiteString expl = new MesquiteString();
		for (int ic=0; ic<numTrees; ic++) {
			CommandRecord.tick("Assessing concerning branches; examining tree " + ic);
			MesquiteTree tree = (MesquiteTree)treesBlock.getTree(ic);

			if (treeFlags != null)
				treeFlags.clear();
			MesquiteBoolean userAborted = new MesquiteBoolean(false);
			treeFlags = flaggerTask.flagTree(tree, treesBlock, treeFlags, userAborted);

			//======== marking trees if requested ========
			if (markTrees){
				tree.setActiveIncrementVersion(false);
				if (treeFlags.anyFlagsSet()){
					NameReference nr = tree.makeAssociatedObjects(flagName);  //Debugg.println NOTE: This will increment tree version, and thus cause recalculation
					ObjectArray flagMarkings = tree.getAssociatedObjects(nr);
					//make marks from all flags
					if (treeFlags.anyBranchFlagsSet()){
						for (int node = 0; node<flagMarkings.getSize(); node++){
							if (treeFlags.isBranchFlagOn(node)){
								MesquiteFlag mflag = new MesquiteFlag(1, flagName, cloudColor);
								flagMarkings.setValue(node, mflag);
							}
						}
					}
					if (treeFlags.anyTaxonFlagsSet()){
						for (int node = 0; node<flagMarkings.getSize(); node++){
							int it = tree.taxonNumberOfNode(node);
							if (treeFlags.isTaxonFlagOn(it)){
								MesquiteFlag mflag = new MesquiteFlag(1, flagName, cloudColor);
								mflag.setAtNode(true);
								flagMarkings.setValue(node, mflag);
							}
						}
					}
					//also mark tree itself
					if (treeFlags.anyFlagsSet()){
						MesquiteFlag mflag = new MesquiteFlag(0, flagName, cloudColor, "Flag: " + flaggerTask.explainFlag(), MesquiteDouble.unassigned);
						tree.attachIfUniqueName(mflag);
						if (treeFlags.getTreeFlag())
							mflag.setBits(1);
					}
					tree.setActiveIncrementVersion(true); 
				}

			}
			//========================================

			String s = "";
			if (treeFlags.getTreeFlag())
				s = StringUtil.appendToList(s, "tree", ", ");
			if (treeFlags.anyTaxonFlagsSet()){
				long num = treeFlags.numTaxonFlagsSet();
				if (num == 1)
					s = StringUtil.appendToList(s, num + " taxon", ", ");
				else
					s = StringUtil.appendToList(s, num + " taxa", ", ");
			}
			if (treeFlags.anyBranchFlagsSet()){
				long num = treeFlags.numBranchFlagsSet();
				if (num==1)
					s = StringUtil.appendToList(s, num + " branch", ", ");
				else
					s = StringUtil.appendToList(s, num + " branches", ", ");
			}
			if (StringUtil.blank(s))
				resultsArray.setValue(ic, "~");
			else
				resultsArray.setValue(ic, s);
			mn.setToUnassigned();
			mn.setValue(ic);
			//numberTask.calculateNumber(tree, mn, expl);
			na.setValue(ic, mn);
			explArray.setValue(ic, expl.getValue());
		}
		na.placeMinimumValue(min);
		na.placeMaximumValue(max);
	}
	public String getExplanationForRow(int ic){
		if (explArray == null || explArray.getSize() <= ic)
			return null;
		return explArray.getValue(ic);
	}
	public String getStringForTree(int ic){
		if (resultsArray==null)
			return "";

		return resultsArray.getValue(ic);
	}
	public String getWidestString(){
		if (flaggerTask==null)
			return "888888888";
		return "Concerns: " + flaggerTask.getVeryShortName()+"8";
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;  // allow markConcerns?
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}
}

