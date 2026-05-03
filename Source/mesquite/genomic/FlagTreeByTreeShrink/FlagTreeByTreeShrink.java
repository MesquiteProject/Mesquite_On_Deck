/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.FlagTreeByTreeShrink;
/*~~  */




import java.awt.Button;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import mesquite.genomic.lib.TreeFlagger;
import mesquite.genomic.lib.TreeFlags;
import mesquite.genomic.lib.TreeShrinkUtil;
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
import mesquite.lib.StringUtil;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.duties.TreeSourceDefinite;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ListDialog;
import mesquite.lib.ui.SingleLineTextField;

/* ======================================================================== */
public class FlagTreeByTreeShrink extends TreeFlagger implements ActionListener {
	double alpha = 0.05;
	String treeShrinkPath = "";
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (!MesquiteThread.isScripting())
			if (!queryOptions())
				return false;
		
		addMenuItem("TreeShrink Options...", new MesquiteCommand("queryOptions", this));
	//	treeSourceTask = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
	return true;
	}
	
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "treeShrinkPath", StringUtil.tokenize(treeShrinkPath));  
		StringUtil.appendXMLTag(buffer, 2, "alpha", alpha);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("treeShrinkPath".equalsIgnoreCase(tag)){
			treeShrinkPath = parser.getFirstToken(content);
		}
		if ("alpha".equalsIgnoreCase(tag)){
			alpha = MesquiteDouble.fromString(content);
		}
}
	/*.................................................................................................................*/
	SingleLineTextField treeShrinkPathField;

	/*.................................................................................................................*/
	boolean queryOptions(){
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Tree Shrink Options",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		treeShrinkPathField = dialog.addTextField ("Path to run_treeshrink.py:", treeShrinkPath, 60, true);
		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		programBrowseButton.setActionCommand("programBrowse");
		
		DoubleField alphaField = dialog.addDoubleField("alpha: ", alpha, 8, 0.0, 1.0);

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			treeShrinkPath = treeShrinkPathField.getText();
			double alphaTemp = alphaField.getValue();
			if (MesquiteDouble.isCombinable(alphaTemp))
				alpha=alphaTemp;

			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("programBrowse")) {
			String pathTemp = MesquiteFile.openFileDialog("Choose path to run_treeshrink.py: ", null, null);
			if (!StringUtil.blank(pathTemp)) {
				treeShrinkPath = pathTemp;
				if (treeShrinkPathField != null)
					treeShrinkPathField.setText(treeShrinkPath);
			}
		} 
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("alpha " + alpha);
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets alpha.", "[decimal number]", commandName, "alpha")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp != alpha){
				alpha = temp; 
				if (!MesquiteThread.isScripting())
					parametersChanged();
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
	
	Bits[] flaggedTerminals;
	TreeVector treesUsed;
	long treesVersion;
	  int whichTree(Tree target, TreeVector trees){
			for (int i = 0; i< trees.size(); i++){
				MesquiteTree treeI = (MesquiteTree)trees.elementAt(i);
				if (treeI.equalsTopology((MesquiteTree)target, true))
					return i;
			}
			return -1;
	 }
	  boolean recalculationNeeded = true;
		public void deassignCalculations(){
		}
	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags) {
		if (tree == null) {
			//Debugg.errln("FLAG TREE NO TREE");
			return flags;
		}
		else if ( context == null) {
			//Debugg.errln("FLAG TREE NO VECTOR ");
			return flags;
		}
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		
		/* 
		 * -- if this is a new treevector, add listener 
		 * -- cache results and recalculate only if context changes or tree changes
		 * */
		boolean recalc = recalculationNeeded || flaggedTerminals == null;
		recalc = recalc || treesUsed == null || context != treesUsed || treesVersion != context.getVersionNumber();
		if (recalc) {
			Debugg.errln("FLAGGING " + context.getVersionNumber());
			flaggedTerminals = TreeShrinkUtil.getSequencesToRemoveFromTreeShrinkRun(this,  context,  treeShrinkPath,  alpha);
			
		}
		treesUsed = context;
		treesVersion = context.getVersionNumber();
		if (flaggedTerminals == null){
			Debugg.errln("TREESHRINK found nothing ");
		}
		else {
		int wT = whichTree(tree, context);
		if (wT >=0){
			
			for (int iT = 0; iT<tree.getNumTaxa(); iT++){
				if (flaggedTerminals[wT].isBitOn(iT)) {
						flags.setTaxonFlag(iT, true);
				}
			}
		}
		else Debugg.errln("TREE NOT FOUND ");
		recalculationNeeded = false;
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
		return "TreeShrink";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		return "TreeShrink";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags taxa according to TreeStrink — if they are participating in an especially long branch in the tree, compared to other trees." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}


}



