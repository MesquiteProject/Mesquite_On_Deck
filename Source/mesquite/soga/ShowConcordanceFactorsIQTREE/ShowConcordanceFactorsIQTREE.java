/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ShowConcordanceFactorsIQTREE;
/*~~  */

import java.util.*;

import org.apache.commons.math3.stat.inference.ChiSquareTest;

import java.awt.*;
import java.awt.image.*;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.MesquiteColorTable;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.soga.lib.Quartet;

/* ======================================================================== */
public class ShowConcordanceFactorsIQTREE extends TreeWindowAssistantSGA { //SHOULD BE ONE TREE ONLY
	
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule(){
		return false;
	}
	/*@@@@@@@@@@@@@@@@@@@@@@@*/
	public Vector extras;
	NameReference sCFnr = NameReference.getNameReference("sCF");
	NameReference gCFnr = NameReference.getNameReference("gCF");
	NameReference gDF1nr =  NameReference.getNameReference("gDF1_N");
	NameReference gDF2nr = NameReference.getNameReference("gDF2_N");
	NameReference gDFPnr = NameReference.getNameReference("gDFP_N");
	NameReference gNnr = NameReference.getNameReference("gN");

	// OPTIONS OF WHAT TO SHOW
	static int SHOWsCF = 0;
	static int SHOWgCF = 1;
	static int SHOWgDF = 2;
	StringArray showOptions;
	int whatToShow = 0;
	MesquiteString optionShown = new MesquiteString();
	
