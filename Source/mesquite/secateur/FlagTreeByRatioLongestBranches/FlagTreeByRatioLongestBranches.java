/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.gtreeAssess.FlagTreeByRatioLongestBranches;
/*~~  */




import java.awt.Checkbox;

import mesquite.gtreeAssess.lib.TreeFlagger;
import mesquite.gtreeAssess.lib.TreeFlaggerBranches;
import mesquite.gtreeAssess.lib.TreeFlaggerWhole;
import mesquite.gtreeAssess.lib.TreeFlags;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.Listable;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.Snapshot;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ListDialog;

/* ======================================================================== */
public class FlagTreeByRatioLongestBranches extends TreeFlagger implements TreeFlaggerWhole, TreeFlaggerBranches {
	boolean unrooted = true;
	boolean ignoreRootDaughters = false;
	double thresholdRatio = 5.0;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (!MesquiteThread.isScripting()){
			if (!queryOptions())
				return false;
		}
		addMenuItem("Branch Length Ratio Options...", new MesquiteCommand("queryOptions", this));
		return true;
	}
	public String explainFlag(){
		return "Ratio of 2 longest branches";
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("unrooted " + unrooted);
		temp.addLine("ignoreRootDaughters " + ignoreRootDaughters);
		temp.addLine("thresholdRatio " + thresholdRatio);
		return temp;
	}

	/*.................................................................................................................*/
	public boolean queryOptions(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Flag by Branch Length Ratio",buttonPressed);  
		DoubleField threshF = dialog.addDoubleField("Threshold ratio to be concerning", thresholdRatio, 6, 1.0, 1000);
		Checkbox unrootedCB = dialog.addCheckBox("Treat tree as unrooted", unrooted);
		Checkbox ignoreRootDaughtersCB = dialog.addCheckBox("If rooted, ignore daughters of root", ignoreRootDaughters);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			unrooted = unrootedCB.getState();
			ignoreRootDaughters = ignoreRootDaughtersCB.getState();
			thresholdRatio = threshF.getValue();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to treat trees as unrooted.", "[true or false]", commandName, "unrooted")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != unrooted){
				unrooted = temp; 
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to treat trees as unrooted.", "[true or false]", commandName, "ignoreRootDaughters")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != ignoreRootDaughters){
				ignoreRootDaughters = temp; 
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets threshold.", "[decimal number]", commandName, "thresholdRatio")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp != thresholdRatio){
				thresholdRatio = temp; 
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
	/** passes which object changed, along with optional integer (e.g. for character) (from MesquiteListener interface)*
	public void changed(Object caller, Object obj, Notification notification){
		parametersChanged();
	}
	 */

	/*======================================================*/
	/* Does any vector-wide calculations, and responses 0 = all ready; 1 = I didn't do it, because it might take a while, and so you should say doImmediately; -1 = sorry, something failed.
	 * The module should feel free to use checksums to determine that nothing that it cares about has changed.
	 * After the employer calls this, it is assumed that the requests to flagTree will happen on the same thread without any changes of data/trees intervening.
	 */
	public int prepareCalculations(TreeVector context, boolean doImmediately){
		return 0;
	}

	Bits longestBranches;


	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted) {
		if (tree == null)
			return flags;
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		flags.clear();
		if (longestBranches == null) longestBranches = new Bits(tree.getNumNodeSpaces());
		MesquiteDouble longest = new MesquiteDouble();
		MesquiteDouble secondLongest = new MesquiteDouble();
		TreeUtil.getLongestBranches(tree, tree.getRoot(), longestBranches, longest, secondLongest, unrooted, ignoreRootDaughters);
		if (longest.isCombinable() && secondLongest.isCombinable() && secondLongest.getValue() != 0){
			double ratio = longest.getValue()/secondLongest.getValue();

			if (ratio>thresholdRatio){
				flags.setTreeFlag(true);
				for (int b = 0; b<longestBranches.getSize(); b++){
					if (longestBranches.isBitOn(b) && tree.nodeExists(b)){
						flags.setBranchFlag(b, true);
					}
				}
			}
		}

		return flags;

	}
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "BrLgthR";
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
		return "Flag by Ratio of Two Longest Branches";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		return "Ratio 2 Longest";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags the longest branch if much longer than second longest branch. This can be a sign of paralogy." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}


}



