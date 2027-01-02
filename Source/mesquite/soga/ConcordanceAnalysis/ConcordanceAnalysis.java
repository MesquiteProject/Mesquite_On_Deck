/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ConcordanceAnalysis;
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
import java.util.zip.CRC32;

import mesquite.lib.CommandChecker;
import mesquite.lib.Commandable;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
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
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.Snapshot;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.duties.TreeSourceDefinite;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.taxa.Taxa;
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
import mesquite.soga.lib.ConcordanceSource;
import mesquite.soga.lib.ASTRAL3ConcordanceResult;
import mesquite.soga.lib.ASTRALLiaison;
import mesquite.soga.lib.ArcOperator;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.SogaLegend;
import mesquite.soga.lib.ToolButtonHolder;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.IQTConcordanceResult;

/* ======================================================================== */
public class ConcordanceAnalysis extends TreeWindowAssistantSGA implements ActionListener {  
	ConcordanceSource concordanceTask;

	final static int GSizeDEFAULT = 84;
	final static int SSizeDEFAULT = 50;
	final static int QSizeDEFAULT = 100;
	final static int SpotSizeDEFAULT = 100;

	int[] pieSizes = new int[]{GSizeDEFAULT, SSizeDEFAULT, QSizeDEFAULT};  //GENES, SITES, ASTRAL sizes
	static final int GENES = 0;
	static final int SITES = 1;
	static final int QUARTET = 2;
	String[] statNames = new String[]{"genes", "sites", "quartets"};
	int preferredSpotSize = SpotSizeDEFAULT;
	MesquiteMenuItemSpec stampMenuItem;

	/*
	 * TO DO
	 * Have stamp record the topology checksum of the tree (rotation-polarized), so Attached source returns nulls if no longer applies
	 * */
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (concordanceTask == null)
			concordanceTask = (ConcordanceSource)hireEmployee(ConcordanceSource.class, "Source of concordance information");