	double contrastPower = 2.0;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		extras = new Vector();
		showOptions = new StringArray(3);
		showOptions.setValue(0, "Site Concordance Factor (sCF)");
		showOptions.setValue(1, "Gene Concordance Factor (gCF)");
		showOptions.setValue(2, "Discordance Asymmetry (gDFs)");
		makeMenu("Concordance");
		MesquiteSubmenuSpec mss = addSubmenu(null, "Show", new MesquiteCommand("setShow", this));
		mss.setList(showOptions);
		mss.setSelected(optionShown);
		optionShown.setValue(showOptions.getValue(whatToShow));
		addMenuItem( "Color scale contrast...", makeCommand("contrastPower",  this));
		addMenuItem( "Close Show Concordance", makeCommand("closeConcordance",  this));
		loadPreferences();
		return true;
	} 
	public void endJob(){
		for (int i = 0; i<extras.size(); i++){
			ConcordanceExtra extra = (ConcordanceExtra)extras.elementAt(i);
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
		temp.addLine("setShow " + ParseUtil.tokenize(optionShown.getValue()));
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of concordance factors", "[on or off]", commandName, "closeConcordance")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Sets option of what to show", "[item number]", commandName, "setShow")) {
			String option = ParseUtil.getFirstToken(arguments, new MesquiteInteger(0));
			int which = showOptions.indexOf(option);
			if (MesquiteInteger.isCombinable(which)){
				whatToShow = which;
				optionShown.setValue(option);
				for (int i = 0; i<extras.size(); i++){
					ConcordanceExtra extra = (ConcordanceExtra)extras.elementAt(i);
					extra.update();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets option of what to show", "[item number]", commandName, "contrastPower")) {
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
					ConcordanceExtra extra = (ConcordanceExtra)extras.elementAt(i);
					extra.update();
				}
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	public double getSiteConcordanceFactor(Tree tree, int node){
		return tree.getAssociatedDouble(sCFnr, node);
	}
	public double getGeneConcordanceFactor(Tree tree, int node){
		return tree.getAssociatedDouble(gCFnr, node);
	}
	public long getDiscordantCountLeft(Tree tree, int node){
		return tree.getAssociatedLong(gDF1nr, node);
	}
	public long getDiscordantCountRight(Tree tree, int node){
		return tree.getAssociatedLong(gDF2nr, node);
	}
	public long getConcordantCount(Tree tree, int node){
		long left = getDiscordantCountLeft(tree, node);
		long right = getDiscordantCountRight(tree, node);
		long poly = tree.getAssociatedLong(gDFPnr, node);
		long total = getTotalDecisiveCount(tree, node);
		if (MesquiteLong.isCombinable(total) && MesquiteLong.isCombinable(left) && MesquiteLong.isCombinable(right) && MesquiteLong.isCombinable(poly))
			return total - left - right - poly;
		return MesquiteLong.unassigned;
	}
	public long getTotalDecisiveCount(Tree tree, int node){
		return tree.getAssociatedLong(gNnr, node);
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		ConcordanceExtra newPj = new ConcordanceExtra(this, treeDisplay);
		extras.addElement(newPj);
		return newPj;
	}

	/*.................................................................................................................*/
	public String getName() {
		return "Show Concordance Factors from IQ-TREE";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows gene concordance factors from IQ-TREE on the tree." ;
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
class ConcordanceExtra extends TreeDisplayExtra   {
	ShowConcordanceFactorsIQTREE module;
	ColorDistribution colorYes = new ColorDistribution(Color.green);
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);

	MesquiteTree myTree;
	public ConcordanceExtra (ShowConcordanceFactorsIQTREE ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;

	}
	public void update(){
		treeDisplay.repaint();
	}
	double[] expEqual = new double[]{0.5, 0.5};
	ChiSquareTest chi2 = new ChiSquareTest();

	double chiSqEqualFreq(long[] obs){
		return chi2.chiSquareTest(expEqual, obs);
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

		if (module.whatToShow == module.SHOWsCF){
			double sCF = module.getSiteConcordanceFactor(tree,node);
			if (MesquiteDouble.isCombinable(sCF)){

				double scCFF = 1.5*((sCF/100.0)-0.33);
				Color color = MesquiteColorTable.getBlueScale(scCFF, 0, 1, false, module.contrastPower);
				return new ColorDistribution(color);  //blue

				/*else {
					float scCFF = (float)(1.0 -Math.pow((sCF/100.0)-0.33, power));
				if (scCFF < 0F)
					scCFF = 0F;
				else if (scCFF > 1F)
					scCFF = 1F;
				//Debugg.errln("scCFF " + scCFF);
			return new ColorDistribution(new Color(scCFF, scCFF, 1.0F));  //blue
				}*/
			}
			
		}
		else if (module.whatToShow == module.SHOWgCF){
			double gCF = module.getGeneConcordanceFactor(tree,node);
			if (MesquiteDouble.isCombinable(gCF)){
				double gcCFF = gCF/100.0;
				Color color = MesquiteColorTable.getBlueScale(gcCFF, 0, 1, false, module.contrastPower);
				return new ColorDistribution(color);  //blue
			}
			
		}
		else {
			long gLeft = module.getDiscordantCountLeft(tree,node);
			long gRight = module.getDiscordantCountRight(tree,node);
			long gN = module.getTotalDecisiveCount(tree,node);
			//System.err.println("@n " + node + " gLeft " + gLeft + " gRight " + gRight + " gTotal " + gN);
			if (!MesquiteLong.isCombinable(gLeft) || !MesquiteLong.isCombinable(gLeft) || !MesquiteLong.isCombinable(gN)){
				return colorNeutral;
			}

			float ch2pDiscordantUnequal = 1.0F;  //highlight these if unequal (suggests introgression)
			if (gLeft>0 || gRight>0){
				if (gLeft == gRight)
					return colorWhite;
				ch2pDiscordantUnequal = (float)chiSqEqualFreq(new long[]{gLeft, gRight});
				//System.err.println("@n " + node + " p " + ch2pDiscordantUnequal +  " gLeft " + gLeft + " gRight " + gRight);
				double whiteCutoff = 0.3;
				if (ch2pDiscordantUnequal>whiteCutoff)
					return colorWhite;

				float scaled = (float)(1.0F - Math.pow((whiteCutoff-ch2pDiscordantUnequal)/whiteCutoff, 2));
				if (gRight>gLeft){  //
					//	System.err.println("@n " + node + " p " + ch2pDiscordantUnequal + " bscaled " + scaled + " gLeft " + gLeft + " gRight " + gRight);
					//return new ColorDistribution(new Color(0.86F, 0.86F, 1.0F));  //blue
					return new ColorDistribution(MesquiteColorTable.getBlueScale(scaled, 0, 1, false, module.contrastPower));  //blue
				}
				else {
					float greenBrightness = 0.9F*(1-scaled) + scaled; 
					//	System.err.println("@n " + node + " p " + ch2pDiscordantUnequal + " gscaled " + scaled + " gLeft " + gLeft + " gRight " + gRight);
					//return new ColorDistribution(new Color(scaled, greenBrightness, scaled)); //green
					return new ColorDistribution(MesquiteColorTable.getGreenScale(scaled, 0, 1, false, module.contrastPower, greenBrightness)); //green
				}
			}
		}
		return colorNeutral;
	}

	/*.................................................................................................................*/
	public void drawOnTree(Tree tree, int node, Graphics g) {

		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTree(tree, d, g);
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
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {
		drawOnTree(tree, node, g);
	}

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		return null;
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}

	public void turnOff() {
		module.extras.removeElement(this);
		super.turnOff();
	}


	public void setTree(Tree tree) {
	}
}

