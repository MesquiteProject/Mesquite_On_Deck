/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.treeflagging.ShowTreeFlags;
/*~~  */

import java.util.*;

import java.awt.*;
import mesquite.lib.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayExtraMW;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteCursor;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquiteMenu;
import mesquite.lib.ui.MesquiteMenuItem;
import mesquite.lib.ui.MesquiteMenuSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.trees.lib.DrawTreeUtil;

/* ======================================================================== */
public class ShowTreeFlags extends TreeDisplayAssistantDI {
	Vector extras;
	MesquiteBoolean showFlags = new MesquiteBoolean(true); 
	double multiplier = 2.0;
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		setUseMenubar(false); //menu available by touching on button
		MesquiteMenuSpec colorMenu = findMenuAmongEmployers("Color");
		MesquiteModule mb = this;
		if (colorMenu != null && colorMenu.getOwnerModule() != null)
			mb = colorMenu.getOwnerModule();
		mb.addCheckMenuItem(colorMenu, "Show Flags (if Present)", makeCommand("showFlags", this), showFlags);
		extras = new Vector();
		return true;
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return false;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		TreeFlagsDrawing spots = new TreeFlagsDrawing(this, treeDisplay, 0); //TODO: should remember all of these or restrict to one
		extras.addElement(spots);
		return spots;
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("showFlags " + showFlags.toOffOnString());
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets whether to show or hide the spots", "[on or off]", commandName, "showFlags")) {
			showFlags.toggleValue(parser.getFirstToken(arguments));
			for (int i = 0; i<extras.size(); i++)
				((TreeDisplayExtra)extras.elementAt(i)).getTreeDisplay().repaint();
		}

		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Show Tree Flags";
	}

	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows flags on trees." ;
	}
	public void endJob(){
		for (int i = 0; i<extras.size(); i++)
			((TreeDisplayExtra)extras.elementAt(i)).turnOff();
		super.endJob();
	}
}

/* ======================================================================== */
class TreeFlagsDrawing extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, TreeDisplayExtraMW, Commandable  {
	ShowTreeFlags nsModule;
	MesquiteTree myTree = null;
	public TreeFlagsDrawing (ShowTreeFlags ownerModule, TreeDisplay treeDisplay, int numTaxa) {
		super(ownerModule, treeDisplay);
		nsModule = ownerModule;
	}

	/*_________________________________________________*/
	private void drawBranchCloudsRec(TreeDisplay treeDisplay, MesquiteTree tree, int node, ObjectArray flags, Graphics g) {
		if (tree.withinCollapsedClade(node))
			return;
		MesquiteFlag flag = (MesquiteFlag)flags.getValue(node);

		if (flag != null){
			if (!flag.getAtNode()) {
				DrawTreeUtil.drawBranchCloud(treeDisplay, tree, node, g, flag.getColor(), nsModule.multiplier);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawBranchCloudsRec(treeDisplay, tree, d, flags, g);

	}

	/*_________________________________________________*/
	private void drawTipCloudsRec(TreeDisplay treeDisplay, MesquiteTree tree, int node, ObjectArray flags, Graphics g) {
		if (tree.withinCollapsedClade(node))
			return;
		MesquiteFlag flag = (MesquiteFlag)flags.getValue(node);
		if (flag != null && tree.nodeIsTerminal(node)){
			if (flag.getAtNode())
				DrawTreeUtil.drawTipCloud(treeDisplay, tree, node, g, flag.getColor(), nsModule.multiplier);
		}

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawTipCloudsRec(treeDisplay, tree, d, flags, g);

	}	

	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		if (!nsModule.showFlags.getValue())
			return;
		NameReference[] flagMarkings = myTree.getAssociatedObjectsStartsWith("flag.");
		if (flagMarkings != null)
			for (int i = 0; i< flagMarkings.length; i++){
				NameReference flagNR = (NameReference)flagMarkings[i];
				ObjectArray flags = myTree.getAssociatedObjects(flagNR);
				if (flags != null)
					drawBranchCloudsRec(treeDisplay, (MesquiteTree)tree, drawnRoot, flags, g);
			}
	}
	public   void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		drawOnTree(tree, drawnRoot, g);
	}

