/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DAFTSurvey;
/*~~  */

import java.applet.*;


import java.util.*;

import org.apache.commons.math3.distribution.NormalDistribution;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;

import mesquite.categ.lib.CategoricalState;
import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.soga.DAFTRunner.DAFTRunner;
import mesquite.soga.lib.ArcOperator;
import mesquite.soga.lib.ArcQuartetRecord;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.DAFTResult;

/*======================================================================== */
/* TODO:
1. Once nodes can be labelled, then process as before.
2. Also Go straight to direction and read final results?
 * */
public class DAFTSurvey extends TreeWindowAssistantISGA {

	DAFTOperator operator = null;
	DAFTRunner daftRunner;
	boolean suppressed = true;  //until script is done, or options answered
	int lastTouched = 0;
	double pValueThreshold = 0.05;

	MesquiteMenuItemSpec nextLowerMmis;
	/* ................................................................................................................. */
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		makeMenu("DAFT_Survey");
		if (daftRunner == null)
			daftRunner = (DAFTRunner)hireNamedEmployee(DAFTRunner.class, "#DAFTRunner");

		if (daftRunner == null) {
			return sorry(getName() + " couldn't start.");
		}
		/*if (!MesquiteThread.isScripting()) {
			if (!queryCalculations())
				return false;
		}

		 */

