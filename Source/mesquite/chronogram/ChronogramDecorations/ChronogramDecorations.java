/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.chronogram.ChronogramDecorations;
/*~~  */

import java.util.*;


import java.awt.*;
import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayExtra;

/* ======================================================================== */
public class ChronogramDecorations extends TreeDisplayAssistantD {
	public Vector extras;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){

		extras = new Vector();  // a vector in case there are multiple tree displays in a window

		//add menu items
		return true;
	} 
	/*.................................................................................................................*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		ChonogramDecorExtra newPj = new ChonogramDecorExtra(this, treeDisplay);
		extras.addElement(newPj);
		return newPj;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Chronogram Decorations";
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();

		//	temp.addLine("setOffset " + xOffset + "  " + yOffset); 

		return temp;
	}
	/*.................................................................................................................*/
	MesquiteInteger pos = new MesquiteInteger();
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets offset of label from nodes", "[offsetX] [offsetY]", commandName, "setOffset")) {
			/*int newX= MesquiteInteger.fromFirstToken(arguments, pos);
			int newY= MesquiteInteger.fromString(arguments, pos);
			if (!MesquiteInteger.isCombinable(newX)){
				MesquiteBoolean answer = new MesquiteBoolean(false);
				MesquiteInteger nX = new MesquiteInteger(xOffset);
				MesquiteInteger nY = new MesquiteInteger(yOffset);
				MesquiteInteger.queryTwoIntegers(containerOfModule(), "Location of Values", "X offset from node", "Y offset from node", answer, nX, nY,-200,200,-200,200, null);
				if (!answer.getValue())
					return null;
				newX = nX.getValue();
				newY = nY.getValue();
			}
			if (newX>-200 && newX <200 && newY>-200 && newY <200 && (newX!=xOffset ||   newY!=yOffset)) {
				xOffset = newX;
				yOffset = newY;
				if (!MesquiteThread.isScripting()) parametersChanged();
			}
			 */
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows graphics connected with chronogram." ;
	}
	public boolean isSubstantive(){
		return true;
	}   	 

}

/* ======================================================================== */
class ChonogramDecorExtra extends TreeDisplayBkgdExtra  {
	ChronogramDecorations ownerModule;
	NameReference errorBarNameRef = NameReference.getNameReference("height_95%_HPD");
	TreeDisplay treeDisplay;
	//	StringInABox
	public ChonogramDecorExtra (ChronogramDecorations ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		this.ownerModule = ownerModule;
		this.treeDisplay = treeDisplay;
	}

	/*.................................................................................................................*/
	public   void myDraw(MesquiteTree tree, int node, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			myDraw(tree, d, g);

		//getting node positions
		double x= treeDisplay.getTreeDrawing().getX(node);
		double y = treeDisplay.getTreeDrawing().getY(node);

		//getting array at node

		double v1 = getLower(tree, node);
		double v2 = getUpper(tree, node);

		g.fillOval((int)(x-10), (int)(y-10), 10, 10);

	}

	double getLower(MesquiteTree tree, int node){
		Object obj = tree.getAssociatedDouble(errorBarNameRef, node);
		if(obj != null && obj instanceof DoubleArray){
			DoubleArray bar = (DoubleArray)obj;
			if (bar.getSize() == 2){
				return  bar.getValue(0);
			}
		}
		return MesquiteDouble.unassigned;
	}
	double getUpper(MesquiteTree tree, int node){
		Object obj = tree.getAssociatedDouble(errorBarNameRef, node);
		if(obj != null && obj instanceof DoubleArray){
			DoubleArray bar = (DoubleArray)obj;
			if (bar.getSize() == 2){
				return  bar.getValue(1);
			}
		}
		return MesquiteDouble.unassigned;
	}
	int interval = 50;
/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int node, Graphics g) {

		Color t = g.getColor();
		g.setColor(Color.lightGray);

		for (int iX = 0; (iX-1) * interval<treeDisplay.getWidth(); iX+=2)
			g.fillRect(iX*interval, 0, interval, treeDisplay.getHeight());
		g.setColor(Color.blue);
	myDraw((MesquiteTree)tree, node, g);
		g.setColor(t);
	}

	void update(){
		treeDisplay.pleaseUpdate(false);
	}
	void setOn(boolean a){
		treeDisplay.pleaseUpdate(false);
	}
	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		return  MesquiteDouble.toString(getLower((MesquiteTree)tree, node)) + " to " + MesquiteDouble.toString(getUpper((MesquiteTree)tree, node));
	}


	/*.................................................................................................................*/
	public   void setTree(Tree tree) {
	}
	/*NameReference assocValueRef = NameReference.getNameReference("consensusFrequency");
	double getValue(Tree tree, int node){
		return tree.getAssociatedDouble(assocValueRef, node);
	}
	 */
	public void turnOff() {
		ownerModule.extras.removeElement(this);
		super.turnOff();
	}

	@Override
	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		// TODO Auto-generated method stub

	}
}



