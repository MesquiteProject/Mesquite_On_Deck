/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.lib;

import java.awt.Color;
import java.awt.Graphics;
import java.util.Vector;

import mesquite.categ.lib.CategoricalState;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Commandable;
import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTimer;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.NameReference;
import mesquite.lib.ObjectArray;
import mesquite.lib.ResultCodes;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterState;
import mesquite.lib.parallel.ParallelParams;
import mesquite.lib.parallel.Parallelizable;
import mesquite.lib.parallel.Parallelizer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayBkgdExtra;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayRequests;
import mesquite.lib.tree.TreeDrawing;
import mesquite.lib.tree.TreeTool;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.ProgressIndicator;

/*====================================*/
public class ArcOperator extends TreeDisplayDrawnExtra implements TreeDisplayBkgdExtra, Commandable   {
	MesquiteTree myTree;
	//TreeTool focusTool;

	boolean verbose = false;
	boolean turnedOff = false;
	ABLegend legend;
	ProgressIndicator progIndicator;
	int numThreads = 4;
	TreeTool focusCladeTool, focusTipTool, outgroupTool, excludeTool, hideTool;
	boolean firstShow = true;
	boolean resultsShown = false;
	NameReference outgroupNR;
	NameReference excludeNR;
	NameReference hiddenNR;
	boolean calculationsStale = true;
	Vector arcsHighestToLowest = new Vector();
	double longestArc = 0; //in pixels, to estimate the extra room needed for the arc on in the tree window
	int ordinalShown = -1;
	int highestOrdinal = -1;

