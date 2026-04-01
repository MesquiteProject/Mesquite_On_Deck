/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DFOILSurvey;
/*~~  */

import java.applet.*;

import java.util.*;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;

import mesquite.categ.lib.CategoricalState;
import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.*;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegend;
import mesquite.lib.tree.TreeDisplayLegendSimpleText;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MQTextArea;
import mesquite.lib.ui.MesquiteFrame;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.QueryDialogs;
import mesquite.lib.ui.RadioButtons;
import mesquite.lib.ui.StringInABox;
import mesquite.soga.DFOILRunner.DFOILRunner;
import mesquite.soga.lib.AB5Calculator;
import mesquite.soga.lib.ArcLegend;
import mesquite.soga.lib.ArcOperator;
import mesquite.soga.lib.ArcQuartetRecord;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.DFOILResult;
import mesquite.soga.lib.GhostParserResult;

/*======================================================================== */

public class DFOILSurvey extends TreeWindowAssistantISGA {

	AB5Calculator calculatorTask;
	DFOILSearchOperator operator = null;
	DFOILRunner dfoilRunner;
	boolean suppressed = true; // until script is done, or options answered
	MesquiteCommand ctC;
	MesquiteString calcTaskName;
	int lastTouched = 0;
	boolean okToReuse = true;

	// OPTIONS
	int numThreads = 1;
	double pThreshold = 0.0001;
	int alarmToShow = ArcQuartetRecord.SHOW_PVALUE;

	boolean showOnlyBonferroni = false;

	MesquiteMenuItemSpec mmSelectSignal, mmSelectConcordant, nextLowerMmis;
	String supportDirectory = null;
	/* ................................................................................................................. */
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		makeMenu("D-FOIL_Survey");
		calculatorTask = (AB5Calculator) hireEmployee(AB5Calculator.class, "Calculator for alternative support for D-FOIL and other possible quintet analysis");
		if (calculatorTask == null) {
			return sorry(getName() + " couldn't start because no calculator was obtained.");
		}
		if (dfoilRunner == null)
			dfoilRunner = (DFOILRunner)hireNamedEmployee(DFOILRunner.class, "#DFOILRunner");
		if (dfoilRunner == null) {
			return sorry(getName() + " couldn't start because DFOILRunner not successfully started.");
		}
		MesquiteMenuItemSpec mmis = addMenuItem("Calculate", makeCommand("recalculate", this));
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
		addMenuItem("-", null);
		addMenuItem("Close D-FOIL Survey", makeCommand("close", this));

		addMenuItem("-", null);
		ctC = makeCommand("setCalculator", this);
		calculatorTask.setHiringCommand(ctC);
		calcTaskName = new MesquiteString(calculatorTask.getName());

		if (numModulesAvailable(AB5Calculator.class) > 1) {
			MesquiteSubmenuSpec mss = addSubmenu(null, "Calculator for Alternative Patterns", ctC, AB5Calculator.class);
			mss.setSelected(calcTaskName);
		}

		addMenuItem("Calculation Options...", new MesquiteCommand("queryCalculations", this));
		addMenuItem("-", null);
		addMenuItem("Display Options...", new MesquiteCommand("queryDisplay", this));
		nextLowerMmis = addMenuItem("Show Quintet of Highest Signal", new MesquiteCommand("nextLower", this));
		nextLowerMmis.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		MesquiteMenuItemSpec nextHigherMmis = addMenuItem("Next Higher Signal", new MesquiteCommand("nextHigher", this));
		nextHigherMmis.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		mmis = addMenuItem("Show All Signals", new MesquiteCommand("showAll", this));
		addMenuItem("-", null);
		MesquiteSubmenuSpec mss = addSubmenu(null, "Select/Deselect Loci, Sites, or Gene Trees");
		mmSelectSignal = addItemToSubmenu(null, mss, "Select/Deselect Discordant Signal...", makeCommand("selectDiscordant", this));
		mmSelectConcordant = addItemToSubmenu(null, mss, "Select/Deselect Concordant...", makeCommand("selectConcordant", this));
		addItemToSubmenu(null, mss, "Why do the menu items above become disabled?", makeCommand("whenDimmed", this));
		mmSelectSignal.setEnabled(false);
		mmSelectConcordant.setEnabled(false);
		mmis.setShortcut(KeyEvent.VK_A); // all
		mmis.setShortcutNeedsShift(true);

		addMenuItem("-", null);
		addMenuItem("Save Signals to File...", new MesquiteCommand("saveSignals", this));
		addMenuItem("-", null);
		supportDirectory = createSupportDirectory() + MesquiteFile.fileSeparator;  

