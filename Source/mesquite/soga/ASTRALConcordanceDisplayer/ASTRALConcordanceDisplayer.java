/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ASTRALConcordanceDisplayer;
/*~~  */


import java.awt.Button;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Vector;

import mesquite.lib.CommandChecker;
import mesquite.lib.Commandable;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.IntegerField;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteLong;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.TreeDisplayAssistantD;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLateExtra;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.soga.lib.ASTRALLiaison;
import mesquite.soga.lib.SogaLegend;
import mesquite.soga.lib.ToolButtonHolder;

/* ======================================================================== */
public class ASTRALConcordanceDisplayer extends TreeDisplayAssistantD implements ActionListener {  

	final static int qSizeDEFAULT = 70;
	final static int ppSizeDEFAULT = 100;
	final static int SpotSizeDEFAULT = 100;

	int[] pieSizes = new int[]{qSizeDEFAULT, ppSizeDEFAULT};  //q's, pp's (f's summarized as total)
	static final int Qs = 0;
	static final int PPs = 1;
	String[] statNames = new String[]{"q values", "posterior probabilities"};
	int preferredSpotSize = SpotSizeDEFAULT;

	/*
	 ASTRAL 3 generates  q1 q2 q3 
	 ASTRAL 4 generates pp1 pp2 pp3 f1 f2 f3 q1 q2 q3 p's local post prob; q's normalized quartet; f's raw quartet frequencies
	 * */
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		makeMenu("ASTRAL_Concordances");
		addMenuItem( "ASTRAL Concordance Display Options...", makeCommand("displayOptions",  this));
		addMenuItem( "Close ASTRAL Concordances", makeCommand("close",  this));
		return true;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "ASTRAL Concordance Displayer";
	}
	/*.................................................................................................................*/
	public String getNameForMenuItem() {
		return "Display ASTRAL Concordances Attached to Tree";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Shows pies at nodes to display ASTRAL concordance results";
	}

	/* ................................................................................................................. */
	public void endJob() {
		if (operator != null) operator.turnOff();
		super.endJob();
	}

	ASTRALConcordanceExtra operator;
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {  //ONE ONLY
		operator = new ASTRALConcordanceExtra(this, treeDisplay);
		return operator;
	}

	/*.................................................................................................................*/
	IntegerField qIF ,  ppIF,  spotIF ;
	public boolean queryDisplayOptions(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "ASTRAL Concordance results — Display Options",buttonPressed); 

		dialog.addLargeOrSmallTextLabel("Set here relative sizes of pies for q factors and pps. Can use percentages, e.g. 100 largest.\n\nTo set which is inside and which outside, set" 
				+" the one desired inside to be smallest, outside to be largest. "
				+"Zero to hide.");
		qIF = dialog.addIntegerField("q values", pieSizes[Qs], 4, 0, 100);
		ppIF = dialog.addIntegerField("posterior probabilities", pieSizes[PPs], 4, 0, 100);
		dialog.addHorizontalLine(1);

		spotIF = dialog.addIntegerField("Preferred outer pie size (pixels)", preferredSpotSize, 4, 10, 512);


		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		Button useDefaultsButton = dialog.addAListenedButton("Set to Defaults", null, this);
		useDefaultsButton.setActionCommand("setToDefaults");
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			pieSizes[PPs]=ppIF.getValue();
			pieSizes[Qs]=qIF.getValue();
			preferredSpotSize = spotIF.getValue();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("setToDefaults")) {
			qIF.setValue(qSizeDEFAULT);
			ppIF.setValue(ppSizeDEFAULT);
			spotIF.setValue(SpotSizeDEFAULT);
		} 
	}

	/*.................................................................................................................*/
	public void setTree(Tree tree) {
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("setSpotDiameter " + preferredSpotSize); 
		temp.addLine("setQDiam " + pieSizes[Qs]); 
		temp.addLine("setPPDiam " + pieSizes[PPs] ); 

		return temp;
	}
	boolean suppressed = true;
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets the diameter of the spots", "[diameter in pixels]", commandName, "setSpotDiameter")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=preferredSpotSize) {
				preferredSpotSize = newDiameter;
				operator.update();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the relative diameter of the pies for Q", "[integer]", commandName, "setQDiam")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=pieSizes[Qs] ) {
				pieSizes[Qs] = newDiameter;
				operator.update();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the relative diameter of the pies for PP", "[integer]", commandName, "setPPDiam")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=pieSizes[PPs]) {
				pieSizes[PPs] = newDiameter;
				operator.update();
			}
		}

		else if (checker.compare(this.getClass(), "Show display options dialog", "[]", commandName, "displayOptions")) {
			if (queryDisplayOptions()){
				operator.update();
			}

		}
		else if (checker.compare(this.getClass(), "Closes display", "[]", commandName, "close")) {
			iQuit();
		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}


}


