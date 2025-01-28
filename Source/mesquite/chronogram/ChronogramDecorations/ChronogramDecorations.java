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
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.TextRotator;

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
	NameReference errorBarNameRef = NameReference.getNameReference("height 95% HPD");
	TreeDisplay treeDisplay;
	//	StringInABox
	boolean drawGrayTimeBars = true;
	int nodeCircleSize = 10;
	int HPDBarHeight = 6;
	int interval = 10;
	TextRotator textRotator;


	public ChonogramDecorExtra (ChronogramDecorations ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		this.ownerModule = ownerModule;
		this.treeDisplay = treeDisplay;
		textRotator = new TextRotator();

	}

	double pixelsPerTime = MesquiteDouble.unassigned;
	double startXValue = MesquiteDouble.unassigned;
	

	/*.................................................................................................................*/
	void reset() {
		pixelsPerTime = MesquiteDouble.unassigned;
		startXValue = MesquiteDouble.unassigned;
	}
	/*.................................................................................................................*/
	double getXFromTime(double time) {
		if (pixelsPerTime==MesquiteDouble.unassigned || startXValue==MesquiteDouble.unassigned) {
			double[] scale = treeDisplay.getScale();
			startXValue=scale[startX];
			double totalScale = scale[endScaleValue] - scale[startScaleValue];
			pixelsPerTime = (scale[startX]-scale[endX])/totalScale;
		}
		return startXValue-pixelsPerTime*time;
	}
	/*.................................................................................................................*/
	public   void drawNodes(MesquiteTree tree, int node, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawNodes(tree, d, g);

		//getting node positions
		double x= treeDisplay.getTreeDrawing().getX(node);
		double y = treeDisplay.getTreeDrawing().getY(node);

		//getting array at node

		Taxa taxa = tree.getTaxa();
		if (!tree.nodeIsTerminal(node)) {
			double v1 = getLower(tree, node);
			double v2 = getUpper(tree, node);
			int lowerX = (int)getXFromTime(v1);
			int upperX = (int)getXFromTime(v2);

			int halfBar = (int)(HPDBarHeight/2.0);

			Composite composite = ColorDistribution.getComposite(g);
			ColorDistribution.setTransparentGraphics(g,0.3f);		
			g.fillRoundRect(upperX, (int)(y-halfBar), (int)(lowerX-upperX), HPDBarHeight, HPDBarHeight, HPDBarHeight);
			ColorDistribution.setComposite(g, composite);		

			g.fillOval((int)(x-nodeCircleSize/2), (int)(y-nodeCircleSize/2), nodeCircleSize, nodeCircleSize);
		}
		else {
			//Debugg.println(taxa.getTaxonName(node)+" x="+x +", y="+y);
		}

	}

	/*.................................................................................................................*/
	double getLower(MesquiteTree tree, int node){
		Object obj = tree.getAssociatedObject(errorBarNameRef, node);
		if(obj != null && obj instanceof DoubleArray){
			DoubleArray bar = (DoubleArray)obj;
			if (bar.getSize() == 2){
				return  bar.getValue(0);
			}
		}
		return MesquiteDouble.unassigned;
	}
	/*.................................................................................................................*/
	double getUpper(MesquiteTree tree, int node){
		Object obj = tree.getAssociatedObject(errorBarNameRef, node);
		if(obj != null && obj instanceof DoubleArray){
			DoubleArray bar = (DoubleArray)obj;
			if (bar.getSize() == 2){
				return  bar.getValue(1);
			}
		}
		return MesquiteDouble.unassigned;
	}
	static int startX = 0;
	static int startY = 1;
	static int endX = 2;
	static int endY = 3;
	static int startScaleValue = 4;
	static int endScaleValue = 5;
	
	int epochHeight = 60;
	int periodHeight = 40;
	/*.................................................................................................................*/
	public void drawPeriodBox(String name, int top, double oldestTime, double youngestTime,Graphics g, Color color) {
		int textYPos = top+epochHeight+periodHeight/2;
		g.setColor(color);
		double oldestX = getXFromTime(oldestTime);
		double youngestX = getXFromTime(youngestTime);
		g.fillRect((int)oldestX,top+epochHeight,(int)(youngestX-oldestX),periodHeight);
		g.setColor(Color.black);
		g.drawRect((int)oldestX,top+epochHeight,(int)(youngestX-oldestX),periodHeight);
		g.drawString(name, (int)(oldestX+(youngestX-oldestX - GraphicsUtil.stringWidth(g, name))/2), textYPos);

	}
	/*.................................................................................................................*/
	public void drawEpochBox(String name, int top, double oldestTime, double youngestTime,Graphics g, Color color) {
		int textYPos = top + ((epochHeight - GraphicsUtil.stringWidth(g, name))/2);
		//textYPos = top+epochHeight;
		//textYPos = top;
		g.setColor(color);
		double oldestX = getXFromTime(oldestTime);
		double youngestX = getXFromTime(youngestTime);
		g.fillRect((int)oldestX,top,(int)(youngestX-oldestX),epochHeight);
		g.setColor(Color.black);
		g.drawRect((int)oldestX,top,(int)(youngestX-oldestX),epochHeight);
	//	g.drawString(name, (int)(oldestX+(youngestX-oldestX - GraphicsUtil.stringWidth(g, name))/2), textYPos);
		textRotator.drawRotatedText(name, g, (int)(oldestX+(youngestX-oldestX-GraphicsUtil.stringHeight(g, name))/2), textYPos);

	}
	/*.................................................................................................................*/
	public void drawEras(int top, Graphics g) {
		Color t = g.getColor();
		drawEpochBox("",top,2.58, 0,g, new Color(0xfff1ae)); 
		drawEpochBox("Pliocene",top,5.33,2.58, g, new Color(0xfaf19c)); 
		drawEpochBox("Miocene",top,23.04,5.33, g, new Color(0xffe625)); 
		drawEpochBox("Oligocene", top,33.9,23.04, g, new Color(0xfbc07c));
		drawEpochBox("Eocene", top,56,33.9, g, new Color(0xf9b470));
		drawEpochBox("Paleocene", top,66,56, g, new Color(0xf7a664));
		drawEpochBox("Upper", top,100.5,66, g, new Color(0xa9ca54));
		drawEpochBox("Lower", top,143.1,100.5, g, new Color(0x90c25d));
		
		drawPeriodBox("", top,2.6,0, g, new Color(0xf4ed84));
		drawPeriodBox("Neogene", top,23,2.6, g, new Color(0xffe625));
		drawPeriodBox("Paleogene", top,66,23, g, new Color(0xf59a5a));
		drawPeriodBox("Cretaceous", top,143.1, 66, g, new Color(0x86be56));
		g.setColor(t);

	}
	/*.................................................................................................................*/
	public   void drawGrayBars(Tree tree, int node, Graphics g) {

		if (drawGrayTimeBars) {
			Color t = g.getColor();
			
			double[] scale = treeDisplay.getScale();
			double totalScale = scale[endScaleValue] - scale[startScaleValue];
			int numBars = (int)(totalScale / interval) + 1;
			double intervalPixels = (interval*((scale[startX]-scale[endX])/totalScale));
			int height = (int)scale[endY];

			g.setColor(ColorDistribution.veryVeryLightGray);
			for (int iX = 1; iX<=numBars; iX++)
				if (iX % 2 == 1)
					g.fillRect((int)(scale[startX]-iX*intervalPixels)+1, 0, (int) intervalPixels, height);
			g.setColor(t);
		}
	}

	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int node, Graphics g) {
		reset();

		if (drawGrayTimeBars) {
			drawGrayBars(tree,node,g);
		}
		
		double[] scale = treeDisplay.getScale();
		int top = (int)scale[endY];
		drawEras(top,g);

		
		Color t = g.getColor();
		g.setColor(Color.blue);
		drawNodes((MesquiteTree)tree, node, g);
		g.setColor(t);
	}

	/*.................................................................................................................*/
	void update(){
		reset();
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
		if (drawGrayTimeBars) {
			drawGrayBars(tree,drawnRoot,g);
		}
		
		Color t = g.getColor();
		g.setColor(Color.blue);
		drawNodes((MesquiteTree)tree, drawnRoot, g);
		g.setColor(t);
	}
}



