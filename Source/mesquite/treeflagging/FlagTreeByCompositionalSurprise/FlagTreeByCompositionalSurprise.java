/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.treeflagging.FlagTreeByCompositionalSurprise;
/*~~  */




import java.awt.Checkbox;

import java.util.Vector;
import java.util.zip.CRC32;

import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.CommandRecord;
import mesquite.lib.Debugg;
import mesquite.lib.Double2DArray;
import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.Listable;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTimer;
import mesquite.lib.Notification;
import mesquite.lib.NumberArray;
import mesquite.lib.Snapshot;
import mesquite.lib.StatsUtil;
import mesquite.lib.duties.NumberForTree;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ListDialog;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.treeflagging.lib.TreeFlagger;
import mesquite.treeflagging.lib.TreeFlags;

/* ======================================================================== */
public class FlagTreeByCompositionalSurprise extends TreeFlagger {
	double alpha = 0.01;
	TreeVector treesBlock;
	boolean calcsNeeded = true;
	//	MesquiteMenuItemSpec mmis;

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		if (!MesquiteThread.isScripting()){
			if (!queryOptions())
				return false;
		}
		addMenuItem("Surprise Options...", new MesquiteCommand("queryOptions", this));
		return true;
	}
	/*.................................................................................................................
	 * @@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@*/
	public boolean loadModule() {
		return false;  
	}
	/* @@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@*/
	
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "CompSurprise";
	}
	public String explainFlag(){
		return "Compositional surprise (alpha " + MesquiteDouble.toString4(alpha) + ")";
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("alpha " + alpha);
		return temp;
	}

	/*.................................................................................................................*/
	public boolean queryOptions(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Flag by Compositional Surprise",buttonPressed);  
		DoubleField threshF = dialog.addDoubleField("Alpha", alpha, 6, 0, 1);

		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			alpha = threshF.getValue();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	/** Indicate what could be paused */
	public void addPausables(Vector pausables) {
		if (pausables != null)
			pausables.addElement(this);
	}
	/** to ask Pausable to pause*/
	public void pause() {
		paused = true;
	}
	/** to ask a Pausable to unpause (i.e. to resume regular activity)*/
	public void unpause() {
		paused = false;
		calcsNeeded = true;
		parametersChanged(null);
	}
	/*.................................................................................................................*/
	boolean paused = false;
	boolean okToCalc() {
		return  !paused;
	}
	public boolean isPaused(){
		return paused;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets alpha.", "[decimal number]", commandName, "alpha")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp != alpha && temp<= 1.0 && temp >= 0){
				alpha = temp; 
				if (!MesquiteThread.isScripting()){
					parametersChanged();
				}
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (okToCalc()){
			outputInvalid();
			calcsNeeded = true;
			parametersChanged(notification);
		}
	}

	/*.................................................................................................................*/
	public void changed(Object caller, Object obj, Notification notification){
		if (Notification.appearsCosmetic(notification))
			return;
		if (okToCalc()){
			outputInvalid();
			calcsNeeded = true;
			parametersChanged(notification);
		}
	}



	// Log-factorial helper to prevent overflow for large n
	private static double logFactorial(int n) {
		double logSum = 0;
		for (int i = 1; i <= n; i++) {
			logSum += Math.log(i);
		}
		return logSum;
	}

	/**
	 * Calculates the Probability Mass Function (PMF).
	 */
	public static double multinomial(int[] counts, double[] probs) {

		int n = 0;
		for (int i = 0; i<counts.length; i++)
			n += counts[i];
		if (n == 0)
			Debugg.errln("EMPTY COUNTS");
		double logProb = logFactorial(n);

		for (int i = 0; i < counts.length; i++) {
			if (probs[i]==0){
				if (counts[i]>0)
					return 0.0;
			}
			else {
				logProb -= logFactorial(counts[i]);
				logProb += counts[i] * Math.log(probs[i]);
			}
		}
		return Math.exp(logProb);
	}



	/*.................................................................................................................*
	double[][] tipInTreeValues;
	long previousChecksum = 0;
	public void doCalcs(){
		if (!okToCalc() || treesBlock == null)
			return;
		int numTrees = treesBlock.size();
		int numTaxa = treesBlock.getTaxa().getNumTaxa();
		if (tipInTreeValues == null || tipInTreeValues.length != numTrees)
			tipInTreeValues = new double[numTrees][numTaxa];
		else
			DoubleArray.deassignArray(tipInTreeValues);
		MesquiteNumber mn = new MesquiteNumber();
		MesquiteString expl = new MesquiteString();
		for (int iTree=0; iTree<numTrees; iTree++) {
			CommandRecord.tick("Number for tree; examining tree " + iTree);
			MesquiteTree tree = (MesquiteTree)treesBlock.getTree(iTree);
			CharacterData lData = tree.findLinkedMatrix(getProject());
			if (lData != null || lData instanceof DNAData){
				DNAData data = (DNAData)lData;
				int numChars = data.getNumChars();
				//first go through and calculate frequencies in each site
				if (frequenciesAtSites == null || frequenciesAtSites.length < numChars)
					frequenciesAtSites = new int[numChars][4];
				else
					IntegerArray.zeroArray(frequenciesAtSites);
				for (int ic = 0; ic<numChars; ic++){
					for (int it = 0; it<numTaxa; it++){
						long stateSet = data.getState(ic, it);
						if (CategoricalState.hasSingleCertainState(stateSet)){
							int s = CategoricalState.minimum(stateSet);
							if (s>=0 && s<4)
								frequenciesAtSites[ic][s]++;
						}
					}					
				}

				//OK, frequencies are obtained. Now for each 
			}
			//	if (tree instanceof MesquiteTree)
			//		((MesquiteTree)tree).setAssignedNumber(ic);
			mn.setToUnassigned();

// DO THE CALCULATION

			tipInTreeValues[iTree][0] = 0;
		}
		calcsNeeded = false;
	}
	 */
	public void deassignCalculations(){
		calcsNeeded = true;
	}
	long treesVersion = 0;
	boolean checkChecksum = true;
	int[][] frequenciesAtSites;
	double[][] probColorInCharacter;
	double[] normalizer;
	double[][] proportionsAtSites;
	boolean[] siteHasData;
	double[] taxonValues;
	boolean[] outliersKDE;
	double[] outlierPsKDE;
	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags) {
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);
		flags.clear();
		if (tree == null)
			return flags;
		int numTaxa = tree.getTaxa().getNumTaxa();
		if (taxonValues == null || taxonValues.length != numTaxa)
			taxonValues = new double[numTaxa];
		else
			DoubleArray.zeroArray(taxonValues);
		CharacterData lData = ((MesquiteTree)tree).findLinkedMatrix(getProject());
	/*	int[] sample = new int[]{0,2};
		double[] distribution = new double[]{0.5, 0.5};
		Debugg.errln("prob " + multinomial(sample, distribution));
*/
		
	//	Debugg.printStackTrace("flag");
		if (lData != null || lData instanceof DNAData){
			DNAData data = (DNAData)lData;
			int numChars = data.getNumChars();
			//first go through and calculate frequencies in each site
			if (frequenciesAtSites == null || frequenciesAtSites.length < numChars){
				frequenciesAtSites = new int[numChars][4];
				proportionsAtSites = new double[numChars][4];
				probColorInCharacter = new double[numChars][4];
				siteHasData = new boolean[numChars];
				normalizer = new double[numChars];
			}
			else {
				IntegerArray.zeroArray(frequenciesAtSites);
				DoubleArray.zeroArray(proportionsAtSites);
				DoubleArray.zeroArray(probColorInCharacter);
				DoubleArray.zeroArray(normalizer);
				Bits.allFalse(siteHasData);
			}
			int numSitesWithData = 0;
			for (int ic = 0; ic<numChars; ic++){
				boolean anyDataInChar = false;
				for (int it = 0; it<numTaxa; it++){
					long stateSet = data.getState(ic, it);
					if (CategoricalState.hasSingleCertainState(stateSet)){
						int s = CategoricalState.minimum(stateSet);
						if (s>=0 && s<4) {
							frequenciesAtSites[ic][s]++;
							anyDataInChar = true;
						}
					}
				}					
				if (anyDataInChar){
					siteHasData[ic] = true;
					numSitesWithData++;
				}
			}
			for (int ic = 0; ic<numChars; ic++){
				if (siteHasData[ic]){
					int totalCount = frequenciesAtSites[ic][0] + frequenciesAtSites[ic][1] + frequenciesAtSites[ic][2] + frequenciesAtSites[ic][3];
					for (int s = 0; s<4; s++)
						proportionsAtSites[ic][s] = 1.0*frequenciesAtSites[ic][s]/totalCount;
				}
			}
			/*
 ∑k in N ( (Prob(next ball has colour X | urn U model = obs. freq. in urn k)
			 * P(previous balls from urn U | urn U model = obs. freq. in urn k)
			 * P(urn k is the reference urn)

			 * */			
			//	Debugg.errln("proportionsAtSites " + Double2DArray.toString(proportionsAtSites));

			for (int ic = 0; ic<numChars; ic++){ //for each character, calculate a normalizer -- the sum of calculated probabilities for each possible state
				double probNextBallHasAnyColor = 0;
				for (int X = 0; X<4; X++){
					double probNextBallHasColorX = 0;
					for (int k = 0; k<numChars; k++){
						//how does this state compare to expectations from all the sites
						double probNextBallHasColorXGivenUrnK = 1.0*frequenciesAtSites[k][X]/
								(frequenciesAtSites[k][0]+frequenciesAtSites[k][1]+frequenciesAtSites[k][2]+frequenciesAtSites[k][3]);
						double probSampleFromICGivenUrnK = multinomial(frequenciesAtSites[ic], proportionsAtSites[k]);
						probNextBallHasColorX += probNextBallHasColorXGivenUrnK * probSampleFromICGivenUrnK; // * probUrnKisReferenceUrn;
						//store prob of each state for each site!!!
					}
					probColorInCharacter[ic][X] = probNextBallHasColorX;
					probNextBallHasAnyColor += probNextBallHasColorX;
				}
				normalizer[ic] = probNextBallHasAnyColor;
			}

			//OK, frequencies are obtained. Now for each taxon, see how surprising its states are
			for (int it = 0; it<numTaxa; it++){
				double sumNegLogProbs = 0;
				double sumProbs = 0;
			//	Debugg.errln("Taxon " + tree.getTaxa().getTaxonName(it));
				int count = 0;
				for (int ic = 0; ic<numChars; ic++){
					if (siteHasData[ic]){
						long stateSet = data.getState(ic, it);
						if (CategoricalState.hasSingleCertainState(stateSet)){
							int X = CategoricalState.minimum(stateSet);
							double probNextBallHasColorX = probColorInCharacter[ic][X];
							/*for (int k = 0; k<numChars; k++){
								//how does this state compare to expectations from all the sites
								double probNextBallHasColorXGivenUrnK = 1.0*frequenciesAtSites[k][X]/
										(frequenciesAtSites[k][0]+frequenciesAtSites[k][1]+frequenciesAtSites[k][2]+frequenciesAtSites[k][3]);
								double probSampleFromICGivenUrnK = multinomial(frequenciesAtSites[ic], proportionsAtSites[k]);
								double probUrnKisReferenceUrn = 1.0/numSitesWithData;
								probNextBallHasColorX += probNextBallHasColorXGivenUrnK * probSampleFromICGivenUrnK; // * probUrnKisReferenceUrn;
								if (false && ic == 0 && k == 0) {
									Debugg.errln("   freq " + IntegerArray.toString(frequenciesAtSites[k]));
									Debugg.errln("   prop " + DoubleArray.toString(proportionsAtSites[k]));
									Debugg.errln("   state in taxon " + DNAState.toString(stateSet));
									Debugg.errln("   probNextBallHasColorXGivenUrnK " + MesquiteDouble.toString4(probNextBallHasColorXGivenUrnK)
									+ " probSampleFromICGivenUrnK " + MesquiteDouble.toString4(probSampleFromICGivenUrnK)
									+ " probUrnKisReferenceUrn " + MesquiteDouble.toString4(probUrnKisReferenceUrn));
								}
								
							}*/
							count++;

							probNextBallHasColorX /= normalizer[ic];
							if (false && it == 8){
								Debugg.errln("   " + MesquiteDouble.toString4(probNextBallHasColorX ));
							}
							//We now have the probability of this state in this site in this taxon
							if (probNextBallHasColorX > 0) {
								sumNegLogProbs += -Math.log(probNextBallHasColorX);
								sumProbs += probNextBallHasColorX;
							}
							else if (false)
								Debugg.errln("ZERO ic " + ic + " " + it);
						}
					}
				}
				double averageNegLogProb = sumNegLogProbs/count;
				double averageProbFromLogs = Math.exp(-averageNegLogProb);
				double averageProb = sumProbs/count;
				//Debugg.errln("Taxon " + tree.getTaxa().getTaxonName(it) + "  avg prob " + averageProb + " avgProbFromLog " + averageProbFromLogs + " numSitesWithData " + numSitesWithData);
				taxonValues[it] = 1.0 - averageProbFromLogs; // so outlier 
						
			}
		}
		outliersKDE = StatsUtil.getOutliersUsingKDE(taxonValues, alpha);
		Debugg.errln("calculated " +  tree.getName());
	//	outlierPsKDE = StatsUtil.getOutlierPValuesUsingKDE(taxonValues);
		//Debugg.errln("outliers " + Bits.toString(outliersKDE));
	//	Debugg.errln("ps " + DoubleArray.toString(outlierPsKDE));
		for (int it = 0; it<numTaxa; it++) {
			if (outliersKDE[it]) {
				flags.setTaxonFlag(it, true);
				Debugg.errln("flagged " + it + " in " +  tree.getName());
			}
		}

		/*
		boolean recalc = calcsNeeded;
		recalc = recalc || treesBlock == null || context != treesBlock || treesVersion != context.getVersionNumber();
		long currentChecksum = 0;
		if (!recalc && checkChecksum){
			CRC32 crc32 = new CRC32();
			crc32.reset();
			context.getVersionsChecksum(crc32);
			currentChecksum = crc32.getValue();
			if (currentChecksum != previousChecksum)
				recalc = true;
			previousChecksum = currentChecksum;
		}
		treesBlock = context;
		if (recalc) {
			if (currentChecksum == 0 && checkChecksum){ //hadn't been calculated
				CRC32 crc32 = new CRC32();
				crc32.reset();
				context.getVersionsChecksum(crc32);
				previousChecksum = crc32.getValue();
			}
			doCalcs();
		}
		//get flogs from tipInTreeValues
		treesVersion = context.getVersionNumber();
		int whichTree = context.whichTreeByForm(tree);
		for (int it = 0; it<tree.getTaxa().getNumTaxa(); it++){
			if (tipInTreeValues[whichTree][it]<alpha)
				flags.setTaxonFlag(it, true);
		}
		 */
		return flags;

	}

	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease() {
		return true;  
	}

	/*.................................................................................................................*/
	public boolean showCitation(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Flag Taxa by Compositional Surprise";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		return "Compositional Surprise";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags a terminal taxon in a tree if it has an unusual base composition compared to the other taxa." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}


}



