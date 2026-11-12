/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.DsuiteSurvey;
/*~~  */

import java.awt.Checkbox;
import java.awt.Label;
import java.awt.event.KeyEvent;
import java.util.Vector;

import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.categ.lib.MCategoricalDistribution;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.IntegerField;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTimer;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.Notification;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.MatrixSourceCoord;
import mesquite.lib.duties.TreeWindowAssistantISGA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquiteSubmenuSpec;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.RadioButtons;
import mesquite.soga.DsuiteRunner.DsuiteRunner;
import mesquite.soga.lib.AB5Calculator;
import mesquite.soga.lib.ArcOperator;
import mesquite.soga.lib.ArcQuartetRecord;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.DsuiteResult;

/*======================================================================== */

public class DsuiteSurvey extends TreeWindowAssistantISGA {

	DsuiteSearchOperator operator = null;
	DsuiteRunner dsuiteRunner;
	boolean suppressed = true; // until script is done, or options answered
	MesquiteCommand ctC;
	MesquiteString calcTaskName;
	int lastTouched = 0;
	boolean okToReuse = true;
	MesquiteCommand calculateCommand;
	MatrixSourceCoord characterSourceTask;
	// OPTIONS
	int numThreads = 1;
	double pThreshold = 0.05;
	int kParam = 20;
	static final int NegLogPValue = 0;
	static final int f4Ratio = 1;
	int toShow = NegLogPValue;

	boolean showFBranchChart = false;
	boolean showFolderAfter = false;
	boolean useVisibleFolder = false;

	MesquiteMenuItemSpec mmSelectSignal, mmSelectConcordant, nextLowerMmis;
	String supportDirectory = null;
	/* ................................................................................................................. */
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		makeMenu("Dsuite_Survey");
		if (dsuiteRunner == null)
			dsuiteRunner = (DsuiteRunner)hireNamedEmployee(DsuiteRunner.class, "#DsuiteRunner");
		if (dsuiteRunner == null) {
			return sorry(getName() + " couldn't start because DsuiteRunner not successfully started.");
		}
		//SEE AB5BySNPs for managing character source
		characterSourceTask = (MatrixSourceCoord) hireNamedEmployee(MatrixSourceCoord.class, "#CharMatrixCoordIndep", DNAState.class);
		if (characterSourceTask == null) {
			return sorry(getName() + " couldn't start because no source of characters was obtained.");
		}
		if (!MesquiteThread.isScripting()){
			if (!queryOptions(null, null))
				return false;
		}
		calculateCommand = makeCommand("recalculate", this);