		if (concordanceTask == null) {
			return sorry(getName() + " couldn't start.");
		}
		makeMenu("Concordance_Analysis");
		//	addMenuItem( "Calculate", makeCommand("calculate",  this)); //MOVES
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));
		addMenuItem( "Source of Concordance Factors...", makeCommand("setConcordanceTask",  this));
		addMenuItem( "-", null);
		addMenuItem( "Close Concordance Analysis", makeCommand("close", this));
		addMenuItem( "-", null);
		addMenuItem( "Display Options...", makeCommand("displayOptions",  this));
		stampMenuItem = addMenuItem( "Staple Factors to Tree", makeCommand("stapleFactors",  this));
		stampMenuItem.setEnabled(concordanceTask.OKToStampFactors());
		suppressed = MesquiteThread.isScripting();
		return true;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Concordance Analysis (IQ-TREE & ASTRAL)";
	}
	public String getNameForMenuItem() {
		return "Concordance Analysis (IQ-TREE & ASTRAL)...";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Presents a concordance analysis using IQ-TREE and ASTRAL-III";
	}
	/* ................................................................................................................. */
	public void endJob() {
		if (operator != null) operator.turnOff();
		super.endJob();
	}

	ConcordanceExtra operator;
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {  //ONE ONLY
		operator = new ConcordanceExtra(this, treeDisplay);
		return operator;
	}

	/*.................................................................................................................*/
	IntegerField genesIF, sitesIF ,  astralIF,  spotIF ;
	public boolean queryDisplayOptions(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Concordance Analysis — Display Options",buttonPressed); 

		dialog.addLargeOrSmallTextLabel("Set here relative sizes of pies for gene,  site, and quartet factors. Can use percentages, e.g. 100 largest.\n\nTo set which is inside and which outside, set" 
				+" the one desired inside to be smallest, outside to be largest. "
				+"Zero to hide.");
		genesIF = dialog.addIntegerField("Genes [IQ-TREE]", pieSizes[GENES], 4, 0, 100);
		sitesIF = dialog.addIntegerField("Sites [IQ-TREE]", pieSizes[SITES], 4, 0, 100);
		astralIF = dialog.addIntegerField("Quartets [ASTRAL]", pieSizes[QUARTET], 4, 0, 100);
		dialog.addHorizontalLine(1);

		spotIF = dialog.addIntegerField("Preferred outer pie size (pixels)", preferredSpotSize, 4, 10, 512);


		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		Button useDefaultsButton = dialog.addAListenedButton("Set to Defaults", null, this);
		useDefaultsButton.setActionCommand("setToDefaults");
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			pieSizes[SITES]=sitesIF.getValue();
			pieSizes[GENES]=genesIF.getValue();
			pieSizes[QUARTET]=astralIF.getValue();
			preferredSpotSize = spotIF.getValue();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("setToDefaults")) {
			genesIF.setValue(GSizeDEFAULT);
			sitesIF.setValue(SSizeDEFAULT);
			astralIF.setValue(QSizeDEFAULT);
			spotIF.setValue(SpotSizeDEFAULT);
		} 
	}

	/*.................................................................................................................*/
	public String getParamsText(){
		return concordanceTask.getParametersText();
	}
	/*.................................................................................................................*/
	Taxa taxa = null;
	Tree speciesTree = null;
	boolean singleMatrix = false;
	IQTConcordanceResult[] iqtResults;
	ASTRAL3ConcordanceResult[] a3Results;
	MesquiteString resultString = new MesquiteString();
	public void setTree(Tree tree) {
	}
	boolean warnedPolytomy = false;
	void doCalcs(Tree tree){
		speciesTree = tree;
		if (speciesTree.nodeIsPolytomous(speciesTree.getRoot())){
			discreetAlert(warnedPolytomy || MesquiteThread.isScripting(), "The concordance analysis cannot be done because the primary tree has a polytomy (multifurcation) at the root.");
			warnedPolytomy = true;
			return;
		}

		taxa = speciesTree.getTaxa();
		if (suppressed )
			return;
		resultString.setValue("");
		Object[] results = concordanceTask.getConcordanceResults((MesquiteTree)speciesTree, resultString);
		if (results != null){
			iqtResults =(IQTConcordanceResult[]) results[0];
			a3Results =(ASTRAL3ConcordanceResult[]) results[1];
		}
		else {
			iqtResults =null;
			a3Results =null;
		}
		operator.update();
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("setConcordanceTask", concordanceTask); 
		temp.addLine("setSpotDiameter " + preferredSpotSize); 
		temp.addLine("setSITESDiam " + pieSizes[SITES]); 
		temp.addLine("setGENESDiam " + pieSizes[GENES]); 
		temp.addLine("setQUARTETDiam " + pieSizes[QUARTET]); 
		temp.addLine("desuppress"); 

		return temp;
	}
	boolean suppressed = true;
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getURLString(),  false);
		}
		else if (checker.compare(this.getClass(), "Closes", null, commandName, "close")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Desuppresses", null, commandName, "desuppress")) {
			suppressed = false;
		}
		/*else if (checker.compare(this.getClass(), "Calculate", null, commandName, "calculate")) {
			suppressed = false;
			doCalcs(speciesTree);
			operator.update();
		}*/
		else if (checker.compare(this.getClass(), "Sets the diameter of the spots", "[diameter in pixels]", commandName, "setSpotDiameter")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=preferredSpotSize) {
				preferredSpotSize = newDiameter;
				operator.update();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the relative diameter of the pies for SITES", "[integer]", commandName, "setSITESDiam")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=preferredSpotSize) {
				pieSizes[SITES] = newDiameter;
				operator.update();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the relative diameter of the pies for GENES", "[integer]", commandName, "setGENESDiam")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=preferredSpotSize) {
				pieSizes[GENES] = newDiameter;
				operator.update();
			}
		}
		else if (checker.compare(this.getClass(), "Sets the relative diameter of the pies for QUARTET", "[integer]", commandName, "setQUARTETDiam")) {
			int newDiameter= MesquiteInteger.fromFirstToken(arguments, new MesquiteInteger(0));
			if (MesquiteInteger.isCombinable(newDiameter) && newDiameter!=preferredSpotSize) {
				pieSizes[QUARTET] = newDiameter;
				operator.update();
			}
		}

		else if (checker.compare(this.getClass(), "Returns the module that gives the IQ-TREE & ASTRAL-III results", null, commandName, "getConcordanceTask")) {
			return concordanceTask;
		}
		else 	if (checker.compare(this.getClass(), "Sets the module that gives the IQ-TREE & ASTRAL-III results", "[name of module]", commandName, "setConcordanceTask")) {
			ConcordanceSource temp = (ConcordanceSource)replaceEmployee(ConcordanceSource.class, arguments, "Source of concordance results", concordanceTask);
			if (temp !=null){
				concordanceTask = temp;
				stampMenuItem.setEnabled(concordanceTask.OKToStampFactors());
				mesquite.lib.MesquiteTrunk.resetMenuItemEnabling();
				if (!MesquiteThread.isScripting())
					operator.update();
				parametersChanged();
				return concordanceTask;
			}
		}
		else if (checker.compare(this.getClass(), "Show display options dialog", "[]", commandName, "displayOptions")) {
			if (queryDisplayOptions()){
				operator.update();
			}

		}
		else if (checker.compare(this.getClass(), "Staples currently shown factors to the tree as metadata", "[]", commandName, "stapleFactors")) {
			operator.stapleFactors();

		}

		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	/* ................................................................................................................. */

	/** Returns a String containing the URL for this module */
	public String getURLString(){
		return getPath() + "index.html";
	}


}


