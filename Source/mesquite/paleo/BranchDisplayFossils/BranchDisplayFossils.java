/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.paleo.BranchDisplayFossils;

import java.util.*;

import java.awt.*;
import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquitePopup;
import mesquite.paleo.lib.PaleoUtil;

/* ======================================================================== */
public class BranchDisplayFossils extends TreeDisplayAssistantDI {

	public Vector extras;
	Image fossilImage;
	Image warningGif;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		fossilImage = MesquiteImage.getImage(getPath() + "ammonite.png");
		warningGif = MesquiteImage.getImage(getPath() + "fossilAgeWarning.gif");
		return true;
	} 
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return false;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		FossilInfoExtra newPj = new FossilInfoExtra(this, treeDisplay);
		extras.addElement(newPj);
		return newPj;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Branch Display for Fossils";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Shows information about taxa flagged as fossils.";
	}
}

/* ======================================================================== */
class FossilInfoExtra extends TreeDisplayExtra implements Commandable  {
	BranchDisplayFossils infoModule;
	Tree tree;
	MesquiteCommand respondCommand;

	public FossilInfoExtra (BranchDisplayFossils ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);

		respondCommand = ownerModule.makeCommand("respond", this);
		infoModule = ownerModule;
	}
	Rectangle warningRect = new Rectangle(0,0, 18, 18);
	double dist(int x, int y, int aX, int aY){
		return Math.sqrt((x-aX)*(x-aX) + (y-aY)*(y-aY));
	}
	
	boolean isFossil(Tree tree, int node){
		int tax = tree.taxonNumberOfNode(node);
		if (tax>=0){
			return tree.getTaxa().getAssociatedBit(PaleoUtil.fossilNameRef, tax);
		}
		return false;
	}
	boolean isFossil(Taxon taxon){
			return taxon.getTaxa().getAssociatedBit(PaleoUtil.fossilNameRef, taxon.getNumber());
	}
	
	int ammoniteSize = 16;
	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int node, Graphics g) {
		if (tree.withinCollapsedClade(node))
			return;
		int offX=0, offY=0;
		if (treeDisplay.isDown())
			offY = -ammoniteSize;
		else if (treeDisplay.isRight())
			offX = -ammoniteSize;
		if (isFossil(tree, node))
			g.drawImage(infoModule.fossilImage, (int)treeDisplay.getTreeDrawing().x[node]+offX, (int)treeDisplay.getTreeDrawing().y[node] + offY, ammoniteSize, ammoniteSize, treeDisplay);
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
	}

	/*.................................................................................................................*/
	public   void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
	}
	
	public String getTaxonStringAddition(Taxon taxon){
		if (isFossil(taxon))
		return "†";
		return "";
	}
	/*.................................................................................................................*/
	public   void setTree(Tree tree) {
		this.tree = tree;
	}
	MesquitePopup popup;
	MesquiteInteger pos = new MesquiteInteger();
	void addToPopup(String s, int node, int response){
		if (popup==null)
			return;
		popup.addItem(s, ownerModule, respondCommand, Integer.toString(node) + " " + Integer.toString(response));
	}
	void respondToPopup(String s,  int responseRequested,  int response){
		if (responseRequested == response)
			ownerModule.alert(s);
	}

	/**to inform TreeDisplayExtra that cursor has just touched branch N*/
	public void cursorTouchBranch(Tree tree, int N, Graphics g){
		/*
		MesquiteTree mTree = (MesquiteTree)tree;
		if (mTree.anyUpsideDownProperties()){
			int originalRoot = mTree.getOriginalRootDaughter();
			if (N == originalRoot)
				respondCommand.doItMainThread(null, null, this);
		}
	*/
	}
	/**to inform TreeDisplayExtra that cursor has just touched the field (not in a branch or taxon)*/
	public boolean cursorTouchField(Tree tree, Graphics g, int x, int y, int modifiers, int clickID){
		if (warningRect.contains(x, y)) {
			respondCommand.doItMainThread(null, null, this);
			return true;
		}
		return false;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) { 

		if (checker.compare(this.getClass(), "Explains", "[branch number]", commandName, "respond")) {
			MesquiteTree mTree = (MesquiteTree)tree;
			if (false){
				ownerModule.discreetAlert("Explanation!");
			}
		}

		return null;
	}

	/*.................................................................................................................*/
	public void turnOff() {
		if (infoModule.extras != null)
			infoModule.extras.removeElement(this);
		super.turnOff();
	}
}




