/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ArcToolManager;

import java.awt.Color;
import java.awt.Graphics;
import java.util.Vector;

import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Commandable;
import mesquite.lib.Debugg;
import mesquite.lib.EmployeeNeed;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.Parser;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.TreeDisplayAssistantI;
import mesquite.lib.duties.TreeUtility;
import mesquite.lib.duties.TreeWindowAssistantI;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.lib.ArcLegend;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;

//new 1.04
/* ======================================================================== */
public class ArcToolManager extends TreeDisplayAssistantI {
	ArcToolOperator operator;
	Vector clients = new Vector();

	public String getName() {
		return "Arc Tool Manager";
	}

	public String getExplanation() {
		return "Coordinates tools for introgression surveys" ;
	}
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		return true;
	}
	/* ................................................................................................................. */
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {  //ONE ONLY
		operator = new ArcToolOperator(this, treeDisplay);
		return operator; //operator;
	}

	public boolean isSubstantive(){
		return false;
	}
	
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "widthContrast", widthContrast);  
		StringUtil.appendXMLTag(buffer, 2, "colorContrast", colorContrast);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("widthContrast".equalsIgnoreCase(tag))
			widthContrast = MesquiteInteger.fromString(content);
		if ("colorContrast".equalsIgnoreCase(tag))
			colorContrast = MesquiteInteger.fromString(content);
	}

	public int widthContrast = 2;
	public int colorContrast = 1;
	public int getDefaultWidthContrast(){
		return widthContrast;
	}
	public int getDefaultColorContrast(){
		return colorContrast;
	}
	public void storeContrastPreferences(int widthContrast, int colorContrast){
		this.widthContrast = widthContrast;
		this.colorContrast = colorContrast;
		storePreferences();
	}

	public void registerToListen(ArcToolsClient listener){
		int numBefore = clients.size();
		clients.addElement(listener);
		operator.resetTools();
		}
	public void deregisterToListen(ArcToolsClient listener){
		clients.removeElement(listener);
		operator.resetTools();
	}

	/*.................................................................................................................*/
	public   void setTree(Tree tree) {
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		if (operator != null){
			temp.addLine("getOperator");
			temp.addLine("tell It");
			Snapshot opSnap = operator.getSnapshot(file);
			temp.incorporate(opSnap, true);
			temp.addLine("endTell");
		}
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Returns the operator", "[]", commandName, "getOperator")) {
			return operator;
		}
		else
			return  super.doCommand(commandName, arguments, checker);
	}
	/*.................................................................................................................*/

}
class ArcToolOperator extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, Commandable   {
	ArcToolManager module;

	public TreeTool focusCladeTool, focusTipTool, outgroupTool, excludeTool, hideTool;
	protected NameReference outgroupNR, excludeNR, hiddenNR, focalCladeNR, focalTipNR;