/* ======================================================================== */
class ConcordanceExtra extends TreeDisplayExtra implements TreeDisplayLateExtra, Commandable, ToolButtonHolder  {
	ConcordanceAnalysis module;
	Color colorConcordant = Color.black;
	Color colorLeft = new Color(0.7F, 1.0F, 0.0F);
	Color colorRight = new Color(0.1F, 0.8F, 1.0F);
	Color colorLeftASTRAL = new Color(1.0F, 0.2F, 0.0F); //new Color(0.7F, 1.0F, 0.0F);
	Color colorRightASTRAL = new Color(1.0F, 0.8F, 0.1F); //new Color(0.1F, 0.8F, 1.0F);
	TreeTool concordanceTool;
	MesquiteTree myTree;
	SogaLegend legend;
	Vector toolButtons = new Vector();
	/*----------------------------------------------------------------*
	public SogaLegend getSogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, ArcOperator operator, int legendWidth, int legendHeight, int scrollTextHeight){
		return new CASogaLegend(treeDisplay, ownerModule, this, legendWidth, legendHeight, scrollTextHeight);
	}
	 */
	MesquiteInteger pos = new MesquiteInteger();
	public ConcordanceExtra (ConcordanceAnalysis ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		concordanceTool = new TreeTool(this, "Concordance Analysis: Focus on Node", ownerModule.getPath(), "concordance.gif", 1,1,"Focus on node in concordance analysis", "This tool sets the focal node of a visualization of a concordance analysis.");
		concordanceTool.setTouchedCommand(new MesquiteCommand("toggleNode",  this));
		concordanceTool.setTouchedFieldCommand(new MesquiteCommand("offNode",  this));
		if (ownerModule.containerOfModule() instanceof MesquiteWindow) {
			toolButtons.addElement(((MesquiteWindow)ownerModule.containerOfModule()).addTool(concordanceTool));
			if (!MesquiteThread.isScripting())
				((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(concordanceTool);
	
		}
		legend = new CASogaLegend(treeDisplay, module, this, 350, 400, 100);
		legend.setLocation(50, 50);
		addPanelPlease(legend);
		legend.setTitleText("Concordance Analysis");
		legend.setShowingText("");
		legend.setScrollText("");
		legend.setQueryURL(module.getURLString());
		legend.setVisible(true);	
		update();
	}
	public Vector getToolButtons(){
		return toolButtons;
	}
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
				legend.setScrollText("");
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
			legend.setScrollText("");
			treeDisplay.repaint();
		}
		return null;
	}
	/*----------------------------------------------------------------*/

	public void update(){
		String s = "Showing: ";
		branchHighlighted = 0;
		s += module.concordanceTask.getNameAndParameters();
		resetPieSequence();
		if (module.pieSizes[pieSequence[0]]> 0){
			String outer, middle, inner;
			if (module.pieSizes[pieSequence[1]]==0){
				inner = "\nPie: " +  module.statNames[pieSequence[0]];
				middle = "";
				outer = "";
			}
			else {
				outer = ", Outer: " + module.statNames[pieSequence[0]];
				if (module.pieSizes[pieSequence[2]]==0) {
					inner = "\nInner: " + module.statNames[pieSequence[1]];
					middle = "";
				}
				else {
					middle = ",  Middle: " + module.statNames[pieSequence[1]];
					inner = "\nInner: " + module.statNames[pieSequence[2]];
				}
			}
			s += inner + middle + outer;
		}
		legend.setShowingText(s);
		legend.setParamsText(module.getParamsText());
		if (!module.resultString.isBlank())
			legend.setScrollText(module.resultString.getValue());
		legend.repaint();
		treeDisplay.repaint();
	}
	/*--------------------------------------------------------------------------------------------------------------------------*/
	int[] pieSequence = new int[3];
	void resetPieSequence(){
		int minSize = IntegerArray.minimum(module.pieSizes);
		int maxSize = IntegerArray.maximum(module.pieSizes);
		if (maxSize == module.pieSizes[module.GENES]) { //prefer GENES outermost
			pieSequence[0] = module.GENES;
			if (minSize ==  module.pieSizes[module.QUARTET]){ //prefer SITES innermost
				pieSequence[1] = module.SITES;
				pieSequence[2] = module.QUARTET;
			}
			else {
				pieSequence[1] = module.QUARTET;
				pieSequence[2] = module.SITES;
			}

		}
		else if  (maxSize == module.pieSizes[module.QUARTET]) { //next prefer ASTRAL outermost
			pieSequence[0] = module.QUARTET;
			if (minSize ==  module.pieSizes[module.GENES]){ //prefer SITES innermost
				pieSequence[1] = module.SITES;
				pieSequence[2] = module.GENES;
			}
			else {
				pieSequence[1] = module.GENES;
				pieSequence[2] = module.SITES;
			}
		}
		else {
			pieSequence[0] = module.SITES;
			if (minSize ==  module.pieSizes[module.GENES]){ //prefer SITES innermost
				pieSequence[1] = module.QUARTET;
				pieSequence[2] = module.GENES;
			}
			else {
				pieSequence[1] = module.GENES;
				pieSequence[2] = module.QUARTET;
			}
		}
	}