	void drawUnder(Tree tree, int drawnRoot, Graphics g){
		boolean defaultDraw = nsModule.showFlags.getValue();
		if (!defaultDraw || flashFlagName != null)
			return;
		Object[] treeMarkings = myTree.getAttachmentStartsWith("flag.", MesquiteFlag.class);
		if (treeMarkings != null)
			for (int i = 0; i< treeMarkings.length; i++){
				MesquiteFlag treeFlag = (MesquiteFlag)treeMarkings[i];
				//draw it according to default draw
				if (treeFlag!= null && treeFlag.showBitSet()){
					boolean thisIsFlash = flashFlagName != null && flashFlagName.equals(treeFlag.getName());
					if (defaultDraw != thisIsFlash)
						DrawTreeUtil.drawTreeCloud(treeDisplay, (MesquiteTree)tree, g, treeFlag.getColor(), nsModule.multiplier);
				}
			}
		NameReference[] flagMarkings = myTree.getAssociatedObjectsStartsWith("flag.");
		if (flagMarkings != null)
			for (int i = 0; i< flagMarkings.length; i++){
				NameReference flagNR = (NameReference)flagMarkings[i];
				boolean thisIsFlash = flashFlagName != null && flashFlagName.equals(flagNR.getName());
				if (defaultDraw != thisIsFlash){
					ObjectArray flags = myTree.getAssociatedObjects(flagNR);
				if (flags != null)
					drawTipCloudsRec(treeDisplay, (MesquiteTree)tree, drawnRoot, flags, g);
				}
			}
	}
	public   void drawUnderTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		if (!MesquiteTree.OK(tree))
			return;
		
			drawUnder(tree, drawnRoot, g);

	}
	public   void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		drawUnderTree(tree, drawnRoot, g);
	}
	public   void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
	}

	String flashFlagName = null;
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Flashes flags", "[flag name]", commandName, "flashFlags")) {
			/*better to send series of commands on main thread, with pause and then repaints
			Parser parser = new Parser(arguments);
			flashFlagName = parser.getFirstToken();
			Debugg.errln("flash " + flashFlagName+ " arguments " + arguments);
			treeDisplay.repaint();
			*/
		}
		return null;
	}

	/**Add any desired menu items to the right click popup*/
	public void addToRightClickPopup(MesquitePopup popup, MesquiteTree tree, int branch){
		if (tree.nodeExists(branch)){
			NameReference[] flagMarkings = myTree.getAssociatedObjectsStartsWith("flag.");
			if (flagMarkings != null) {
				boolean first = true;
				for (int i = 0; i< flagMarkings.length; i++){
					NameReference flagNR = flagMarkings[i];
					ObjectArray flags = myTree.getAssociatedObjects(flagNR);
					if (flags != null && flags.getValue(branch)!= null) {
						MesquiteFlag flag = (MesquiteFlag)flags.getValue(branch);
						if (first)
							popup.addItem("-", null, Integer.toString(branch));
						first = false;
					//	Debugg.errln("add " + ParseUtil.tokenize(flag.getName()));
						if (tree.nodeIsInternal(branch))
							popup.addItem("Flag on branch: " + flag, new MesquiteCommand("flashFlags", this), ParseUtil.tokenize(flag.getName()));  //Integer.toString(branch)
						else
							popup.addItem("Flag at tip: " + flag,  new MesquiteCommand("flashFlags", this), ParseUtil.tokenize(flag.getName()));
					}
				}
			}
			return;
		}
		Object[] treeMarkings = myTree.getAttachmentStartsWith("flag.", MesquiteFlag.class);
		if (treeMarkings != null){
			for (int i = 0; i< treeMarkings.length; i++){
				MesquiteFlag treeFlag = (MesquiteFlag)treeMarkings[i];
			//	Debugg.errln("add " + ParseUtil.tokenize(treeFlag.getName()));
				if (treeFlag!= null)
					popup.addItem("Flag on tree: " + treeFlag,  new MesquiteCommand("flashFlags", this), ParseUtil.tokenize(treeFlag.getName()));
			}
		}

	}

}



