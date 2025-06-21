/* Mesquite source code.  Copyright 2024 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.FlagByTSZap;
/*~~  */



import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Color;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.TextEvent;
import java.awt.event.TextListener;

import javax.swing.JLabel;

import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.RequiresAnyDNAData;
import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.CompatibilityTest;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.IntegerField;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Notification;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharInclusionSet;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.MatrixFlags;
import mesquite.lib.duties.MatrixFlagger;
import mesquite.lib.duties.MatrixFlaggerForTrimming;
import mesquite.lib.duties.MatrixFlaggerForTrimmingSites;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ColorTheme;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.SingleLineTextField;

/* ======================================================================== */
public class FlagByTSZap extends MatrixFlaggerForTrimmingSites implements ActionListener, ItemListener, TextListener {

	// parameters =================================
	static double proportionDiscordanceDEFAULT = 0.2; 
	static int blockSizeDEFAULT = 10; 
	static int minNucsDEFAULT = 3; 
	//static double frequencyDifferenceThresholdDEFAULT = 0.75;
	static boolean ignoreExcludedDEFAULT = false;
	static boolean considerGapFreqsDEFAULT = true;


	/*
	 * TO ADD
	 * -- Also consider difference in gap frequency (like fifth state!)
	 * -- don't count gap freq if taxon has no data THEREFORE better gene by gene
	/*
	static boolean treatGapAsStateDEFAULT = true; //(-e)
	 */
	double proportionDiscordance = proportionDiscordanceDEFAULT; //(-p)
	int blockSize = blockSizeDEFAULT; //(-b)
	//double frequencyDifferenceThreshold = frequencyDifferenceThresholdDEFAULT; //(-d)
	MesquiteBoolean ignoreExcluded  = new MesquiteBoolean(ignoreExcludedDEFAULT); //()
	int minNucs = minNucsDEFAULT; //minimum number of nucleotides for frequency to be calculated (e.g. non-gaps) in non-stranscriptome taxa
	MesquiteBoolean considerGapFreqs = new MesquiteBoolean(considerGapFreqsDEFAULT);




	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (!MesquiteThread.isScripting()) {
			if (!queryOptions())
				return false;
		}
		addMenuItem("TSZap Options...",  makeCommand("setOptions",  this));
		return true;
	}
	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyDNAData();
	}
	/*.................................................................................................................*/
	public void queryLocalOptions () {
		if (queryOptions())
			storePreferences();
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();

		temp.addLine("proportionDiscordance " + proportionDiscordance);
		temp.addLine("blockSize " + blockSize);
		temp.addLine("minNucs " + minNucs);
		temp.addLine("ignoreExcluded " + ignoreExcluded.toOffOnString());
		temp.addLine("considerGapFreqs " + considerGapFreqs.toOffOnString());

		return temp;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Presents options dialog box.", "[on or off]", commandName, "setOptions")) {
			boolean q = queryOptions();
			if (q)
				parametersChanged();

		}
		else if (checker.compare(this.getClass(), "Sets proportion of sites in span discordant to trigger selection.", "[number between 0 and 1 inclusive]", commandName, "proportionDiscordance")) {
			double s = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (MesquiteDouble.isCombinable(s)){
				proportionDiscordance = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 

			}
		}
		else if (checker.compare(this.getClass(), "Sets block size of TSZap selection.", "[integer]", commandName, "blockSize")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				blockSize = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
		else if (checker.compare(this.getClass(), "Sets minimum number of nucleotides among non-transcriptome taxa for TSZap selection.", "[integer]", commandName, "minNucs")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				minNucs = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
/*		else if (checker.compare(this.getClass(), "Sets required frequency difference in dominant state in TS zone selection.", "[number between 0 and 1 inclusive]", commandName, "frequencyDifferenceThreshold")) {
			double s = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (MesquiteDouble.isCombinable(s)){
				frequencyDifferenceThreshold = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}

		}*/
		else if (checker.compare(this.getClass(), "Sets whether or not to ignore excluded characters.", "[on or off]", commandName, "ignoreExcluded")) {
			boolean current = ignoreExcluded.getValue();
			ignoreExcluded.toggleValue(parser.getFirstToken(arguments));
			if (current!=ignoreExcluded.getValue()) {
				parametersChanged();
			}
		}

		else if (checker.compare(this.getClass(), "Sets whether or not to consider gap frequencies.", "[on or off]", commandName, "considerGapFreqs")) {
			boolean current = considerGapFreqs.getValue();
			considerGapFreqs.toggleValue(parser.getFirstToken(arguments));
			if (current!=considerGapFreqs.getValue()) {
				parametersChanged();
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "proportionDiscordance", proportionDiscordance);  
		StringUtil.appendXMLTag(buffer, 2, "blockSize", blockSize);  
		StringUtil.appendXMLTag(buffer, 2, "minNucs", minNucs);  
	//	StringUtil.appendXMLTag(buffer, 2, "frequencyDifferenceThreshold", frequencyDifferenceThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "ignoreExcluded", ignoreExcluded);  
		StringUtil.appendXMLTag(buffer, 2, "considerGapFreqs", considerGapFreqs);  
		return buffer.toString();
	}
	public void processSingleXMLPreference (String tag, String flavor, String content){
		processSingleXMLPreference(tag, content);
	}

	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("proportionDiscordance".equalsIgnoreCase(tag))
			proportionDiscordance = MesquiteDouble.fromString(content);
		if ("blockSize".equalsIgnoreCase(tag))
			blockSize = MesquiteInteger.fromString(content);
		if ("minNucs".equalsIgnoreCase(tag))
			minNucs = MesquiteInteger.fromString(content);
	//	if ("frequencyDifferenceThreshold".equalsIgnoreCase(tag))
	//		frequencyDifferenceThreshold = MesquiteDouble.fromString(content);
		if ("ignoreExcluded".equalsIgnoreCase(tag))
			ignoreExcluded.setValue(MesquiteBoolean.fromTrueFalseString(content));
		if ("considerGapFreqs".equalsIgnoreCase(tag))
			considerGapFreqs.setValue(MesquiteBoolean.fromTrueFalseString(content));
	}
	/*.................................................................................................................*/
	public String getVersion() {
		return "1.0";
	}


	IntegerField blockSizeField;
	IntegerField minNucsField;
	DoubleField propDiscordField, freqDiffField;
	Checkbox igEx, cGF;
	SingleLineTextField paramsInfo;
	public boolean queryOptions() {
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Criteria for TSZap",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		String s = "TSZap (Transcriptome Zap) is a method for identifying regions of sequences that are not homologous between data from two different sources, e.g. transcriptome sequences versus UCE sequences. "
				+ "<p>When transcriptomes and genomic sequences are aligned together, the transcriptomes will show well-aligned blocks of another exon aligned against ragged flank regions in the genomic sequences."
				+ "<p>TSZap attempts to find such regions.."; 
		dialog.appendToHelpString(s);

		dialog.addLabel("You must first have the non-transcriptome rows selected before using TSZap");
		blockSizeField = dialog.addIntegerField("Length of blocks (-b)", blockSize, 4);
		minNucsField = dialog.addIntegerField("Min. number nucleotides (non-gaps) in non-transcriptome sequences", minNucs, 4);
		propDiscordField = dialog.addDoubleField("Average frequency-discordance to trigger block selection", proportionDiscordance, 4);
	//	freqDiffField = dialog.addDoubleField("Frequency difference threshold to be considered discordant", frequencyDifferenceThreshold, 4);
		cGF = dialog.addCheckBox("Consider gap frequencies as well.", considerGapFreqs.getValue());

		igEx = dialog.addCheckBox("Ignore excluded characters.", ignoreExcluded.getValue());
		blockSizeField.getTextField().addTextListener(this);
		propDiscordField.getTextField().addTextListener(this);
		minNucsField.getTextField().addTextListener(this);
		dialog.addHorizontalLine(1);
		//	dialog.addBlankLine();

		/*
		paramsInfo = dialog.addTextField("Report parameters as:", "", 30);
		paramsInfo.setEditable(false);
		paramsInfo.setBackground(ColorTheme.getInterfaceBackgroundPale());
		resetParamsInfo();
		 */
		dialog.setDefaultComponent(propDiscordField.getTextField());
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		Button useDefaultsButton = null;
		useDefaultsButton = dialog.addAListenedButton("Set to Defaults", null, this);
		useDefaultsButton.setActionCommand("setToDefaults");


		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			proportionDiscordance = propDiscordField.getValue();
		//	frequencyDifferenceThreshold = freqDiffField.getValue();
			blockSize = blockSizeField.getValue();
			minNucs = minNucsField.getValue();
			ignoreExcluded.setValue(igEx.getState());
			considerGapFreqs.setValue(cGF.getState());
			resetParamsInfo();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("setToDefaults")) {
			propDiscordField.setValue(proportionDiscordanceDEFAULT);
			blockSizeField.setValue(blockSizeDEFAULT);
		//	freqDiffField.setValue(frequencyDifferenceThresholdDEFAULT);
			igEx.setState(ignoreExcludedDEFAULT);
			cGF.setState(considerGapFreqsDEFAULT);

		} 
		resetParamsInfo();
	}
	public void itemStateChanged(ItemEvent e) {
		resetParamsInfo();
	}
	public void textValueChanged(TextEvent e) {
		resetParamsInfo();
	}
	void resetParamsInfo(){
		/*String info = "b=" + SSField.getValueAsString() + " d=" + NDField.getValueAsString() + " p=" + PIField.getValueAsString() + " e=" + tGAS.getState();
		if (!getProject().isProcessDataFilesProject && fSO.getState())
			info += " sot=" + pgSField.getValue();
		paramsInfo.setText(info);*/
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}
	/*.................................................................................................................*/
	/*
	MesquiteBoolean treatGapAsState = new MesquiteBoolean(treatGapAsStateDEFAULT);
	 */
	double[] siteDiscordance;
	boolean[] toSelect;
	CharInclusionSet inclusionSet = null;
	final static int NOCOUNT = 5;
	final static int GAP = 4;
	/*.................................................................................................................*/
	int getEffectiveState(CategoricalData data, int ic, int it) {
		if (considerGapFreqs.getValue() && data.isInapplicable(ic, it))
			return GAP;
		long stateSet = data.getState(ic, it);
		if (CategoricalState.isCombinable(stateSet) && !CategoricalState.hasMultipleStates(stateSet)) {
			int s = CategoricalState.getOnlyElement(stateSet);
			if (s>=0 && s<4)
				return s;
		}
		return NOCOUNT;
	}
	/*.................................................................................................................*/
	boolean taxonIsTranscriptome(int it, CategoricalData data) {
		return !data.getTaxa().getSelected(it);
	}

	/*======================================================*/
	int[] tsFreqACGT = new int[6];
	int[] ntsFreqACGT = new int[6];
	/*.................................................................................................................*/
	/* returns either (a) the difference between the frequency of the dominant state in the transcriptomes and its frequency in the non-tss
	 * or (b) the difference in frequency of gaps, as long as gaps are more frequent in the non-tss
	 * whichever is greater */
	double discordance(CategoricalData data, int ic) {
		if (ic>=data.getNumChars() || ic <0)
			return 0;
		
		int tsNumNucs = 0;
		int ntsNumNucs = 0;
		int tsNumGaps = 0;
		int ntsNumGaps = 0;
		IntegerArray.zeroArray(tsFreqACGT);
		IntegerArray.zeroArray(ntsFreqACGT);
		int tsN = 0;
		int ntsN = 0;
		//calculating base frequencies in this character within and outside of transcriptome sequences
		for (int it = 0; it < data.getNumTaxa(); it++) {
			int state = getEffectiveState(data, ic, it);
			if (taxonIsTranscriptome(it, data)){
				tsN++;
				if (state < GAP){
					tsFreqACGT[state]++;
					tsNumNucs++;
				}
				else if (state == GAP){
					tsNumGaps++;
				}
			}
			else {
				ntsN++;
				if (state < GAP){
					ntsFreqACGT[state]++;
					ntsNumNucs++;
				}
				else if (state == GAP){
					ntsNumGaps++;
				}
			}
		}
		//System.err.println("@ " + ic + " tsNumNucs " + tsNumNucs + " ntsNumNucs " + ntsNumNucs);
		//seeing if frequencies are sufficiently different within and outside of transcriptome sequences
		double freqDiff = 0;
		if (ntsNumNucs> minNucs){ //enough data for frequencies
			int tsDominant = -1;
			int maxFreq = 0;
			boolean mult = false;
			for (int i = 0; i<4; i++){
				if (tsFreqACGT[i]>maxFreq){
					mult = false;
					tsDominant = i;
					maxFreq = tsFreqACGT[i];
				}
				else if (tsFreqACGT[i]==maxFreq)
					mult = true;
			}
			if (!mult && tsDominant >=0){
				freqDiff = (1.0*tsFreqACGT[tsDominant]/tsNumNucs) - (1.0*ntsFreqACGT[tsDominant]/ntsNumNucs);
				//		System.err.println("    " + ic + "  freqDiff " +  freqDiff + " frequencyDifferenceThreshold " + frequencyDifferenceThreshold);
				//		System.err.println("    " + ic + "  tsFREQ " +  (1.0*tsFreqACGT[tsDominant]/tsNumNucs) + " ntsFREQ " + (1.0*ntsFreqACGT[tsDominant]/ntsNumNucs));
				//		if (discord)
				//			System.err.println("@ " + ic);
			}
		}
		double gapDiff = 0;
		if (considerGapFreqs.getValue()){
			double fGapTS = tsNumGaps*1.0/tsN;
			double fGapNTS = ntsNumGaps*1.0/ntsN;
		//	System.err.println("@ ic " + ic + " fGapTS " + fGapTS + " fGapNTS " + fGapNTS);
			if (fGapNTS>fGapTS)
				gapDiff = fGapNTS-fGapTS;
		}

		return MesquiteDouble.maximum(freqDiff, gapDiff);
	}
