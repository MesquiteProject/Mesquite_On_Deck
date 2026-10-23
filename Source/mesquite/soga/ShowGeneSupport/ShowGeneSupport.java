/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ShowGeneSupport;
/*~~  */

import java.util.*;



import java.awt.*;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegendSimpleText;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.soga.lib.GeneSupportEvaluator;
import mesquite.soga.lib.GeneSupportRecord;

/* ======================================================================== */
public class ShowGeneSupport extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	public Vector extras;
	GeneSupportEvaluator supportTask;

	double contrastPower = 2.0;
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/

	/* TO DO
	 * have submenu to choose support task
	 * have ASTRAL one (and give instructions)
	 * give instructions for IQTREE or give message for first tree without
	 * have homemade sCF
	 * have homemade gCF
	 * in import IQT suppress branch numbers
	 */
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();

		makeMenu("Gene_Support");
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));
		addMenuSeparator();
		addMenuItem( "Close Gene Support", makeCommand("closeGeneSupport",  this));
		addMenuSeparator();
		supportTask = (GeneSupportEvaluator)hireEmployee(GeneSupportEvaluator.class, "Gene support evaluator");
		if (supportTask == null) {
			return sorry(getName() + " couldn't start because no calculator was obtained.");
		}

		addMenuItem( "Evaluator of Gene Support...", makeCommand("setSupportTask",  this));
		addMenuItem( "Color scale contrast...", makeCommand("contrastPower",  this));
		loadPreferences();
		return true;
	} 
	public void endJob(){
		for (int i = 0; i<extras.size(); i++){
			GeneSupportExtra extra = (GeneSupportExtra)extras.elementAt(i);
			extra.turnOff();
		}
		super.endJob();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("contrastPower".equalsIgnoreCase(tag)) 
			contrastPower = MesquiteDouble.fromString(content);

	}

	public String preparePreferencesForXML () {

		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "contrastPower", contrastPower);  

		return buffer.toString();
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("setSupportTask", supportTask);
		temp.addLine("contrastPower " + ParseUtil.tokenize(MesquiteDouble.toString(contrastPower)));
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of gene support", "[on or off]", commandName, "closeGeneSupport")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getPath() + "index.html", false);
			}

		else if (checker.compare(this.getClass(), "Sets the support evaluator", "[name of module]", commandName, "setSupportTask")) {
			GeneSupportEvaluator temp = (GeneSupportEvaluator)replaceEmployee(GeneSupportEvaluator.class, arguments, "Evaluator of gene support", supportTask);
			if (temp !=null){
				supportTask = temp;
				for (int i = 0; i<extras.size(); i++){
					GeneSupportExtra extra = (GeneSupportExtra)extras.elementAt(i);
					extra.resetLegend();
				}
				parametersChanged();
				return supportTask;
			}
		}
		else if (checker.compare(this.getClass(), "Sets contrast of color scale", "[number above 0]", commandName, "contrastPower")) {
			double d = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (!MesquiteDouble.isCombinable(d)){
				d = MesquiteDouble.queryDouble(containerOfModule(), "Contrast of color scale", 
						"Enter a number above 0 (1.0=linear, 2.0=default)", contrastPower);
				if (MesquiteDouble.isCombinable(d))
					storePreferences();
			}
			if (MesquiteDouble.isCombinable(d)){
				contrastPower = d;
				for (int i = 0; i<extras.size(); i++){
					GeneSupportExtra extra = (GeneSupportExtra)extras.elementAt(i);
					extra.update();
				}
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (MesquiteThread.isScripting())
			return;
		for (int i = 0; i<extras.size(); i++){
			GeneSupportExtra extra = (GeneSupportExtra)extras.elementAt(i);
			extra.update();
		}
	}
	GeneSupportRecord getValue(Tree tree, int node){
		return supportTask.getSupportValue(tree,node);
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		GeneSupportExtra newPj = new GeneSupportExtra(this, treeDisplay);
		extras.addElement(newPj);
		return newPj;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "(!) Show Gene Support";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows support by genes for clades or partitions." ;
	}

	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}

	@Override
	public void setTree(Tree tree) {
		// TODO Auto-generated method stub

	}



}