	public ArcOperator(MesquiteModule ownerModule, TreeDisplay treeDisplay, int numThreads) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		legend = new ABLegend(treeDisplay);
		legend.setSize(600, 400);
		legend.setLocation(50, 50);
		resetLegend(null);
		addPanelPlease(legend);
		legend.setVisible(true);	
		this.numThreads = numThreads;
		if (numThreads < 0)
			this.numThreads = 1;
		focusCladeTool = new TreeTool(this, "Focus on Clade", ownerModule.getPath(), "ABfocalClade.gif", 1,1,"Focus on clade in ABBA-BABA search", "This tool sets the focal clade of ABBA-BABA search.");
		focusCladeTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocus",  this));
		focusTipTool = new TreeTool(this, "Focus on Tip", ownerModule.getPath(), "ABfocalTip.gif", 1,1,"Focus on tip in ABBA-BABA search", "This tool sets the focal tip of ABBA-BABA search.");
		focusTipTool.setTouchedTaxonCommand(new MesquiteCommand("toggleFocusTip",  this));
		outgroupTool = new TreeTool(this, "Designate outgroups", ownerModule.getPath(), "ABoutgroup.gif", 1,1,"Designate outgroups for ABBA-BABA search", "This tool designates taxa available as outgroups for ABBA-BABA search. ");
		outgroupTool.setTouchedTaxonCommand(new MesquiteCommand("touchOutgroupTaxon",  this));
		outgroupTool.setTouchedCommand(new MesquiteCommand("touchOutgroupNode",  this));
		excludeTool = new TreeTool(this, "Designate excluded", ownerModule.getPath(), "ABexclude.gif", 1,1,"Set excluded taxa for ABBA-BABA search", "This tool designates taxa available as excluded for ABBA-BABA search. ");
		excludeTool.setTouchedTaxonCommand(new MesquiteCommand("touchExcludeTaxon",  this));
		excludeTool.setTouchedCommand(new MesquiteCommand("touchExcludeNode",  this));
		hideTool = new TreeTool(this, "Designate hidden", ownerModule.getPath(), "ABhide.gif", 1,1,"Hide taxon's signals for ABBA-BABA search", "This tool hides the display of ABBA-BABA signals. ");
		hideTool.setTouchedTaxonCommand(new MesquiteCommand("touchHideTaxon",  this));
		hideTool.setTouchedCommand(new MesquiteCommand("touchHideNode",  this));
		if (ownerModule.containerOfModule() instanceof MesquiteWindow) {
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusCladeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(focusTipTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(outgroupTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(excludeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).addTool(hideTool);
			if (!MesquiteThread.isScripting())
				((MesquiteWindow)ownerModule.containerOfModule()).setCurrentTool(focusCladeTool);
		}

	}
	void setNumThreads(int n){
		numThreads =n;
		if (parallelizer != null){
			parallelizer.setNumThreads(numThreads);
		}
	}
	void logTop(int n){
		if (arcsHighestToLowest != null){
			for (int i = 0; i<n && i<arcsHighestToLowest.size(); i++){
				ABBABABAQuartetRecord qr = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(i);
				module.logln("" + i + "  " + qr);
			}
		}
	}
	ABBABABAQuartetRecord ordinalQuartetShown(){
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null){
			return null;
		}
		if (ordinalShown<arcsHighestToLowest.size()){
			ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(ordinalShown);
			return qR;
		}
		return null;
	}
	boolean selectMenuItemsActive = false;
	void resetSelectSubmenu(){
		ABBABABAQuartetRecord shownQuartet = ordinalQuartetShown();
		if (ordinalShown<0 || cladeFocussedDisplay || myTree == null || shownQuartet == null){
			module.nextLowerMmis.setName("Show Quartet of Highest Signal");
			//	abbababaModule.mmSelectSignal.setName("Select/Deselect Discordant Signal");
			//	abbababaModule.mmSelectConcordant.setName( "Select/Deselect Concordant");
			module.mmSelectSignal.setEnabled(false);
			module.mmSelectConcordant.setEnabled(false);
			selectMenuItemsActive = false;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else {  //ordinal being shown
			//	abbababaModule.mmSelectSignal.setName("Select/Deselect Discordant Signal");
			//	abbababaModule.mmSelectConcordant.setName( "Select/Deselect Concordant");
			module.nextLowerMmis.setName("Next Lower Signal");
			module.mmSelectSignal.setEnabled(true);
			module.mmSelectConcordant.setEnabled(true);
			selectMenuItemsActive = true;
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}
	String getListOfSignals(){
		int contextCladeForDrawing = myTree.getRoot();
		if (cladeFocussedDisplay) 
			contextCladeForDrawing = cladeFocusNode;
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return "No signals";
		StringBuffer msb = new StringBuffer();
		for (int k = 0; k< arcsHighestToLowest.size(); k++){  //listing all quartets in sequence
			ABBABABAQuartetRecord qRecord = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(k);
			//Show only the introgressed node's record to make sure each quartet is represented once each
			if ((qRecord.storedAtNode == qRecord.receivingNode) && showableQuartetArc(qRecord, false, false) && myTree.isAncestor(contextCladeForDrawing, qRecord.forkNode)) {
				msb.append(qRecord.toString() + "\n");
			}
		}
		return msb.toString();
	}

	int getHighestOrdinal(){
		if (arcsHighestToLowest == null || arcsHighestToLowest.size() == 0)
			return -1;
		int countShowable = 0;
		int countTotal = 0;
		ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!

		while (qR != null){
			if (showableQuartetArc(qR, false, false, true))
				countShowable++;
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				qR = null;
		}
		return countShowable-1;
	}
	ABBABABAQuartetRecord getOrdinalQuartet(Vector alarms, int ordinal){
		if (alarms == null || alarms.size() == 0)
			return null;
		int countShowable = 0;
		int countTotal = 0;
		ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(0);  //!!! must get ordinal shown among those in clade!

		while (qR != null){
			if (showableQuartetArc(qR, false, false, true)){
				if (countShowable == ordinal)
					return qR;
				countShowable++;
			}
			countTotal++;
			if (countTotal< arcsHighestToLowest.size())
				qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(countTotal);  //!!! must get ordinal shown among those in clade!
			else
				qR = null;
		}
		return null;
	}

	void showAll(){
		ordinalShown = -1;
		if (selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();
	}
	void nextHigher(){
		if (ordinalShown <= 0)
			return;
		ordinalShown--;
		if (!selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();
	}
	void nextLower(){
		//	if (cladeFocussedDisplay)//this will be removed when ordinals allowed for a focused node
		//		return;

		if (ordinalShown >=getHighestOrdinal())
			return;
		ordinalShown++;
		if (!selectMenuItemsActive)
			resetSelectSubmenu();
		treeDisplay.repaint();

	}
	void togglePattern(boolean discordant){
		ABBABABAQuartetRecord qR = ordinalQuartetShown();
		if (qR == null)
			return;
		if (discordant)
			module.calculatorTask.selectSupporting(myTree.getTaxa(),  qR.focalTaxa[0], qR.focalTaxa[1], qR.focalTaxa[2], qR.focalTaxa[3], 0, 0);
		else
			module.calculatorTask.selectSupporting(myTree.getTaxa(),  qR.focalTaxa[0], qR.focalTaxa[1], qR.focalTaxa[2], qR.focalTaxa[3], 2, 0);


	}
	/*.................................................................................................................*/

	/* ................................................................................................................. */
	/** Gets the next set of 4 focal tips. 
	 * They are first proposed just as the next combination of four tips, then assessed as to whether they make a valid quartet for ABBA-BABA, i.e. with one among the outgroups, and otherwise a ladder */
	synchronized int[] getNextFocalTipNodes(int[] pFocals, PQT pqt, boolean countQuartets){

		int num = pqt.quartetTips.length;
		if (pFocals == null){
			pFocals = new int[4];
			pFocals[0] = 0; pFocals[1] = 1; pFocals[2] = 2; pFocals[3] = 2; //2 because at first step it will try to add one
			for (int focal0 = 0; focal0< num; focal0++){  //yes, this is rather silly
				for (int focal1 = focal0+1; focal1< num; focal1++){
					for (int focal2 = focal1+1; focal2< num; focal2++){
						for (int focal3 = focal2+1; focal3< num; focal3++){
							//make sure they are not excluded
							if (!isDesignatedNode(terminalNodes[focal1], excludeNR) && !isDesignatedNode(terminalNodes[focal2], excludeNR) &&!isDesignatedNode(terminalNodes[focal3], excludeNR) &&!isDesignatedNode(terminalNodes[focal0], excludeNR)){
								if (countQuartets)
									allQuartetsOfIncluded++;
								for (int i = 0; i<num; i++)  //initialize to first 4
									pqt.quartetTips[i] = false;
								pqt.quartetTips[focal0] = true; pqt.quartetTips[focal1] = true; pqt.quartetTips[focal2] = true; pqt.quartetTips[focal3] = true;
								if (assessAndPrepareCandidateSubtree(pqt)){ //assessSubtree not only checks whether acceptable quartet, but also assigns focalA, B, C, D
									pFocals[0] = focal0; pFocals[1] = focal1; pFocals[2] = focal2; pFocals[3] = focal3;
									if (countQuartets){
										numQuartetsAsA_or_B[nodeOfTaxon(pqt.focalATaxon)]++;
										numQuartetsAsA_or_B[nodeOfTaxon(pqt.focalBTaxon)]++;
										numQuartetsAsC_inOut[nodeOfTaxon(pqt.focalCTaxon_inOut)]++;
										numQuartetsAsFork[pqt.pairNode]++;
									}
									return pFocals;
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
		while (true){
			if (focal3 < num-1)
				focal3++;
			else if (focal2 < num -2){
				focal2++;
				focal3 = focal2+1;
			}
			else if (focal1 < num -3){
				focal1++;
				focal2 = focal1+1;
				focal3 = focal2+1;
			}
			else if (focal0 < num -4){
				focal0++;
				focal1 = focal0+1;
				focal2 = focal1+1;
				focal3 = focal2+1;
			}
			else
				return null;
			if (!isDesignatedNode(terminalNodes[focal1], excludeNR) && !isDesignatedNode(terminalNodes[focal2], excludeNR) &&!isDesignatedNode(terminalNodes[focal3], excludeNR) &&!isDesignatedNode(terminalNodes[focal0], excludeNR)){
				if (countQuartets)
					allQuartetsOfIncluded++;
				for (int i = 0; i<num; i++)  //initialize to first 4
					pqt.quartetTips[i] = false;
				pqt.quartetTips[focal0] = true; pqt.quartetTips[focal1] = true; pqt.quartetTips[focal2] = true; pqt.quartetTips[focal3] = true;

				if (assessAndPrepareCandidateSubtree(pqt)){ //assessSubtree not only checks whether acceptable quartet, but also assigns focalA, B, C, D
					pFocals[0] = focal0; pFocals[1] = focal1; pFocals[2] = focal2; pFocals[3] = focal3;
					if (countQuartets){
						numQuartetsAsA_or_B[nodeOfTaxon(pqt.focalATaxon)]++;
						numQuartetsAsA_or_B[nodeOfTaxon(pqt.focalBTaxon)]++;
						numQuartetsAsC_inOut[nodeOfTaxon(pqt.focalCTaxon_inOut)]++;
						numQuartetsAsFork[pqt.pairNode]++;
					}
					return pFocals;
				}
			}
		}
	}
	/* ................................................................................................................. */

	/* ................................................................................................................. */
	class ABBABABAQuartetRecord extends ArcQuartetRecord {
		MesquiteInteger[] factors = new MesquiteInteger[3];
		boolean passesGlobalBonferroni = false;

		public ABBABABAQuartetRecord(double alarm, int mrcaCD, boolean tipRecord, MesquiteInteger[] fs, int storedAtNode){
			super(mrcaCD, tipRecord, storedAtNode);
			for (int i = 0; i<3; i++)
				factors[i] = new MesquiteInteger();
			this.alarmLevel = alarm;
			this.forkNode = mrcaCD;
			this.tipRecord = true;
			this.storedAtNode = storedAtNode;
			setFactors(fs);
		}
		void setOtherStuff(int outgroupNode, int donatingNode, boolean passesGlobalBonferroni){
			this.outgroupNode = outgroupNode;
			this.donatingNode = donatingNode;
			this.passesGlobalBonferroni = passesGlobalBonferroni;
		}
		void setFocalTaxa(int outgroup, int C_inOut, int introgressedAB, int sitterAB){
			focalTaxa[0] = outgroup; focalTaxa[1] = C_inOut; focalTaxa[2]=introgressedAB; focalTaxa[3]=sitterAB;
		}
		void setFactors(MesquiteInteger[] fs){
			if (fs == null)
				return;
			factors[0].setValue(fs[0]); factors[1].setValue(fs[1]); factors[2].setValue(fs[2]);
		}
		public String summary(){
			String s = "";
			s += " " + metricExplanationVeryShort() + ": " + metricValueToString(alarmLevel);
			if (factors != null)
				s += " Discordance imbalance: " + factors[0] +" vs " + factors[1] + " (vs. " + factors[2] + ")";
			return s;
		}
		public String introgressedName(){
			return myTree.getTaxa().getTaxonName(taxonOfNode(receivingNode));
		}
		public String donatingName(){
			return myTree.getTaxa().getTaxonName(taxonOfNode(donatingNode));
		}

		public String toString(){
			String s = summary();
			if (focalTaxa != null) {
				String sA = Integer.toString(focalTaxa[2]);
				String sB = Integer.toString(focalTaxa[3]);
				if (receivingNode == nodeOfTaxon(focalTaxa[2])) sA += "*";
				if (receivingNode == nodeOfTaxon(focalTaxa[3])) sB += "*";
				s += " (" + (focalTaxa[0]) + ",(" + (focalTaxa[1]) + "(" + sA + "," + sB + ")))";
			}
			s += " [from node " + donatingNode + " to " +receivingNode + ", sitting " + sittingNode + " outgroup " + outgroupNode + "] [tip record: " + tipRecord + "] [stored at node: " + storedAtNode + "]";
			return s;
		}
	}
	//  information for each thread
	class PQT {
		int ID = 0;
		long pairFound = 0;
		long tripleFound = 0;
		int pairNode = -1;
		int tripleNode = -1;
		int quadrupleNode = -1;
		int numFound = 0;
		int[] focalTaxa = new int[4];
		int focalOutgroupTaxon, focalCTaxon_inOut, focalATaxon, focalBTaxon;
		int BBAA = 0;
		int ABBA = 0;
		int BABA = 0;
		ABBABABACalculator calculatorTask;
		int whichItemBeingCalculated = -2;
		MesquiteInteger[] factors;
		//long setSpacesOccupied = 0L;
		boolean[] quartetTips;
		public PQT(){
			reset();
		}
		void reset(){
			pairFound = 0;
			tripleFound = 0;
			pairNode = -1;
			tripleNode = -1;
			quadrupleNode = -1;
			numFound = 0;
			focalOutgroupTaxon = focalCTaxon_inOut = focalATaxon = focalBTaxon =-1;
			BBAA = 0;
			ABBA = 0;
			BABA = 0;
			whichItemBeingCalculated = -2;
		}
		public String toString(){
			String s = "PQT " + ID + " focal taxa " + focalOutgroupTaxon+ " " + focalCTaxon_inOut+ " " + focalATaxon+ " " + focalBTaxon;
			return s;
		}
	}
	int[] numQuartetsAsC_inOut;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	int[] numQuartetsAsA_or_B;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	int[] numQuartetsAsFork;  //counts number of times a tip appears in a quartet, or a node is at the CD fork
	/*_________________________________________________*/
	/* two conditions must be met:
	 * -- must be 4 focal taxa
	 * -- they must form a ladder subtree, i.e. there must exist a clade with three taxa
	 * */

	private long findFocalTips(MesquiteTree tree, int node, PQT pqt) {  //returns bits of focal taxa in clade
		if (tree.withinCollapsedClade(node))
			return 0;
		if (isDesignatedNode(node, excludeNR))
			return 0;
		if (tree.nodeIsTerminal(node)) {
			int tipInSequence = IntegerArray.indexOf(terminalNodes, node);
			boolean emphasized = tipInSequence >=0  && pqt.quartetTips[tipInSequence];
			if (emphasized){
				int it = tree.taxonNumberOfNode(node);
				if (pqt.numFound<4){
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
				long foundInClade = findFocalTips(tree,  d, pqt);
				if (foundInClade == -1)  // too many
					return -1;
				setFound = setFound | foundInClade;
			}
			if (CategoricalState.cardinality(setFound)>4)  // too many
				return -1;
			else if (CategoricalState.cardinality(setFound)==3){//it's a ladder!
				if (pqt.tripleNode <0 && pqt.pairNode>=0)
					pqt.tripleNode = node;
				pqt.tripleFound = setFound;
			}
			else if (CategoricalState.cardinality(setFound)==2){//the pair
				if (pqt.pairNode <0)
					pqt.pairNode = node;
				pqt.pairFound = setFound;
			}
			else if (CategoricalState.cardinality(setFound)==4){//the quadruple
				if (pqt.quadrupleNode <0 && pqt.pairNode>=0 && pqt.tripleNode>=0)
					pqt.quadrupleNode = node;
			}
			return setFound;
		}
	}
	/* ................................................................................................................. */
	public synchronized boolean assessAndPrepareCandidateSubtree(PQT pqt){
		pqt.reset();
		ready = false;
		for (int i = 0; i<4; i++)
			pqt.focalTaxa[i] = -1;
		long setSpacesOccupied = findFocalTips(myTree, myTree.getRoot(), pqt);
		if (setSpacesOccupied == -1 || CategoricalState.cardinality(setSpacesOccupied)!=4){  // too many
			return false;
		}
		else if (pqt.tripleFound == 0 || pqt.pairFound == 0)  // not a ladder
			return false;
		else {
			int focalA = pqt.focalTaxa[CategoricalState.minimum(pqt.pairFound)];
			int focalB = pqt.focalTaxa[CategoricalState.maximum(pqt.pairFound)];
			int focalC_inOut = pqt.focalTaxa[CategoricalState.maximum(pqt.tripleFound-pqt.pairFound)];
			int focalOutgroup = pqt.focalTaxa[CategoricalState.maximum(setSpacesOccupied-pqt.tripleFound)];
			Taxa taxa = myTree.getTaxa();
			if (isDesignatedNode(nodeOfTaxon(focalOutgroup), excludeNR) || isDesignatedNode(nodeOfTaxon(focalC_inOut), excludeNR) || isDesignatedNode(nodeOfTaxon(focalA), excludeNR) || isDesignatedNode(nodeOfTaxon(focalB), excludeNR))
				return false;
			if (anyDesignatedNodes(outgroupNR)){
				if (!isDesignatedNode(nodeOfTaxon(focalOutgroup), outgroupNR))
					return false;
				if (isDesignatedNode(nodeOfTaxon(focalC_inOut), outgroupNR) || isDesignatedNode(nodeOfTaxon(focalA), outgroupNR) || isDesignatedNode(nodeOfTaxon(focalB), outgroupNR))
					return false;
			}
			pqt.focalATaxon = focalA;
			pqt.focalBTaxon = focalB;
			pqt.focalCTaxon_inOut = focalC_inOut;
			pqt.focalOutgroupTaxon = focalOutgroup;
			return true;
		}
	}
	/* ................................................................................................................. */
	String metricExplanation(){
		if (module.alarmToCalculate == ABBABABASearch.P_ALARM)
			return "-log10 of approx. P-value of discordance asymmetry";
		else if (module.alarmToCalculate == ABBABABASearch.DISCORD_EXCEEDS_CONCORD_ALARM)
			return "Ratio of discordant to concordant";
		return "?????";
	}
	/* ................................................................................................................. */
	String metricExplanationVeryShort(){
		if (module.alarmToCalculate == ABBABABASearch.P_ALARM)
			return "-log10 P";
		else if (module.alarmToCalculate == ABBABABASearch.DISCORD_EXCEEDS_CONCORD_ALARM)
			return "disc./conc.";
		return "?????";
	}
	String metricValueToString(double value){
		if (module.alarmToCalculate == ABBABABASearch.P_ALARM){
			String s = MesquiteDouble.toStringDigitsSpecified(value, 4);
			s += " (p = " + MesquiteBigDecimal.toStringFromLog10(-value) + ")";
			System.err.println("@ " + s);
			return s;
		}
		else 
			return MesquiteDouble.toStringDigitsSpecified(value, 4);
	}
	int taxonOfNode(int node){
		return myTree.taxonNumberOfNode(node);
	}
	int nodeOfTaxon(int taxon){
		return myTree.nodeOfTaxonNumber(taxon);
	}
	int numTerminals(){
		if (terminalNodes == null)
			return 0;
		return terminalNodes.length;
	}
	/*-------------ListableVector----------------*/
	//This assumes v is already sorted into descending order!
	public void insertElementInDescendingOrder(Vector v, ABBABABAQuartetRecord hd) {
		if (hd==null) {
			MesquiteMessage.warnProgrammer("null object added to Vector " + v);
			MesquiteMessage.printStackTrace();
			return;
		}
		for (int i = 0; i<v.size(); i++){
			Object obj = v.elementAt(i);
			if (obj instanceof ABBABABAQuartetRecord){
				ABBABABAQuartetRecord hoi = (ABBABABAQuartetRecord)obj;
				if (hd.getDouble()>hoi.getDouble()) {
					v.insertElementAt(hd, i);
					return;
				}
			}
		}
		v.addElement(hd);
	}
	/*-------------ListableVector----------------*
	//This assumes vBase and v are already sorted into descending order!
	public void insertElementsInDescendingOrder(Vector vBase, Vector v) {
		if (vBase.size() == 0){
			for (int iV = 0; iV<v.size(); iV++)
				vBase.addElement(v.elementAt(iV));
			return;
		}
		int iBase = 0;
		int iV = 0;
		while (iV < v.size()){  //go though incoming elements, and try to fit into next place in base vector
			Object oV = v.elementAt(iV);  
			boolean foundPlace = false;
			if (oV instanceof QuartetRecord){ 
				QuartetRecord dV = (QuartetRecord)oV;
				while (iBase < vBase.size() && !foundPlace){
					Object oBase = vBase.elementAt(iBase);  
					if (oBase instanceof QuartetRecord && dV.getDouble() > ((QuartetRecord)oBase).getDouble()){
						foundPlace = true;
						vBase.insertElementAt(dV, iBase);
					}
					iBase++; // go to next regardless
				}
				if (!foundPlace){
					vBase.addElement(oV);
					foundPlace = true;
				}

			}
			else { //not numbered
				vBase.addElement(oV);
			}
			iV++; //get next one to place!
		}
	}/* ##################################################################################################################. */
	/* ................................................................................................................. */
	ColorDistribution colorNeutral = new ColorDistribution(Color.lightGray);
	ColorDistribution colorWhite = new ColorDistribution(Color.white);
	Color colorViolet = ColorDistribution.colorFromHex("#a540ff");  //"#8d02f9"
	ObjectArray alarmQuartets = new ObjectArray(8);
	DoubleArray highestToOtherNode = new DoubleArray(8);
	boolean ready = false;
	//String legendMessage = "";
	PQT first_pqt = new PQT();
	/* ................................................................................................................. */
	int[] terminalNodes;
	boolean calculationPending = false;
	int totalValidQuartets = 0;
	int totalQuartetsPassingGlobalBonferroni = 0;
	int allQuartetsOfIncluded = 0;
	int[] currentFocals = null;
	double highestAlarmRegardlessWhetherPasses = 0;
	/* ................................................................................................................. */
	public void calculateAlarm(PQT pqt, boolean record){  //struggling with the first quartet being done twice, so in first of parallel calculation is only a dummy! Not recorded
		MesquiteString resultMessage = new MesquiteString();
		pqt.factors = pqt.calculatorTask.getABBA_BABA_BBAA(myTree.getTaxa(),  pqt.focalOutgroupTaxon,  pqt.focalCTaxon_inOut,  pqt.focalATaxon,  pqt.focalBTaxon,  resultMessage);
		if (pqt.factors != null && record) {

			double alarm = 0;
			int f0 = pqt.factors[0].getValue();
			int f1 = pqt.factors[1].getValue();
			int f2 = pqt.factors[2].getValue();
			//first version, if there is ABBA/BABA asymmetry, approx of real test (binomial on # ABBA vs. #BABA).
			if (module.alarmToCalculate == ABBABABASearch.P_ALARM) {
				MesquiteBigDecimal bH = ArcUtils.pValueCoinFlip(f0, f1);
				double approxProbability = bH.getDoubleValue();
				if (approxProbability <module.binomialThreshold)
					alarm = -bH.getLog10();  //remember as alarm only if below threshold
				double score = -bH.getLog10();
				if (score > highestAlarmRegardlessWhetherPasses)
					highestAlarmRegardlessWhetherPasses = score;
			}
			//second version, if either ABBA BABA is greater than BBAA
			else if (module.alarmToCalculate == ABBABABASearch.DISCORD_EXCEEDS_CONCORD_ALARM){
				if (pqt.factors[0].greaterThan(pqt.factors[2]) || pqt.factors[1].greaterThan(pqt.factors[2])){
					if (f2 == 0)
						alarm = 2;
					else
						alarm = MesquiteDouble.maximum(f0/f2, f1/f2);
					if (alarm > highestAlarmRegardlessWhetherPasses)
						highestAlarmRegardlessWhetherPasses = alarm;
				}
			}

			if (alarm>0){
				int focalANode = myTree.nodeOfTaxonNumber(pqt.focalOutgroupTaxon);
				int focalBNode = myTree.nodeOfTaxonNumber(pqt.focalCTaxon_inOut);
				int focalCNode = myTree.nodeOfTaxonNumber(pqt.focalATaxon);
				int focalDNode = myTree.nodeOfTaxonNumber(pqt.focalBTaxon);
				int mrcaCD = myTree.mrca(focalCNode, myTree.nodeOfTaxonNumber(pqt.focalBTaxon));
				boolean passesGlobalBonferroni = true;
				if (module.alarmToCalculate == module.P_ALARM){
					MesquiteBigDecimal tempMBD = new MesquiteBigDecimal(0,0);
					tempMBD.setValueLog10(-alarm);
					tempMBD.multiply(totalValidQuartets);
					passesGlobalBonferroni = !tempMBD.greaterThan(module.binomialThreshold, 0);
				}
				if (passesGlobalBonferroni)
					totalQuartetsPassingGlobalBonferroni++;
				ABBABABAQuartetRecord forkRecord = new ABBABABAQuartetRecord(alarm, mrcaCD, false, pqt.factors, mrcaCD);
				forkRecord.setOtherStuff(focalANode, focalBNode, passesGlobalBonferroni);
				forkRecord.setFocalTaxa(pqt.focalOutgroupTaxon, pqt.focalCTaxon_inOut, pqt.focalATaxon, pqt.focalBTaxon);
				forkRecord.ID = pqt.ID;

				ABBABABAQuartetRecord  tipRecordDonor = new ABBABABAQuartetRecord(alarm, mrcaCD, true, pqt.factors, focalBNode);
				tipRecordDonor.setFocalTaxa(pqt.focalOutgroupTaxon, pqt.focalCTaxon_inOut, pqt.focalATaxon, pqt.focalBTaxon);
				tipRecordDonor.setOtherStuff(focalANode, focalBNode, passesGlobalBonferroni);

				ABBABABAQuartetRecord  tipRecordRecip = new ABBABABAQuartetRecord(alarm, mrcaCD, true, pqt.factors, 0);
				tipRecordRecip.setFocalTaxa(pqt.focalOutgroupTaxon, pqt.focalCTaxon_inOut, pqt.focalATaxon, pqt.focalBTaxon);
				tipRecordRecip.setOtherStuff(focalANode, focalBNode, passesGlobalBonferroni);

				insertElementInDescendingOrder((Vector)alarmQuartets.getValue(mrcaCD), forkRecord);
				insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalBNode), tipRecordDonor);

				if (pqt.factors[0].greaterThan(pqt.factors[1])){ //abba
					forkRecord.receivingNode = focalCNode;  
					tipRecordDonor.receivingNode = focalCNode;
					tipRecordRecip.receivingNode = focalCNode;
					forkRecord.sittingNode = focalDNode;
					tipRecordDonor.sittingNode = focalDNode;
					tipRecordRecip.sittingNode = focalDNode;
					tipRecordRecip.storedAtNode = focalCNode;
					insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalCNode), tipRecordRecip);  //recipient
				}
				else if (pqt.factors[1].greaterThan(pqt.factors[0])){ //baba
					forkRecord.receivingNode = focalDNode;
					tipRecordDonor.receivingNode = focalDNode;
					tipRecordRecip.receivingNode = focalDNode;
					forkRecord.sittingNode = focalCNode;
					tipRecordDonor.sittingNode = focalCNode;
					tipRecordRecip.sittingNode = focalCNode;
					tipRecordRecip.storedAtNode = focalDNode;
					insertElementInDescendingOrder((Vector)alarmQuartets.getValue(focalDNode), tipRecordRecip);  //recipient
				}
				else {
					//((Vector)alarmQuartets.getValue(mrcaCD)).addElement(new int[]{pqt.focalA, pqt.focalB, pqt.focalC, pqt.focalD});
					//((Vector)alarmQuartets.getValue(mrcaCD)).addElement(new int[]{pqt.focalA, pqt.focalB, pqt.focalD, pqt.focalC});
				}
			}
		}	}

	/* ##################################################################################################################. */
	void OOOOOOOOOOOOOOO___CALC___OOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find doCalcs in Outline view in Eclipse
	}

	/* ##################################################################################################################. */
	boolean stopped = false;
	public void doCalcs(){
		if (module.suppressed)
			return;
		if (firstShow){
			legend.setLocation(50, 20);
			firstShow = false;
		}
		calculationPending = true;
		highestAlarmRegardlessWhetherPasses = 0;
		ordinalShown = -1;
		whichFocals = -1;
		//First, get terminal nodes in sequence, and initialize first set of 4
		terminalNodes = myTree.getTerminalNodes(myTree.getRoot());
		if (numTerminals()<4)
			return;
		int num = numTerminals();
		alarmQuartets.resetSize(myTree.getNumNodeSpaces());
		highestToOtherNode.resetSize(myTree.getNumNodeSpaces());
		for (int i= 0; i<alarmQuartets.getSize();i++){
			Object v = alarmQuartets.getValue(i);
			if (v == null)
				alarmQuartets.setValue(i, new Vector());
			else
				((Vector)v).removeAllElements();
		}
		designateInternals(myTree, myTree.getRoot(), excludeNR); //mark clades as entirely excluded to speed recursion

		progIndicator = new ProgressIndicator(ownerModule.getProject(),"Searching for ABBA-BABA signals", "", 0, true);
		progIndicator.toFront();

		progIndicator.start();
		progIndicator.setText("Calculating total number of appropriate quartets");
		PQT pqt = new PQT();  //Object to store details of quartet
		pqt.ID = 1;
		pqt.quartetTips = null;


		if (numQuartetsAsA_or_B == null || numQuartetsAsA_or_B.length != myTree.getNumNodeSpaces()){
			numQuartetsAsA_or_B =new int[myTree.getNumNodeSpaces()];
			numQuartetsAsC_inOut =new int[myTree.getNumNodeSpaces()];
			numQuartetsAsFork =new int[myTree.getNumNodeSpaces()];
		}
		else for (int i = 0; i< myTree.getNumNodeSpaces(); i++){
			numQuartetsAsA_or_B[i] = 0;
			numQuartetsAsC_inOut[i] = 0;
			numQuartetsAsFork[i] = 0;
		}
		pqt.quartetTips = new boolean[num];

		int[] focals = null;

		totalValidQuartets = 0;
		allQuartetsOfIncluded = 0;

		while ((focals = getNextFocalTipNodes(focals, pqt, true)) != null) {
			totalValidQuartets++;
			if (totalValidQuartets % 1000 == 0)
				progIndicator.setText("Calculating total number of appropriate quartets: " + totalValidQuartets);
		}

		ownerModule.logln("Total number of valid quartets: " + totalValidQuartets + "; total number of quartets among included taxa: " + allQuartetsOfIncluded);


		currentFocals = null;
		first_pqt.quartetTips = new boolean[numTerminals()];
		first_pqt.ID = 3;

		first_pqt.calculatorTask =module.calculatorTask; 
		progIndicator.setTotalValue(totalValidQuartets);
		progIndicator.setText("Examining " + totalValidQuartets + " quartets", true, true);
		stopped = false;
		long startTime = System.currentTimeMillis();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		parallelizer.go();
		/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
		module.logln("Time used for ABBA-BABA search " + MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startTime));
		module.okToReuse = true;
		numCompleted = totalValidQuartets;

		progIndicator.setText("Sorting quartets with signal", true, true);

		arcsHighestToLowest.removeAllElements();
		for (int i = 0; i< numTerminals(); i++){  //find all highest arcs between terminal nodes
			Vector alarms = (Vector)alarmQuartets.getValue(terminalNodes[i]); 
			if (alarms != null) {
				for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
					ABBABABAQuartetRecord qRecord = (ABBABABAQuartetRecord)alarms.elementAt(k);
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
			ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(i);
			if (qR != null && qR.alarmLevel>0){
				highestOrdinal++;
				if (treeDisplay.isUp() || treeDisplay.isDown())
					longestArc = MesquiteDouble.maximum(longestArc, Math.abs(xPos[qR.receivingNode]- xPos[qR.donatingNode]));
				else
					longestArc = MesquiteDouble.maximum(longestArc, Math.abs(yPos[qR.receivingNode]- yPos[qR.donatingNode]));

			}
		}
		progIndicator.goAway();
		calculationPending = false;
		calculationsStale = false;

		//========== PREPARING GENERAL LEGEND MESSAGE REPORTING CALCULATIONS ==========
		String cSLM = "";
		if (numCompleted < totalValidQuartets)
			cSLM = "\n---\nINCOMPLETE SEARCH. " + numCompleted + " of " +  totalValidQuartets + " total appropriate quartets examined. Quartets using tips toward the right side of the tree will be underrepresented.";
		else
			cSLM = "\n" + (highestOrdinal) + " quartets in the tree show signal of introgression, out of " + totalValidQuartets + " total quartets.";
		if (highestOrdinal <1) {
			if (module.alarmToCalculate == module.P_ALARM)
				cSLM += "\nHighest signal found: " + MesquiteBigDecimal.toStringFromLog10(-highestAlarmRegardlessWhetherPasses);
			else 				
				cSLM += "\nHighest signal found: " + highestAlarmRegardlessWhetherPasses;

		}
		if (module.alarmToCalculate == module.P_ALARM)
			cSLM += " (The signal in " + totalQuartetsPassingGlobalBonferroni + " of these quartets is strong enough to be still significant under a Bonferroni correction for the total number of quartet comparisons, given the alpha chosen in Calculations Options.)";
		if (arcsHighestToLowest.size()>0){
			ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(0);
			cSLM += "\nHighest signal overall: " + qR.summary();
		}
		if (module.alarmToCalculate == module.P_ALARM) {
			cSLM +="\nBonferroni correction: ";
			if (!module.showOnlyBonferroni)
				cSLM += "OFF (all individually significant signals shown)";
			else 
				cSLM += "ON (only signals passing corrected alpha shown)";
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

	void summarizeQuartets(Vector alarms, String title){
		System.err.println(title);
		for (int i = 0; i<alarms.size(); i++)
			System.err.println(" alarm " + i + " " + alarms.elementAt(i));
	}
	/*
	void sortQuartets(Vector v, String notice){
		if (v == null || v.size() <2)
			return;
		for (int i=1; i<v.size(); i++) {
			if (i% 100 == 0) progIndicator.setText(notice + " [" + i + " of " + v.size() + "]", true, true);
			for (int k= i-1; k>=0 && alarmInVector(v, k)<alarmInVector(v, k+1); k--) {
				swapParts(v, k, k+1);
			}
		}
	}
	void swapParts(Vector v, int k, int kplusone){
		QuartetRecord qRk = (QuartetRecord)v.elementAt(k);  //second in sequence
		QuartetRecord qRkplusone = (QuartetRecord)v.elementAt(kplusone);  //first in sequence
		v.removeElement(qRk);
		v.insertElementAt(qRk, kplusone);
		v.removeElement(qRkplusone);
		v.insertElementAt(qRkplusone, k);
	}
	 */
	double alarmInVector(Vector v, int i){
		if (v == null || i>= v.size())
			return 0;
		ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)v.elementAt(i);
		return qR.alarmLevel;
	}
	/* ##################################################################################################################. */
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	//Following to satisfy Parallelizable interface
	/*+++++++++++++++++++++++++++++++++++++++++++++++++++++*/
	public int getTotalPossibleParallelItemCount() {
		return totalValidQuartets;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public void markInappropriateItems(Parallelizer parallelizer) {

	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	int numCompleted = 0;
	int whichFocals = -1;
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public synchronized int getNextParallelItemAndReserve(ParallelParams pp, Parallelizer parallelizer) {
		if (pp == null)
			return 0;
		PQT pqt = (PQT)pp.threadObjects[1];
		pqt.quartetTips = new boolean[numTerminals()];


		if (whichFocals>=totalValidQuartets){
			return -1;
		}
		else {
			currentFocals = getNextFocalTipNodes(currentFocals, pqt, false);
			if (currentFocals == null){
				return -1;
			}
			whichFocals++;
			pqt.whichItemBeingCalculated = whichFocals;
			parallelizer.setItemStatus(whichFocals, Parallelizer.BEINGCALCULATED);
		}

		return whichFocals;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public ParallelParams doFirstCalculation_Parallel(int firstItem, Parallelizer parallelizer, MesquiteInteger resultCode) {
		whichFocals = -1;
		numCompleted = 0;
		ParallelParams pp = new ParallelParams();
		pp.responsibleEmployer = ownerModule;
		pp.employees = new MesquiteModule[]{(MesquiteModule)module.calculatorTask};
		pp.threadObjects = new Object[]{ myTree.cloneTree(), first_pqt};
		getNextParallelItemAndReserve(pp, parallelizer);
		//currentFocals = getNextFocalTipNodes(null, first_pqt, false);
		calculateAlarm(first_pqt, false);
		//numCompleted++;  //first one is not recorded!
		totalQuartetsPassingGlobalBonferroni = 0;
		parallelizer.setItemStatus(firstItem, Parallelizer.SUCCESS);
		resultCode.setValue(ResultCodes.NO_ERROR);
		whichFocals = 0;
		return pp;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public synchronized ParallelParams cloneForParallel(ParallelParams params, Parallelizer parallelizer) {
		if (params == null)
			return null;
		ParallelParams pp = new ParallelParams();
		pp.responsibleEmployer = ownerModule;
		MesquiteModule mb = parallelizer.cloneEmployee(ownerModule, (MesquiteModule)module.calculatorTask, ABBABABACalculator.class);
		mb.setUseMenubar(false); 
		pp.employees = new MesquiteModule[]{mb};
		PQT pqt = new PQT();
		pqt.ID = 2;
		pqt.quartetTips = new boolean[numTerminals()];
		pqt.calculatorTask = (ABBABABACalculator)mb;
		pp.threadObjects = new Object[]{ myTree.cloneTree(), pqt};
		return pp; 
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	boolean finished = false;
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public int doItemCalculation_Parallel(int item, ParallelParams params, Parallelizer parallelizer) {
		if (stopped || (progIndicator != null && progIndicator.isAborted())){
			stopped = true;
			return ResultCodes.USER_STOPPED;
		}
		MesquiteTree tree = (MesquiteTree)params.threadObjects[0];
		PQT pqt = (PQT)params.threadObjects[1];

		calculateAlarm(pqt, true);
		numCompleted++;

		if (numCompleted % 100 == 0)
			progIndicator.toFront();

		//if (whichFocals % 1000 == 0)
		//	ownerModule.logln("Completed " + numCompleted);
		if (progIndicator != null){
			progIndicator.setCurrentValue(numCompleted);
			if (numCompleted != totalValidQuartets)
				progIndicator.setText(MesquiteDouble.toStringDigitsSpecified(100.0*numCompleted/totalValidQuartets, 1) + "% of " + totalValidQuartets + " quartets examined");
			else
				progIndicator.setText("All quartets examined; making sure nothing is missing");

		}
		return ResultCodes.NO_ERROR;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	public boolean pleaseReuseParallelThreads() {
		return module.okToReuse;
	}
	/*~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/*\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\=\*/
	/* ##################################################################################################################. */
	/* ##################################################################################################################. */
	/* ................................................................................................................. */
	public void setTree(Tree tree) {
		myTree = (MesquiteTree)tree;
		if (turnedOff)
			return;
		terminalNodes = myTree.getTerminalNodes(myTree.getRoot());
		calculationsStale = true;
		refresh();
	}

	/* ##################################################################################################################. */
	void OOOOOO___DRAWING___OOOOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}
	Vector maxAlarmQsHighlighted = new Vector();
	static int BOTH_DIRECTIONS = 0;
	static int INCOMING = 1;
	static int OUTGOING = 2;
	//	int whichLoopsShown = 0;

	boolean cladeFocussedDisplay = false;
	int cladeFocusNode = -1;
	boolean tipFocussedDisplay = false;
	int tipFocusNode = -1;

	double colorContrast(double strength){
		if (module.colorContrast == 0)
			return 1.0;
		if (module.colorContrast == 1)
			return Math.sqrt(strength);
		if (module.colorContrast == 2)
			return strength;
		if (module.colorContrast == 3)
			return strength*strength;
		return strength*strength*strength;
	}
	double widthContrast(double strength){
		if (module.widthContrast == 0)
			return 1.0;
		double s = strength;
		for (int i=0; i<module.widthContrast; i++) 
			s *= strength;
		return s;
	}
	
	int basicArcOffset = 6;
	
	/*.................................................................................................................*/
	public   void assessMinMaxAlarm(Tree tree, int node, MesquiteNumber min, MesquiteNumber max, boolean global) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			assessMinMaxAlarm(tree, d, min, max, global);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		updateLowestAlarm(node, min, global);
		updateHighestAlarm(node, max, global);
	}


	MesquiteBigDecimal tempMBD = new MesquiteBigDecimal(0, 0); 


	boolean showableQuartetArc(ABBABABAQuartetRecord qRecord, boolean global, boolean countCladeContext){
		return showableQuartetArc(qRecord,global, countCladeContext, false);
	}
	boolean showableQuartetArc(ABBABABAQuartetRecord qRecord, boolean global, boolean countCladeContext, boolean pureDisplayContext){
		//all must pass Bonferroni if active
		if (module.alarmToCalculate == module.P_ALARM && module.showOnlyBonferroni && ! qRecord.passesGlobalBonferroni)
			return false; //already figured out in calculations

		//pureDisplayContext disables global and countClade context
		if (pureDisplayContext){
			if (isDesignatedNode(qRecord.receivingNode, hiddenNR) || isDesignatedNode(qRecord.donatingNode, hiddenNR))
				return false;
			global= false;
			countCladeContext = false;
		}
		//If global count, then all 
		if (global)
			return true;

		if (tipFocussedDisplay && !countCladeContext){  //if countCladeContext, we don't focus only on quartets involved the focal tip regardless
			if (qRecord.receivingNode != tipFocusNode && qRecord.donatingNode != tipFocusNode)
				return false;
		}
		if (cladeFocussedDisplay) {
			boolean introgressedInClade = myTree.isAncestor(cladeFocusNode, qRecord.receivingNode);
			boolean donatingInClade = myTree.isAncestor(cladeFocusNode, qRecord.donatingNode);
			if (!introgressedInClade && !donatingInClade)
				return false;
			if (module.restrictArcsWithinFocalClade){
				if (!introgressedInClade || !donatingInClade)
					return false;
			}
		}
		return true;
	}

	void updateLowestAlarm(int node, MesquiteNumber value, boolean global){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)alarmQuartets.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			ABBABABAQuartetRecord qRecord = (ABBABABAQuartetRecord)alarms.elementAt(k);
			if (showableQuartetArc(qRecord, global, false))
				value.setMeIfIAmMoreThan(qRecord.alarmLevel);  //find highestAlarm at node
		}
	}
	void updateHighestAlarm(int node, MesquiteNumber value, boolean global){
		//find highest alarm among quartets at this node
		Vector alarms = (Vector)alarmQuartets.getValue(node);
		if (alarms == null)
			return;
		for (int k = 0; k<alarms.size(); k++){
			ABBABABAQuartetRecord qRecord = (ABBABABAQuartetRecord)alarms.elementAt(k);
			if (showableQuartetArc(qRecord, global, false))
				value.setMeIfIAmLessThan(qRecord.alarmLevel);  //find highestAlarm at node
		}
	}
	MesquiteNumber tempMN = new MesquiteNumber(); 
	double getHighestAlarmAtNode(int node, boolean global){
		//find highest alarm among quartets at this node
		tempMN.setValue(0);
		updateHighestAlarm(node, tempMN, global);
		return tempMN.getDoubleValue();
	}


	public boolean requestTraceMode(){
		return true;
	}

	/* ................................................................................................................. */
	public void refresh() {
		if (turnedOff)
			return;
		resetLegend(null);
		treeDisplay.redoCalculations(88129);
		treeDisplay.repaint();
	}
	/*.................................................................................................................*/
	public   void drawOnTreeAlarm(Tree tree, int node, Graphics g, MesquiteNumber minAlarm, MesquiteNumber maxAlarm) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			drawOnTreeAlarm(tree, d, g, minAlarm, maxAlarm);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		//for strength of color, use alarm as proportion of highest alarm among similar nodes
		ColorDistribution c = null;
		double alarm = getHighestAlarmAtNode(node, false);
		if (alarm == 0 || !MesquiteDouble.isCombinable(alarm))
			c = colorWhite;
		else {
			if (tree.nodeIsTerminal(node)) {
				double strength = 0;
				if (maxAlarm.getDoubleValue()==minAlarm.getDoubleValue())
					strength = 1.0;
				else
					strength = (alarm-minAlarm.getDoubleValue())/(maxAlarm.getDoubleValue()-minAlarm.getDoubleValue());
				double paleness = 1.0 - colorContrast(strength);
				if (paleness<0.4)
					paleness = 0.4;
				paleness = (double)ColorDistribution.brighten(paleness, 0.5);
				c = new ColorDistribution(new Color((float)paleness, (float)paleness, 1.0F));  //blue for terminal
			}
			else {
				double strength = 0;
				if (maxAlarm.getDoubleValue()==minAlarm.getDoubleValue())
					strength = 1.0;
				else
					strength =   (alarm-minAlarm.getDoubleValue())/(maxAlarm.getDoubleValue()-minAlarm.getDoubleValue());
				Color or = ColorDistribution.brighter(Color.orange, strength);
				c = new ColorDistribution(or);  
			}
			resultsShown = true;
		}
		treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, c, g);			
	}
	/*.................................................................................................................*/
	public   void fillBranchesWhenHighlightedTip(Tree tree, int node, int layerHighlightNode, boolean withinHighlight, MesquiteNumber minAlarmWithin, MesquiteNumber maxAlarmWithin, Graphics g) {
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			fillBranchesWhenHighlightedTip(tree, d, layerHighlightNode, withinHighlight || node == layerHighlightNode,minAlarmWithin, maxAlarmWithin, g);
		if (tree.withinCollapsedClade(node) && !tree.isLeftmostTerminalOfCollapsedClade(node))
			return;
		//DRAWING TERMINAL NODE
		if (tree.nodeIsTerminal(node)){
			if (maxAlarmWithin.isUnassigned() ||  maxAlarmWithin.getDoubleValue()== 0){
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
			}
			else {
				Vector alarms = (Vector)alarmQuartets.getValue(layerHighlightNode); //look only at alarming quartets of highlighted node
				if (alarms == null) {
					treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorWhite, g);			
					return;
				}
				MesquiteNumber maxAtNode = new MesquiteNumber();
				for (int k = 0; k<alarms.size(); k++){
					ABBABABAQuartetRecord qRecord = (ABBABABAQuartetRecord)alarms.elementAt(k);
					//determine if this quartet includes this terminal node as a participant
					if (qRecord.receivingNode == node && withinHighlight) 
						maxAtNode.setMeIfIAmLessThan(qRecord.alarmLevel);
					else if (nodeOfTaxon(qRecord.focalTaxa[1])== node && !withinHighlight) 
						maxAtNode.setMeIfIAmLessThan(qRecord.alarmLevel);
				}

				ColorDistribution c; 
				//for strength of color, use alarm as proportion of highest alarm among similar nodes
				double alarm = maxAtNode.getDoubleValue();
				if (!MesquiteDouble.isCombinable(alarm))
					c = colorWhite;
				else {
					double strength = 0;
					if (maxAlarmWithin.getDoubleValue()==minAlarmWithin.getDoubleValue())
						strength = 1.0;
					else
						strength = (alarm-minAlarmWithin.getDoubleValue())/(maxAlarmWithin.getDoubleValue()-minAlarmWithin.getDoubleValue());
					double paleness = 1.0 - colorContrast(strength);
					if (paleness<0.4)
						paleness = 0.4;
					paleness = (double)ColorDistribution.brighten(paleness, 0.5);
					c = new ColorDistribution(new Color((float)paleness, (float)paleness, 1.0F));  //blue for terminal
				}
				treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, c, g);	
			}
		}
		else
			treeDisplay.getTreeDrawing().fillBranchWithColors(tree,  node, colorNeutral, g);			

	}	

	/*.................................................................................................................*/
	public   void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		myTree = (MesquiteTree)tree;
		if (!MesquiteTree.OK(tree)) 
			return;
		resultsShown = false;
		ordinalMessage = "";
		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();
		boolean colourBranches = !calculationPending && !calculationsStale && alarmQuartets != null;
		colourBranches  = colourBranches && (!cladeFocussedDisplay || (!isDesignatedNode(cladeFocusNode, outgroupNR) && !allDesignated((MesquiteTree)tree, cladeFocusNode, outgroupNR)));
		colourBranches  = colourBranches && (!tipFocussedDisplay || (!isDesignatedNode(tipFocusNode, outgroupNR)));
		if (colourBranches){
			MesquiteNumber minAlarmGlobal = new MesquiteNumber();  //Over the whole 
			MesquiteNumber maxAlarmGlobal = new MesquiteNumber();
			assessMinMaxAlarm(tree, tree.getRoot(), minAlarmGlobal, maxAlarmGlobal, !module.rescaleWidthsWithinClade);
			MesquiteNumber minAlarmContextClade = null;
			MesquiteNumber maxAlarmContextClade = null;
			int contextCladeForDrawing = drawnRoot;
			if (cladeFocussedDisplay) {
				//if the cladeFocusNode is not contained inside the drawn clade, the drawnRoot must stay the same
				if (tree.isAncestor(drawnRoot, cladeFocusNode))
					contextCladeForDrawing = cladeFocusNode;
				minAlarmContextClade = new MesquiteNumber();
				maxAlarmContextClade = new MesquiteNumber();
				assessMinMaxAlarm(tree, cladeFocusNode, minAlarmContextClade, maxAlarmContextClade, false);
			}
			else {
				minAlarmContextClade = minAlarmGlobal;
				maxAlarmContextClade = maxAlarmGlobal;
			}
			drawOnTreeAlarm(tree, contextCladeForDrawing, g, minAlarmGlobal, maxAlarmGlobal);

			if (ordinalShown>=0){
				ABBABABAQuartetRecord qR = getOrdinalQuartet(arcsHighestToLowest, ordinalShown);
				if (qR != null) {
					double alarm = qR.alarmLevel;
					double aD = alarm/maxAlarmGlobal.getDoubleValue();
					if (module.scaleToSpecified)
						aD= alarm/module.specifiedScale;
					Color cc = g.getColor();
					ArcUtils.spotAtNode(treeDisplay, qR.sittingNode, Color.gray, g, 0.7);
					ArcUtils.spotAtNode(treeDisplay, qR.outgroupNode, colorViolet, g, 0.7);
					if (aD>1) {
						g.setColor(Color.blue);
						aD = 1.0;
					}
					else
						g.setColor(ColorDistribution.aquamarine);
					ArcUtils.drawArcNodeToNode( g, treeDisplay,qR.donatingNode, qR.receivingNode, edgeWidth*2*widthContrast(alarm/maxAlarmGlobal.getDoubleValue()), 0.3F);
					ordinalMessage = "Quartet shown has a signal of " + MesquiteDouble.toStringDigitsSpecified(qR.alarmLevel, 4) +", which is the " + MesquiteInteger.toStringOrdinal(ordinalShown+1, true) + " highest. Discordance imbalance: " + qR.factors[0] +" vs " + qR.factors[1] + ".";
					ordinalMessage += "\nSignal of introgression is between " + qR.introgressedName()  + " and " + qR.donatingName() + "\n";
					g.setColor(cc);
					resetLegend(null);
				}
			}
			else {
				Color cc = g.getColor();
				for (int i = 0; i< numTerminals(); i++){  //show all highest arcs
					if (tree.isAncestor(contextCladeForDrawing, terminalNodes[i])) {
						Vector alarms = (Vector)alarmQuartets.getValue(terminalNodes[i]); //look only at alarming quartets of highlighted node
						if (alarms != null) {
							g.setColor(ColorDistribution.aquamarine);
							highestToOtherNode.zeroArray();
							for (int k = 0; k<alarms.size(); k++){  //Finding the biggest too or from each to each other
								ABBABABAQuartetRecord qRecord = (ABBABABAQuartetRecord)alarms.elementAt(k);
								if (showableQuartetArc(qRecord, false, false, true)){
									if (qRecord.receivingNode == terminalNodes[i]){
										double currentHigh = highestToOtherNode.getValue(qRecord.donatingNode);
										if (currentHigh < qRecord.alarmLevel)
											highestToOtherNode.setValue(qRecord.donatingNode, qRecord.alarmLevel);
									}
									else if (qRecord.donatingNode == terminalNodes[i]){
										double currentHigh = highestToOtherNode.getValue(qRecord.receivingNode);
										if (currentHigh < qRecord.alarmLevel)
											highestToOtherNode.setValue(qRecord.receivingNode, qRecord.alarmLevel);
									}
								}
							}
							for (int k = 0; k < highestToOtherNode.getSize(); k++){
								double alarm = highestToOtherNode.getValue(k);
								if (alarm > 0.0) {
									double aDWidth = 0;
									if (module.scaleToSpecified){
										aDWidth= alarm/module.specifiedScale;
										if (aDWidth >1)
											aDWidth = 1;
									}
									else
										if (module.rescaleWidthsWithinClade)
										aDWidth = alarm/maxAlarmContextClade.getDoubleValue();
									else
										aDWidth = alarm/maxAlarmGlobal.getDoubleValue();
									double aDColor = alarm/maxAlarmContextClade.getDoubleValue();
									if (module.scaleToSpecified){
										aDColor= alarm/module.specifiedScale;
										if (aDColor>1)
											aDColor = 1;
										g.setColor(Color.blue);
									}
									ArcUtils.drawArcNodeToNode( g, treeDisplay, terminalNodes[i], k, edgeWidth*2*widthContrast(aDWidth), (float)(colorContrast(aDColor)*0.3));
									if (module.scaleToSpecified)
										g.setColor(ColorDistribution.aquamarine);
								}
							}
						}
					}
				}
				g.setColor(cc);
			}
		}
	}
	/*.................................................................................................................*/
	public   void drawUnderTree(Tree tree, int node, Graphics g) {
		if (tree.withinCollapsedClade(node))
			return;
		if (cladeFocussedDisplay){
			if (node == cladeFocusNode)
				ArcUtils.spotAtNode(treeDisplay, cladeFocusNode, Color.orange, g, 0.7);
		}
		if (tipFocussedDisplay){
			if (node == tipFocusNode)
				ArcUtils.spotAtNode(treeDisplay, tipFocusNode, Color.cyan, g, 0.7);
		}
		if (tree.nodeIsTerminal(node)){
			if (isDesignatedNode(node, outgroupNR) && ordinalShown<0) 
				ArcUtils.spotAtNode(treeDisplay, node, colorViolet, g, 0.9, 0.677);
			if (isDesignatedNode(node, excludeNR) && ordinalShown<0) 
				ArcUtils.XAtNode(treeDisplay, node, Color.black, g);
			if (isDesignatedNode(node, hiddenNR) && ordinalShown<0) 
				ArcUtils.spotAtNode(treeDisplay, node, Color.black, g, 0.6, 0.5);
			
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			drawUnderTree(tree, d, g);

	}
	/*.................................................................................................................*/
	public   void printUnderTree(Tree tree, int node, Graphics g) {
		drawUnderTree(tree, node, g);
	}
	/* ##################################################################################################################. */
	void OOOOOOOO___END__DRAWTREE___OOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}
	/* ##################################################################################################################. */
	void OOOOOOOO___LEGEND_AND_CURSOR___OOOOOOOOOOOOOOOOOOOOOOOOOOO(){
		//this is here just to make it easy to find drawOnTree etc. in Outline view in Eclipse
	}



	/* ................................................................................................................. */
	String calculationsSummaryLegendMessage;
	String ordinalMessage;
	String previousLegendText = "";
	/*We know ordinal is on because ordinal < 0
	// we know calculations are pending or stale becuase of calculationPending or calculationsState
	// basicLegendMessage tells us what is the calculations.
	 * */
	void resetLegend(String specialMessage){
		String introString = "";
		String scrollString = "";
		introString = "ABBA-BABA Search for Introgression Signal";
		introString +="\nMeasure of discordance: " + module.calculatorTask.getNameAndParameters();
		if (calculationPending)
			introString += "\n---\nCalculations in progress.";
		else if (calculationsStale){
			introString += "\n---\nCalculations need to be done. ";
			boolean outgroupsDesig = anyDesignatedNodes(outgroupNR);
			boolean exDesig = anyDesignatedNodes(excludeNR);
			if (outgroupsDesig)
				scrollString += "The violet spots indicate taxa designated as outgroups. If desired, change this using the Outgroup tool.\n";
			if (exDesig)
				scrollString += "The X's indicate taxa excluded from the calculations. If desired, change this using the Exclude tool.\n";
			if (!outgroupsDesig && !exDesig)
				scrollString += "Designate taxa as outgroups if desired using the Outgroup tool or exclude taxa using the Exclude tool.\n";
			scrollString += " Then, choose Calculate from the menu.\n";
		}
		else {
			introString += "\nSignal measured by " + metricExplanation();
			if (!StringUtil.blank(specialMessage)) {
				scrollString += specialMessage;
			}
			if (ordinalShown>=0 && !StringUtil.blank(ordinalMessage))
				scrollString += ordinalMessage;
			if (!StringUtil.blank(calculationsSummaryLegendMessage)) {
				if (!StringUtil.blank(scrollString))
					scrollString += "\n---\n";

				scrollString += calculationsSummaryLegendMessage;
			}
		}
		if (previousLegendText.equals(scrollString))
			return;
		previousLegendText = scrollString;
		legend.setIntroText(introString);
		legend.setDetail(scrollString);
		legend.checkSize();
		legend.adjustLocation();
		legend.repaint();
		treeDisplay.repaint();
	}

	boolean respondToOutgroup(Tree tree, int node){
		if (isDesignatedNode(node, outgroupNR)){
			resetLegend("\n- - -\nNo signal can be inferred at this branch because it is designated as an outgroup.");
			return true;
		}
		else if (allDesignated((MesquiteTree)tree, node, outgroupNR)){
			resetLegend("\n- - -\nThere are no quartets in this region because all are designated as outgroups.");
			return true;
		}
		return false;
	}
	void detailsToLegend(){
		String legendMessage = "";
		if (numCompleted < totalValidQuartets)
			legendMessage += "INCOMPLETE SEARCH. Not all appropriate quartets examined. Quartets using tips toward the right side of the tree will be underrepresented.\n---\n";

		if (cladeFocusNode>=0) {
			int countTotalInContext = 0;
			double maxAlarmContext = 0;
			for (int i = 0; i< arcsHighestToLowest.size(); i++){ //this has only one copy of each quartet record
				ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)arcsHighestToLowest.elementAt(i);
				if (showableQuartetArc(qR, false, true)){
					countTotalInContext++;
					if (qR.alarmLevel > maxAlarmContext) 
						maxAlarmContext = qR.alarmLevel;
				}
			}
			if (module.restrictArcsWithinFocalClade){
				legendMessage += "Only signals shown are those whose suggested introgression partners are both within the focal clade. (See Display Options, \"Show signal only when contained within focal clade.)\"\n";
				legendMessage += "\n" + countTotalInContext + " quartets show a signal of introgression involving two taxa within the focal clade\n";
			}
			else
				legendMessage += "\n" + countTotalInContext + " quartets show a signal of introgression involving a taxon within the focal clade\n";
		}

		if (tipFocusNode>=0) {
			Object obj = alarmQuartets.getValue(tipFocusNode);
			int countVisible = 0;
			if (obj != null){
				Vector alarmQsAtHighlightNode = (Vector)obj;
				if (alarmQsAtHighlightNode.size()>0){
					double maxAlarm = 0;

					for (int i = 0; i< alarmQsAtHighlightNode.size(); i++){
						ABBABABAQuartetRecord qR = (ABBABABAQuartetRecord)alarmQsAtHighlightNode.elementAt(i);
						if ((qR.receivingNode == tipFocusNode || qR.donatingNode == tipFocusNode) && showableQuartetArc(qR, false, false)){ 
							countVisible++;
							if (qR.alarmLevel > maxAlarm) 
								maxAlarm = qR.alarmLevel;
						}
					}		
				}
			}
			if (cladeFocusNode>=0)
				legendMessage += "\nIn " + (countVisible) + " quartets within the focal clade involving this focal taxon (cyan spot), there is signal of introgression with another.";
			else
				legendMessage += "\nIn " + (countVisible) + " quartets out of " + (numQuartetsAsC_inOut[tipFocusNode] + numQuartetsAsA_or_B[tipFocusNode]) +" involving this focal taxon (cyan spot), there is signal of introgression with another.";
		}

		resetLegend(legendMessage);
		//treeDisplay.repaint();
	}
	public boolean cursorTouchField(Tree tree, Graphics g, int x, int y, int modifiers, int clickID, MesquiteTool tool){
		if (calculationPending || calculationsStale)
			return false;
		if (tool == focusCladeTool){
			if (cladeFocussedDisplay)
				ordinalShown = -1;
			cladeFocusNode = -1;
			boolean wasCladeFocussed = cladeFocussedDisplay;
			cladeFocussedDisplay = false;
			if (wasCladeFocussed)
				resetSelectSubmenu();
			resetLegend(null);
			treeDisplay.repaint();
			return true;
		}
		else if (tool == focusTipTool) {
			if (tipFocussedDisplay)
				ordinalShown = -1;
			tipFocusNode = -1;
			boolean wasTipFocussed = tipFocussedDisplay;
			tipFocussedDisplay = false;
			if (wasTipFocussed)
				resetSelectSubmenu();
			resetLegend(null);
			treeDisplay.repaint();
			return true;
		}
		return false;
	}
	public boolean cursorTouchBranch(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){ //$%$%$%
		if (calculationPending || calculationsStale)
			return false;
		if (tool == outgroupTool || tool == excludeTool){
			return true;
		}
		if ((tool == focusCladeTool || tool == focusTipTool) && respondToOutgroup(tree, N))
			return true;
		if (tool == focusCladeTool){
			if (tree.nodeIsTerminal(N))
				return false;
			if (cladeFocussedDisplay && N == cladeFocusNode){
				cladeFocussedDisplay = false;
				ordinalShown = -1;
				cladeFocusNode = -1;
				resetSelectSubmenu();
				treeDisplay.repaint();
			}
			else {
				if (cladeFocussedDisplay && cladeFocusNode != N)
					ordinalShown = -1;

				cladeFocussedDisplay = true;
				cladeFocusNode = N;
				detailsToLegend();
				treeDisplay.repaint();
			}
			return true;
		}
		else if (tool == focusTipTool) {
			if (!tree.nodeIsTerminal(N))
				return false;
			if (tipFocussedDisplay && N == tipFocusNode){
				tipFocussedDisplay = false;
				ordinalShown = -1;
				tipFocusNode = -1;
				resetSelectSubmenu();
				treeDisplay.repaint();
			}
			else {
				if (tipFocussedDisplay && tipFocusNode != N)
					ordinalShown = -1;

				tipFocussedDisplay = true;
				tipFocusNode = N;
				detailsToLegend();
				treeDisplay.repaint();
			}
			return true;
		}
		return false;
	}
	public void cursorTouchTaxon(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){ //$%$%$%
		if (tool != focusCladeTool)
			return ;
		if (calculationPending)
			return;
		if (modifiers != 0)
			cursorTouchBranch(tree, nodeOfTaxon(N), g, modifiers, tool);
	}

	/*
	public void cursorEnterBranch(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){
		if (tool != focusTool)
			return;
		if (calculationPending)
			return;
		if (!holdHighlight) {
			legendHighlightNode = N;
			detailsToLegend(tree, N, modifiers);
		}
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g, int modifiers, MesquiteTool tool){
		if (tool != focusTool && tool != outgroupTool)
			return;
		if (calculationPending)
			return;
		if (!holdHighlight){
			legendHighlightNode = -1;
			resetLegend(null);
		}
	}
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		if (tool != focusTool && tool != outgroupTool)
			return;
		if (calculationPending)
			return;
		if (!holdHighlight){
			legendHighlightNode = -1;
			resetLegend(null);
		}
	}
	 */
	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		borders.minimalHeightFromTips = (int)(longestArc/2);
		return borders;
	}

	/* ................................................................................................................. */
	CharacterState cs = null;

	/** return a text version of information at node */
	public String textAtNode(Tree tree, int node) {
		return "";
	}

	/** return any additional explanatory text, e.g. if there is extensive information too verbose for a legend but which should be output to text view */
	public String additionalText(Tree tree, int node) {
		return "";
	}

	public void printOnTree(Tree tree, int drawnRoot, Graphics g) {
		drawOnTree(tree, drawnRoot, g);
	}
	/*	private void outgroupClade(MesquiteTree tree, int node, int touched, boolean withinClade, boolean downward) {  //returns bits of focal taxa in clade
		if (tree.nodeIsTerminal(node)) {
			if (withinClade && !downward){
			}
		}
		else {
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
				outgroupClade(tree,  d, touched, withinClade || d == touched, downward);
			}

		}
	}
	 */
	MesquiteInteger pos = new MesquiteInteger();
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Focus for ABBA-BABA search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "toggleFocus")) {
			int nodeFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (treeDisplay.getTree() == null || !MesquiteInteger.isCombinable(nodeFound))
				return null;

		}
		else if (checker.compare(this.getClass(), "Available outgroups for ABBA-BABA search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Available outgroups for ABBA-BABA search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchOutgroupNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, outgroupNR), outgroupNR); //toggle outgroup
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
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
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be the available outgroups", "[node number]", commandName, "setCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(outgroupNR);
				designateClade(myTree, branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from available outgroups", "[node number]", commandName, "removeCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Includes taxa outside of clade to be among available outgroups", "[node number]", commandName, "addUnCladeToOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be the available outgroups. ", "[node number]", commandName, "setUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(outgroupNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from available outgroups", "[node number]", commandName, "removeUnCladeAsOutgroups")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, outgroupNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}

		else if (checker.compare(this.getClass(), "Excluded from for ABBA-BABA search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Excluded from ABBA-BABA search", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchExcludeNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, excludeNR), excludeNR); //toggle outgroup
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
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
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those excluded", "[node number]", commandName, "setCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateClade(myTree, branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those excluded", "[node number]", commandName, "removeCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those excluded", "[node number]", commandName, "addUnCladeToExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those excluded. ", "[node number]", commandName, "setUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(excludeNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those excluded", "[node number]", commandName, "removeUnCladeAsExcluded")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, excludeNR);
				calculationsStale = true;
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from for ABBA-BABA search", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				flipDesignationNode(nodeOfTaxon(taxonFound), hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Hidden from ABBA-BABA display", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchHideNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			int x= MesquiteInteger.fromString(arguments, pos); //getting x and y from arguments
			int y= MesquiteInteger.fromString(arguments, pos);
			if (myTree.nodeIsTerminal(branchFound)){
				designateNode(branchFound, !isDesignatedNode(branchFound, hiddenNR), hiddenNR); //toggle outgroup
				resetLegend(null);
				treeDisplay.repaint();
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
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa in clade to be those hidden", "[node number]", commandName, "setCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateClade(myTree, branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa in clade from those hidden", "[node number]", commandName, "removeCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateClade(myTree, branchFound, false, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Adds taxa outside of clade among those hidden", "[node number]", commandName, "addUnCladeToHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Sets taxa outside of clade to be those hidden. ", "[node number]", commandName, "setUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				deDesignateAll(hiddenNR);
				designateUnClade(myTree, myTree.getRoot(), branchFound, true, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}
		else if (checker.compare(this.getClass(), "Removes taxa outside of clade from those hidden", "[node number]", commandName, "removeUnCladeAsHidden")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && myTree.getRoot() != branchFound){
				designateUnClade(myTree, myTree.getRoot(), branchFound, false, hiddenNR);
				resetLegend(null);
				treeDisplay.repaint();
			}
		}		return null;
	}
	boolean isDesignatedNode(int node, NameReference nr){
		if (node<=0)
			return false;
		if (myTree.getAssociatedBits(nr) == null)
			return false;
		return myTree.getAssociatedBit(nr, node);
	}

	boolean designateInternals(MesquiteTree tree, int node, NameReference nr){
		if (tree.nodeIsTerminal(node))
			return (isDesignatedNode(node, nr));
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			if (!designateInternals(tree, d, nr)) {
				designateNode(node, false, nr);
				return false;
			}
		}
		designateNode(node, true, nr);
		return true;
	}
	boolean anyDesignatedRec(MesquiteTree tree, int node, NameReference nr){
		if (tree.nodeIsTerminal(node)){
			if (isDesignatedNode(node, nr))
				return true;
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			if (anyDesignatedRec(tree, d, nr))
				return true;
		}
		return false;
	}
	boolean anyDesignatedNodes(NameReference nr){
		if (myTree == null)
			return false;
		if (myTree.getAssociatedBits(nr) == null)
			return false;
		return anyDesignatedRec(myTree, myTree.getRoot(), nr);
	}
	void flipDesignationNode(int node, NameReference nr){

		boolean emphasized = isDesignatedNode(node, nr);
		designateNode(node, !emphasized, nr);
	}
	void designateNode(int node, boolean designate, NameReference nr){
		myTree.setAssociatedBit(nr, node, designate);
	}
	void deDesignateAll(NameReference nr){
		Bits b = myTree.getAssociatedBits(nr);
		if (b != null)
			b.clearAllBits();
	}
	/*-----------------------------------------*/
	/** Designates or dedesignates all nodes in the clade */
	private void designateClade(MesquiteTree tree, int node, boolean select, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			designateNode(node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			designateClade(tree, d, select, nr);
		}
	}
	/*-----------------------------------------*/
	/** Selects or deselects all nodes outside the clade */
	private void designateUnClade(MesquiteTree tree, int node, int targetNode, boolean select, NameReference nr) {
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
	private boolean allDesignated(MesquiteTree tree, int node, NameReference nr) {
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
	private boolean allDesignatedBelow(MesquiteTree tree, int node, int targetNode, NameReference nr) {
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
		turnedOff = true;
		if (parallelizer != null)
			parallelizer.shutDown();
		removePanelPlease(legend);
		if (ownerModule != null && ownerModule.containerOfModule() instanceof MesquiteWindow) {
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusCladeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(focusTipTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(excludeTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(hideTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(outgroupTool);
		}
		super.turnOff();
	}

}