//	boolean discord = Math.abs(freqDiff) > frequencyDifferenceThreshold;

	/*======================================================*/
	/** Marks those characters in conflict with others*/
	public void markThoseWithConflict(CategoricalData data){
		if (!data.getTaxa().anySelected())
			return;
		if (siteDiscordance == null || siteDiscordance.length != data.getNumChars()) {
			siteDiscordance = new double[data.getNumChars()];
			toSelect = new boolean[data.getNumChars()];
		}
		for (int ic=0; ic<siteDiscordance.length; ic++) {
			siteDiscordance[ic] = discordance(data, ic);
			toSelect[ic] = false;

		}
	}
	/*======================================================*/

	void selectSpanByProportion(int ic, double[] discordanceBySite, boolean[] toSelect, double proportionDiscord, int spanSize, CharacterData data) {
		if (discordanceBySite[ic] == 0)
			return;
		double blockDiscordance = 0;  //since ic's being conflicted is already considered; was 0 before shift to allow skipping excluded
		int lastHit = -1;
		int k =1;  //since the first step of the span is already considered through ic being conflicted; was 0 before shift to allow skipping excluded
		for (int icN=getNextCharacter(data, ic); icN>=0 && k<spanSize; icN=getNextCharacter(data, icN), k++) {  //this construction is used in case one is skipping characters
			if (icN < discordanceBySite.length && discordanceBySite[icN]>0) {
				blockDiscordance += discordanceBySite[icN];
				lastHit = icN;
			}			
		}
		if (blockDiscordance/spanSize >= proportionDiscord) {
			k = 0;
			for (int icN=ic; icN>=0 && k<spanSize; icN=getNextCharacter(data, icN), k++)   //this construction is used in case one is skipping characters
				if (icN<toSelect.length && icN<=lastHit)
					toSelect[icN]=true;

		}
		/*  if not excluding characters
		int count = 0;  
		int lastHit = -1;
			for (int k = 0; k<spanSize && ic+k<hasConflict.length; k++) {
			if (hasConflict[ic+k]) {
				count++;
				lastHit = ic+k;
			}
		}

		if (1.0*count/spanSize >= proportionIncomp) {
			for (int k = ic; k<=lastHit && k<toSelect.length; k++) {
				toSelect[k]=true;
			}
		}
		 */
	}

	static boolean warned = false;
	/*.................................................................................................................*/
	public MatrixFlags flagMatrix(CharacterData data, MatrixFlags flags) {

		if (data!=null && data.getNumChars()>0 && data instanceof CategoricalData){
			if (flags == null)
				flags = new MatrixFlags(data);
			else {
				flags.reset(data);
			}
			if (!data.getTaxa().anySelected()) {
				if (!warned)
					discreetAlert("For TSZap to be used, the non-transcriptome taxa must be selected");
				else
					logln("For TSZap to be used, the  non-transcriptome taxa must be selected");
				warned = true;
				return flags;
			}
			markThoseWithConflict((CategoricalData)data);
			for (int ic=getFirstCharacter(data); ic>=0; ic=getNextCharacter(data, ic)) {  //this construction is used in case one is skipping characters
				selectSpanByProportion(ic, siteDiscordance, toSelect, proportionDiscordance, blockSize, data);
			}

			for (int ic=getFirstCharacter(data); ic>=0; ic=getNextCharacter(data, ic)) {  // construction used in case one is skipping characters
				if (toSelect[ic]) {
					for (int it = 0; it<data.getNumTaxa(); it++)
						if (taxonIsTranscriptome(it, (CategoricalData)data))
							flags.addCellFlag( it, ic, ic);
				}
			}


		}
		return flags;
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	int getFirstCharacter(CharacterData data) {
		if (data == null || data.getNumChars()==0)
			return -1;
		return getNextCharacter(data, -1);
	}
	/*.................................................................................................................*/
	int getNextCharacter(CharacterData data, int ic) {
		if (!ignoreExcluded.getValue()) {
			int icN= ic+1;
			if (icN>= data.getNumChars())
				icN= -1;
			return icN;
		}
		else {
			if (inclusionSet != null) {
				int icN = ic+1;
				while (icN<data.getNumChars() && !inclusionSet.isBitOn(icN)) { //finding next included
					icN++;
				}
				if (icN>= data.getNumChars())
					return -1;
				return icN;
			}
			int icN= ic+1;
			if (icN>= data.getNumChars())
				return -1;
			return icN;
		}
	}
	/*.................................................................................................................*/
	int getLastCharacter(CharacterData data) {
		if (data == null || data.getNumChars()==0)
			return -1;
		return getPreviousCharacter(data, data.getNumChars());
	}
	/*.................................................................................................................*/
	int getPreviousCharacter(CharacterData data, int ic) {		
		if (!ignoreExcluded.getValue()) {
			if (ic<=0)
				return -1;
			return ic-1;
		}
		else {
			if (ic<=0)
				return -1;
			if (inclusionSet != null) {
				int icN = ic-1;
				while (icN>0 && !inclusionSet.isBitOn(icN)) { //finding next included
					icN--;
				}
				if (icN<0)
					return -1;
				return icN;
			}
			return ic-1;
		}

	}
	/*.................................................................................................................*/
	public String getName() {
		return "TSZap";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags sites according to TSZap criteria." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
}