/* ======================================================================== */
class GeneSupportExtra extends TreeDisplayExtra   {
	ShowGeneSupport module;
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);
	TreeDisplayLegendSimpleText legend;
	String legendMessage = "";

	MesquiteTree myTree;
	public GeneSupportExtra (ShowGeneSupport ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		legend = new TreeDisplayLegendSimpleText(treeDisplay);
		legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);	

	}
	/* ................................................................................................................. */
	void resetLegend(){
		String s = null;
		s = "Gene support: " + module.supportTask.getName();
		if (!StringUtil.blank(legendMessage))
			s += "\n" + legendMessage;
		legend.setText(s);
		legend.checkSize();
		legend.repaint();
	}
	public void update(){
		response.setValue("");
		legendMessage = "";
		if (!module.supportTask.calculateGeneSupport(treeDisplay.getTree(), response)){
			//Debugg.errln("No support information: " + response);
			legendMessage = response.toString();
		}
		else legendMessage = response.toString();
		resetLegend();
		treeDisplay.repaint();
	}

	public boolean requestTraceMode(){
		return true;
	}

	/* Possible highlights
	 * If concordant is in minority, colour by how bad it is, i.e. how unequal compared to highest of two discordant
	 * If concordant is in majority
	 *  -- add spot to show how strongly in majority, i.e. how unequal compared to highest of two discordant, as long as p<0.1, e.g.
	 *  -- colour to show how unequal are two discordant
	 * 
	 * */
	ColorDistribution getColor(Tree tree, int node){
		GeneSupportRecord record = module.getValue(tree, node);
		if (!MesquiteDouble.isCombinable(record.value))
			return colorNeutral;
		else if (record.value == 0)
			return colorWhite;
		else if (record.colorCode == GeneSupportRecord.GREEN){
			float greenBrightness = (float)(0.9*(1-record.value) + record.value); 
			return new ColorDistribution(MesquiteColorTable.getGreenScale(record.value, 0, 1, false, module.contrastPower, greenBrightness)); //green
		}
		else if (record.colorCode == GeneSupportRecord.BLUE){
			Color color = MesquiteColorTable.getBlueScale(record.value, 0, 1, false, module.contrastPower);
			return new ColorDistribution(color);  //blue
		}
		else if (record.colorCode == GeneSupportRecord.RED){
			Color color = MesquiteColorTable.getRedScale(record.value, 0, 1, false, module.contrastPower);
			return new ColorDistribution(color);  //red
		}
		else {
			Color color = MesquiteColorTable.getGrayScale(record.value, 0, 1, false, module.contrastPower);
			return new ColorDistribution(color);  //red
		}
	}
	/*.................................................................................................................*/
	public void drawOnTreeRec(Tree tree, int node, Graphics g) {

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTreeRec(tree, d, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;

		//support inapplicable
		if (tree.getRoot() == node || tree.nodeIsTerminal(node) || 
				(tree.getRoot() == tree.motherOfNode(node) && 
				!tree.nodeIsPolytomous(tree.getRoot()) && 
				(tree.nodeIsTerminal(tree.previousSisterOfNode(node))||tree.nodeIsTerminal(tree.nextSisterOfNode(node))))){
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			
			return;
		}

		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, getColor(tree, node), g);			


	}

	MesquiteString response = new MesquiteString();
	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {

		drawOnTreeRec(tree, node, g);



	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		drawOnTree(tree, node, g);
	}
	public void cursorEnterBranch(Tree tree, int N, Graphics g){
		GeneSupportRecord record = module.getValue(tree, N);
		if (record == null)
			return;
		Debugg.errln(record.message);
		
	}

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		GeneSupportRecord record = module.getValue(tree, node);
		if (record == null)
			return null;
		return record.message;
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}

	public void turnOff() {
		removePanelPlease(legend);
		module.extras.removeElement(this);
		super.turnOff();
	}


	public void setTree(Tree tree) {
		response.setValue("");
		legendMessage = "";
		if (!module.supportTask.calculateGeneSupport(tree, response)){
			//Debugg.errln("No support information: " + response);
			legendMessage = response.toString();
		}
		else legendMessage = response.toString();
		resetLegend();
	}
}