		return true;
	}

	/* ................................................................................................................. */
	/** Generated by an employee who quit. The MesquiteModule should act accordingly. */
	public void employeeQuit(MesquiteModule employee) {
		if (employee == calculatorTask)
			iQuit();
	}

	/* ................................................................................................................. */
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) { // ONE ONLY
		operator = new DFOILSearchOperator(this, treeDisplay, numThreads);
		return operator;
	}
	/* ................................................................................................................. *

	boolean queryCalculations() {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(), "Search for discordant gene signals", buttonPressed); // MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		dialog.addLabel("Highlight discordance signalled by:");
		RadioButtons rb = dialog.addRadioButtons(new String[] { "P-value for D-FOIL asymmetry", "Discordance asymmetry score", "Discordant signal outweighs concordant" }, alarmToShow);
		dialog.addHorizontalLine(1);
		DoubleField thresholdField = dialog.addDoubleField("If P-value, threshold to trigger alarm (alpha)", binomialThreshold, 10, 0, 0.5);
		Checkbox bonferroniCB = dialog.addCheckBox("If P-value, use Bonferroni correction", showOnlyBonferroni);
		dialog.addHorizontalLine(1);

		IntegerField threadsField = dialog.addIntegerField("Number of parallel calculations (threads)", numThreads, 4, 1, 256);

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue() == 0) {
			numThreads = threadsField.getValue();
			binomialThreshold = thresholdField.getValue();
			alarmToShow = rb.getValue();
			showOnlyBonferroni = bonferroniCB.getState();

			storePreferences();
			suppressed = false;
		}
		dialog.dispose();
		return (buttonPressed.getValue() == 0);
	}

	/* ................................................................................................................. */
	/* ................................................................................................................. */
	public String preparePreferencesForXML() {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "numThreads", numThreads);
		return buffer.toString();
	}

	/* ................................................................................................................. */
	public void processSingleXMLPreference(String tag, String content) {
		if ("numThreads".equalsIgnoreCase(tag))
			numThreads = MesquiteInteger.fromString(content);
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		// temp.addLine("setLastTouched " + lastTouched);
		temp.addLine("setCalculator", calculatorTask);
		temp.addLine("pThreshold " + pThreshold);
		temp.addLine("alarmToCalculate " + alarmToShow);
		if (operator != null) {
			temp.addLine("getOperator");
			temp.addLine("tell It");
			Snapshot opSnap = operator.getSnapshot(file);
			temp.incorporate(opSnap, true);
			temp.addLine("endTell");
		}

		temp.addLine("desuppress");
		return temp;
	}

	/* ................................................................................................................. */
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "desuppress")) {
			suppressed = false;
		}
		else if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "recalculate")) {
			suppressed = false;
			operator.doCalcs();
			operator.refresh();
		}
		else if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "getOperator")) {
			return operator;
		}
		else if (checker.compare(this.getClass(), "Returns the calculator module", null, commandName, "setCalculator")) {
			AB5Calculator temp = (AB5Calculator) replaceEmployee(AB5Calculator.class, arguments, "Calculator for alternative support for D-FOIL analysis", calculatorTask);
			if (temp != null) {
				calculatorTask = temp;
				calculatorTask.setHiringCommand(ctC);
				calcTaskName.setValue(calculatorTask.getName());
				if (!MesquiteThread.isScripting()) {
					okToReuse = false;
					operator.calculationsStale = true;
					// operator.doCalcs();
					operator.refresh();
				}
				return calculatorTask;
			}
		}
		else if (checker.compare(this.getClass(), "Here just to eat up commands to thread employees", null, commandName, "getEmployee")) {
			return null;
		}
		/*else if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "queryCalculations")) {
			double oldBinomThresh = binomialThreshold;
			int oldAlarmToCalc = alarmToShow;
			if (queryCalculations()) {
				if (!MesquiteThread.isScripting()) {
					if (oldBinomThresh != binomialThreshold || oldAlarmToCalc != alarmToShow)
						operator.doCalcs();
					operator.refresh();
				}
			}
		}*/
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryDisplay")) {
			if (operator.queryDisplay()) {
				if (!MesquiteThread.isScripting()) {
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows next higher alarm", null, commandName, "nextHigher")) {
			operator.nextHigher();
		}
		else if (checker.compare(this.getClass(), "Saves signals to file", null, commandName, "saveSignals")) {
			String signals = operator.getListOfSignals();
			if (StringUtil.blank(signals))
				alert("Sorry, there are no signals to save.");
			else
				MesquiteFile.putFileContentsQuery("Save signals to file", signals, false);
		}
		else if (checker.compare(this.getClass(), "Shows next lower alarm", null, commandName, "nextLower")) {
			operator.nextLower();
		}
		else if (checker.compare(this.getClass(), "Show all alarms", null, commandName, "showAll")) {
			operator.showAll();
		}
		else if (checker.compare(this.getClass(), "Selects/deselects discordant loci/sites/gene trees.", "[]", commandName, "selectDiscordant")) {

			operator.togglePattern(true);
		}
		else if (checker.compare(this.getClass(), "Selects/deselects concordant loci/sites/gene trees.", "[]", commandName, "selectConcordant")) {
			operator.togglePattern(false);
		}
		else if (checker.compare(this.getClass(), "Explains why the menu items are dimmed.", "[]", commandName, "whenDimmed")) {
			alert("The above menu items are available only if a single quartet is shown, for instance if you have used Show Quartet of Highest Signal. Otherwise, the menu item will be dimmed.");
		}
		else if (checker.compare(this.getClass(), "Sets which alarm to calculate.", "[integer]", commandName, "alarmToCalculate")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				alarmToShow = s;
				if (!MesquiteThread.isScripting()) {
					operator.doCalcs();
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets the Bonferroni filter for display.", "[true or false]", commandName, "showOnlyBonferroni")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showOnlyBonferroni) {
				showOnlyBonferroni = temp;
				showOnlyBonferroni = false; //Debugg.println
				if (!MesquiteThread.isScripting()) {
					operator.refresh();
				}
			}
		}

		else if (checker.compare(this.getClass(), "Sets p value threshold.", "[decimal]", commandName, "pThreshold")) {
			parser.setString(arguments);
			double s = MesquiteDouble.fromString(parser);
			if (MesquiteDouble.isCombinable(s)) {
				pThreshold = s;
				if (!MesquiteThread.isScripting()) {
					operator.doCalcs();
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Turns off the D-FOIL survey", null, commandName, "close")) {
			operator.turnOff();
			iQuit();
			resetContainingMenuBar();
		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}

	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (!suppressed && employee == calculatorTask) {
			operator.calculationsStale = true;
			operator.refresh();
		}
	}

	/* ................................................................................................................. */
	public void endJob() {
		if (operator != null)
			operator.turnOff();
		super.endJob();
	}

	/* ................................................................................................................. */
	public String getName() {
		return "D-FOIL Survey";
	}

	/* ................................................................................................................. */
	public boolean isPrerelease() {
		return true;
	}

	/* ................................................................................................................. */
	/** returns current parameters, for logging etc.. */
	public String getParameters() {
		if (calculatorTask == null)
			return "";
		return "Survey for D-FOIL signals using:" + calculatorTask.getNameAndParameters();
	}

	/* ................................................................................................................. */
	public String getExplanation() {
		return "Surveys a tree for D-FOIL signals.";
	}

	public void setTree(Tree tree) {
		// let this happen via tree display extra
		// if (operator != null)
		// operator.setTree(tree);

	}
}

/* ======================================================================== */
class DFOILSearchOperator extends ArcOperator {

	DFOILSurvey module;


	public DFOILSearchOperator(DFOILSurvey ownerModule, TreeDisplay treeDisplay, int numThreads) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		okToCollapse = true;
		resetLegend(null, true, false);
	}

	public String getNameForCommands() {
		return "D-FOIL";
	}

	public String getLegendHeading() {
		if (module == null)
			return "module null";
		if (module == null)
			return "module.calculatorTask";
		return "D-FOIL Survey for Introgression Signal \nDiscordance assessed by: " + module.calculatorTask.getNameAndParameters();
	}

	public String getSignalExplanation() {
		return "\nSignal measured by " + metricExplanation();
	}

	public boolean canDistinguishPolarized() {
		return true;
	}

	public boolean canDistinguishGhost() {
		return false;
	}


	protected void resetSelectSubmenu() {
		AB5QtetRecord shownQuartet = (AB5QtetRecord) ordinalQuartetShown();
		if (selectMenuItemsActive && (ordinalShown < 0 || myTree == null || shownQuartet == null)) {
			module.nextLowerMmis.setName("Show Quartet of Highest Signal");
			module.mmSelectSignal.setEnabled(false);
			module.mmSelectConcordant.setEnabled(false);
			selectMenuItemsActive = false;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else if (!selectMenuItemsActive) { // ordinal being shown
			selectMenuItemsActive = true;
			module.nextLowerMmis.setName("Next Lower Signal");
			module.mmSelectSignal.setEnabled(true);
			module.mmSelectConcordant.setEnabled(true);
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}

	int queryCalculations(boolean discordant) {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		String name = "discordant with tree";
		if (!discordant)
			name = "concordant with tree";
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Select or deselect signals " + name, buttonPressed); // MesquiteTrunk.mesquiteTrunk.containerOfModule()
		MesquiteInteger mi = new MesquiteInteger(4);

		dialog.addLabel("Select or deselect genes, sites, or gene trees that are " + name);
		RadioButtons rb = dialog.addRadioButtons(new String[] { "Select", "Deselect", "Toggle" }, 0);
		dialog.addHorizontalLine(1);
		int choice = -1;
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue() == 0) {
			choice = rb.getValue();
		}
		dialog.dispose();
		return choice;
	}

	void togglePattern(boolean discordant) {
		int choice = queryCalculations(discordant);
		if (choice < 0)
			return;
		if (choice == 0)
			choice = 1;
		else if (choice == 1)
			choice = 0;
		AB5QtetRecord qR = (AB5QtetRecord) ordinalQuartetShown();
		if (qR == null) {
			return;
		}
		if (discordant)
			module.calculatorTask.selectSupporting(myTree.getTaxa(), qR.focalTaxa, 0, choice);
		else
			module.calculatorTask.selectSupporting(myTree.getTaxa(), qR.focalTaxa, 2, choice);

	}
	/* ................................................................................................................. */

	/* ................................................................................................................. */
	/**
	 * Gets the next set of 4 focal tips. They are first proposed just as the next combination of four tips, then assessed as to whether they make a valid quartet for ABBA-BABA, i.e. with one among the outgroups, and otherwise a ladder
	 */
	synchronized int[] getNextFocalTipNodes(int[] pFocals, PQ5T pqt, boolean countQuintets) {

		int num = pqt.quintetTips.length;
		if (pFocals == null) {
			pFocals = new int[5];
			pFocals[0] = 0;
			pFocals[1] = 1;
			pFocals[2] = 2;
			pFocals[3] = 3;
			pFocals[4] = 3; // 3 because at first step it will try to add one
			for (int focal0 = 0; focal0 < num; focal0++) { // yes, this is rather silly
				for (int focal1 = focal0 + 1; focal1 < num; focal1++) {
					for (int focal2 = focal1 + 1; focal2 < num; focal2++) {
						for (int focal3 = focal2 + 1; focal3 < num; focal3++) {
							for (int focal4 = focal3 + 1; focal4 < num; focal4++) {
								// make sure they are not excluded
								if (!isDesignatedNode(terminalNodes[focal0], excludeNR) && !isDesignatedNode(terminalNodes[focal1], excludeNR) && !isDesignatedNode(terminalNodes[focal2], excludeNR) && !isDesignatedNode(terminalNodes[focal3], excludeNR) && !isDesignatedNode(terminalNodes[focal4], excludeNR)) {
									if (countQuintets)
										allQtetsOfIncluded++;
									for (int i = 0; i < num; i++) // initialize to first 4
										pqt.quintetTips[i] = false;
									pqt.quintetTips[focal0] = true;
									pqt.quintetTips[focal1] = true;
									pqt.quintetTips[focal2] = true;
									pqt.quintetTips[focal3] = true;
									pqt.quintetTips[focal4] = true;
									if (assessAndPrepareCandidateSubtree(pqt)) { // assessSubtree not only checks whether acceptable quartet, but also assigns focalA, B, C, D
										pFocals[0] = focal0;
										pFocals[1] = focal1;
										pFocals[2] = focal2;
										pFocals[3] = focal3;
										pFocals[4] = focal4;
										if (countQuintets) {
											numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[0])]++;
											numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[1])]++;
											numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[2])]++;
											numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[3])]++;
											// numQuartetsAsPlayer[nodeOfTaxon(pqt.focalCTaxon_inOut)]++;
											// numQuartetsAsFork[pqt.pairNode12]++;
										}
										return pFocals;
									}
								}
							}
						}
					}
				}
			}
			return null;
		}
		int focal0 = pFocals[0];
		int focal1 = pFocals[1];
		int focal2 = pFocals[2];
		int focal3 = pFocals[3];
		int focal4 = pFocals[4];
		while (true) {
			if (focal4 < num - 1)
				focal4++;
			else if (focal3 < num - 2) {
				focal3++;
				focal4 = focal3 + 1;
			}
			else if (focal2 < num - 3) {
				focal2++;
				focal3 = focal2 + 1;
				focal4 = focal3 + 1;
			}
			else if (focal1 < num - 4) {
				focal1++;
				focal2 = focal1 + 1;
				focal3 = focal2 + 1;
				focal4 = focal3 + 1;
			}
			else if (focal0 < num - 5) {
				focal0++;
				focal1 = focal0 + 1;
				focal2 = focal1 + 1;
				focal3 = focal2 + 1;
				focal4 = focal3 + 1;
			}
			else
				return null;
			if (!isDesignatedNode(terminalNodes[focal0], excludeNR) && !isDesignatedNode(terminalNodes[focal1], excludeNR) && !isDesignatedNode(terminalNodes[focal2], excludeNR) 
					&& !isDesignatedNode(terminalNodes[focal3], excludeNR) && !isDesignatedNode(terminalNodes[focal4], excludeNR)) {
				if (countQuintets)
					allQtetsOfIncluded++;
				for (int i = 0; i < num; i++) // initialize to first 4
					pqt.quintetTips[i] = false;
				pqt.quintetTips[focal0] = true;
				pqt.quintetTips[focal1] = true;
				pqt.quintetTips[focal2] = true;
				pqt.quintetTips[focal3] = true;
				pqt.quintetTips[focal4] = true;

				if (assessAndPrepareCandidateSubtree(pqt)) { // assessSubtree not only checks whether acceptable quartet, but also assigns focalA, B, C, D
					pFocals[0] = focal0;
					pFocals[1] = focal1;
					pFocals[2] = focal2;
					pFocals[3] = focal3;
					pFocals[4] = focal4;
					if (countQuintets) {
						numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[0])]++;
						numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[1])]++;
						numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[2])]++;
						numQuartetsAsExchangeable[nodeOfTaxon(pqt.focalTaxa[3])]++;
						// numQuartetsAsPlayer[nodeOfTaxon(pqt.focalCTaxon_inOut)]++;
						// numQuartetsAsFork[pqt.pairNode12]++;
					}
					return pFocals;
				}
			}
		}
	}
	/* ................................................................................................................. */

	/* ................................................................................................................. */
	class AB5QtetRecord extends ArcQuartetRecord {
		boolean passesGlobalBonferroni = false;

		public double DFO_Pvalue, DIL_Pvalue, DFI_Pvalue, DOL_Pvalue;

		public AB5QtetRecord(DFOILResult result, boolean tipRecord, int storedAtNode) {
			super(0, tipRecord, storedAtNode);
			double pValueStrongest = result.lowestP();
			double alarm = 0;
			if (pValueStrongest ==0)
				alarm = 10;
			else {
				alarm = -Math.log10(pValueStrongest);
			if (alarm>10)
			alarm = 10;
			}
			focalTaxa = new int[5];  //taxa
				for (int i = 0; i < 5; i++)
					focalTaxa[i] = result.focalTaxa[i];
			setPValueNegLog10(alarm);
			this.forkNode = 0;
			this.tipRecord = tipRecord;
			this.storedAtNode = storedAtNode;
			if (result.bothWays)
				conclusion = ArcQuartetRecord.introgressionUnpolarized;
			else
				conclusion = ArcQuartetRecord.introgressionPolarizedIn;
			}

		void setOtherStuff(int outgroupNode, int donatingNode, boolean passesGlobalBonferroni) {
			this.outgroupNode = outgroupNode;
			this.donatingNode = donatingNode;
			this.passesGlobalBonferroni = passesGlobalBonferroni;
		}

		void setFocalTaxa(int[] ft) {
			for (int i = 0; i<5; i++)
				focalTaxa[i] = ft[i];
		}

		void setFactors(MesquiteInteger[] fs) {
			if (fs == null)
				return;
			factors[0] = fs[0].getValue();
			factors[1] = fs[1].getValue();
			factors[2] = fs[2].getValue();
		}

		public String summary() {
			String s = "";
			s += " " + metricExplanationVeryShort() + ": " + metricValueToString(getAlarmLevel(alarmToShow));
			if (factors != null)
				s += " Discordance imbalance: " + factors[0] + " vs " + factors[1] + " (vs. " + factors[2] + ")";
			return s;
		}

		public String introgressedName() {
			return myTree.getTaxa().getTaxonName(taxonOfNode(receivingNode));
		}

		public String donatingName() {
			return myTree.getTaxa().getTaxonName(taxonOfNode(donatingNode));
		}

		public String toString() {
			String s = summary();
			if (focalTaxa != null) {
				String sA = Integer.toString(focalTaxa[2]);
				String sB = Integer.toString(focalTaxa[3]);
				if (receivingNode == nodeOfTaxon(focalTaxa[2]))
					sA += "*";
				if (receivingNode == nodeOfTaxon(focalTaxa[3]))
					sB += "*";
				s += " (" + (focalTaxa[0]) + ",(" + (focalTaxa[1]) + "(" + sA + "," + sB + ")))";
			}
			s += " [from node " + donatingNode + " to " + receivingNode + ", sitting " + sittingNode + " outgroup " + outgroupNode + "] [tip record: " + tipRecord + "] [stored at node: " + storedAtNode + "]";
			return s;
		}

		public String getOrdinalMessage(int ordinalShown, int alarmToShow) {
			String ordinalMessage = "Quartet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(getAlarmLevel(alarmToShow), 4) + ", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown + 1, true) + " highest. ";
			ordinalMessage += "\nDiscordance imbalance: " + factors[0] + " vs " + factors[1] + " (vs. " + factors[2] + ").";
			ordinalMessage += "\nSignal of introgression is between " + introgressedName() + " and " + donatingName() + "\n";
			return ordinalMessage;
		}
	}

	// information for each thread
	class PQ5T {
		int ID = 0;
		long pairFound12 = 0;
		long pairFound34 = 0;
		long doublePairFound = 0;
		int pairNode12 = -1;
		int pairNode34 = -1;
		int quadrupleNode = -1;
		int quintupleNode = -1;
		int numFound = 0;

		int[] focalTaxa = new int[5];

		int[] pattern = new int[16];


		int whichItemBeingCalculated = -2;

		MesquiteInteger[] factors;

		// long setSpacesOccupied = 0L;
		boolean[] quintetTips;

		public PQ5T() {
			reset();
		}

		void reset() {
			pairFound12 = 0;
			pairFound34 = 0;
			doublePairFound = 0;
			pairNode12 = -1;
			pairNode34 = -1;
			quadrupleNode = -1;
			quintupleNode = -1;
			numFound = 0;
			for (int i = 0; i < 5; i++)
				focalTaxa[i] = -1;
			whichItemBeingCalculated = -2;
		}

		public String toString() {
			String s = "PQT " + ID + " P1 " + focalTaxa[0] + " P2 " + focalTaxa[1] + " P3 " + focalTaxa[2] + " P4 " + focalTaxa[3] + " outgroup " + focalTaxa[4];
			return s;
		}
	}
	/* _________________________________________________ */
	/*
	 * two conditions must be met: -- must be 5 focal taxa -- they must form a ladder subtree, i.e. there must exist a clade with three taxa
	 */

	private long findFocalTips(MesquiteTree tree, int node, PQ5T pqt) { // returns bits of focal taxa in clade
		if (tree.withinCollapsedClade(node))
			return 0;
		if (isDesignatedNode(node, excludeNR))
			return 0;
		if (tree.nodeIsTerminal(node)) {
			int tipInSequence = IntegerArray.indexOf(terminalNodes, node);
			boolean emphasized = tipInSequence >= 0 && pqt.quintetTips[tipInSequence];
			if (emphasized) {
				int it = tree.taxonNumberOfNode(node);
				if (pqt.numFound < 5) {
					pqt.focalTaxa[pqt.numFound] = it;
					long whichFound = CategoricalState.makeSet(pqt.numFound);
					pqt.numFound++;
					return whichFound;
				}
				else {
					pqt.numFound++;
					return -1;
				}
			}
			return 0;
		}
		else {
			long setFound = 0;
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
				long foundInClade = findFocalTips(tree, d, pqt);
				if (foundInClade == -1) // too many
					return -1;
				setFound = setFound | foundInClade;
			}
			if (CategoricalState.cardinality(setFound) > 5) // too many
				return -1;
			else if (CategoricalState.cardinality(setFound) == 3) {// it's a ladder! Not allowed
				return -1;
			}
			else if (CategoricalState.cardinality(setFound) == 4) {// it's two pairs!
				if (pqt.quadrupleNode < 0) {
					pqt.quadrupleNode = node;
					pqt.doublePairFound = setFound;
				}
			}
			else if (CategoricalState.cardinality(setFound) == 2) {// a pair
				if (pqt.pairNode12 < 0) {
					pqt.pairNode12 = node;
					pqt.pairFound12 = setFound;
				}
				else if (pqt.pairFound12 != setFound && pqt.pairNode34 < 0) {
					pqt.pairNode34 = node;
					pqt.pairFound34 = setFound;
				}
			}
			else if (CategoricalState.cardinality(setFound) == 5) {// the quadruple
				if (pqt.quintupleNode < 0 && pqt.pairNode12 >= 0 && pqt.pairNode34 >= 0)
					pqt.quintupleNode = node;
			}
			return setFound;
		}
	}

	/* ................................................................................................................. */
	public synchronized boolean assessAndPrepareCandidateSubtree(PQ5T pqt) {
		pqt.reset();
		ready = false;
		for (int i = 0; i < 4; i++)
			pqt.focalTaxa[i] = -1;
		long setSpacesOccupied = findFocalTips(myTree, myTree.getRoot(), pqt);
		if (setSpacesOccupied == -1 || CategoricalState.cardinality(setSpacesOccupied) != 5) { // too many
			return false;
		}
		else if (pqt.doublePairFound == 0 || pqt.pairFound12 == 0 || pqt.pairFound34 == 0) // not a symm 4 plus outgroup
			return false;
		else {
			int P1 = pqt.focalTaxa[CategoricalState.minimum(pqt.pairFound12)];
			int P2 = pqt.focalTaxa[CategoricalState.maximum(pqt.pairFound12)];
			int P3 = pqt.focalTaxa[CategoricalState.minimum(pqt.pairFound34)];
			int P4 = pqt.focalTaxa[CategoricalState.maximum(pqt.pairFound34)];
			int Out = pqt.focalTaxa[CategoricalState.maximum(setSpacesOccupied - pqt.doublePairFound)];
			Taxa taxa = myTree.getTaxa();
			if (isDesignatedNode(nodeOfTaxon(Out), excludeNR) || isDesignatedNode(nodeOfTaxon(P1), excludeNR) || isDesignatedNode(nodeOfTaxon(P2), excludeNR) || isDesignatedNode(nodeOfTaxon(P3), excludeNR) || isDesignatedNode(nodeOfTaxon(P4), excludeNR))
				return false;
			if (anyDesignatedNodes(outgroupNR)) {
				if (!isDesignatedNode(nodeOfTaxon(Out), outgroupNR))
					return false;
				if (isDesignatedNode(nodeOfTaxon(P1), outgroupNR) || isDesignatedNode(nodeOfTaxon(P2), outgroupNR) || isDesignatedNode(nodeOfTaxon(P3), outgroupNR) || isDesignatedNode(nodeOfTaxon(P4), excludeNR))
					return false;
			}
			pqt.focalTaxa[0] = P1;
			pqt.focalTaxa[1] = P2;
			pqt.focalTaxa[2] = P3;
			pqt.focalTaxa[3] = P4;
			pqt.focalTaxa[4] = Out;
			return true;
		}
	}

	/* ................................................................................................................. */
	String metricExplanation() {
		if (module.alarmToShow == ArcQuartetRecord.SHOW_PVALUE)
			return "-log10 of approx. P-value of discordance asymmetry";
		else if (module.alarmToShow == ArcQuartetRecord.SHOW_DISCORDDOM)
			return "Ratio of discordant to concordant";
		else if (module.alarmToShow == ArcQuartetRecord.SHOW_ASYMMSCORE)
			return "Discordance asymmetry score";
		return "?????";
	}

	/* ................................................................................................................. */
	String metricExplanationVeryShort() {
		if (module.alarmToShow == ArcQuartetRecord.SHOW_PVALUE)
			return "-log10 P";
		else if (module.alarmToShow == ArcQuartetRecord.SHOW_DISCORDDOM)
			return "disc./conc.";
		else if (module.alarmToShow == ArcQuartetRecord.SHOW_ASYMMSCORE)
			return "asymm. score";
		return "?????";
	}

	String metricValueToString(double value) {
		if (module.alarmToShow == ArcQuartetRecord.SHOW_PVALUE) {
			String s = MesquiteDouble.toStringDigitsSpecified(value, 4);
			s += " (p = " + MesquiteBigDecimal.toStringFromLog10(-value) + ")";
			return s;
		}
		else
			return MesquiteDouble.toStringDigitsSpecified(value, 4);
	}

	/* ##################################################################################################################. */
	PQ5T first_pqt = new PQ5T();
	/* ................................................................................................................. */
	int totalQuartetsPassingGlobalBonferroni = 0;
	int allQtetsOfIncluded = 0;
	double highestPValueAlarmRegardlessWhetherPasses = 0;
	double highestAsymmScoreAlarmRegardlessWhetherPasses = 0;
	double highestDiscordDominanceAlarmRegardlessWhetherPasses = 0;

	/* ................................................................................................................. *
	public void calculateAlarm(PQ5T pqt, boolean record) { // struggling with the first quartet being done twice, so in first of parallel calculation is only a dummy! Not recorded
		MesquiteString resultMessage = new MesquiteString();
		pqt.factors = module.calculatorTask.getAB5Counts(myTree.getTaxa(), pqt.focalTaxa, resultMessage);
		if (pqt.factors != null && record) {

			boolean alarm = false;
			double pValueNL = 0;
			double discordDominance = 0;
			double asymmScore = 0;

			int f0 = pqt.factors[0].getValue();
			int f1 = pqt.factors[1].getValue();
			int f2 = pqt.factors[2].getValue();

			// first version, if there is ABBA/BABA asymmetry, approx of real test (binomial on # ABBA vs. #BABA).
			MesquiteBigDecimal bH = ArcUtils.pValueCoinFlip(f0, f1);
			double approxProbability = bH.getDoubleValue();
			pValueNL = -bH.getLog10(); // remember as alarm only if below threshold
			if (pValueNL > highestPValueAlarmRegardlessWhetherPasses)
				highestPValueAlarmRegardlessWhetherPasses = pValueNL;
			if (approxProbability < module.binomialThreshold)
				alarm = true;

			// second version, if either ABBA BABA is greater than BBAA
			if (pqt.factors[0].greaterThan(pqt.factors[2]) || pqt.factors[1].greaterThan(pqt.factors[2]))
				alarm = true;
			if (f2 == 0)
				discordDominance = 2;
			else
				discordDominance = MesquiteDouble.maximum(1.0 * f0 / f2, 1.0 * f1 / f2);
			if (discordDominance > highestDiscordDominanceAlarmRegardlessWhetherPasses)
				highestDiscordDominanceAlarmRegardlessWhetherPasses = discordDominance;
			if (!module.showOnlyBonferroni && discordDominance > 1)
				alarm = true;

			// third version, asymmetry score
			// asymmScore

			int minAll = MesquiteInteger.minimum(f0, f1, f2);
			if (f0 + f1 + f2 == 0)
				asymmScore = 0;
			else
				asymmScore = 1.0 * (f0 - minAll + f1 - minAll) / (f0 + f1 + f2);

			if (asymmScore > highestAsymmScoreAlarmRegardlessWhetherPasses)
				highestAsymmScoreAlarmRegardlessWhetherPasses = asymmScore;
			/**
			 * 
			 * //System.err.println("@ pValueNL " + pValueNL + " discordDominance" + discordDominance + " asymmScore " + asymmScore); if (alarm){ int focalANode = myTree.nodeOfTaxonNumber(pqt.focalOutgroupTaxon); int focalBNode = myTree.nodeOfTaxonNumber(pqt.focalCTaxon_inOut); int focalCNode = myTree.nodeOfTaxonNumber(pqt.focalATaxon); int focalDNode = myTree.nodeOfTaxonNumber(pqt.focalBTaxon); int mrcaCD = myTree.mrca(focalCNode, myTree.nodeOfTaxonNumber(pqt.focalBTaxon)); MesquiteBigDecimal tempMBD = new MesquiteBigDecimal(0,0); tempMBD.setValueLog10(-pValueNL);
			 * tempMBD.multiply(totalValidQuartets); boolean passesGlobalBonferroni = !tempMBD.greaterThan(module.binomialThreshold, 0);
			 * 
			 * if (passesGlobalBonferroni) totalQuartetsPassingGlobalBonferroni++; ABBABABAQuartetRecord forkRecord = new ABBABABAQuartetRecord(pValueNL, asymmScore, discordDominance, mrcaCD, false, pqt.factors, mrcaCD); forkRecord.setOtherStuff(focalANode, focalBNode, passesGlobalBonferroni); forkRecord.setFocalTaxa(pqt.focalOutgroupTaxon, pqt.focalCTaxon_inOut, pqt.focalATaxon, pqt.focalBTaxon);
			 * 
			 * ABBABABAQuartetRecord tipRecordDonor = new ABBABABAQuartetRecord(pValueNL, asymmScore, discordDominance, mrcaCD, true, pqt.factors, focalBNode); tipRecordDonor.setFocalTaxa(pqt.focalOutgroupTaxon, pqt.focalCTaxon_inOut, pqt.focalATaxon, pqt.focalBTaxon); tipRecordDonor.setOtherStuff(focalANode, focalBNode, passesGlobalBonferroni); tipRecordDonor.ID = forkRecord.ID;
			 * 
			 * ABBABABAQuartetRecord tipRecordRecip = new ABBABABAQuartetRecord(pValueNL, asymmScore, discordDominance, mrcaCD, true, pqt.factors, 0); tipRecordRecip.setFocalTaxa(pqt.focalOutgroupTaxon, pqt.focalCTaxon_inOut, pqt.focalATaxon, pqt.focalBTaxon); tipRecordRecip.setOtherStuff(focalANode, focalBNode, passesGlobalBonferroni); tipRecordRecip.ID = forkRecord.ID;
			 * 
			 * insertElementInDescendingOrder((Vector)alarmQuartets.getValue(mrcaCD), forkRecord); insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalBNode), tipRecordDonor);
			 * 
			 * if (pqt.factors[0].greaterThan(pqt.factors[1])){ //abba forkRecord.receivingNode = focalCNode; tipRecordDonor.receivingNode = focalCNode; tipRecordRecip.receivingNode = focalCNode; forkRecord.sittingNode = focalDNode; tipRecordDonor.sittingNode = focalDNode; tipRecordRecip.sittingNode = focalDNode; tipRecordRecip.storedAtNode = focalCNode; insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalCNode), tipRecordRecip); //recipient } else if (pqt.factors[1].greaterThan(pqt.factors[0])){ //baba forkRecord.receivingNode = focalDNode;
			 * tipRecordDonor.receivingNode = focalDNode; tipRecordRecip.receivingNode = focalDNode; forkRecord.sittingNode = focalCNode; tipRecordDonor.sittingNode = focalCNode; tipRecordRecip.sittingNode = focalCNode; tipRecordRecip.storedAtNode = focalDNode; insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalDNode), tipRecordRecip); //recipient } else { //((Vector)alarmQuartets.getValue(mrcaCD)).addElement(new int[]{pqt.focalA, pqt.focalB, pqt.focalC, pqt.focalD}); //((Vector)alarmQuartets.getValue(mrcaCD)).addElement(new int[]{pqt.focalA, pqt.focalB,
			 * pqt.focalD, pqt.focalC}); } }
			 
		}
	}

	/* ##################################################################################################################. */
	boolean stopped = false;

	public void doCalcs() {
		if (module.suppressed)
			return;
		if (firstShow) {
			legend.setLocation(50, 20);
			firstShow = false;
		}
		alarmToShow = module.alarmToShow;
		calculationPending = true;
		highestPValueAlarmRegardlessWhetherPasses = 0;
		highestAsymmScoreAlarmRegardlessWhetherPasses = 0;
		highestDiscordDominanceAlarmRegardlessWhetherPasses = 0;
		ordinalShown = -1;

		// First, get terminal nodes in sequence, and initialize first set of 4
		terminalNodes = myTree.getTerminalNodes(myTree.getRoot());
		if (numTerminals() < 4)
			return;
		int num = numTerminals();
		alarmQtets.resetSize(myTree.getNumNodeSpaces());
		highestToOtherNode.resetSize(myTree.getNumNodeSpaces(), myTree.getNumNodeSpaces());
		for (int i = 0; i < alarmQtets.getSize(); i++) {
			Object v = alarmQtets.getValue(i);
			if (v == null)
				alarmQtets.setValue(i, new Vector());
			else
				((Vector) v).removeAllElements();
		}
		ArcUtils.designateInternals(myTree, myTree.getRoot(), excludeNR); // mark clades as entirely excluded to speed recursion
		Debugg.errln("any outgroups " + anyDesignatedNodes(outgroupNR));
	//	progIndicator = new ProgressIndicator(ownerModule.getProject(), "Searching for D-FOIL signals", "", 0, true);
		//progIndicator.toFront();

		//progIndicator.start();
		//progIndicator.setText("Calculating total number of appropriate quartets");
		PQ5T pqt = new PQ5T(); // Object to store details of quartet
		pqt.ID = 1;
		pqt.quintetTips = null;

		if (numQuartetsAsExchangeable == null || numQuartetsAsExchangeable.length != myTree.getNumNodeSpaces()) {
			numQuartetsAsExchangeable = new int[myTree.getNumNodeSpaces()];
			// numQuartetsAsPlayer =new int[myTree.getNumNodeSpaces()];
			// numQuartetsAsFork =new int[myTree.getNumNodeSpaces()];
		}
		else
			for (int i = 0; i < myTree.getNumNodeSpaces(); i++) {
				numQuartetsAsExchangeable[i] = 0;
				// numQuartetsAsPlayer[i] = 0;
				// numQuartetsAsFork[i] = 0;
			}
		pqt.quintetTips = new boolean[num];

		int[] focals = null;

		totalValidQtets = 0;
		allQtetsOfIncluded = 0;

		Debugg.errln("COUNTING ########## " + totalValidQtets);
		
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer();
		outputBuffer.append("#chrom	position	AAAAA	AAABA	AABAA	AABBA	ABAAA	ABABA	ABBAA	ABBBA	BAAAA	BAABA	BABAA	BABBA	BBAAA	BBABA	BBBAA	BBBBA");
		while ((focals = getNextFocalTipNodes(focals, pqt, true)) != null) {
			totalValidQtets++;
			pqt.factors = module.calculatorTask.getAB5Counts(myTree.getTaxa(),  pqt.focalTaxa,  null);
			String quintetName = "\nq";
			for (int i = 0; i<5; i++)
				quintetName += "_" +  pqt.focalTaxa[i];
			outputBuffer.append(quintetName);
			outputBuffer.append("\t0");
			for (int i = 0; i<16; i++)
				outputBuffer.append("\t" + pqt.factors[i]);
		//	if (totalValidQtets % 1000 == 0)
		//		progIndicator.setText("Calculating total number of appropriate quartets: " + totalValidQtets);
		}
		Debugg.errln("[" + outputBuffer + "]");
		MesquiteFile.putFileContents(module.supportDirectory+"patternCounts.txt", outputBuffer,false, false);
		Debugg.errln("COUNTED ########## " + totalValidQtets);

		ownerModule.logln("Total number of valid quartets: " + totalValidQtets + "; total number of quartets among included taxa: " + allQtetsOfIncluded);

		currentFocals = null;
		first_pqt.quintetTips = new boolean[numTerminals()];
		first_pqt.ID = 3;

	//	progIndicator.setTotalValue(totalValidQtets);
	//	progIndicator.setText("Examining " + totalValidQtets + " quartets", true, true);
		stopped = false;
		startTime = System.currentTimeMillis();
		module.showSupportDirectory();
		
		
		
		module.dfoilRunner.runDFOIL(module.supportDirectory+"patternCounts.txt", new MesquiteCommand("resultsReturned", this));
/*
		RUN
		
		module.logln("Time used for ABBA-BABA search " + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		module.okToReuse = true;
		numCompleted = totalValidQtets;

		progIndicator.setText("Sorting quartets with signal", true, true);

		arcsHighestToLowest.removeAllElements();
		for (int i = 0; i < numTerminals(); i++) { // find all highest arcs between terminal nodes
			Vector alarms = (Vector) alarmQtets.getValue(terminalNodes[i]);
			if (alarms != null) {
				for (int k = 0; k < alarms.size(); k++) { // Finding the biggest too or from each to each other
					AB5QtetRecord qRecord = (AB5QtetRecord) alarms.elementAt(k);
					if (qRecord.receivingNode == terminalNodes[i]) {
						insertElementInDescendingOrder(arcsHighestToLowest, qRecord);
					}
				}
			}
		}

		double[] xPos = treeDisplay.getTreeDrawing().x;
		double[] yPos = treeDisplay.getTreeDrawing().y;

		longestArc = 0;
		highestOrdinal = 0;
		for (int i = 0; i < arcsHighestToLowest.size(); i++) {
			AB5QtetRecord qR = (AB5QtetRecord) arcsHighestToLowest.elementAt(i);
			if (qR != null && qR.getAlarmLevel(alarmToShow) > 0) {
				highestOrdinal++;
				if (treeDisplay.isUp() || treeDisplay.isDown())
					longestArc = MesquiteDouble.maximum(longestArc, Math.abs(xPos[qR.receivingNode] - xPos[qR.donatingNode]));
				else
					longestArc = MesquiteDouble.maximum(longestArc, Math.abs(yPos[qR.receivingNode] - yPos[qR.donatingNode]));

			}
		}
		progIndicator.goAway();
		calculationPending = false;
		calculationsStale = false;

		// ========== PREPARING GENERAL LEGEND MESSAGE REPORTING CALCULATIONS ==========
		String cSLM = "";
		if (numCompleted < totalValidQtets)
			cSLM = "\n---\nINCOMPLETE SEARCH. " + numCompleted + " of " + totalValidQtets + " total appropriate quartets examined. Quartets using tips toward the right side of the tree will be underrepresented.";
		else
			cSLM = "\n" + (highestOrdinal) + " quartets in the tree show signal of introgression, out of " + totalValidQtets + " total quartets.";
		if (highestOrdinal < 1) {
			double highestAsymmScoreAlarmRegardlessWhetherPasses = 0;
			double highestDiscordDominanceAlarmRegardlessWhetherPasses = 0;
			if (module.alarmToShow == ArcQuartetRecord.SHOW_PVALUE)
				cSLM += "\nHighest signal found: " + MesquiteBigDecimal.toStringFromLog10(-highestPValueAlarmRegardlessWhetherPasses);
			else if (module.alarmToShow == ArcQuartetRecord.SHOW_ASYMMSCORE)
				cSLM += "\nHighest signal found: " + MesquiteDouble.toStringDigitsSpecified(highestAsymmScoreAlarmRegardlessWhetherPasses, 5);
			else if (module.alarmToShow == ArcQuartetRecord.SHOW_DISCORDDOM)
				cSLM += "\nHighest signal found: " + MesquiteDouble.toStringDigitsSpecified(highestDiscordDominanceAlarmRegardlessWhetherPasses, 5);

		}
		if (module.alarmToShow == ArcQuartetRecord.SHOW_PVALUE)
			cSLM += " (The signal in " + totalQuartetsPassingGlobalBonferroni + " of these quartets is strong enough to be still significant under a Bonferroni correction for the total number of quartet comparisons, given the alpha chosen in Calculations Options.)";
		if (arcsHighestToLowest.size() > 0) {
			AB5QtetRecord qR = (AB5QtetRecord) arcsHighestToLowest.elementAt(0);
			cSLM += "\nHighest signal overall: " + qR.summary();
		}
		if (module.alarmToShow == ArcQuartetRecord.SHOW_PVALUE) {
			cSLM += "\nBonferroni correction: ";
			if (!module.showOnlyBonferroni)
				cSLM += "OFF (all individually significant signals shown)";
			else
				cSLM += "ON (only signals passing corrected alpha shown)";
		}
		cSLM += "\n---\n";
		if (!anyDesignatedNodes(outgroupNR))
			cSLM += "\nSelect taxa in order to indicate the quartets' potential outgroup taxon";
		cSLM += "\nBlue terminal branches show relative strength of signal for introgression to or from taxon." + "\nOrange internal branches show relative strength of signal for introgression in a quartet" + " involving a descendant taxon of the branch, and some taxon outside the clade.";
		if (anyDesignatedNodes(outgroupNR))
			cSLM += "\nViolet spots show taxa designated as outgroups.";
		if (anyDesignatedNodes(excludeNR))
			cSLM += "\nX's show taxa excluded from the calculations.";
		if (anyDesignatedNodes(excludeNR))
			cSLM += "\nSmall grey spots show taxa hidden from the display, though they are included in the calculations.";
		calculationsSummaryLegendMessage = cSLM;

		refresh();
		// summarizeQuartets((Vector)alarmQuartets.getValue(12), "In CSLM");
		// ============================================================

		if (System.currentTimeMillis() - startTime > 60000)
			MesquiteMessage.beep();
			*/
	}
	long startTime = 0;
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Results returned", "[success or failure]", commandName, "resultsReturned")) {
			String s= parser.getFirstToken(arguments);
			if (s.equals("success"))
				harvestDFOILResults();

		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	void harvestDFOILResults(){
		DFOILResult[] grr = module.dfoilRunner.getDFOILResults();

		module.logln("Time used for D-FOIL survey " + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		module.logln("Processing results");
		int numSignals = 0;
		if (grr == null || grr.length<2){
		}
		else {
			for (int i = 1; i< grr.length; i++){
				DFOILResult result = grr[i];
				if (result.hasSignalBasicAlpha()) {
					registerAlarm(result);
					numSignals++;
				}
			}
		}
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/


		arcsHighestToLowest.removeAllElements();
		for (int i = 0; i< numTerminals(); i++){  //find all highest arcs between terminal nodes
			Vector alarms = (Vector)alarmQtets.getValue(terminalNodes[i]); 
			if (alarms != null) {
				for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
					AB5QtetRecord qRecord = (AB5QtetRecord)alarms.elementAt(k);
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
			AB5QtetRecord qR = (AB5QtetRecord)arcsHighestToLowest.elementAt(i);
			if (qR != null && qR.getAlarmLevel(alarmToShow)>0){
				highestOrdinal++;
				/*if (qR.result.conclusion != ArcQuartetRecord.unsampledIntrConclusion){
					if (treeDisplay.isUp() || treeDisplay.isDown())
						longestArc = MesquiteDouble.maximum(longestArc, Math.abs(xPos[qR.receivingNode]- xPos[qR.donatingNode]));
					else
						longestArc = MesquiteDouble.maximum(longestArc, Math.abs(yPos[qR.receivingNode]- yPos[qR.donatingNode]));
				}*/
			}
		}
		calculationPending = false;
		calculationsStale = false;
		resetLegend(null, true, true);
		//========== PREPARING GENERAL LEGEND MESSAGE REPORTING CALCULATIONS ==========
		String cSLM = "";
		if (numSignals>0)
			cSLM += "Signal found in " + numSignals + " out of " + totalValidQtets + " total triplets.";
		if (arcsHighestToLowest.size()>0){
			AB5QtetRecord qR = (AB5QtetRecord)arcsHighestToLowest.elementAt(0);
			cSLM += "\nHighest signal overall: " + qR.summary();
		}
		cSLM += "\n---\n";
		if (!anyDesignatedNodes(outgroupNR))
			cSLM += "\nSelect taxa in order to indicate the quartets' potential outgroup taxon"; 
		cSLM += "\nBlue terminal branches show relative strength of signal for introgression to or from taxon."
				+ "\nOrange internal branches show relative strength of signal for introgression in a quartet"
				+" involving a descendant taxon of the branch, and some taxon outside the clade.";
		if (anyDesignatedNodes(outgroupNR))
			cSLM += "\nViolet spots show taxa designated as outgroups.";
		if (anyDesignatedNodes(excludeNR))
			cSLM += "\nX's show taxa excluded from the calculations.";
		if (anyDesignatedNodes(excludeNR))
			cSLM += "\nSmall grey spots show taxa hidden from the display, though they are included in the calculations.";
		calculationsSummaryLegendMessage = cSLM;
		
		refresh();
		//summarizeQuartets((Vector)alarmQuartets.getValue(12), "In CSLM"); 
		//============================================================

		if (System.currentTimeMillis() - startTime > 60000)
			MesquiteMessage.beep();

	}
	
	/* ................................................................................................................. */
	public void registerAlarm(DFOILResult result){  
		if (result.hasSignalBasicAlpha() && result.fromP>0 && result.toP >0){
			
			int[] nodes = new int[5];
			for (int i = 0; i<5; i++)
				nodes[i] = myTree.nodeOfTaxonNumber(result.focalTaxa[i]);
			Debugg.errln("" + result);
			int fromNode = nodes[result.fromP-1];
			AB5QtetRecord  tipRecordDonor = new AB5QtetRecord(result, true, fromNode);
			tipRecordDonor.donatingNode = fromNode;
		//tipRecordDonor.ID = result.ID;
			//tipRecordRecip.ID = result.ID;
			insertElementInDescendingOrder((Vector)alarmQtets.getValue(fromNode), tipRecordDonor);
			if (result.bothWays){
				int anc = 0;
				if (result.toP == 12)
					anc = myTree.mrca(nodes[0], nodes[1]);
				else if (result.toP == 34)
					anc = myTree.mrca(nodes[2], nodes[3]);

				AB5QtetRecord  tipRecordRecip = new AB5QtetRecord(result, false, anc);
				tipRecordRecip.receivingNode = anc;
				tipRecordDonor.receivingNode = anc;
				tipRecordRecip.donatingNode = fromNode;
				insertElementInDescendingOrder((Vector)alarmQtets.getValue(anc), tipRecordRecip);  //recipient
			}
			else  {
				int toNode = nodes[result.toP-1];
				
				AB5QtetRecord  tipRecordRecip = new AB5QtetRecord(result, true, toNode);
				tipRecordRecip.receivingNode = toNode;
				tipRecordDonor.receivingNode = toNode;
				tipRecordRecip.donatingNode = fromNode;
				insertElementInDescendingOrder((Vector)alarmQtets.getValue(toNode), tipRecordRecip);  //recipient
			}

		}	}

	protected boolean showableQuartetArc(ArcQuartetRecord qRecord, int cladeFocusNode, int tipFocusNode, boolean global, boolean countCladeContext, boolean pureDisplayContext) {
		if (module.showOnlyBonferroni && !((AB5QtetRecord) qRecord).passesGlobalBonferroni)
			return false; // already figured out in calculations
		return super.showableQuartetArc(qRecord, cladeFocusNode, tipFocusNode, global, countCladeContext, pureDisplayContext);
	}

	/*-----------------------------------------*/
	public void turnOff() {
		super.turnOff();
	}

}

/* ======================================================================== */