	/*----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------*/
	void drawArcs(Tree tree, int node, Graphics g){
		if (tree.nodeIsPolytomous(tree.motherOfNode(node)))
			return;
		if (module.iqtResults == null ||  node>= module.iqtResults.length ||  module.iqtResults[node] == null)
			return;
		double concordant = module.iqtResults[node].sCF;
		double left = module.iqtResults[node].sDF1;
		double right = module.iqtResults[node].sDF2;
		if (!MesquiteDouble.isCombinable(concordant) || !MesquiteDouble.isCombinable(left) || !MesquiteDouble.isCombinable(right))
			return;


		int leftDaughter = tree.firstDaughterOfNode(node);
		int rightDaughter = tree.nextSisterOfNode(leftDaughter);
		int cousin = tree.singleSisterOfNode(node);
		double leftThick = left/(left+right);
		double rightThick = right/(left+right);
		if (concordant >0){
			leftThick = left/(concordant);
			rightThick = right/(concordant);
		}
		Color c = g.getColor();
		g.setColor(colorLeft);
		ArcUtils.drawArcNodeToNode( g, treeDisplay,leftDaughter, cousin, 20*leftThick, 0.3F);
		g.setColor(colorRight);
		ArcUtils.drawArcNodeToNode( g, treeDisplay,rightDaughter, cousin, 20*rightThick, 0.3F);
		g.setColor(c);
		if (right>left){
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorRight, rightThick*1.5, g, true);
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorLeft, leftThick*1.5, g, true);
		}
		else {
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorLeft, leftThick*1.5, g, true);
			ArcUtils.triangleAtNode(treeDisplay, cousin, colorRight, rightThick*1.5, g, true);

		}
	}
	/*----------------------------------------------------------------*/

	ColorDistribution getPie(int node, int whatToShow, MesquiteInteger pieCount){
		double concordant = 0;
		double  left = 0;
		double right = 0;
		double nothing = 0;
		Color cLeft = colorLeft;
		Color cRight = colorRight;
		if (whatToShow == module.SITES){
			if (module.iqtResults == null ||  node>= module.iqtResults.length ||  module.iqtResults[node] == null)
				return null;
			concordant = module.iqtResults[node].sCF;
			left = module.iqtResults[node].sDF1;
			right = module.iqtResults[node].sDF2;
			nothing =0;
		}
		else if (whatToShow == module.GENES){
			if (module.iqtResults == null ||  node>= module.iqtResults.length ||  module.iqtResults[node] == null)
				return null;
			concordant = module.iqtResults[node].gCF;
			left = module.iqtResults[node].gDF1;
			right = module.iqtResults[node].gDF2;
			nothing = 100 - (concordant+left+right);
		}
		else if (whatToShow == module.QUARTET){
			if (module.a3Results == null ||  node>= module.a3Results.length ||  module.a3Results[node] == null)
				return null;
			concordant = module.a3Results[node].q1;
			left = module.a3Results[node].q3;
			right = module.a3Results[node].q2;
			cLeft = colorLeftASTRAL;
			cRight = colorRightASTRAL;
			nothing = 1.0 - (concordant+left+right);
		}
		ColorDistribution pie = new ColorDistribution();
		if (!(MesquiteDouble.isCombinable(left) || MesquiteDouble.isCombinable(right) || MesquiteDouble.isCombinable(concordant))){
			pie.setColor(0, ColorDistribution.veryLightGray);
			pie.setWeight(0, 1);
		}
		else if (nothing>0){
			pie.setColor(0, Color.white);
			pie.setWeight(0, nothing/2);
			pie.setColor(1, cLeft);
			pie.setWeight(1, left);
			pie.setColor(2, Color.black);
			pie.setWeight(2, concordant);
			pie.setColor(3, cRight);
			pie.setWeight(3, right);
			pie.setColor(4, Color.white);
			pie.setWeight(4, nothing/2);
			pieCount.increment();
		}
		else  {
			pie.setColor(0, cLeft);
			pie.setWeight(0, left);
			pie.setColor(1, Color.black);
			pie.setWeight(1, concordant);
			pie.setColor(2, cRight);
			pie.setWeight(2, right);
			pieCount.increment();
		}
		return pie;
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	void drawPlate(Graphics g, int node, double x, double y, double dia, double edgeComp){
		int total = IntegerArray.maximum(module.pieSizes);
		if (total<=0)
			return;
		Color c = g.getColor();
		g.setColor(treeDisplay.getBackground());
		g.fillOval((int)(x-dia/2+edgeComp), (int)(y-dia/2+edgeComp), (int)dia, (int)dia);

		g.setColor(c);
	}
	void drawPie(Graphics g, int node, ColorDistribution pie, int whichPie, int layer, double x, double y, double dia, double startAngle, double edgeComp){
		int total = IntegerArray.maximum(module.pieSizes);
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
		if (whichPie == module.SITES){ //no white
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
	/*
	 * 			if (module.iqtResults == null ||  node>= module.iqtResults.length ||  module.iqtResults[node] == null)
				return null;
			concordant = module.iqtResults[node].sCF;
			left = module.iqtResults[node].sDF1;
			right = module.iqtResults[node].sDF2;
	 */
	boolean hasIQTResults(int node){
		if (module.iqtResults != null && node< module.iqtResults.length &&  module.iqtResults[node] != null){
			return !module.iqtResults[node].isEmpty();
		}
		return false;
	}
	public void drawExplanationLabels(Graphics g, Tree tree, int node){
		TreeDrawing drawing = treeDisplay.getTreeDrawing();

		double x = drawing.x[node];
		double y = drawing.y[node];
		double dia = module.preferredSpotSize;
		int buff = 4;
		int rectEdge = 2;
		int T = GraphicsUtil.stringHeight(g, "Qy")+buff*2;
		if (treeDisplay.isRight() || treeDisplay.isLeft()) 
			T *= 1.5;

		Color c = g.getColor();
		double xTitle = 0, yTitle = 0, xN = 0, xqC=0, xqL=0, xqR=0, yN = 0, yqC=0, yqL=0, yqR=0; int centerXN=0, centerXqC=0, centerXqL=0, centerXqR=0 , centerYqC=1, centerYqL=1, centerYqR=1, centerYN=1;
		int astralOrbit = 1;
		int astralTitleOrbitLR = 0;
		int astralTitleOrbitUD = 2;
		if (hasIQTResults(node)){
			astralOrbit = 6;
			astralTitleOrbitLR = 2;
			IQTConcordanceResult iqtR = module.iqtResults[node];
			if (treeDisplay.isUp()) {
				xTitle = x; yTitle = y-dia/2 - T*2; xqC = x; centerXqC = 1; yqC = y+dia/2+buff + 4; centerYqC= 2; xqL = x-buff; centerXqL = 2; yqL = y-dia/2-buff; centerYqL = 3; xqR = x+buff*2 ; centerXqR = 0; yqR = y-dia/2-buff; centerYqR = centerYqL; xN = x; yN = yqC+T; centerXN = 1; centerYN = 2;//NOT ready
			}
			else if (treeDisplay.isDown()) {
				xTitle = x; yTitle = y+dia/2 + T*2; xqC = x; centerXqC = 1; yqC = y-dia/2 -buff - 4; centerYqC= 3; xqL = x-buff; centerXqL = 2; yqL = y+dia/2+buff; centerYqL = 2; xqR = x+buff*2; centerXqR = 0; yqR = y+dia/2+buff; centerYqR = centerYqL; xN = x; yN = yqC-T; centerXN = 1;centerYN = 3;//NOT ready
			}
			else if (treeDisplay.isRight()) {
				xTitle = x; yTitle = y-dia/2 - T*2; xqC = x - dia/2 - buff; centerXqC = 2; yqC = y; xqL = x + dia/2+buff; centerXqL = 0; yqL = y-T; xqR = x + dia/2+buff; centerXqR = 0; yqR = y+T; xN = x; yN = y+dia/2+buff + T; centerXN = 1;//ready
			}
			else if (treeDisplay.isLeft()) {
				xTitle = x; yTitle = y-dia/2 - T*2; xqC = x + dia/2 + buff*3; centerXqC = 0; yqC = y; xqL = x -dia/2-buff; centerXqL = 2; yqL = y-T; xqR = x - dia/2-buff; centerXqR = 2; yqR = y+T; xN = x; yN = y+dia/2+buff + T; centerXN = 1;//ready
			}
			g.setColor(Color.white);
			GraphicsUtil.fillCircleAtCenter(g, x, y, dia/2 +T*9, 0.8F);
			g.setColor(Color.black);
			GraphicsUtil.drawCircleAtCenter(g, x, y, dia/2 +T*3, 0.5F);
			GraphicsUtil.drawCircleAtCenter(g, x, y, dia/2 +T*6, 0.5F);
			GraphicsUtil.drawCircleAtCenter(g, x, y, dia/2 +T*9, 0.5F);

			GraphicsUtil.drawStringOverTransparentRectangle(g, "IQ-TREE Sites", xTitle, yTitle, 1, centerYN, rectEdge, Color.white, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "sDF1 = " + MesquiteDouble.toString4(iqtR.sDF1), xqL, yqL, centerXqL, centerYqL, rectEdge, colorLeft, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "sDF2 = " + MesquiteDouble.toString4(iqtR.sDF2),  xqR, yqR, centerXqR, centerYqR, rectEdge, colorRight, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "sN = " + MesquiteDouble.toString4(iqtR.sN), xN, yN, centerXN, centerYN, rectEdge, ColorDistribution.veryLightGray, 0.96F, true);
			g.setColor(Color.white);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "sCF = " + MesquiteDouble.toString4(iqtR.sCF), xqC, yqC, centerXqC, centerYqC, rectEdge, Color.black, 0.96F, true);
			if (treeDisplay.isUp()) {
				xTitle = x; yTitle = y-dia/2 - T*5; xqC = x; centerXqC = 1; yqC = y+dia/2+buff + 4 + T*3; centerYqC= 2; xqL = x - dia/2 - T*3; centerXqL = 2; yqL = y+buff; centerYqL = 3; xqR = x+dia/2 +buff+T*3; centerXqR = 0; yqR = y+buff; centerYqR = centerYqL; xN = x; yN = yqC + T; centerXN = 1; centerYN = 2;//NOT ready
			}
			else if (treeDisplay.isDown()) {
				xTitle = x; yTitle = y+dia/2 + T*5; xqC = x; centerXqC = 1; yqC = y-dia/2 -buff - 4-T*3; centerYqC= 3; xqL = x - dia/2- T*3; centerXqL = 2; yqL = y-buff; centerYqL = 2; xqR = x + dia/2 + buff +T*3; centerXqR = 0; yqR = y-buff; centerYqR = centerYqL; xN = x; yN = yqC - T; centerXN = 1;centerYN = 3;//NOT ready
			}
			else if (treeDisplay.isRight()) {
				xTitle = x; yTitle = y-dia/2 - T*5; xqC = x - dia/2 - buff-T*3; centerXqC = 2; yqC = y; xqL = x - dia/2-buff-T*3; centerXqL = 2; yqL = y-T; xqR = x - dia/2-buff-T*3; centerXqR = 2; yqR = y+T; xN = x; yN = y+dia/2+buff + T*4; centerXN = 1;//ready
			}
			else if (treeDisplay.isLeft()) {
				xTitle = x; yTitle = y-dia/2 - T*5; xqC = x + dia/2 + buff+T*3; centerXqC = 0; yqC = y; xqL = x +dia/2+buff+T*3; centerXqL = 0; yqL = y-T; xqR = x +dia/2+buff+T*3; centerXqR = 0; yqR = y+T; xN = x; yN = y+dia/2+buff + T*4; centerXN = 1;//ready
			}
			g.setColor(Color.black);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "IQ-TREE Genes", xTitle, yTitle, 1, centerYN, rectEdge, Color.white, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "gDF1 = " + MesquiteDouble.toString4(iqtR.gDF1), xqL, yqL, centerXqL, centerYqL, rectEdge, colorLeft, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "gDF2 = " + MesquiteDouble.toString4(iqtR.gDF2),  xqR, yqR, centerXqR, centerYqR, rectEdge, colorRight, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "gN = " + MesquiteDouble.toString4(iqtR.gN), xN, yN, centerXN, centerYN, rectEdge, ColorDistribution.veryLightGray, 0.96F, true);
			g.setColor(Color.white);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "gCF = " + MesquiteDouble.toString4(iqtR.gCF), xqC, yqC, centerXqC, centerYqC, rectEdge, Color.black, 0.96F, true);
		}


		if (module.a3Results != null && node< module.a3Results.length &&  module.a3Results[node] != null){
			ASTRAL3ConcordanceResult a3R = module.a3Results[node];
			int aOT = astralOrbit*T;
			if (treeDisplay.isUp()) {
				xTitle = x; yTitle = y-dia/2 - aOT - T*astralTitleOrbitUD; xqC = x; centerXqC = 1; yqC = y+dia/2+buff + 4+aOT; centerYqC= 2; xqL = x-buff; centerXqL = 2; yqL = y-dia/2-buff-aOT; centerYqL = 3; xqR = x+buff*2 ; centerXqR = 0; yqR = y-dia/2-buff-aOT; centerYqR = centerYqL; xN = x; yN = yqR-aOT; centerXN = 1; centerYN = 3;//NOT ready
			}
			else if (treeDisplay.isDown()) {
				xTitle = x; yTitle = y+dia/2 + aOT+T*astralTitleOrbitUD; xqC = x; centerXqC = 1; yqC = y-dia/2 -buff - 4-aOT; centerYqC= 3; xqL = x-buff; centerXqL = 2; yqL = y+dia/2+buff+aOT; centerYqL = 2; xqR = x+buff*2; centerXqR = 0; yqR = y+dia/2+buff+aOT; centerYqR = centerYqL; xN = x; yN = yqR+aOT; centerXN = 1;centerYN = 2;//NOT ready
			}
			else if (treeDisplay.isRight()) {
				xTitle = x; yTitle = y-dia/2 - aOT - T*astralTitleOrbitLR; xqC = x - dia/2 - buff-aOT; centerXqC = 2; yqC = y; xqL = x + dia/2+buff+aOT; centerXqL = 0; yqL = y-T; xqR = x + dia/2+buff+aOT; centerXqR = 0; yqR = y+T; xN = xqL; yN = yqC; centerXN = centerXqL;//ready
			}
			else if (treeDisplay.isLeft()) {
				xTitle = x; yTitle = y-dia/2 - aOT  - T*astralTitleOrbitLR; xqC = x + dia/2 + buff+aOT; centerXqC = 0; yqC = y; xqL = x -dia/2-buff-aOT; centerXqL = 2; yqL = y-T; xqR = x - dia/2-buff-aOT; centerXqR = 2; yqR = y+T; xN = xqL; yN = yqC; centerXN = centerXqL;//ready
			}
			g.setColor(Color.black);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "ASTRAL", xTitle, yTitle, 1, centerYN, rectEdge, Color.white, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "q2 = " + MesquiteDouble.toString4(a3R.q2), xqL, yqL, centerXqL, centerYqL, rectEdge, colorLeftASTRAL, 0.96F, true);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "q3 = " + MesquiteDouble.toString4(a3R.q3),  xqR, yqR, centerXqR, centerYqR, rectEdge, colorRightASTRAL, 0.96F, true);
			g.setColor(Color.white);
			GraphicsUtil.drawStringOverTransparentRectangle(g, "q1 = " + MesquiteDouble.toString4(a3R.q1), xqC, yqC, centerXqC, centerYqC, rectEdge, Color.black, 0.96F, true);

		}
		g.setColor(c);
	}
	/*--------------------------------------------------------------------------------------------------*/
	public void drawOnTreeRec(Tree tree, int node, Graphics g) {
		if (module.iqtResults ==null || module.a3Results == null)
			return;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTreeRec(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		if (tree.nodeIsPolytomous(node) || tree.nodeIsTerminal(node))
			return;
		TreeDrawing drawing = treeDisplay.getTreeDrawing();

		if (branchHighlighted== node){
			drawExplanationLabels( g,  tree,  node);
		}
		if (branchHighlighted == node && showArcs){
			drawArcs( tree,  node,  g);
		}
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
			ColorDistribution pie0 = getPie(node, pieSequence[0], pieCount);
			ColorDistribution pie1 = getPie(node, pieSequence[1], pieCount);
			ColorDistribution pie2 = getPie(node, pieSequence[2], pieCount);
			if (pieCount.getValue() == 0)
				return;
			drawPlate(g, node, x, y, dia, edgeComp);
			drawPie(g, node, pie0, pieSequence[0], 0, x, y, dia, startAngle, edgeComp);
			drawPie(g, node, pie1, pieSequence[1], 1, x, y, dia, startAngle, edgeComp);
			drawPie(g, node, pie2, pieSequence[2], 2, x, y, dia, startAngle, edgeComp);
		}
	}

	/*--------------------------------------------------------------------------------------------------*/
	public void drawOnTree(Tree tree, int node, Graphics g) {
		if (module.iqtResults ==null || module.a3Results == null)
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
		double gOther = 100.0 - (module.iqtResults[node].gCF  +  module.iqtResults[node].gDF1   +module.iqtResults[node].gDF2 );
		// WAYNECHECK protect against no result
		String details = "For Branch:\ngene gCF " + MesquiteDouble.toString4(module.iqtResults[node].gCF)  + ", gDF1 " + MesquiteDouble.toString4(module.iqtResults[node].gDF1)   + ", gDF2 " + MesquiteDouble.toString4(module.iqtResults[node].gDF2) + ", other " + MesquiteDouble.toString4(gOther)
		+ "\nsite sCF " + MesquiteDouble.toString4(module.iqtResults[node].sCF)  + ", sDF1 " + MesquiteDouble.toString4(module.iqtResults[node].sDF1)   + ", sDF2 " + MesquiteDouble.toString4(module.iqtResults[node].sDF2)
		+ "\nquartet q1 " + MesquiteDouble.toString4(module.a3Results[node].q1)  + ", q2 " + MesquiteDouble.toString4(module.a3Results[node].q2)   + ", q3 " + MesquiteDouble.toString4(module.a3Results[node].q3)
		;
		return details;
	}
	/*.................................................................................................................*/

	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}
	/*.................................................................................................................*/
	/*--------------------------------------------------------------------------------------------------*/

	void setDoublesNotBetween(MesquiteTree tree, NameReference nr){
		DoubleArray d = tree.getAssociatedDoubles(nr);
		if (d != null){ 
			d.setBetweenness(false);
		}
	}
	public void stapleFactors() { 
		if (myTree != null  && module.concordanceTask.OKToStampFactors()) {
			IQTConcordanceResult.stampTree(myTree, module.iqtResults);
			ASTRAL3ConcordanceResult.stampTree(myTree, module.a3Results);

			long checksum = myTree.getFormChecksum();
			myTree.detachObjectOfName("formChecksumIQTA3");
			myTree.attach(new MesquiteLong("formChecksumIQTA3", checksum));
			myTree.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		}
	}
	/*.................................................................................................................*/

	public void setTree(Tree tree) {

		myTree = (MesquiteTree)tree;
		module.doCalcs(tree);
	}
	/*.................................................................................................................*/
	boolean showArcs = false;
	boolean usingTempFocusNode = false;
	int branchHighlighted = 0;
	public void cursorEnterBranch(Tree tree, int N, Graphics g) {
		if (!usingTempFocusNode && branchHighlighted>0) {//one is really designated
			String details = "";

			if (!module.resultString.isBlank())
				details += module.resultString.getValue();
			details += textAtNode(tree, branchHighlighted);		
			if (showArcs) details += "\n\nArcs show site discordance factors";
			legend.setScrollText(details);
			return;
		}
		String details = "";

		if (!module.resultString.isBlank())
			details += module.resultString.getValue();
		details += textAtNode(tree, N);		
		MesquiteTool currentTool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
		if (currentTool != concordanceTool) {
			legend.setScrollText(details);
			return;
		}
		if (showArcs) details += "\n\nArcs show site discordance factors";
		legend.setScrollText(details);
		if (branchHighlighted != N){
			branchHighlighted = N;
			usingTempFocusNode = true;
			treeDisplay.repaint();
		}
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g) {
		if (!usingTempFocusNode && branchHighlighted>0) {//one is really designated
			String details = "";
			if (!module.resultString.isBlank())
				details += module.resultString.getValue();
			details += textAtNode(tree, branchHighlighted);		
			if (showArcs)details += "\n\nArcs show site discordance factors";
			legend.setScrollText(details);
			return;
		}
		String details = "";
		if (!module.resultString.isBlank())
			details += module.resultString.getValue();
		legend.setScrollText(details);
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
			String details = "";

			if (!module.resultString.isBlank())
				details += module.resultString.getValue();
			details += textAtNode(tree, branchHighlighted);		
			if (showArcs)details += "\n\nArcs show site discordance factors";
			legend.setScrollText(details);
			return;
		}
		String details = "";
		if (!module.resultString.isBlank())
			details += module.resultString.getValue();
		legend.setScrollText(details);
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

class CASogaLegend extends SogaLegend {
	Image concordanceGIF;
	public CASogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, TreeDisplayExtra extra, int width, int height, int scrollTextHeight) {
		super(treeDisplay, ownerModule, extra, width, height, scrollTextHeight);
		concordanceGIF = MesquiteImage.getImage(ownerModule.getPath() + "concordance.gif"); 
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