		MesquiteMenuItemSpec mmis = addMenuItem("Calculate", calculateCommand);
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));
		addMenuItem("Dsuite Survey Options...", new MesquiteCommand("queryOptions", this));

		addMenuItem("-", null);
		addMenuItem("Close Dsuite Survey", makeCommand("close", this));


		addMenuItem("-", null);
		addMenuItem("Contrast & Color of Signals...", new MesquiteCommand("queryContrast", this));
		addMenuItem("Signal Filters...", new MesquiteCommand("querySignalShow", this));
		nextLowerMmis = addMenuItem("Show Quartet of Highest Signal", new MesquiteCommand("nextLower", this));
		nextLowerMmis.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		MesquiteMenuItemSpec nextHigherMmis = addMenuItem("Next Higher Signal", new MesquiteCommand("nextHigher", this));
		nextHigherMmis.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		mmis = addMenuItem("Show All Signals", new MesquiteCommand("showAll", this));
		addMenuItem("-", null);

		mmis.setShortcut(KeyEvent.VK_A); // all
		mmis.setShortcutNeedsShift(true);

		addMenuItem("-", null);
		addMenuItem("Save Signals to File...", new MesquiteCommand("saveSignals", this));
		addMenuItem("-", null);
		supportDirectory = createSupportDirectory() + MesquiteFile.fileSeparator;  

		return true;
	}

	/* ................................................................................................................. */
	public TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) { // ONE ONLY
		operator = new DsuiteSearchOperator(this, treeDisplay, numThreads);
		return operator;
	}
	/* ................................................................................................................. */

	boolean queryOptions(MesquiteBoolean recalcNeeded, MesquiteBoolean reArcNeeded) {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(), "Dsuite options", buttonPressed); 
		MesquiteInteger mi = new MesquiteInteger(4);
		dialog.addLabel("Dsuite calculation options");
		IntegerField kField = dialog.addIntegerField("Number of Jackknife blocks (=k; def. 20)", kParam, 5, 1, 99999);
		Checkbox showFBranchCB = dialog.addCheckBox("Show Fbranch chart", showFBranchChart);
		dialog.addHorizontalLine(1);
		dialog.addLabel("Display options");
		dialog.addLabel("Show signal strength by:", Label.LEFT);
		RadioButtons rb = dialog.addRadioButtons(new String[]{"-log P-value","f4 ratio"},toShow);
		DoubleField pField = dialog.addDoubleField("P-value threshold (alpha)", pThreshold, 5, 0, 1);

		dialog.addHorizontalLine(1);
		//Note: should work directly in visible folder, but it's not executing (ProcessBuilder result 126) in DsuiteRunner
		Checkbox useVisibleFolderCB = dialog.addCheckBox("Make visible the folder containing analysis files", useVisibleFolder);
		Checkbox showFolderAfterCB = dialog.addCheckBox("Show analysis folder after completion", showFolderAfter);
		dialog.addBlankLine();


		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue() == 0) {
			showFBranchChart = showFBranchCB.getState();
			showFolderAfter = showFolderAfterCB.getState();
			useVisibleFolder = useVisibleFolderCB.getState();
			if (recalcNeeded != null && kParam != kField.getValue())
				recalcNeeded.setValue(true);
			kParam = kField.getValue();
			if (reArcNeeded != null && pThreshold != pField.getValue())
				reArcNeeded.setValue(true);
			pThreshold = pField.getValue();
			toShow = rb.getValue();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue() == 0);
	}

	/* ................................................................................................................. */
	/* ................................................................................................................. */
	public String preparePreferencesForXML() {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "showFBranchChart", showFBranchChart);
		StringUtil.appendXMLTag(buffer, 2, "useVisibleFolder", useVisibleFolder);
		StringUtil.appendXMLTag(buffer, 2, "showFolderAfter", showFolderAfter);
		return buffer.toString();
	}

	/* ................................................................................................................. */
	public void processSingleXMLPreference(String tag, String content) {
		if ("showFBranchChart".equalsIgnoreCase(tag))
			showFBranchChart = MesquiteBoolean.fromTrueFalseString(content);
		if ("showFolderAfter".equalsIgnoreCase(tag))
			showFolderAfter = MesquiteBoolean.fromTrueFalseString(content);
		if ("useVisibleFolder".equalsIgnoreCase(tag))
			useVisibleFolder = MesquiteBoolean.fromTrueFalseString(content);
	}

	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getMatrixSource", characterSourceTask);
		temp.addLine("pThreshold " + pThreshold);
		temp.addLine("kParam " + kParam);
		temp.addLine("showFBranchChart " + showFBranchChart);
		temp.addLine("useVisibleFolder " + useVisibleFolder);
		temp.addLine("showFolderAfter " + showFolderAfter);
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
			if (operator == null)
				return null;
			operator.doCalcs();
			operator.refresh();
		}
		else if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getURLString(),  false);
		}
		else if (checker.compare(this.getClass(), "Undoes suppression of calculations when scripting", null, commandName, "getOperator")) {
			return operator;
		}
		else if (checker.compare(this.getClass(), "Gets the matrix source task", null, commandName, "getMatrixSource")) {
			return characterSourceTask;
		}

		else if (checker.compare(this.getClass(), "Here just to eat up commands to thread employees", null, commandName, "getEmployee")) {
			return null;
		}

		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryContrast")) {
			if (operator.queryContrast()) {
				if (!MesquiteThread.isScripting()) {
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "querySignalShow")) {
			if (operator.querySignalShow()){
				if (!MesquiteThread.isScripting()){
					operator.reprocessSignalArcs();
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "queryOptions")) {
			MesquiteBoolean recalc = new MesquiteBoolean(false);
			MesquiteBoolean reArc = new MesquiteBoolean(false);
			if (queryOptions(recalc, reArc)){
				if (!MesquiteThread.isScripting()){
					if (recalc.getValue())
						operator.doCalcs();
					else if (reArc.getValue())
						operator.reprocessSignalArcs();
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
		else if (checker.compare(this.getClass(), "Shows next lower signal", null, commandName, "nextLower")) {
			operator.nextLower();
		}
		else if (checker.compare(this.getClass(), "Show all signal", null, commandName, "showAll")) {
			operator.showAll();
		}
		else if (checker.compare(this.getClass(), "Shows the FBranch chart when done.", "[true or false]", commandName, "showFBranchChart")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showFBranchChart) {
				showFBranchChart = temp;
			}
		}
		else if (checker.compare(this.getClass(), "Shows folder.", "[true or false]", commandName, "showFolderAfter")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showFolderAfter) {
				showFolderAfter = temp;
			}
		}
		else if (checker.compare(this.getClass(), "Uses a visible folder.", "[true or false]", commandName, "useVisibleFolder")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != useVisibleFolder) {
				useVisibleFolder = temp;
			}
		}

		else if (checker.compare(this.getClass(), "Sets k parameter.", "[integer]", commandName, "kParam")) {
			parser.setString(arguments);
			int s = MesquiteInteger.fromString(parser);
			if (MesquiteInteger.isCombinable(s)) {
				kParam = s;
				if (!MesquiteThread.isScripting()) {
					operator.doCalcs();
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
					operator.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Turns off the Dsuite survey", null, commandName, "close")) {
			operator.turnOff();
			iQuit();
			resetContainingMenuBar();
		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}
	/* ................................................................................................................. */
	public boolean requestPrimaryChoice () {
		return true;
	}

	/* ................................................................................................................. *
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
		return "Dsuite Survey";
	}

	/* ................................................................................................................. */
	public boolean isPrerelease() {
		return true;
	}

	/* ................................................................................................................. */
	/** returns current parameters, for logging etc.. *
	public String getParameters() {
		if (calculatorTask == null)
			return "";
		return "Survey for ABBA-BABA signals using:" + calculatorTask.getNameAndParameters();
	}

	/* ................................................................................................................. */
	public String getExplanation() {
		return "Surveys a tree for ABBA-BABA signals using Dsuite.";
	}

	public void setTree(Tree tree) {
		// let this happen via tree display extra
		// if (operator != null)
		// operator.setTree(tree);
	}

	/** Returns a String containing the URL for this module */
	public String getURLString(){
		return getPath() + "index.html";
	}

}

/* ======================================================================== */
class DsuiteSearchOperator extends ArcOperator {

	DsuiteSurvey module;

	public DsuiteSearchOperator(DsuiteSurvey ownerModule, TreeDisplay treeDisplay, int numThreads) {
		super(ownerModule, treeDisplay, 400, 200, 100);
		module = ownerModule;
		legend.setQueryURL(module.getURLString());
		legend.setCalculateCommand(module.calculateCommand);
		resetLegend(true, false);
		widthContrast = 2; //"None", "Proportional — s", "Medium — s^2", "High — s^3", "Very high — s^4", "Exponential — 2^(10*(s-1))", "Exponential high — 2^(100*(s-1))", "11"},widthContrast);
		colorContrast = 3; //"None", "Softened — √s", "Proportional — s", "Medium — s^2", "High — s^3", "Very high — s^5", "Exponential — 2^(10*(s-1))", "Exponential high — 2^(100*(s-1))"},colorContrast);
	}

	public String getNameForCommands() {
		return "Dsuite";
	}
	public boolean usesOutgroups(){ return true; }
	public boolean usesExcluded(){ return true; }
	public boolean permitFocalNode(){ return true; }
	public boolean permitFocalClade(){ return true; }
	public boolean permitFocalCladeAsTip(){ return false; }
	public boolean permitHidden(){ return true; }
	public boolean permitFocalNodeAsInternal(){return false;}

	public void prepareLegendIntro() {
		legend.setTitleText("Dsuite Survey using ABBA-BABA test on biallelic sites");
		if (calculationPending)
			legend.setScrollText("Calculations in progress");
		else if (calculationsStale)
			legend.setScrollText("Calculations needed. Select Calculate in menu");
		legend.setShowingText(getSignalExplanation());
	}

	public String getSignalExplanation() {
		return "\nSignal measured by " + metricExplanation();
	}

	public boolean canDistinguishPolarized() {
		return false;
	}
	public boolean canDistinguishBidirectional() {
		return false;
	}

	public boolean canDistinguishGhost() {
		return false;
	}


	protected void resetSelectSubmenu() {
		DsuiteQtetRecord shownQuartet = (DsuiteQtetRecord) ordinalArcShown();
		if ((ordinalShown < 0 || myTree == null || shownQuartet == null)) {
			module.nextLowerMmis.setName("Show Quartet of Highest Signal");
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else { // ordinal being shown
			module.nextLowerMmis.setName("Next Lower Signal");
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}

	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Results returned", "[success or failure]", commandName, "resultsReturned")) {
			String s= parser.getFirstToken(arguments);
			if (s.equals("success"))
				harvestDsuiteResults();
			else {
				legend.setScrollText( "Calculations failed.");

				refresh();
				if (progIndicator!= null)
					progIndicator.goAway();
			}

		}
		else
			return super.doCommand(commandName, arguments, checker);
		return null;
	}



	/* ................................................................................................................. */


	/* ................................................................................................................. */
	class DsuiteQtetRecord extends ArcQuartetRecord {
		//boolean passesGlobalBonferroni = false;
		public double Dstatistic, ZScore, pValue, f4Ratio;
		int BBAA, ABBA, BABA;
		public int p1, p2, p3;
		//boolean significantByDsuite = false;
		DsuiteResult result;
		/*from Malinski et al.: "The
		site patterns are ordered such that the pattern BBAA refers to P1
		and P2 sharing the derived allele, ABBA to P2 and P3 sharing the
		derived allele, and BABA to P1 and P3 sharing the derived allele."*/
		public DsuiteQtetRecord(DsuiteResult result, boolean tipRecord, int storedAtNode) {
			super(0, tipRecord, storedAtNode);
			this.result = result;
			Dstatistic = result.Dstatistic;
			ZScore = result.ZScore;
			pValue = result.pValue;
			f4Ratio = result.f4Ratio;
			BBAA = result.BBAA;
			ABBA = result.ABBA;
			BABA = result.BABA;
			focalTaxa = new int[4];  //taxa
			focalTaxa[0] = result.outgroup; 
			focalTaxa[1] = result.p3; //the C_inOut
			if (result.ABBA>result.BABA){
				focalTaxa[2]=result.p2;  //introgressedAB
				focalTaxa[3]=result.p1; //sitterAB
			}
			else {
				focalTaxa[2]=result.p1; //introgressedAB
				focalTaxa[3]=result.p2; //sitterAB
			}
			//from ABBABABA survey		focalTaxa[0] = outgroup; focalTaxa[1] = C_inOut; focalTaxa[2]=introgressedAB; focalTaxa[3]=sitterAB;

			this.forkNode = 0;
			this.tipRecord = tipRecord;
			this.storedAtNode = storedAtNode;
			resetConclusion();
			//significantByDsuite = result.hasSignalByDsuite();
		}

		public ArcQuartetRecord getClone(){
			DsuiteQtetRecord clone = new DsuiteQtetRecord(result, tipRecord, storedAtNode);
			return clone;
		}
		/*	void setOtherStuff(int outgroupNode, int donatingNode, boolean passesGlobalBonferroni) {
			this.outgroupNode = outgroupNode;
			this.donatingNode = donatingNode;
			this.passesGlobalBonferroni = passesGlobalBonferroni;
		}
		 */
		public void resetConclusion(){
			if (result.pValue<module.pThreshold)
				conclusion = ArcQuartetRecord.introgressionUnpolarized;
			else
				conclusion = ArcQuartetRecord.noIntrogressionFound;
		}
		public boolean showable(){
			return pValue < module.pThreshold;  
		}
		public double getSignalLevel(){
			if (module.toShow == module.NegLogPValue)
				return -Math.log10(pValue);
			return f4Ratio;
		}



		public String summary() {
			String s = "";

			//	s += " " + metricExplanationVeryShort() + ": " + metricValueToString(getSignalLevel());
			s += "\nP-value: " + MesquiteDouble.toString4(pValue) + " (-log10 P = " + MesquiteDouble.toString4(-Math.log10(pValue)) + ")";
			s += "\nf4 ratio: " + MesquiteDouble.toString4(f4Ratio);
			s += "\nDiscordance imbalance: " + ABBA +" vs " + BABA + " (vs. " + BBAA + ")";
			if (conclusion == ArcQuartetRecord.introgressionUnpolarized)
				s += "(unpolarized)";
			//	if (factors != null)
			//		s += " Discordance imbalance: " + factors[0] + " vs " + factors[1] + " (vs. " + factors[2] + ")";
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

		public String getOrdinalMessage(int ordinalShown) {
			String ordinalMessage = "Quartet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(getSignalLevel(), 4) + ", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown + 1, true) + " highest. ";
			//	ordinalMessage += "\nDiscordance imbalance: " + factors[0] + " vs " + factors[1] + " (vs. " + factors[2] + ").";
			ordinalMessage += "\nSignal of introgression is between " + introgressedName() + " and " + donatingName() + "\n";
			ordinalMessage += "SUMMARY: " + summary();
			return ordinalMessage;
		}
	}



	/* ................................................................................................................. */
	String metricExplanation() {
		
		if (module == null || module.toShow == module.NegLogPValue)
			return "-Log10 p Value";
		return "f4 Ratio";
	}

	/* ................................................................................................................. */
	String metricExplanationVeryShort() {
		if (module.toShow == module.NegLogPValue)
			return "-Log10 p Value";
		return "f4 Ratio";
	}

	String metricValueToString(double value) {
		return MesquiteDouble.toStringDigitsSpecified(value, 4);
	}

	/* ##################################################################################################################. */
	/* ##################################################################################################################. */
	boolean stopped = false;

	public void doCalcs() {
		totalValidSets = 0;
		if (module.suppressed)
			return;

		if (firstShow) {
			//legend.setLocation(50, 20);
			firstShow = false;
		}
		int outgroupNode = ArcUtils.findOutgroupNode(myTree, myTree.getRoot());
		if (outgroupNode <0){
			if (outgroupNode == -1)
				module.discreetAlert("You need to have one outgroup taxon specified using the outgroup tool (the violet spot).");
			else
				module.discreetAlert("You need to have exactly one outgroup taxon specified using the outgroup tool (the violet spot).");
			return;
		}

		calculationPending = true;
		ordinalShown = -1;
		legend.setScrollText("Calculations in progress");
		resetLegend(true, true);
		int num = numTerminals();
		prepareSignalArcs(myTree);
		ArcUtils.designateInternals(myTree, myTree.getRoot(), excludeNR); // mark clades as entirely excluded to speed recursion

		startTime = System.currentTimeMillis();

		stopped = false;
		startTime = System.currentTimeMillis();
		MCategoricalDistribution matrix = (MCategoricalDistribution)module.characterSourceTask.getCurrentMatrix(myTree.getTaxa());
		DNAData data = (DNAData)matrix.getParentData();
		matrixName = data.getName();
		legend.setParamsText("Matrix: " + matrixName);
		resetLegend(true, false);
		int outgroupTaxon = myTree.taxonNumberOfNode(outgroupNode);
		//Save VCF file
		ProgressIndicator progIndicator = new ProgressIndicator(ownerModule.getProject(),"Dsuite", "", 3, false);
		progIndicator.toFront();
		progIndicator.start();
		module.dsuiteRunner.runDsuite(data, myTree, outgroupTaxon, module.supportDirectory, module.showFBranchChart, module.useVisibleFolder, module.showFolderAfter, new MesquiteCommand("resultsReturned", this), progIndicator);
	}
	long startTime = 0;
	String matrixName = "";


	private void harvestSignals(MesquiteTree tree, int node) { // returns bits of focal taxa in clade
		Vector alarms = (Vector)signalArcs.getValue(node); 
		if (alarms != null) {
			for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
				DsuiteQtetRecord qRecord = (DsuiteQtetRecord)alarms.elementAt(k);
				if (qRecord.receivingNode == node){
					insertElementInDescendingOrder(arcsHighestToLowest, qRecord);
				}
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			harvestSignals(tree, d);
		}
	}

	int numSignals = 0;
	void harvestDsuiteResults(){
		legend.setScrollText("Calculations done");
		DsuiteResult[] grr = module.dsuiteRunner.getDsuiteResults();
		module.logln("Time used by Dsuite " + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		module.logln("Processing results");
		if (grr == null || grr.length<1){
			module.logln("No results obtained");
		}
		else {
			totalValidSets = grr.length;
			for (int i = 1; i< grr.length; i++){
				DsuiteResult result = grr[i];
				if (result.pValue < 0.05) {
					registerSignal(result);
					numSignals++;
				}
			}
		}
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/

		processSignalArcsForDisplay(myTree);
		

		/*
		longestArc = 0;
		highestOrdinal = 0;
		for (int i=0; i<arcsHighestToLowest.size(); i++) {
			DsuiteQtetRecord qR = (DsuiteQtetRecord)arcsHighestToLowest.elementAt(i);
			if (qR != null && qR.getSignalLevel()>0){
				highestOrdinal++;

			}
		}*/
		calculationPending = false;
		calculationsStale = false;
		resetLegend(true, true);
		//========== PREPARING GENERAL LEGEND MESSAGE REPORTING CALCULATIONS ==========
		resetDefaultScrollText();
		legend.setNodesSetText(myTree);
		legend.setParamsText("Matrix: " + matrixName);
		refresh();
		if (progIndicator!= null)
			progIndicator.goAway();

		if (System.currentTimeMillis() - startTime > 60000)
			MesquiteMessage.beep();

	}
	public String getDefaultScrollText(){
		if (calculationsStale)
			return "Calculations need to be done. Select Calculate in menu.";
		else if (calculationPending)
			return "Calculations in progress.";
		String cSLM = "";
		if (numSignals>0){
			cSLM += "Signal found in " + numSignals + " out of " + totalValidSets + " total quartets.";
			cSLM += "\n" + (highestOrdinal) + " of these signals pass the various filters to be shown now.";
		}
		else
			cSLM += "No signals found in the " + totalValidSets + " total quartets.";
		if (arcsHighestToLowest.size()>0){
			DsuiteQtetRecord qR = (DsuiteQtetRecord)arcsHighestToLowest.elementAt(0);
			cSLM += "\nHighest signal overall: " + qR.summary();
		}

		return cSLM;
	}

	void resetDefaultScrollText(){
		legend.setScrollText(getDefaultScrollText());
		resetLegend(true, false);
	}
	public void processSignalArcsForDisplay(Tree tree){
		
		super.processSignalArcsForDisplay(tree);
		resetDefaultScrollText();
	}

	/* ................................................................................................................. */
	void registerSignal(DsuiteResult result){  
			int fromNode = myTree.nodeOfTaxonNumber(result.p3); //p3 is one of the participants for sure
			DsuiteQtetRecord  tipRecordDonor = new DsuiteQtetRecord(result, true, fromNode);
			tipRecordDonor.donatingNode = fromNode;
			insertElementInDescendingOrder((Vector)signalArcs.getValue(fromNode), tipRecordDonor);

			// that one's focal[2] will nowr ecord the other participating node. Treat it as a recipient
			int toNode = myTree.nodeOfTaxonNumber(tipRecordDonor.focalTaxa[2]);
			DsuiteQtetRecord  tipRecordRecip = new DsuiteQtetRecord(result, true, toNode);
			tipRecordRecip.receivingNode = toNode;
			tipRecordDonor.receivingNode = toNode;
			tipRecordRecip.donatingNode = fromNode;
			insertElementInDescendingOrder((Vector)signalArcs.getValue(toNode), tipRecordRecip);  //recipient
	}

	protected boolean showableArc(ArcQuartetRecord qRecord, int cladeFocusNode, int tipFocusNode, boolean global, boolean countCladeContext, boolean pureDisplayContext) {
		return super.showableArc(qRecord, cladeFocusNode, tipFocusNode, global, countCladeContext, pureDisplayContext);
	}
	public void refresh(){
		super.refresh();
	}
	/*-----------------------------------------*/
	public void turnOff() {
		super.turnOff();
	}

}

/* ======================================================================== */