/* ======================================================================== */
class ASTRALConcordanceExtra extends TreeDisplayExtra implements TreeDisplayLateExtra, Commandable, ToolButtonHolder  {
	ASTRALConcordanceDisplayer module;
	Color colorConcordant = Color.black;
	Color colorLeft = new Color(1.0F, 0.2F, 0.0F); //new Color(0.7F, 1.0F, 0.0F);
	Color colorRight = new Color(1.0F, 0.8F, 0.1F); //new Color(0.1F, 0.8F, 1.0F);
	TreeTool concordanceTool;
	MesquiteTree myTree;
	SogaLegend legend;
	Vector toolButtons = new Vector();
	public ASTRALConcordanceExtra (ASTRALConcordanceDisplayer ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		concordanceTool = new TreeTool(this, "Concordance Analysis: Focus on Node", ownerModule.getPath(), "concordance.gif", 1,1,"Focus on node in ASTRAL concordance results", "This tool sets the focal node of a visualization of ASTRAL concordance resu.ts.");
		concordanceTool.setTouchedCommand(new MesquiteCommand("toggleNode",  this));
		concordanceTool.setTouchedFieldCommand(new MesquiteCommand("offNode",  this));
		if (ownerModule.containerOfModule() instanceof MesquiteWindow) {
			toolButtons.addElement(((MesquiteWindow)ownerModule.containerOfModule()).addTool(concordanceTool));
			if (!MesquiteThread.isScripting())
				((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(concordanceTool);

		}
		
		legend = new ACASogaLegend(treeDisplay, module, this, 350, 400, 100);
		legend.setLocation(50, 50);
		addPanelPlease(legend);
		legend.setTitleText("ASTRAL Concordance Results");
		legend.setShowingText("");
		legend.setScrollText("");
		if (!StringUtil.blank(module.getURLString()))
			legend.setQueryURL(module.getURLString());
		legend.setVisible(true);	
		update();
	}
	public Vector getToolButtons(){
		return toolButtons;
	}
	/*----------------------------------------------------------------*/
	MesquiteInteger pos = new MesquiteInteger();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Focus for concordance analysis", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleNode")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (treeDisplay.getTree().nodeIsTerminal(nodeFound))
				return null;
			usingTempFocusNode = false;
			if (nodeFound == branchHighlighted){ // truning off
				if (usingTempFocusNode)
					usingTempFocusNode = false;
				branchHighlighted = 0;
				legend.setScrollText(getAnyWarningText());
			}
			else {
				branchHighlighted =nodeFound;
				usingTempFocusNode = false;
			}
			treeDisplay.repaint();
			return null;
		}
		else if (checker.compare(this.getClass(), "Focus for concordance analysis", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "offNode")) {
			branchHighlighted =0;
			usingTempFocusNode = false;
			legend.setScrollText(getAnyWarningText());
			treeDisplay.repaint();
		}
		return null;
	}
	/*----------------------------------------------------------------*/
	void updateLegend(){
		String s = "";
		branchHighlighted = 0;
		resetPieSequence();
		if (myTree != null){
			if (module.pieSizes[pieSequence[0]]> 0){
				String outer, inner;
				if (module.pieSizes[pieSequence[1]]==0){
					inner = " " +  module.statNames[pieSequence[0]];
					outer = "";
				}
				else if (hasPies(myTree, 0) && hasPies(myTree, 1)) {
					outer = ", Outer: " + module.statNames[pieSequence[0]];
					inner = "Inner: " + module.statNames[pieSequence[1]];

				}
				else {
					outer = "";
					if (hasPies(myTree, pieSequence[0])) 
						inner = " " +  module.statNames[pieSequence[0]];
					else if (hasPies(myTree, pieSequence[1]))
						inner = " " +  module.statNames[pieSequence[1]];
					else
						inner = "";
				}
				s += inner  + outer;
			}
		}
		if (myTree != null){
			MesquiteString av = (MesquiteString)myTree.getAttachment("ASTRALVersion", MesquiteString.class);
			if (av != null && !StringUtil.blank(av.getValue()))
				s += "\nTree from " + av.getValue();
		}
		legend.setShowingText(s);
	}
	public void update(){
		updateLegend();
		legend.repaint();
		treeDisplay.repaint();
	}
	/*--------------------------------------------------------------------------------------------------------------------------*/
	int[] pieSequence = new int[2];
	void resetPieSequence(){
		int minSize = IntegerArray.minimum(module.pieSizes);
		int maxSize = IntegerArray.maximum(module.pieSizes);
		if (maxSize == module.pieSizes[module.Qs]) { //prefer Qs outermost
			pieSequence[0] = module.Qs;
			pieSequence[1] = module.PPs;
		}
		else
			pieSequence[0] = module.PPs;
		pieSequence[1] = module.Qs;
	}



	/*----------------------------------------------------------------*/

	ColorDistribution getPie(Tree tree, int node, int whatToShow, MesquiteInteger pieCount){
		double concordant = 0;
		double  left = 0;
		double right = 0;
		if (whatToShow == module.PPs){
			if (!hasPPs(tree))
				return null;
			concordant =  MesquiteDouble.useIfNotCombinable(getPP1(tree, node), 0);
			left = MesquiteDouble.useIfNotCombinable(getPP2(tree, node), 0);
			right =  MesquiteDouble.useIfNotCombinable(getPP3(tree, node), 0);
		}
		else if (whatToShow == module.Qs){
			if (!hasQs(tree))
				return null;
			concordant =  MesquiteDouble.useIfNotCombinable(getQ1(tree, node), 0);
			left =  MesquiteDouble.useIfNotCombinable(getQ2(tree, node), 0);
			right =  MesquiteDouble.useIfNotCombinable(getQ3(tree, node), 0);
		}
		ColorDistribution pie = new ColorDistribution();
		if (!(MesquiteDouble.isCombinable(left) || MesquiteDouble.isCombinable(right) || MesquiteDouble.isCombinable(concordant))){
			pie.setColor(0, ColorDistribution.veryLightGray);
			pie.setWeight(0, 1);
		}
		else if (left == 0 && right == 0 && concordant == 0){
			pie.setColor(0, ColorDistribution.veryLightGray);
			pie.setWeight(0, 1);
		}

		else  {
			pie.setColor(0, colorLeft);
			pie.setWeight(0, left);
			pie.setColor(1, Color.black);
			pie.setWeight(1, concordant);
			pie.setColor(2, colorRight);
			pie.setWeight(2, right);
			pieCount.increment();
		}
		return pie;
	}
	/*.................................................................................................................*/
	boolean hasPies(Tree tree, int kind){
		if (kind == module.PPs)
			return hasPPs(tree);
		else if (kind == module.Qs)
			return hasQs(tree);
		return false;
	}
	boolean hasQs(Tree tree){
		return ((MesquiteTree)tree).getAssociatedDoubles(ASTRALLiaison.q1NR) != null;
	}
	boolean hasPPs(Tree tree){
		return ((MesquiteTree)tree).getAssociatedDoubles(ASTRALLiaison.pp1NR) != null;
	}
	boolean hasFs(Tree tree){
		return (((MesquiteTree)tree).getAssociatedDoubles(ASTRALLiaison.f1NR) != null);
	}
	double getQ1(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.q1NR, node);
	}
	double getQ2(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.q2NR, node);
	}
	double getQ3(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.q3NR, node);
	}
	double getF1(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.f1NR, node);
	}
	double getF2(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.f2NR, node);
	}
	double getF3(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.f3NR, node);
	}
	double sumFrequencies(Tree tree, int node){
		double sum = MesquiteDouble.add(MesquiteDouble.unassigned, getF1(tree, node));
		sum = MesquiteDouble.add(sum, getF2(tree, node));
		sum = MesquiteDouble.add(sum, getF3(tree, node));
		return sum;
	}
	double getPP1(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.pp1NR, node);
	}
	double getPP2(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.pp2NR, node);
	}
	double getPP3(Tree tree, int node){
		return ((MesquiteTree)tree).getAssociatedDouble(ASTRALLiaison.pp3NR, node);
	}

	int getMaxPieSize(Tree tree){
		if (!hasPies(tree, 0))
			return module.pieSizes[1];
		if (!hasPies(tree, 1))
			return module.pieSizes[0];
		return IntegerArray.maximum(module.pieSizes);
	}
	/*.................................................................................................................*/
	void drawPlate(Graphics g, int node, double x, double y, double dia, double edgeComp, int total){

		if (total<=0)
			return;
		Color c = g.getColor();
		g.setColor(treeDisplay.getBackground());
		g.fillOval((int)(x-dia/2+edgeComp), (int)(y-dia/2+edgeComp), (int)dia, (int)dia);

		g.setColor(c);
	}
	void drawPie(Graphics g, int node, ColorDistribution pie, int whichPie, int layer, double x, double y, double dia, double startAngle, double edgeComp, int total){
		if (total<=0)
			return;
		if (module.pieSizes[whichPie] == 0)
			return;
		if (pie == null)
			return;
		dia = dia*module.pieSizes[whichPie]/total;
		GraphicsUtil.drawPie( g, pie, x-dia/2+edgeComp, y-dia/2+edgeComp, dia, startAngle, true, false);
		Color c = g.getColor();
		g.setColor(Color.black);
		if (whichPie == module.PPs){ //no white
			double narTH = 0.3; 

			if (treeDisplay.isUp()) 
				GraphicsUtil.drawLine((Graphics2D)g, x+edgeComp, y-dia/2+1+edgeComp, x+edgeComp, y+edgeComp-1, narTH);
			else if (treeDisplay.isDown())
				GraphicsUtil.drawLine((Graphics2D)g, x+edgeComp, y+dia/2-1+edgeComp, x+edgeComp, y+edgeComp+1, narTH);
			else if (treeDisplay.isRight()) 
				GraphicsUtil.drawLine((Graphics2D)g, x+dia/2-1+edgeComp, y+edgeComp, x+edgeComp+1, y+edgeComp, narTH);
			else if (treeDisplay.isLeft())
				GraphicsUtil.drawLine((Graphics2D)g, x-dia/2+1+edgeComp, y+edgeComp, x+edgeComp, y+edgeComp, narTH);
		}
		g.setColor(Color.white);
		float cTh = 1.4F;
		if (layer == 0){ //needs overall halo
			if (branchHighlighted == node && !usingTempFocusNode)
				cTh = 2.4F;
			GraphicsUtil.drawOval(g, x-dia/2+edgeComp-cTh, y-dia/2+edgeComp-cTh, dia+cTh+cTh, dia+cTh+cTh, cTh*2F);
		}
		else { //needs separating halo
			cTh = 0.8F;
			GraphicsUtil.drawOval(g, x-dia/2+edgeComp-cTh, y-dia/2+edgeComp-cTh, dia+cTh+cTh, dia+cTh+cTh, cTh*2F);
		}
		g.setColor(Color.black);
		//drawing black circle
		cTh = 0.3F;
		GraphicsUtil.drawOval(g, x-dia/2+edgeComp-cTh, y-dia/2+edgeComp-cTh, dia+cTh+cTh, dia+cTh+cTh, cTh*2F);
		g.setColor(c);
	}

	/*--------------------------------------------------------------------------------------------------*/
	public void drawOnTreeRec(Tree tree, int node, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTreeRec(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		if (tree.nodeIsPolytomous(node) || tree.nodeIsTerminal(node))
			return;
		TreeDrawing drawing = treeDisplay.getTreeDrawing();

		if (branchHighlighted <=0 || branchHighlighted == node){
			double x = drawing.x[node];
			double y = drawing.y[node];
			double dia = module.preferredSpotSize;
			if (branchHighlighted == 0 && dia> treeDisplay.getTaxonSpacing()*1.2)
				dia = treeDisplay.getTaxonSpacing()-1;
			double edgeComp = drawing.useEdgeWidth()/2.0;
			double startAngle = 90;
			if (treeDisplay.isUp())
				startAngle = 90;
			else if (treeDisplay.isDown())
				startAngle = 270;
			else if (treeDisplay.isRight())
				startAngle = 0;
			else if (treeDisplay.isLeft())
				startAngle = 180;
			MesquiteInteger pieCount = new MesquiteInteger(0);
			ColorDistribution pie0 = getPie(tree, node, pieSequence[0], pieCount);
			ColorDistribution pie1 = getPie(tree, node, pieSequence[1], pieCount);
			if (pieCount.getValue() == 0)
				return;
			int total = getMaxPieSize(tree);
			// === PIEs, Stacked
			drawPlate(g, node, x, y, dia, edgeComp, total);
			if (hasPies(tree, pieSequence[0]))
				drawPie(g, node, pie0, pieSequence[0], 0, x, y, dia, startAngle, edgeComp, total);
			if (hasPies(tree, pieSequence[1]))
				drawPie(g, node, pie1, pieSequence[1], 1, x, y, dia, startAngle, edgeComp, total);
			// === TEXT for highlighted nodes
			if (branchHighlighted== node){
				if (hasQs(tree)){
					int buff = 8;
					int vertOffset = GraphicsUtil.stringHeight(g, "Qy")+buff*2;
					double xf = 0, xq1=0, xq2=0, xq3=0, yf = 0, yq1=0, yq2=0, yq3=0; int centerXf=0, centerXq1=0, centerXq2=0, centerXq3=0 , centerYq1=1, centerYq2=1, centerYq3=1, centerYf=1;
					if (treeDisplay.isUp()) {
						xq1 = x; centerXq1 = 1; yq1 = y+dia/2+12; centerYq1= 2; xq2 = x-buff; centerXq2 = 2; yq2 = y-dia/2-buff; centerYq2 = 3; xq3 = x+buff ; centerXq3 = 0; yq3 = y-dia/2-buff; centerYq3 = centerYq2; xf = x; yf = yq3-vertOffset; centerXf = 1; centerYf = 3;//NOT ready
					}
					else if (treeDisplay.isDown()) {
						xq1 = x; centerXq1 = 1; yq1 = y-dia/2 -12; centerYq1= 3; xq2 = x-buff; centerXq2 = 2; yq2 = y+dia/2+buff; centerYq2 = 2; xq3 = x+buff; centerXq3 = 0; yq3 = y+dia/2+buff; centerYq3 = centerYq2; xf = x; yf = yq3+vertOffset; centerXf = 1;centerYf = 2;//NOT ready
					}
					else if (treeDisplay.isRight()) {
						xq1 = x - dia/2 - buff; centerXq1 = 2; yq1 = y; xq2 = x + dia/2+buff; centerXq2 = 0; yq2 = y-vertOffset; xq3 = x + dia/2+buff; centerXq3 = 0; yq3 = y+vertOffset; xf = xq2; yf = yq1; centerXf = centerXq2;//ready
					}
					else if (treeDisplay.isLeft()) {
						xq1 = x + dia/2 + buff; centerXq1 = 0; yq1 = y; xq2 = x -dia/2-buff; centerXq2 = 2; yq2 = y-vertOffset; xq3 = x - dia/2-buff; centerXq3 = 2; yq3 = y+vertOffset; xf = xq2; yf = yq1; centerXf = centerXq2;//ready
					}
					Color c = g.getColor();
					g.setColor(Color.white);
					GraphicsUtil.drawStringOverTransparentRectangle(g, "q1 = " + MesquiteDouble.toString4(getQ1(tree, node)), xq1, yq1, centerXq1, centerYq1, 4, Color.black, 0.96F, true);
					g.setColor(Color.black);
					GraphicsUtil.drawStringOverTransparentRectangle(g, "q2 = " + MesquiteDouble.toString4(getQ2(tree, node)), xq2, yq2, centerXq2, centerYq2, 4, colorLeft, 0.96F, true);
					GraphicsUtil.drawStringOverTransparentRectangle(g, "q3 = " + MesquiteDouble.toString4(getQ3(tree, node)),  xq3, yq3, centerXq3, centerYq3, 4, colorRight, 0.96F, true);
					//g.drawString(MesquiteDouble.toString4(fs), (int)(x + dia/2+8), (int)y);
					g.setColor(c);
					if (hasFs(tree)){
						double fs = sumFrequencies(tree, node);
						if (MesquiteDouble.isCombinable(fs)){
							Color cc = g.getColor();
							g.setColor(Color.black);
							//IF RIGHT
							GraphicsUtil.drawStringOverTransparentRectangle(g, "n = " + MesquiteDouble.toString4(fs), xf, yf, centerXf, centerYf, 4, Color.white, 0.96F, true);
							//g.drawString(MesquiteDouble.toString4(fs), (int)(x + dia/2+8), (int)y);
							g.setColor(cc);
						}
					}

				}
			}


		}
	}

	/*--------------------------------------------------------------------------------------------------*/
	public void drawOnTree(Tree tree, int node, Graphics g) {
		if (!hasQs(tree))
			return;
		g.setPaintMode();
		Shape oldClip = g.getClip();
		g.setClip(null);
		resetPieSequence();
		drawOnTreeRec(tree, node, g);
		g.setClip(oldClip);
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		drawOnTree(tree, node, g);
	}

	/*--------------------------------------------------------------------------------------------------*/
	/*--------------------------------------------------------------------------------------------------*/
	/*--------------------------------------------------------------------------------------------------*/
	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		String s = "";
		if (hasQs(tree)){
			s+= "\nq1 " + MesquiteDouble.toString4(getQ1(tree, node)) +  "; q2 " + MesquiteDouble.toString4(getQ2(tree, node)) +  "; q3 " + MesquiteDouble.toString4(getQ3(tree, node)) ;
		}
		if (hasPPs(tree)){
			s+= "\npp1 " + MesquiteDouble.toString4(getPP1(tree, node)) +  "; pp2 " + MesquiteDouble.toString4(getPP2(tree, node)) +  "; pp3 " + MesquiteDouble.toString4(getPP3(tree, node)) ;
		}
		if (hasFs(tree)){
			s+= "\nf1 " + MesquiteDouble.toString4(getF1(tree, node)) +  "; f2 " + MesquiteDouble.toString4(getF2(tree, node)) +  "; f3 " + MesquiteDouble.toString4(getF3(tree, node)) ;
		}
		/*double gOther = 100.0 - (module.iqtResults[node].gCF  +  module.iqtResults[node].gDF1   +module.iqtResults[node].gDF2 );
		// WAYNECHECK protect against no result
		String details = "For Branch:\ngene gCF " + MesquiteDouble.toString4(module.iqtResults[node].gCF)  + ", gDF1 " + MesquiteDouble.toString4(module.iqtResults[node].gDF1)   + ", gDF2 " + MesquiteDouble.toString4(module.iqtResults[node].gDF2) + ", other " + MesquiteDouble.toString4(gOther)
		+ "\nsite sCF " + MesquiteDouble.toString4(module.iqtResults[node].sCF)  + ", sDF1 " + MesquiteDouble.toString4(module.iqtResults[node].sDF1)   + ", sDF2 " + MesquiteDouble.toString4(module.iqtResults[node].sDF2)
		+ "\nquartet q1 " + MesquiteDouble.toString4(module.a3Results[node].q1)  + ", q2 " + MesquiteDouble.toString4(module.a3Results[node].q2)   + ", q3 " + MesquiteDouble.toString4(module.a3Results[node].q3)
		;
		return details;
		 */
		return s;
	}
	/*.................................................................................................................*/

	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}
	/*.................................................................................................................*/

	/*.................................................................................................................*/

	public void setTree(Tree tree) {

		myTree = (MesquiteTree)tree;
		updateLegend();
	}
	/*.................................................................................................................*/
	String getAnyWarningText(){
		if (myTree == null)
			return "";
		if (!ASTRALLiaison.anyASTRALInfo(myTree)){
			return "No ASTRAL results are attached to the tree.\n";
		}
		if (ASTRALLiaison.anyUpsideDown(myTree)){
			return "The tree appears to have been rerooted since the ASTRAL results were obtained, and thus the results may be invalid.\n";
		}
		return "";

	}
	boolean usingTempFocusNode = false;
	int branchHighlighted = 0;
	public void cursorEnterBranch(Tree tree, int N, Graphics g) {
		if (!usingTempFocusNode && branchHighlighted>0) {//one is really designated
			String details = getAnyWarningText() + textAtNode(tree, branchHighlighted);
			legend.setScrollText(details);
			return;
		}
		String details = getAnyWarningText() + textAtNode(tree, N);
		MesquiteTool currentTool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
		if (currentTool != concordanceTool) {
			legend.setScrollText(details);
			return;
		}
		legend.setScrollText(details);
		if (branchHighlighted != N){
			branchHighlighted = N;
			usingTempFocusNode = true;
			treeDisplay.repaint();
		}
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g) {
		if (!usingTempFocusNode && branchHighlighted>0) {//one is really designated
			String details = getAnyWarningText() + textAtNode(tree, branchHighlighted);
			legend.setScrollText(details);
			return;
		}
		legend.setScrollText(getAnyWarningText());
		MesquiteTool currentTool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
		if (currentTool != concordanceTool)
			return;
		if (branchHighlighted >0){
			branchHighlighted = 0;
			usingTempFocusNode = false;
			treeDisplay.repaint();
		}
	}
	/**to inform TreeDisplayExtra that cursor has just moved OUTSIDE of taxa or branches*/
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		if (!usingTempFocusNode && branchHighlighted>0) {//one is really designated
			String details = getAnyWarningText() + textAtNode(tree, branchHighlighted);
			legend.setScrollText(details);
			return;
		}
		legend.setScrollText(getAnyWarningText());
		MesquiteTool currentTool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
		if (currentTool != concordanceTool)
			return;
		if (branchHighlighted >0){
			branchHighlighted = 0;
			usingTempFocusNode = false;
			treeDisplay.repaint();
		}
	}
	/*.................................................................................................................*/

	public void turnOff() {
		if (ownerModule != null && ownerModule.containerOfModule() instanceof MesquiteWindow) {
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(concordanceTool);
		}
		removePanelPlease(legend);

		super.turnOff();
	}
}

class ACASogaLegend extends SogaLegend {
	Image concordanceGIF;
	public ACASogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, TreeDisplayExtra extra, int width, int height, int scrollTextHeight) {
		super(treeDisplay, ownerModule, extra, width, height, scrollTextHeight);
		concordanceGIF = MesquiteImage.getImage(ownerModule.getPath() + "concordance.gif"); 
		Debugg.errln("ASTRALLiaison.getDocsPath() " + ASTRALLiaison.getDocsPath());
		setQueryURL(ASTRALLiaison.getDocsPath());
	}
	public boolean usesExtraDisplayTools(){
		return true;
	}
	public boolean usesExtraCalculationTools(){
		return false;
	}
	public int drawDisplayTools(Graphics g, int left, int y, int incX){
		left = super.drawDisplayTools(g, left, y, incX);
		g.drawImage(concordanceGIF, left+=incX, y, this);
		return left;
	}

}