		MesquiteMenuItemSpec mmis = addMenuItem( "Calculate", makeCommand("recalculate", this));
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
		//	addMenuItem("Calculation Options...", new MesquiteCommand("queryCalculations", this));
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));

		addMenuItem( "-", null);
		addMenuItem( "Close DAFT Survey", makeCommand("close", this));
		addMenuItem( "-", null);
		addMenuItem("P-Value Threshold...", new MesquiteCommand("queryPValue", this));
		addMenuItem( "-", null);
		addMenuItem("Contrast & Color of Signals...", new MesquiteCommand("queryContrast", this));
		addMenuItem("Signal Filters...", new MesquiteCommand("querySignalShow", this));
		nextLowerMmis = addMenuItem("Show Highest Signal", new MesquiteCommand("nextLower", this));
		nextLowerMmis.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		MesquiteMenuItemSpec nextHigherMmis = addMenuItem("Next Higher Signal", new MesquiteCommand("nextHigher", this));
		nextHigherMmis.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		mmis = addMenuItem("Show All Signals", new MesquiteCommand("showAll", this));
		mmis.setShortcut(KeyEvent.VK_A); // all
		mmis.setShortcutNeedsShift(true);

		addMenuItem( "-", null);
		addMenuItem("Save Signals to File...", new MesquiteCommand("saveSignals", this));
		addMenuItem( "-", null);

		return true;
	}
	/* ................................................................................................................. */
	public boolean isPrerelease() {
		return true; 
		// complain if path not set
		// As long as DAFT requires rooting consistency, do not send gene trees that are rooted inconsistently. 
		//    OR require an single outgroup, and that it is sister to rest, and don't use genes lacking the outgroup
	}
	/* ................................................................................................................. */
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}

	/* ................................................................................................................. */
	/** Generated by an employee who quit. The MesquiteModule should act accordingly. */
	public void employeeQuit(MesquiteModule employee) {
		if (employee == daftRunner)
			iQuit();
	}


	/* ................................................................................................................. */
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {  //ONE ONLY
		if (!MesquiteThread.isScripting())
			queryCalculations();
		operator = new DAFTOperator(this, treeDisplay);
		return operator;
	}
	/*.................................................................................................................*/

	boolean queryPValue(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "P-value threshold",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		DoubleField thresholdField = dialog.addDoubleField("P-value threshold (alpha) to be counted as significant signal", pValueThreshold, 10, 0, 0.5);
		//	Checkbox bonferroniCB = dialog.addCheckBox("Use Bonferroni correction", showOnlyBonferroni);
		//IntegerField minSampleSize = dialog.addIntegerField("Minimum sample size of discordant patterns", minimumSampleSizeDiscordance, 10, 0, 9999999);
		//	;
		dialog.addHorizontalLine(1);
		//dialog.setHelpURL(null, getPath() + "index.html");

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			pValueThreshold = thresholdField.getValue();
			//	alarmToShow = rb.getValue();
			//	showOnlyBonferroni = bonferroniCB.getState();
			//	minimumSampleSizeDiscordance = minSampleSize.getValue();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	boolean queryCalculations(){
		return true; 

	}
	/*.................................................................................................................*/

	/*.................................................................................................................*
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "numThreads", numThreads);  
		return buffer.toString();
	}
	/*.................................................................................................................*
	public void processSingleXMLPreference (String tag, String content) {
		if ("numThreads".equalsIgnoreCase(tag))
			numThreads = MesquiteInteger.fromString(content);
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getRunner", daftRunner);
		if (operator != null){
			temp.addLine("getOperator");
			temp.addLine("tell It");
			Snapshot opSnap = operator.getSnapshot(file);
			temp.incorporate(opSnap, true);
			temp.addLine("endTell");
		}
		return temp;
	}

	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "desuppress")) {
			suppressed = false;
		}
		else if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "recalculate")) {
			suppressed = false;
			operator.calculationsStale = true;
			operator.treeDisplay.repaint();
			operator.doCalcs();
			operator.refresh();
		}

		else if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getURLString(),  false);
		}
		else if (checker.compare(this.getClass(), "Returns the DAFT runner module", null, commandName, "getRunner")) {
			return daftRunner;
		}
		else if (checker.compare(this.getClass(), "Queries P value", null, commandName, "queryPValue")) {
			double oldPThresh = pValueThreshold;
			//boolean oldBF = showOnlyBonferroni;;
			//int oldSampleSize = minimumSampleSizeDiscordance;
			if (queryPValue()){
				if (!MesquiteThread.isScripting()){
					if (oldPThresh != pValueThreshold) // || oldBF != showOnlyBonferroni || oldSampleSize != minimumSampleSizeDiscordance)
						//operator.doCalcs();
						operator.resetReport();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Here just to eat up commands to thread employees", null, commandName, "getEmployee")) {
			return null;
		}
		else if (checker.compare(this.getClass(), "Returns the TreeDisplayExtra", null, commandName, "getOperator")) {
			return operator;
		}

		else if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "queryCalculations")) {
			/*
			if (queryCalculations()){
				operator.setNumThreads(numThreads);
				if (!MesquiteThread.isScripting()){
					operator.doCalcs();
					operator.refresh();
				}
			}*/
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryContrast")) {
			if (operator.queryContrast()){
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "querySignalShow")) {
			if (operator.querySignalShow()){
				if (!MesquiteThread.isScripting()){
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows next higher signal", null, commandName, "nextHigher")) {
			operator.nextHigher();
		}
		else if (checker.compare(this.getClass(), "Saves signals to file", null, commandName, "saveSignals")) {
			String signals = operator.getListOfSignals();
			if (StringUtil.blank(signals))
				alert("Sorry, there are no signals to save.");
			else MesquiteFile.putFileContentsQuery("Save signals to file", signals, false);
		}
		else if (checker.compare(this.getClass(), "Shows next lower signal", null, commandName, "nextLower")) {
			operator.nextLower();
		}
		else if (checker.compare(this.getClass(), "Show all signals", null, commandName, "showAll")) {
			operator.showAll();
		}



		else if (checker.compare(this.getClass(), "Turns off the DAFT survey", null, commandName, "close")) {
			iQuit();
			resetContainingMenuBar();
		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}

	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (!suppressed && employee == daftRunner) {
			operator.calculationsStale = true;
			operator.refresh();
		}
	}

	/* ................................................................................................................. */
	public void endJob() {
		if (operator != null) operator.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	public String getName() {
		return "DAFT Survey";
	}

	/* ................................................................................................................. */
	public String getExplanation() {
		return "Surveys a tree for DAFT signals.";
	}

	public void setTree(Tree tree) {
		//let this happen via tree display extra
		//if (operator != null)
		//	operator.setTree(tree);
	}
	
	/** Returns a String containing the URL for this module */
	public String getURLString(){
		return getPath() + "index.html";
	}

}

/* ======================================================================== */
class DAFTOperator extends ArcOperator   {

	DAFTSurvey module;

	public DAFTOperator(DAFTSurvey ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		legend.setSize(350, 250);
		legend.setScrollHeight(100);
		module = ownerModule;
		legend.setQueryURL(module.getURLString());
		resetLegend(true, false);
		widthContrast = 2; //"None", "Proportional — s", "Medium — s^2", "High — s^3", "Very high — s^4", "Exponential — 2^(10*(s-1))", "Exponential high — 2^(100*(s-1))", "11"},widthContrast);
		colorContrast = 3; //"None", "Softened — √s", "Proportional — s", "Medium — s^2", "High — s^3", "Very high — s^5", "Exponential — 2^(10*(s-1))", "Exponential high — 2^(100*(s-1))"},colorContrast);

	}

	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return false; }
	public boolean permitFocalNode(){ return true; }
	public boolean permitFocalClade(){ return true; }
	public boolean permitHidden(){ return true; }
	public boolean permitFocalNodeAsInternal(){return true;}

	public  String getNameForCommands() {
		return "DAFT";
	}
	public  void prepareLegendIntro() {
		legend.setTitleText("DAFT Survey for Introgression Signal");
		legend.setShowingText(getSignalExplanation());
		if (calculationPending)
			legend.setScrollText("Calculations in progress");
		else if (calculationsStale)
			legend.setScrollText("Calculations needed. Select Calculate in menu");
	}
	public String getSignalExplanation(){
		return ""; //\nSignal measured by " + metricExplanation();
	}
	public boolean canDistinguishPolarized(){
		return true;
	}
	public boolean canDistinguishBidirectional() {
		return true;
	}
	public boolean canDistinguishGhost(){
		return false;
	}

	public void resetSelectSubmenu(){
		DAFTFocusRecord shownQuartet = (DAFTFocusRecord)ordinalArcShown();
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null || shownQuartet == null){
			module.nextLowerMmis.setName("Show Highest Signal");
			selectMenuItemsActive = false;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else {  //ordinal being shown
			module.nextLowerMmis.setName("Next Lower Signal");
			selectMenuItemsActive = true;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Results returned", "[success or failure]", commandName, "resultsReturned")) {
			String s= parser.getFirstToken(arguments);
			if (s.equals("success"))
				harvestDAFTResults();
			else {
				calculationPending = false;
				calculationsStale = false;
				legend.setScrollText("Calculations failed. Please check log for details.");
				resetLegend(true, true);
			}


		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}



	/* ................................................................................................................. */

	/* ................................................................................................................. */
	class DAFTFocusRecord extends ArcQuartetRecord {
		DAFTResult result;
		double negZScore;
		public String[] origRow;
		public DAFTFocusRecord(DAFTResult result, boolean tipRecord, int storedAtNode){
			super(0, tipRecord, storedAtNode);
			origRow = result.originalRow;
			this.result = result;
			conclusion = result.conclusion;
			negZScore = -MesquiteDouble.minimum(result.zUncle, result.zSibling);
			focalTaxa[0] = taxonOfNode(result.uncle); focalTaxa[1] =  taxonOfNode(result.focal); focalTaxa[2]= taxonOfNode(result.test); focalTaxa[3]= taxonOfNode(result.sibling);
			receivingNode = result.receiverNode;
			donatingNode = result.donorNode;
			if (receivingNode <0 || donatingNode<0)
				Debugg.errln("NEG " + StringArray.toString(origRow));
			/*if (result.directional){
				arcOverflow = Color.red;
				arcBaseColor = Color.red;
			}
			else {
				arcOverflow = Color.blue;
				arcBaseColor = ColorDistribution.aquamarine;
			}
			 */
			//	sittingNode = nodeOfTaxon(result.Taxon_A);
			//	outgroupNode = nodeOfTaxon(result.);
			//	donatingNode = nodeOfTaxon(result.Taxon_C);

		}
		public ArcQuartetRecord getClone(){
			DAFTFocusRecord clone = new DAFTFocusRecord(result, tipRecord, storedAtNode);
			return clone;
		}
		double pValue(){
			double z = -negZScore;
			if (z>0)
				return 1.0;
			double p = 2*normal.cumulativeProbability(z);
			return p;
		}
		public boolean showable(){
			double p = pValue();
			return p < module.pValueThreshold;
		}

		public String summary(){
			String s = "";
			s += " Z-score: -" + MesquiteDouble.toString4(negZScore) + "; P-value by Normal distribution: " + MesquiteDouble.toString4(pValue());
			return s;
		}
		NormalDistribution normal = new NormalDistribution();
		boolean usePValue = false;
		public double getSignalLevel(){
			if (usePValue){
				double z = -negZScore;
				if (z>0)
					z = -1;
				return -Math.log10(2*normal.cumulativeProbability(z));
			}
			return negZScore;
		}
		public String introgressedName(){
			return myTree.getTaxa().getTaxonName(taxonOfNode(receivingNode));
		}
		public String donatingName(){
			return myTree.getTaxa().getTaxonName(taxonOfNode(donatingNode));
		}
		public String toString(){
			String s =result.toString();
			if (focalTaxa != null) {
				String sC = Integer.toString(focalTaxa[2]);
				String sD = Integer.toString(focalTaxa[3]);
				if (receivingNode == nodeOfTaxon(focalTaxa[2])) sC += "*";
				if (receivingNode == nodeOfTaxon(focalTaxa[3])) sD += "*";
				s += " (" + (focalTaxa[0]) + ",(" + (focalTaxa[1]) + "(" + sC + "," + sD + ")))";
			}
			//s += " [from node " + donatingNode + " to " +introgressedNode + ", sitting " + sittingNode + " outgroup " + outgroupNode + "] [tip record: " + tipRecord + "] [stored at node: " + storedAtNode + "]";
			return s;
		}
		public String getOrdinalMessage(int ordinalShown ){
			String ordinalMessage = "Event shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(getSignalLevel(), 4) +", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown+1, true) + " highest.";
			ordinalMessage += "\nSignal of introgression is between " + introgressedName()  + " and " + donatingName() + "\n";
			ordinalMessage += "\nDAFT conclusion and details:\n" + toString() + "\n";
			return ordinalMessage;
		}
	}

	/*_________________________________________________*/

	/* ................................................................................................................. */
	String metricExplanation(){
		return "Z-score";
	}
	/* ................................................................................................................. */
	String metricExplanationVeryShort(){
		return "Z-score";
	}
	String metricValueToString(double value){
		return MesquiteDouble.toStringDigitsSpecified(value, 4);
	}
	/* ##################################################################################################################. */
	/* ................................................................................................................. */
	//String legendMessage = "";
	//PTT first_pqt = new PTT();
	/* ................................................................................................................. */
	int[] currentFocals = null;

	static int IDs =0;
	/* ................................................................................................................. */
	public void registerSignal(DAFTResult result){  
		if (result.hasSignal()){

			DAFTFocusRecord  tipRecordDonor = new DAFTFocusRecord(result, true, result.donorNode);
			tipRecordDonor.ID = IDs++;

			DAFTFocusRecord  tipRecordRecip = new DAFTFocusRecord(result, true, result.receiverNode);
			tipRecordRecip.ID = tipRecordDonor.ID;

			insertElementInDescendingOrder((Vector)signalArcs.getValue(result.donorNode), tipRecordDonor);
			insertElementInDescendingOrder((Vector)signalArcs.getValue(result.receiverNode), tipRecordRecip);  //recipient

		}	}

	/* ##################################################################################################################. */
	boolean stopped = false;
	boolean calculationsInProgress = false;
	long startTime = 0;

	public void doCalcs(){
		if (module.suppressed)
			return;
		if (firstShow){
			legend.setLocation(50, 20);
			firstShow = false;
		}
		ordinalShown = -1;
		//First, get terminal nodes in sequence, and initialize first set of 4
		if (myTree.numberOfTerminalsInClade(myTree.getRoot())<4)
		return;;

		calculationsInProgress = true;

		prepareSignalArcs(myTree);
		ArcUtils.designateInternals(myTree, myTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion



		calculationPending = true;

		legend.setScrollText( "Calculations in progress. Results will be displayed when DAFT is finished. Please keep this file open to be able to see the results.");
		legend.setParamsText("\n");
		resetLegend(true, true);
		startTime = System.currentTimeMillis();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		MesquiteTree speciesTree = myTree;
		ProgressIndicator progIndicator = new ProgressIndicator(ownerModule.getProject(),"DAFT", "", 5, false);
		progIndicator.toFront();

		progIndicator.start();

		boolean started = module.daftRunner.runDAFT(speciesTree, new MesquiteCommand("resultsReturned", this), progIndicator, legend);
		if (!started){
			progIndicator.goAway();
			progIndicator = null;
		}
	}
	/*+##################################################+*/

	void harvestDAFTResults(){
		DAFTResult[] grr = module.daftRunner.getDAFTResults();

		module.logln("Time used for DAFT survey " + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		module.logln("Processing results");
		int numSignals = 0;
		if (grr == null || grr.length<2){
			module.logln("No signals found.");
		}
		else {
			for (int i = 0; i< grr.length; i++){
				DAFTResult result = grr[i];
				if (result != null && result.hasSignal()) {
					registerSignal(result);
					numSignals++;
				}
			}
			module.logln("" +grr.length + " results returned, " + numSignals + " with signal");
		}
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/


		processSignalArcs(myTree);

/*arcsHighestToLowest.removeAllElements();
		for (int i = 0; i< numTerminals(); i++){  //find all highest arcs between terminal nodes
			Vector alarms = (Vector)signalArcs.getValue(terminalNodes[i]); 
			if (alarms != null) {
				for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
					DAFTFocusRecord qRecord = (DAFTFocusRecord)alarms.elementAt(k);
					if (qRecord.receivingNode == terminalNodes[i]){
						insertElementInDescendingOrder(arcsHighestToLowest, qRecord);
					}
				}
			}
		}

		double[]xPos = treeDisplay.getTreeDrawing().x;
		double[]yPos = treeDisplay.getTreeDrawing().y;

		longestArc = 0;
		highestOrdinal = 0;
		for (int i=0; i<arcsHighestToLowest.size(); i++) {
			DAFTFocusRecord qR = (DAFTFocusRecord)arcsHighestToLowest.elementAt(i);
			if (qR != null && qR.getSignalLevel()>0){
				highestOrdinal++;
				if (qR.conclusion != ArcQuartetRecord.ghostIntrogression){
					if (treeDisplay.isUp() || treeDisplay.isDown())
						longestArc = MesquiteDouble.maximum(longestArc, Math.abs(xPos[qR.receivingNode]- xPos[qR.donatingNode]));
					else
						longestArc = MesquiteDouble.maximum(longestArc, Math.abs(yPos[qR.receivingNode]- yPos[qR.donatingNode]));
				}
			}
		}
		*/
		calculationPending = false;
		calculationsStale = false;
		resetLegend(true, true);

		resetReport();
		//============================================================

		if (System.currentTimeMillis() - startTime > 60000)
			MesquiteMessage.beep();

	}

	public void resetReport(){
		highestOrdinal = getCountAcceptableSignals();
		//========== PREPARING GENERAL LEGEND MESSAGE REPORTING CALCULATIONS ==========
		String cSLM = "";
		if (highestOrdinal>0)
			cSLM += " " + highestOrdinal + " signals found exceeding the set thresholds.";
		if (arcsHighestToLowest.size()>0){
			DAFTFocusRecord qR = (DAFTFocusRecord)arcsHighestToLowest.elementAt(0);
			cSLM += "\nHighest signal overall: " + qR.summary();
		}
		legend.setParamsText(cSLM);
		legend.setNodesSetText(myTree);
		refresh();
	}

}