	public ArcToolOperator(ArcToolManager ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		outgroupNR = ArcUtils.outgroupNR; excludeNR = ArcUtils.excludeNR; hiddenNR = ArcUtils.hiddenNR; focalCladeNR = ArcUtils.focalCladeNR; focalTipNR = ArcUtils.focalTipNR;
		focusCladeTool = new TreeTool(this, "Introgression Survey: Focus on Clade", ownerModule.getPath(), "focalClade.gif", 1,1,"Focus on clade in introgression signal survey", "This tool sets the focal clade of introgression signal survey.");
		focusCladeTool.setTouchedCommand(new MesquiteCommand("toggleFocusClade",  this));
		focusCladeTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffClade",  this));
		focusTipTool = new TreeTool(this, "Introgression Survey: Focus on Tip", ownerModule.getPath(), "focalTip.gif", 1,1,"Focus on tip in introgression signal survey", "This tool sets the focal tip of introgression signal survey.");
		focusTipTool.setTouchedCommand(new MesquiteCommand("toggleFocusTip",  this));
		focusTipTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocusTaxonTip",  this));
		focusTipTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffTip",  this));
		outgroupTool = new TreeTool(this, "Introgression Survey: Designate outgroup", ownerModule.getPath(), "outgroup.gif", 1,1,"Designate outgroups for introgression signal survey", "This tool designates taxa available as outgroups for introgression signal survey. ");
		outgroupTool.setTouchedTaxonCommand(new MesquiteCommand("touchOutgroupTaxon",  this));
		outgroupTool.setTouchedCommand(new MesquiteCommand("touchOutgroupNode",  this));
		excludeTool = new TreeTool(this, "Introgression Survey: Designate excluded", ownerModule.getPath(), "exclude.gif", 1,1,"Set excluded taxa for introgression signal survey", "This tool designates taxa available as excluded for introgression signal survey. ");
		excludeTool.setTouchedTaxonCommand(new MesquiteCommand("touchExcludeTaxon",  this));
		excludeTool.setTouchedCommand(new MesquiteCommand("touchExcludeNode",  this));
		hideTool = new TreeTool(this, "Introgression Survey: Designate hidden", ownerModule.getPath(), "hide.gif", 1,1,"Hide taxon's signals for introgression signal survey", "This tool hides the display of introgression signals. ");
		hideTool.setTouchedTaxonCommand(new MesquiteCommand("touchHideTaxon",  this));
		hideTool.setTouchedCommand(new MesquiteCommand("touchHideNode",  this));
	}
	/*-----------------------------------------*/
	boolean anyUseExclude(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesExcluded())
				return true;
		}
		return false;
	}
	boolean anyUseFocalClade(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesFocalClade())
				return true;
		}
		return false;
	}
	boolean anyPermitFocalCladeAsTip(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.permitFocalCladeAsTip())
				return true;
		}
		return false;
	}
	boolean anyUseFocalTip(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesFocalTip())
				return true;
		}
		return false;
	}
	boolean anyUseOutgroups(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesOutgroups())
				return true;
		}
		return false;
	}
	boolean anyUseHidden(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesHidden())
				return true;
		}
		return false;
	}

	public void resetTools(){
		if (ownerModule == null){
			return;
		}
		if (ownerModule.containerOfModule() instanceof MesquiteWindow) {
			if (anyUseFocalClade()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusCladeTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusCladeTool);
			if (anyUseFocalTip()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusTipTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusTipTool);
			if (anyUseOutgroups()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(outgroupTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(outgroupTool);
			if (anyUseExclude()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(excludeTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(excludeTool);
			if (anyUseHidden()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(hideTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(hideTool);
		}

		if (module.clients.size() == 0) {
			MesquiteTool tool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
			if (tool == focusCladeTool || tool ==  focusTipTool || tool ==  hideTool || tool ==   outgroupTool || tool ==   excludeTool)
				((MesquiteWindow)ownerModule.containerOfModule()).setGraphicsDefaultCursor();
		}

	}
	public void notifyDesignationChange(NameReference nr){
		for (int i= 0; i< module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			client.aboutToChange(nr); 
		}
		displayTree().notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		for (int i= 0; i< module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			client.changed(nr); 
		}
		treeDisplay.repaint();
	}

	MesquiteTree displayTree(){
		return (MesquiteTree)treeDisplay.getTree();
	}

	protected boolean okToShowFocus(Tree tree, int node){
		if (isDesignatedNode(node, outgroupNR) || isDesignatedNode(node, excludeNR))
			return false;
		else if (allDesignated((MesquiteTree)tree, node, outgroupNR) || allDesignated((MesquiteTree)tree, node, excludeNR))
			return false;
		return false;
	}
	protected int getOutgroupNode(){
		return findDesignatedNode(outgroupNR);
	}
	protected int getFocalClade(){
		return findDesignatedNode(focalCladeNR);
	}
	protected int getFocalTip(){
		return findDesignatedNode(focalTipNR);
	}
	protected int taxonOfNode(int node){
		return treeDisplay.getTree().taxonNumberOfNode(node);
	}
	protected int nodeOfTaxon(int taxon){
		return treeDisplay.getTree().nodeOfTaxonNumber(taxon);
	}

	MesquiteInteger pos = new MesquiteInteger();
	protected Parser parser = new Parser();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		int cladeFocusNode =getFocalClade();
		int tipFocusNode = getFocalTip();
		if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusClade")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (okToShowFocus(displayTree(), nodeFound) || (!anyPermitFocalCladeAsTip()&& displayTree().nodeIsTerminal(nodeFound)))
				return null;
			if (nodeFound == cladeFocusNode) //find cladeFocusNode myself
				deDesignateAll(focalCladeNR);
			else {
				deDesignateAll(focalCladeNR);
				designateNode(nodeFound, true, focalCladeNR);
			}
			notifyDesignationChange(focalCladeNR);

			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffClade")) {
			deDesignateAll(focalCladeNR);
			notifyDesignationChange(focalCladeNR);
		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusTip")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (okToShowFocus(displayTree(), nodeFound) || !treeDisplay.getTree().nodeIsTerminal(nodeFound))
				return null;
			if (nodeFound == tipFocusNode)
				deDesignateAll(focalTipNR);
			else {
				deDesignateAll(focalTipNR);
				designateNode(nodeFound, true, focalTipNR);
			}
			notifyDesignationChange(focalTipNR);
			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusTaxonTip")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(taxonFound))
				return null;
			int nodeFound = nodeOfTaxon(taxonFound);
			if (okToShowFocus(displayTree(), nodeFound) || !treeDisplay.getTree().nodeIsTerminal(nodeFound))
				return null;
			if (nodeFound == tipFocusNode)
				deDesignateAll(focalTipNR);
			else {
				deDesignateAll(focalTipNR);
				designateNode(nodeFound, true, focalTipNR);
			}
			notifyDesignationChange(focalTipNR);
			return null;		
		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffTip")) {
			deDesignateAll(focalTipNR);
			notifyDesignationChange(focalTipNR);
		}
		else if (checker.compare(this.getClass(), "Available outgroups for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Available outgroups for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (displayTree().nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, outgroupNR), outgroupNR); //toggle outgroup
				notifyDesignationChange(outgroupNR);
			}
			else {
				MesquitePopup popup = new MesquitePopup(treeDisplay);
				popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to available outgroups", new MesquiteCommand("addCladeToOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Set as available outgroups", new MesquiteCommand("setCladeAsOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Remove from available outgroups", new MesquiteCommand("removeCladeAsOutgroups", this),  Integer.toString(branchFound));
				popup.addItem("-",  MesquiteCommand.nullCommand, null);
				popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to available outgroups", new MesquiteCommand("addUnCladeToOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Set as available outgroups", new MesquiteCommand("setUnCladeAsOutgroups", this), Integer.toString(branchFound));
				popup.addItem("Remove from available outgroups", new MesquiteCommand("removeUnCladeAsOutgroups", this),  Integer.toString(branchFound));
				popup.showPopup(x, y);
			}
		}
		else if (checker.compare(this.getClass(), "Includes taxa in clade among available outgroups", "[node number]", commandName, "addCladeToOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateClade(displayTree(), branchFound, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be the available outgroups", "[node number]", commandName, "setCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				deDesignateAll(outgroupNR);
				designateClade(displayTree(), branchFound, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from available outgroups", "[node number]", commandName, "removeCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateClade(displayTree(), branchFound, false, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Includes taxa outside of clade to be among available outgroups", "[node number]", commandName, "addUnCladeToOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be the available outgroups. ", "[node number]", commandName, "setUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				deDesignateAll(outgroupNR);
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from available outgroups", "[node number]", commandName, "removeUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}

		else if (checker.compare(this.getClass(), "Excluded from for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(displayTree().nodeOfTaxonNumber(taxonFound), excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Excluded from introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (displayTree().nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, excludeNR), excludeNR); //toggle outgroup
				notifyDesignationChange(excludeNR);
			}
			else {
				MesquitePopup popup = new MesquitePopup(treeDisplay);
				popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to excluded", new MesquiteCommand("addCladeToExcluded", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be excluded", new MesquiteCommand("setCladeAsExcluded", this), Integer.toString(branchFound));
				popup.addItem("Remove from excluded", new MesquiteCommand("removeCladeAsExcluded", this),  Integer.toString(branchFound));
				popup.addItem("-",  MesquiteCommand.nullCommand, null);
				popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to excluded", new MesquiteCommand("addUnCladeToExcluded", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be excluded", new MesquiteCommand("setUnCladeAsExcluded", this), Integer.toString(branchFound));
				popup.addItem("Remove from excluded", new MesquiteCommand("removeUnCladeAsExcluded", this),  Integer.toString(branchFound));
				popup.showPopup(x, y);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa in clade among those excluded", "[node number]", commandName, "addCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateClade(displayTree(), branchFound, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those excluded", "[node number]", commandName, "setCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateClade(displayTree(), branchFound, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those excluded", "[node number]", commandName, "removeCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateClade(displayTree(), branchFound, false, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those excluded", "[node number]", commandName, "addUnCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those excluded. ", "[node number]", commandName, "setUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those excluded", "[node number]", commandName, "removeUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from display of introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (displayTree().nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, hiddenNR), hiddenNR); //toggle outgroup
				notifyDesignationChange(hiddenNR);
			}
			else {
				MesquitePopup popup = new MesquitePopup(treeDisplay);
				popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to hidden", new MesquiteCommand("addCladeToHidden", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be hidden", new MesquiteCommand("setCladeAsHidden", this), Integer.toString(branchFound));
				popup.addItem("Remove from hidden", new MesquiteCommand("removeCladeAsHidden", this),  Integer.toString(branchFound));
				popup.addItem("-",  MesquiteCommand.nullCommand, null);
				popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
				popup.addItem("Add to hidden", new MesquiteCommand("addUnCladeToHidden", this), Integer.toString(branchFound));
				popup.addItem("Set as the taxa to be hidden", new MesquiteCommand("setUnCladeAsHidden", this), Integer.toString(branchFound));
				popup.addItem("Remove from hidden", new MesquiteCommand("removeUnCladeAsHidden", this),  Integer.toString(branchFound));
				popup.showPopup(x, y);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa in clade among those hidden", "[node number]", commandName, "addCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateClade(displayTree(), branchFound, true, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those hidden", "[node number]", commandName, "setCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateClade(displayTree(), branchFound, true, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those hidden", "[node number]", commandName, "removeCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateClade(displayTree(), branchFound, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those hidden", "[node number]", commandName, "addUnCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those hidden. ", "[node number]", commandName, "setUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those hidden", "[node number]", commandName, "removeUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}		
		else if (checker.compare(this.getClass(), "Sets focus tip tool as window's current tool", null, commandName, "setFocusTipToolAsCurrent")) {
			if (anyUseFocalTip()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusTipTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets hide tool as window's current tool", null, commandName, "setHideToolAsCurrent")) {
			if (anyUseHidden()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(hideTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets focus clade tool as window's current tool", null, commandName, "setFocusToolAsCurrent")) {
			if (anyUseFocalClade()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusCladeTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets outgroup tool as window's current tool", null, commandName, "setOutgroupToolAsCurrent")) {
			if (anyUseOutgroups()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(outgroupTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets exclude tool as window's current tool", null, commandName, "setExcludeToolAsCurrent")) {
			if (anyUseExclude()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(excludeTool);
			return null;
		}


		return null;
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == focusCladeTool)
			temp.addLine("setFocusToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == focusTipTool)
			temp.addLine("setFocusTipToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == hideTool)
			temp.addLine("setHideToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == outgroupTool)
			temp.addLine("setOutgroupToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == excludeTool)
			temp.addLine("setExcludeToolAsCurrent");

		return temp;
	}

	protected boolean isDesignatedNode(int node, NameReference nr){
		if (node<=0)
			return false;
		if (displayTree().getAssociatedBits(nr) == null)
			return false;
		return displayTree().getAssociatedBit(nr, node);
	}

	protected boolean anyDesignatedRec(MesquiteTree tree, int node, NameReference nr){
		if (isDesignatedNode(node, nr))
			return true;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			if (anyDesignatedRec(tree, d, nr))
				return true;
		}
		return false;
	}
	protected boolean anyDesignatedNodes(NameReference nr){
		if (displayTree() == null)
			return false;
		if (displayTree().getAssociatedBits(nr) == null)
			return false;
		return anyDesignatedRec(displayTree(), displayTree().getRoot(), nr);
	}


	protected int findDesignatedRec(MesquiteTree tree, int node, NameReference nr){
		if (isDesignatedNode(node, nr))
			return node;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			int des = findDesignatedRec(tree, d, nr);
			if (des>=0)
				return des;
		}
		return -1;
	}
	protected int findDesignatedNode(NameReference nr){
		if (displayTree() == null)
			return -1;
		if (displayTree().getAssociatedBits(nr) == null)
			return -1;
		return findDesignatedRec(displayTree(), displayTree().getRoot(), nr);
	}
	protected void flipDesignationNode(int node, NameReference nr){

		boolean emphasized = isDesignatedNode(node, nr);
		designateNode(node, !emphasized, nr);
	}
	protected void designateNode(int node, boolean designate, NameReference nr){
		displayTree().setAssociatedBit(nr, node, designate);
	}
	protected void deDesignateAll(NameReference nr){
		Bits b = displayTree().getAssociatedBits(nr);
		if (b != null)
			b.clearAllBits();
	}
	/*-----------------------------------------*/
	/** Designates or dedesignates all nodes in the clade */
	protected  void designateClade(MesquiteTree tree, int node, boolean select, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			designateNode(node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			designateClade(tree, d, select, nr);
		}
	}
	/*-----------------------------------------*/
	/** Selects or deselects all nodes outside the clade */
	protected  void designateUnClade(MesquiteTree tree, int node, int targetNode, boolean select, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			designateNode(node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (d != targetNode)
				designateUnClade(tree, d, targetNode, select, nr);
		}
	}
	/*-----------------------------------------*/
	/** Returns whether all nodes in clade selected */
	protected  boolean allDesignated(MesquiteTree tree, int node, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			return (isDesignatedNode(node, nr));
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (!allDesignated(tree, d, nr))
				return false;
		}
		return true;
	}
	/*-----------------------------------------*/
	/** Returns whether all nodes in clade selected */
	protected  boolean allDesignatedBelow(MesquiteTree tree, int node, int targetNode, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			return (isDesignatedNode(node, nr));
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (d != targetNode){
				if (!allDesignatedBelow(tree, d, targetNode, nr))
					return false;
			}
		}
		return true;
	}



	/*-----------------------------------------*/
	public void turnOff() {
		//if (parallelizer != null)
		//	parallelizer.shutDown();
		module.clients.removeAllElements();
		resetTools();
		super.turnOff();
	}

	/*.................................................................................................................*/
	protected Color colorViolet = ColorDistribution.colorFromHex("#a540ff");  //"#8d02f9"
	public   void drawUnderTreeRec(Tree tree, int node, Graphics g, int cladeFocusNode, int tipFocusNode) {
		if (tree.withinCollapsedClade(node))
			return;
		if (showCladeFocus && node == cladeFocusNode)
			ArcUtils.spotAtNode(treeDisplay, cladeFocusNode, Color.orange, g, 0.7);

		if (showTipFocus && node == tipFocusNode)
			ArcUtils.spotAtNode(treeDisplay, tipFocusNode, Color.cyan, g, 0.7);

		if (tree.nodeIsTerminal(node)){
			if (showOutgroups && isDesignatedNode(node, outgroupNR)) 
				ArcUtils.spotAtNode(treeDisplay, node, colorViolet, g, 0.9, 0.677);
			if (showExcluded && isDesignatedNode(node, excludeNR)) 
				ArcUtils.XAtNode(treeDisplay, node, Color.black, g);
			if (showHidden && isDesignatedNode(node, hiddenNR)) 
				ArcUtils.spotAtNode(treeDisplay, node, Color.black, g, 0.6, 0.5);

		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			drawUnderTreeRec(tree, d, g, cladeFocusNode, tipFocusNode);

	}
	boolean showOutgroups = false;
	boolean showExcluded = false;
	boolean showHidden = false;
	boolean showCladeFocus = false;
	boolean showTipFocus = false;
	/*.................................................................................................................*/
	public   void drawUnderTree(Tree tree, int drawnRoot, Graphics g) {
		if (module.clients.size()<=0)
			return;
		int focalClade = getFocalClade();
		int focalTip = getFocalTip();
		showOutgroups = anyUseOutgroups();
		showExcluded = anyUseExclude();
		showHidden = anyUseHidden();
		showCladeFocus = anyUseFocalClade();
		showTipFocus = anyUseFocalTip();
		drawUnderTreeRec(tree, drawnRoot, g, focalClade, focalTip);
	}
	public void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
		drawUnderTree(tree, drawnRoot, g);
	}

	public void setTree(Tree tree) {
	}

	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
	}

	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
	}

	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return true;
	}

}

