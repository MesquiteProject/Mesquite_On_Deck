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
import mesquite.soga.lib.SogaLegend;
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

	public TreeTool focusCladeTool, focusNodeTool, outgroupTool, excludeTool, hideTool, lockTool; //, highlightTool;
	protected NameReference outgroupNR, excludeNR, hiddenNR, focalCladeNR, focalNodeNR, lockedNR; //, highlightNR;

	public ArcToolOperator(ArcToolManager ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		outgroupNR = ArcUtils.outgroupNR; excludeNR = ArcUtils.excludeNR; lockedNR = ArcUtils.lockedNR; hiddenNR = ArcUtils.hiddenNR; focalCladeNR = ArcUtils.focalCladeNR; focalNodeNR = ArcUtils.focalNodeNR; //highlightNR = ArcUtils.highlightTipsNR;
		focusCladeTool = new TreeTool(this, "Introgression Survey: Focus on Clade", ownerModule.getPath(), "focalClade.gif", 1,1,"Focus on clade in introgression signal survey", "This tool sets the focal clade of introgression signal survey.");
		focusCladeTool.setTouchedCommand(new MesquiteCommand("toggleFocusClade",  this));
		focusCladeTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffClade",  this));
		focusNodeTool = new TreeTool(this, "Introgression Survey: Focus on Node", ownerModule.getPath(), "focalNode.gif", 1,1,"Focus on node in introgression signal survey", "This tool sets the focal node of introgression signal survey.");
		focusNodeTool.setTouchedCommand(new MesquiteCommand("toggleFocusNode",  this));
		focusNodeTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocusNodeViaTaxonName",  this));
		focusNodeTool.setTouchedFieldCommand(new MesquiteCommand("toggleFocusOffNode",  this));
		outgroupTool = new TreeTool(this, "Introgression Survey: Designate outgroup", ownerModule.getPath(), "outgroup.gif", 1,1,"Designate outgroups for introgression signal survey", "This tool designates taxa available as outgroups for introgression signal survey. ");
		outgroupTool.setTouchedTaxonCommand(new MesquiteCommand("touchOutgroupTaxon",  this));
		outgroupTool.setTouchedCommand(new MesquiteCommand("touchOutgroupNode",  this));
		excludeTool = new TreeTool(this, "Introgression Survey: Designate excluded", ownerModule.getPath(), "exclude.gif", 1,1,"Set excluded taxa for introgression signal survey", "This tool designates taxa or nodes as excluded for introgression signal survey. ");
		excludeTool.setTouchedTaxonCommand(new MesquiteCommand("touchExcludeTaxon",  this));
		excludeTool.setTouchedCommand(new MesquiteCommand("touchExcludeNode",  this));
		lockTool = new TreeTool(this, "Introgression Survey: Designate locked", ownerModule.getPath(), "lock.gif", 1,1,"Set locked nodes for introgression signal survey", "This tool designates taxa or nodes as locked for introgression signal survey. ");
		lockTool.setTouchedTaxonCommand(new MesquiteCommand("touchLockTaxon",  this));
		lockTool.setTouchedCommand(new MesquiteCommand("touchLockNode",  this));
		hideTool = new TreeTool(this, "Introgression Survey: Designate hidden", ownerModule.getPath(), "hide.gif", 1,1,"Hide taxon's signals for introgression signal survey", "This tool hides the display of introgression signals. ");
		hideTool.setTouchedTaxonCommand(new MesquiteCommand("touchHideTaxon",  this));
		hideTool.setTouchedCommand(new MesquiteCommand("touchHideNode",  this));
	/*	highlightTool = new TreeTool(this, "Introgression Survey: Designate highlighted", ownerModule.getPath(), "highlight.gif", 1,1,"Set highlighted taxa for introgression signal survey", "This tool designates taxa or nodes as highlighted for introgression signal survey. ");
		highlightTool.setTouchedTaxonCommand(new MesquiteCommand("touchHighlightTaxon",  this));
		highlightTool.setTouchedCommand(new MesquiteCommand("touchHighlightNode",  this));
		highlightTool.setTouchedFieldCommand(new MesquiteCommand("touchHighlightField",  this));*/
	}
	/*-----------------------------------------*/
	boolean anyFocalRespondLive(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.focalRespondsLive())
				return true;
		}
		return false;
	}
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
			if (client.permitFocalClade())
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
	boolean anyPermitFocalNodeAsInternal(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.permitFocalNodeAsInternal())
				return true;
		}
		return false;
	}
	boolean anyUseFocalNode(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.permitFocalNode())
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
			if (client.permitHidden())
				return true;
		}
		return false;
	}
	boolean anyUseLock(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesLock())
				return true;
		}
		return false;
	}
	boolean anyUseHighlights(){
		for (int i = 0; i<module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			if (client.usesHighlights())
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
			if (anyUseFocalNode()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusNodeTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusNodeTool);
			if (anyUseOutgroups()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(outgroupTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(outgroupTool);
			if (anyUseExclude()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(excludeTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(excludeTool);
			if (anyUseHidden()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(hideTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(hideTool);
			if (anyUseLock()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(lockTool);
			else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(lockTool);
			//if (anyUseHighlights()) ((MesquiteWindow)ownerModule.containerOfModule()).addTool(highlightTool);
			//else ((MesquiteWindow)ownerModule.containerOfModule()).removeTool(highlightTool);
		}

		if (module.clients.size() == 0) {
			MesquiteTool tool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
			if (tool == focusCladeTool || tool ==  focusNodeTool || tool ==  hideTool || tool ==   outgroupTool || tool ==   excludeTool)
				((MesquiteWindow)ownerModule.containerOfModule()).setGraphicsDefaultCursor();
		}

	}
	public void notifyDesignationChange(NameReference nr){
		notifyDesignationChange(nr, false);
	}

	public void notifyDesignationChange(NameReference nr, boolean live){
		for (int i= 0; i< module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			client.aboutToChange(nr, live); 
		}
		displayTree().notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		for (int i= 0; i< module.clients.size(); i++){
			ArcToolsClient client = (ArcToolsClient)module.clients.elementAt(i);
			client.changed(nr, live); 
		}
		treeDisplay.repaint();
	}

	MesquiteTree displayTree(){
		return (MesquiteTree)treeDisplay.getTree();
	}

	boolean okToShowFocus(MesquiteTree tree, int node){
		if (ArcUtils.isDesignatedNode(tree, node, outgroupNR) || ArcUtils.isDesignatedNode(tree, node, excludeNR))
			return false;
		else if (ArcUtils.allDesignatedTips((MesquiteTree)tree, node, outgroupNR) || ArcUtils.allDesignatedTips((MesquiteTree)tree, node, excludeNR))
			return false;
		return true;
	}
	protected int getSingleOutgroupNode(MesquiteTree tree){
		return ArcUtils.findSingleDesignatedNode(tree, outgroupNR);
	}
	protected int getFocalClade(MesquiteTree tree){
		return ArcUtils.findSingleDesignatedNode(tree, focalCladeNR);
	}
	protected int getFocalNode(MesquiteTree tree){
		return ArcUtils.findSingleDesignatedNode(tree, focalNodeNR);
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
		int cladeFocusNode =getFocalClade(displayTree());
		int nodeFocusNode = getFocalNode(displayTree());
		// vvvvvvvvvvvvvvvvvvvvvvvv  FOCAL CLADE vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv
		if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusClade")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (!okToShowFocus(displayTree(), nodeFound) || (!anyPermitFocalCladeAsTip()&& displayTree().nodeIsTerminal(nodeFound)))
				return null;
			if (nodeFound == cladeFocusNode){ //found cladeFocusNode itself, therefore turn off
				if (usingTempFocusClade)
					usingTempFocusClade = false;
				else
					ArcUtils.deDesignateAll(displayTree(), focalCladeNR);
			}
			else {
				ArcUtils.deDesignateAll(displayTree(), focalCladeNR);
				ArcUtils.designateNode(displayTree(), nodeFound, true, focalCladeNR);
			}
			notifyDesignationChange(focalCladeNR);

			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffClade")) {
			ArcUtils.deDesignateAll(displayTree(), focalCladeNR);
			notifyDesignationChange(focalCladeNR);
		}
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// vvvvvvvvvvvvvvvvvvvvvvvv  FOCAL NODE vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusNode")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;
			if (!okToShowFocus(displayTree(), nodeFound) || (!anyPermitFocalNodeAsInternal() && !treeDisplay.getTree().nodeIsTerminal(nodeFound)))
				return null;
			if (nodeFound == nodeFocusNode){
				if (usingTempFocusNode)
					usingTempFocusNode = false;
				else
					ArcUtils.deDesignateAll(displayTree(), focalNodeNR);
			}
			else {
				ArcUtils.deDesignateAll(displayTree(), focalNodeNR);
				ArcUtils.designateNode(displayTree(), nodeFound, true, focalNodeNR);
				usingTempFocusNode = false;
			}
			notifyDesignationChange(focalNodeNR);
			return null;

		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusNodeViaTaxonName")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(taxonFound))
				return null;
			int nodeFound = nodeOfTaxon(taxonFound);
			if (!okToShowFocus(displayTree(), nodeFound))
				return null;
			if (nodeFound == nodeFocusNode) {
				if (usingTempFocusNode)
					usingTempFocusNode = false;
				else
					ArcUtils.deDesignateAll(displayTree(), focalNodeNR);
			}
			else {
				ArcUtils.deDesignateAll(displayTree(), focalNodeNR);
				ArcUtils.designateNode(displayTree(), nodeFound, true, focalNodeNR);
				usingTempFocusNode = false;
			}
			notifyDesignationChange(focalNodeNR);
			return null;		
		}
		else if (checker.compare(this.getClass(), "Focus for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocusOffNode")) {
			ArcUtils.deDesignateAll(displayTree(), focalNodeNR);
			notifyDesignationChange(focalNodeNR);
		}
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// vvvvvvvvvvvvvvvvvvvvvvvv  OUTGROUP TAXA vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv
		else if (checker.compare(this.getClass(), "Available outgroups for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				ArcUtils.flipDesignationNode(displayTree(), nodeOfTaxon(taxonFound), outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Available outgroups for introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (displayTree().nodeIsTerminal(branchFound)){
				ArcUtils.designateNode(displayTree(), branchFound, !ArcUtils.isDesignatedNode(displayTree(), branchFound, outgroupNR), outgroupNR); //toggle outgroup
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
				ArcUtils.designateClade(displayTree(), branchFound, true, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be the available outgroups", "[node number]", commandName, "setCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.deDesignateAll(displayTree(), outgroupNR);
				ArcUtils.designateClade(displayTree(), branchFound, true, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from available outgroups", "[node number]", commandName, "removeCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				ArcUtils.designateClade(displayTree(), branchFound, false, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Includes taxa outside of clade to be among available outgroups", "[node number]", commandName, "addUnCladeToOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be the available outgroups. ", "[node number]", commandName, "setUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.deDesignateAll(displayTree(), outgroupNR);
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from available outgroups", "[node number]", commandName, "removeUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, true, outgroupNR);
				notifyDesignationChange(outgroupNR);
			}
		}

		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// vvvvvvvvvvvvvvvvvvvvvvvv  LOCKED NODES vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv
		else if (checker.compare(this.getClass(), "Locked in introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchLockTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				ArcUtils.flipDesignationNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), lockedNR);
				notifyDesignationChange(lockedNR);
			}
		}
		else if (checker.compare(this.getClass(), "Locked in introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchLockNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				if (displayTree().nodeIsTerminal(branchFound)){
					ArcUtils.flipDesignationNode(displayTree(), branchFound, lockedNR);
					notifyDesignationChange(lockedNR);
				}
				else {
					int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
					int y= MesquiteInteger.fromString(arguments, pos);
					MesquitePopup popup = new MesquitePopup(treeDisplay);
					if (displayTree().nodeIsInternal(branchFound))
						popup.addItem("Nodes in clade:", (MesquiteCommand)null, null);
					popup.addItem("Add to locked", new MesquiteCommand("addCladeToLocked", this), Integer.toString(branchFound));
					popup.addItem("Remove from locked", new MesquiteCommand("removeCladeAsLocked", this),  Integer.toString(branchFound));
					popup.addItem("-",  MesquiteCommand.nullCommand, null);
					if (displayTree().nodeIsInternal(branchFound))
						popup.addItem("Nodes outside of clade:", (MesquiteCommand)null, null);
					else
						popup.addItem("Nodes other than this one:", (MesquiteCommand)null, null);

					popup.addItem("Add to locked", new MesquiteCommand("addUnCladeToLocked", this), Integer.toString(branchFound));
					popup.addItem("Remove from locked", new MesquiteCommand("removeUnCladeAsLocked", this),  Integer.toString(branchFound));
					popup.showPopup(x, y);
				}
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa in clade among those locked", "[node number]", commandName, "addCladeToLocked")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateClade(displayTree(), branchFound, true, false, lockedNR);
				notifyDesignationChange(lockedNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those locked", "[node number]", commandName, "removeCladeAsLocked")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				ArcUtils.designateClade(displayTree(), branchFound, false,false,  lockedNR);
				notifyDesignationChange(lockedNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those locked", "[node number]", commandName, "addUnCladeToLocked")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, false, lockedNR);
				notifyDesignationChange(lockedNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those locked", "[node number]", commandName, "removeUnCladeAsLocked")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false,false,  lockedNR);
				notifyDesignationChange(lockedNR);
			}
		}
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// vvvvvvvvvvvvvvvvvvvvvvvv  EXCLUDED TAXA vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv

		else if (checker.compare(this.getClass(), "Excluded from for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				ArcUtils.flipDesignationNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Excluded from introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (displayTree().nodeIsTerminal(branchFound)){
				ArcUtils.designateNode(displayTree(), branchFound, !ArcUtils.isDesignatedNode(displayTree(), branchFound, excludeNR), excludeNR); //toggle outgroup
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
				ArcUtils.designateClade(displayTree(), branchFound, true, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those excluded", "[node number]", commandName, "setCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.deDesignateAll(displayTree(), excludeNR);
				ArcUtils.designateClade(displayTree(), branchFound, true, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those excluded", "[node number]", commandName, "removeCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				ArcUtils.designateClade(displayTree(), branchFound, false, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those excluded", "[node number]", commandName, "addUnCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those excluded. ", "[node number]", commandName, "setUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.deDesignateAll(displayTree(), excludeNR);
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those excluded", "[node number]", commandName, "removeUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, true, excludeNR);
				notifyDesignationChange(excludeNR);
			}
		}
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// vvvvvvvvvvvvvvvvvvvvvvvv  HIGHLIGHTED TAXA vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv
/*
		else if (checker.compare(this.getClass(), "Highlighted in introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHighlightTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				boolean shift = (arguments.contains("shift"));
				if (shift)
					ArcUtils.flipDesignationNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), highlightNR);
				else {
					boolean currentTouched = ArcUtils.isDesignatedNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), highlightNR);
					ArcUtils.deDesignateAll(displayTree(), highlightNR);
					ArcUtils.designateNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), !currentTouched, highlightNR);
				}
				notifyDesignationChange(highlightNR);
			}
		}
		else if (checker.compare(this.getClass(), "Highlighted in introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHighlightNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);

			if (MesquiteInteger.isCombinable(branchFound)){
				if (displayTree().nodeIsTerminal(branchFound)){
					int taxonFound = displayTree().taxonNumberOfNode(branchFound);
					boolean shift = (arguments.contains("shift"));
					if (shift)
						ArcUtils.flipDesignationNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), highlightNR);
					else {
						ArcUtils.deDesignateAll(displayTree(), highlightNR);
						ArcUtils.designateNode(displayTree(), displayTree().nodeOfTaxonNumber(taxonFound), true, highlightNR);
					}
				}
				else {
					MesquitePopup popup = new MesquitePopup(treeDisplay);
					if (displayTree().nodeIsInternal(branchFound))
						popup.addItem("Taxa in clade:", (MesquiteCommand)null, null);
					popup.addItem("Add to highlighted", new MesquiteCommand("addCladeToHighlighted", this), Integer.toString(branchFound));
					popup.addItem("Remove from highlighted", new MesquiteCommand("removeCladeAsHighlighted", this),  Integer.toString(branchFound));
					popup.addItem("-",  MesquiteCommand.nullCommand, null);
					if (displayTree().nodeIsInternal(branchFound))
						popup.addItem("Taxa outside of clade:", (MesquiteCommand)null, null);
					else
						popup.addItem("Taxa other than this one:", (MesquiteCommand)null, null);
					popup.addItem("Add to highlighted", new MesquiteCommand("addUnCladeToHighlighted", this), Integer.toString(branchFound));
					popup.addItem("Remove from highlighted", new MesquiteCommand("removeUnCladeAsHighlighted", this),  Integer.toString(branchFound));
					popup.showPopup(x, y);
				}
			}
		}
		else if (checker.compare(this.getClass(), "Touch field with highlight tool in introgression survey", "[x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHighlightField")) {
			if (ArcUtils.anyDesignatedNodes(displayTree(), highlightNR)){
				ArcUtils.deDesignateAll(displayTree(), highlightNR);
				notifyDesignationChange(highlightNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa in clade among those highlighted", "[node number]", commandName, "addCladeToHighlighted")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateClade(displayTree(), branchFound, true, true, highlightNR);
				notifyDesignationChange(highlightNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those highlighted", "[node number]", commandName, "removeCladeAsHighlighted")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				ArcUtils.designateClade(displayTree(), branchFound, false, true, highlightNR);
				notifyDesignationChange(highlightNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those highlighted", "[node number]", commandName, "addUnCladeToHighlighted")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, true, highlightNR);
				notifyDesignationChange(highlightNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those highlighted", "[node number]", commandName, "removeUnCladeAsHighlighted")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, true, highlightNR);
				notifyDesignationChange(highlightNR);
			}
		}*/
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// vvvvvvvvvvvvvvvvvvvvvvvv  HIDDEN TAXA vvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvvv
		else if (checker.compare(this.getClass(), "Hidden from for introgression survey", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				ArcUtils.flipDesignationNode(displayTree(), nodeOfTaxon(taxonFound), hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from display of introgression survey", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (displayTree().nodeIsTerminal(branchFound)){
				ArcUtils.designateNode(displayTree(), branchFound, !ArcUtils.isDesignatedNode(displayTree(), branchFound, hiddenNR), hiddenNR); //toggle outgroup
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
			if (MesquiteInteger.isCombinable(branchFound)){
				ArcUtils.designateClade(displayTree(), branchFound, true, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those hidden", "[node number]", commandName, "setCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.deDesignateAll(displayTree(), hiddenNR);
				ArcUtils.designateClade(displayTree(), branchFound, true, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those hidden", "[node number]", commandName, "removeCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				ArcUtils.designateClade(displayTree(), branchFound, false, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those hidden", "[node number]", commandName, "addUnCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those hidden. ", "[node number]", commandName, "setUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.deDesignateAll(displayTree(), hiddenNR);
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, true, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those hidden", "[node number]", commandName, "removeUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().getRoot() != branchFound){
				ArcUtils.designateUnClade(displayTree(), displayTree().getRoot(), branchFound, false, false, hiddenNR);
				notifyDesignationChange(hiddenNR);
			}
		}		
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		// ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
		else if (checker.compare(this.getClass(), "Sets focus node tool as window's current tool", null, commandName, "setFocusNodeToolAsCurrent")) {
			if (anyUseFocalNode()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusNodeTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets hide tool as window's current tool", null, commandName, "setHideToolAsCurrent")) {
			if (anyUseHidden()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(hideTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets lock tool as window's current tool", null, commandName, "setLockToolAsCurrent")) {
			if (anyUseLock()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(lockTool);
			return null;
		}
		/*else if (checker.compare(this.getClass(), "Sets highlight tool as window's current tool", null, commandName, "setHighlightToolAsCurrent")) {
			if (anyUseHighlights()) ((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(highlightTool);
			return null;
		}*/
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
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == focusNodeTool)
			temp.addLine("setFocusNodeToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == hideTool)
			temp.addLine("setHideToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == outgroupTool)
			temp.addLine("setOutgroupToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == excludeTool)
			temp.addLine("setExcludeToolAsCurrent");
		else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == lockTool)
			temp.addLine("setLockToolAsCurrent");
	//	else if (((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool() == highlightTool)
	//		temp.addLine("setHilightToolAsCurrent");

		return temp;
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
	public   void drawUnderTreeRec(MesquiteTree tree, int node, Graphics g, int cladeFocusNode, int nodeFocusNode) {
		if (tree.withinCollapsedClade(node))
			return;
		if (showCladeFocus && node == cladeFocusNode)
			ArcUtils.triangleAtNode(treeDisplay, cladeFocusNode, Color.orange, 2.5, g, true);

		if (showNodeFocus && node == nodeFocusNode)
			ArcUtils.spotAtNode(treeDisplay, nodeFocusNode, ColorDistribution.strongOrange, g, 0.7, 0, Color.red);

		//if (showHighlighted && ArcUtils.isDesignatedNode(tree, node, highlightNR)){
		//	ArcUtils.spotAtNode(treeDisplay, node, Color.cyan, g, 0.7, 0, Color.blue, 1.5F);
		//}
		if (tree.nodeIsTerminal(node)){
			if (showOutgroups && ArcUtils.isDesignatedNode(tree, node, outgroupNR)) 
				ArcUtils.spotAtNode(treeDisplay, node, colorViolet, g, 0.9, 0.677);
			if (showExcluded && ArcUtils.isDesignatedNode(tree, node, excludeNR)) 
				ArcUtils.XAtNode(treeDisplay, node, Color.black, g);
			if (showHidden && ArcUtils.isDesignatedNode(tree, node, hiddenNR)) 
				ArcUtils.spotAtNode(treeDisplay, node, Color.black, g, 0.6, 0.5);

		}
		if (showLocked && ArcUtils.isDesignatedNode(tree, node, lockedNR)) 
			ArcUtils.lockAtNode(treeDisplay, node, Color.black, g);
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			drawUnderTreeRec(tree, d, g, cladeFocusNode, nodeFocusNode);

	}
	boolean showOutgroups = false;
	boolean showExcluded = false;
	boolean showHidden = false;
	boolean showCladeFocus = false;
	boolean showNodeFocus = false;
	boolean showLocked = false;
	boolean showHighlighted = false;
	/*.................................................................................................................*/
	public   void drawUnderTree(Tree tree, int drawnRoot, Graphics g) {
		if (module.clients.size()<=0)
			return;
		int focalClade = getFocalClade((MesquiteTree)tree);
		int focalNode = getFocalNode((MesquiteTree)tree);
		showOutgroups = anyUseOutgroups();
		showExcluded = anyUseExclude();
		showHidden = anyUseHidden();
		showCladeFocus = anyUseFocalClade();
		showNodeFocus = anyUseFocalNode();
		showHighlighted = anyUseHighlights();
		showLocked = anyUseLock();
		drawUnderTreeRec((MesquiteTree)tree, drawnRoot, g, focalClade, focalNode);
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

	void cursorEnter(Tree tree, int N){
		if (!anyFocalRespondLive())
			return;
		MesquiteTool currentTool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
		if (currentTool == focusNodeTool){
			if (usingTempFocusNode && getFocalNode((MesquiteTree)tree)==N) //already here
				return;
			if (!usingTempFocusNode && getFocalNode((MesquiteTree)tree)>0) //set for a node
				return;
			if (!okToShowFocus((MesquiteTree)tree, N) || (!anyPermitFocalNodeAsInternal() && !tree.nodeIsTerminal(N)))
				return;

			ArcUtils.deDesignateAll((MesquiteTree)tree, focalNodeNR);
			ArcUtils.designateNode((MesquiteTree)tree, N, true, focalNodeNR);
			usingTempFocusNode = true;
			notifyDesignationChange(focalNodeNR, true);	
		}
		else if (currentTool == focusCladeTool){
			if (usingTempFocusClade && getFocalClade((MesquiteTree)tree)==N) //already here
				return;
			if (!usingTempFocusClade && getFocalClade((MesquiteTree)tree)>0)  //set for a clade
				return;
			if (!okToShowFocus((MesquiteTree)tree, N) || (!anyPermitFocalCladeAsTip() && tree.nodeIsTerminal(N)))
				return;

			ArcUtils.deDesignateAll((MesquiteTree)tree, focalCladeNR);
			ArcUtils.designateNode((MesquiteTree)tree, N, true, focalCladeNR);
			usingTempFocusClade = true;
			notifyDesignationChange(focalCladeNR, true);	
		}
	}
	void cursorExit(Tree tree){
		if (!anyFocalRespondLive())
			return;
		MesquiteTool currentTool = ((MesquiteWindow)ownerModule.containerOfModule()).getCurrentTool();
		if (currentTool == focusNodeTool){
			if (!usingTempFocusNode)
				return;

			ArcUtils.deDesignateAll(displayTree(), focalNodeNR);
			usingTempFocusNode = false;
			notifyDesignationChange(focalNodeNR, true);
		}
		else if (currentTool == focusCladeTool){
			if (!usingTempFocusClade)
				return;

			ArcUtils.deDesignateAll(displayTree(), focalCladeNR);
			usingTempFocusClade = false;
			notifyDesignationChange(focalCladeNR, true);
		}
	}

	boolean usingTempFocusNode = false;
	boolean usingTempFocusClade = false;
	public void cursorEnterBranch(Tree tree, int N, Graphics g) {

		cursorEnter(tree, N);
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g) {
		cursorExit(tree);
	}
	/**to inform TreeDisplayExtra that cursor has just moved OUTSIDE of taxa or branches*/
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		cursorExit(tree);
	}
	/**to inform TreeDisplayExtra that cursor has just entered name of terminal taxon M*/
	public void cursorEnterTaxon(Tree tree, int M, Graphics g){
		cursorEnter(tree, tree.nodeOfTaxonNumber(M));
	}
	/**to inform TreeDisplayExtra that cursor has just exited name of terminal taxon M*/
	public void cursorExitTaxon(Tree tree, int M, Graphics g){
		cursorExit(tree);
	}

	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return true;
	}

}

