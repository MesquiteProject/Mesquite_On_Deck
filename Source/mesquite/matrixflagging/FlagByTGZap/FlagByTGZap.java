/* Mesquite source code.  Copyright 2024 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.FlagByTGZap;
/*~~  */



import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Color;
import java.awt.Container;
import java.awt.Label;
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
import mesquite.lib.taxa.Taxa;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ColorTheme;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.MQJLabel;
import mesquite.lib.ui.RadioButtons;
import mesquite.lib.ui.SingleLineTextField;

/* ======================================================================== */
public class FlagByTGZap extends MatrixFlaggerForTrimming implements ActionListener, ItemListener, TextListener {

	// parameters =================================
	static double blockDiscordanceThresholdDEFAULT = 0.2; 
	static double relWtGapDiffDEFAULT = 1.0;
	static int blockSizeDEFAULT = 15; 
	static int minNucsTDEFAULT = 1; 
	static int minNucsGDEFAULT = 1; 

	static int FLAG_Transcriptomes = 0;
	static int FLAG_Nontranscriptomes = 1;
	static int FLAG_Both = 2;
	static int whichFlaggedDEFAULT = FLAG_Transcriptomes;



	static boolean ignoreExcludedDEFAULT = false;
	static boolean considerGapPropDEFAULT = false;
	static boolean onlyTaxaWithDataDEFAULT = true;
	static boolean selectTranscriptomesDEFAULT = true;

	/* The RNASeq data (transcriptome) is referred to as "transcriptome"
	 * The whole genome sequencing, UCE, AHE, etc. data is referred to as "genome"
	 */

	/*
	 * TO ADD
	 * -- add option to delete codon positions in genome
	 * -- option to bias that T or G are more conservative. e.g. If T more conservative, then gap diff only counted if gapPropG>gapPropT, and only T-view freq diff counted
	 */



	double blockDiscordanceThreshold = blockDiscordanceThresholdDEFAULT; //(-d) Threshold for total discordance in a block. (See definition below)
	double relWtGapDiff = relWtGapDiffDEFAULT;
	int blockSize = blockSizeDEFAULT; //(-b) Block size
	MesquiteBoolean ignoreExcluded  = new MesquiteBoolean(ignoreExcludedDEFAULT); //(-ie) Whether to ignore excluded characters
	int minNucsT = minNucsTDEFAULT;  //(-mt) //minimum number of nucleotides for nucleotide frequency to be calculated (e.g. non-gaps) in genome taxa
	int minNucsG = minNucsGDEFAULT;  //(-mg) //minimum number of nucleotides for nucleotide frequency to be calculated (e.g. non-gaps) in genome taxa
	MesquiteBoolean considerGapProps = new MesquiteBoolean(considerGapPropDEFAULT); //(-g) Whether to consider gap proportions as well
	MesquiteBoolean onlyTaxaWithData = new MesquiteBoolean(onlyTaxaWithDataDEFAULT); //(-o) Whether to calculate gap proportions only from taxa with data in matrix

	MesquiteBoolean assumeTranscriptomesConservative = new MesquiteBoolean(false);  //whether transcriptomes are assumed more conservative;


	int whichFlagged = whichFlaggedDEFAULT;  //Which are flagged, transcriptomes, nontranscripomes, or botht
	boolean whichFlaggedFixed = false; // can be an incoming condition at startup, and fixes which flagged
	MesquiteBoolean selectTranscriptomes = new MesquiteBoolean(selectTranscriptomesDEFAULT); //Whether the selected taxa are transcriptomes or non-tranascriptomes
	/* Definition of block discordance. 
	 * The discordance over a block of contiguous sites is defined as the per-site average of the individual discordances of the sites.
	 * 
	 * The discordance of a site is defined as follows. (See method 	double discordance(CategoricalData data, int ic))
	 * 
	 * If gap proportions are not considered, the discordance of a site is the absolute value of the difference in frequency in the dominant transcriptome nucleotide between the transcriptome and genome taxa.
	 * Thus, if a proportion 0.8 of the transcriptome taxa have Gs, then that is the dominant nucleotide. If the genome taxa have a proportion 0.2 of Gs, then the site discordance is 0.6.
	 * 
	 * If gap proportions are considered, thgenome of gaps in transcriptomes versus genomes is calculated. This is not the absolute value; it is positive only if there are more gaps among the genome taxa. 
	 * Gap proportions can ignore taxa with no sequence in matrix.
	 * 
	 * The discordance of the site is then either the difference in dominant nucleotide frequency, or the difference in gap proportion, whichever is greater.
	 * 
	 * In other words, this is the algorithm:
— Calculate frequencies of nucleotides and gaps in both transcriptome and genome taxa. The state needs to be unambiguous. Uncertainties/polymorphisms are not considered.
— Find the most frequent (= dominant) nucleotide among the transcriptomes. (If two are equal, there is none.) 
— If there is no dominant transcriptome nucleotide, the site is ignored
— If there is a dominant transcriptome nucleotide, then calculate freqDiff = the *absolute* value of the difference between its frequency in transcriptomes vs. genomes.
— If gaps are considered, then calculate the gap proportion difference gapDiff = freq(gaps in genomes) - freq(gaps in transcriptomes). (Not absolute value.)
	 */

	Taxa taxa;


	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (condition != null && condition instanceof MesquiteInteger){
			whichFlagged = ((MesquiteInteger)condition).getValue();
			whichFlaggedFixed = true;
		}
		if (!MesquiteThread.isScripting()) {
			if (!queryOptions(null))
				return false;
		}
		addMenuItem("TGZap Options...",  makeCommand("setOptions",  this));
		return true;
	}

	public void endJob(){
		if (taxa != null)
			taxa.removeListener(this);
		super.endJob();
	}
	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyDNAData();
	}
	/*.................................................................................................................*/
	public void queryLocalOptions () {
		if (queryOptions(taxa))
			storePreferences();
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();

		temp.addLine("blockDiscordanceThreshold " + blockDiscordanceThreshold);
		temp.addLine("relWtGapDiff  " + relWtGapDiff);
		temp.addLine("blockSize " + blockSize);
		temp.addLine("minNucsT " + minNucsT);
		temp.addLine("minNucsG " + minNucsG);
		temp.addLine("ignoreExcluded " + ignoreExcluded.toOffOnString());
		temp.addLine("considerGapProps " + considerGapProps.toOffOnString());
		temp.addLine("onlyTaxaWithData " + onlyTaxaWithData.toOffOnString());
		temp.addLine("whichFlagged " + whichFlagged);
		temp.addLine("assumeTranscriptomesConservative " + assumeTranscriptomesConservative.toOffOnString());
		temp.addLine("selectTranscriptomes " + selectTranscriptomes.toOffOnString());

		return temp;
	}
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Presents options dialog box.", "[on or off]", commandName, "setOptions")) {
			boolean q = queryOptions(taxa);
			if (q)
				parametersChanged();

		}
		else if (checker.compare(this.getClass(), "Sets proportion of sites in span discordant to trigger selection.", "[number between 0 and 1 inclusive]", commandName, "blockDiscordanceThreshold")) {
			double s = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (MesquiteDouble.isCombinable(s)){
				blockDiscordanceThreshold = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 

			}
		}
		else if (checker.compare(this.getClass(), "Sets proportion of sites in span discordant to trigger selection.", "[number between 0 and 1 inclusive]", commandName, "relWtGapDiff")) {
			double s = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (MesquiteDouble.isCombinable(s)){
				relWtGapDiff = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 

			}
		}
		else if (checker.compare(this.getClass(), "Sets block size of TGZap selection.", "[integer]", commandName, "blockSize")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				blockSize = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
		else if (checker.compare(this.getClass(), "Sets minimum number of nucleotides among transcriptome taxa for TGZap selection.", "[integer]", commandName, "minNucsT")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				minNucsT = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
		else if (checker.compare(this.getClass(), "Sets minimum number of nucleotides among genome taxa for TGZap selection.", "[integer]", commandName, "minNucsG")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				minNucsG = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
		else if (checker.compare(this.getClass(), "Sets which are selected.", "[0=transcriptomes, 1=genomes, 2 = both]", commandName, "whichFlagged")) {
			if (whichFlaggedFixed)
				return null;
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				whichFlagged = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to assume transcriptomes more conservative.", "[on or off]", commandName, "assumeTranscriptomesConservative")) {
			boolean current = assumeTranscriptomesConservative.getValue();
			assumeTranscriptomesConservative.toggleValue(parser.getFirstToken(arguments));
			if (current!=assumeTranscriptomesConservative.getValue()) {
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether or not to ignore excluded characters.", "[on or off]", commandName, "ignoreExcluded")) {
			boolean current = ignoreExcluded.getValue();
			ignoreExcluded.toggleValue(parser.getFirstToken(arguments));
			if (current!=ignoreExcluded.getValue()) {
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether or not to consider gap proportions.", "[on or off]", commandName, "considerGapProps")) {
			boolean current = considerGapProps.getValue();
			considerGapProps.toggleValue(parser.getFirstToken(arguments));
			if (current!=considerGapProps.getValue()) {
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to intepret selected taxa as transcriptomes or genomes.", "[on or off]", commandName, "selectTranscriptomes")) {
			boolean current = selectTranscriptomes.getValue();
			selectTranscriptomes.toggleValue(parser.getFirstToken(arguments));
			if (current!=selectTranscriptomes.getValue()) {
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether or not to calculate gap proportions only on taxa with sequence in matrix.", "[on or off]", commandName, "onlyTaxaWithData")) {
			boolean current = onlyTaxaWithData.getValue();
			onlyTaxaWithData.toggleValue(parser.getFirstToken(arguments));
			if (current!=onlyTaxaWithData.getValue()) {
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
		StringUtil.appendXMLTag(buffer, 2, "blockDiscordanceThreshold", blockDiscordanceThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "relWtGapDiff", relWtGapDiff);  
		StringUtil.appendXMLTag(buffer, 2, "blockSize", blockSize);  
		StringUtil.appendXMLTag(buffer, 2, "minNucsT", minNucsT);  
		StringUtil.appendXMLTag(buffer, 2, "minNucsG", minNucsG);  
		StringUtil.appendXMLTag(buffer, 2, "whichFlagged", whichFlagged);  
		StringUtil.appendXMLTag(buffer, 2, "assumeTranscriptomesConservative", assumeTranscriptomesConservative);  
		StringUtil.appendXMLTag(buffer, 2, "ignoreExcluded", ignoreExcluded);  
		StringUtil.appendXMLTag(buffer, 2, "considerGapProps", considerGapProps);  
		StringUtil.appendXMLTag(buffer, 2, "onlyTaxaWithData", onlyTaxaWithData);  
		StringUtil.appendXMLTag(buffer, 2, "selectTranscriptomes", selectTranscriptomes);  
		return buffer.toString();
	}
	public void processSingleXMLPreference (String tag, String flavor, String content){
		processSingleXMLPreference(tag, content);
	}

	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("blockDiscordanceThreshold".equalsIgnoreCase(tag))
			blockDiscordanceThreshold = MesquiteDouble.fromString(content);
		if ("relWtGapDiff".equalsIgnoreCase(tag))
			relWtGapDiff = MesquiteDouble.fromString(content);
		if ("blockSize".equalsIgnoreCase(tag))
			blockSize = MesquiteInteger.fromString(content);
		if ("minNucsG".equalsIgnoreCase(tag))
			minNucsG = MesquiteInteger.fromString(content);
		if ("minNucsT".equalsIgnoreCase(tag))
			minNucsT = MesquiteInteger.fromString(content);
		if ("ignoreExcluded".equalsIgnoreCase(tag))
			ignoreExcluded.setValue(MesquiteBoolean.fromTrueFalseString(content));
		if ("considerGapProps".equalsIgnoreCase(tag))
			considerGapProps.setValue(MesquiteBoolean.fromTrueFalseString(content));
		if ("onlyTaxaWithData".equalsIgnoreCase(tag))
			onlyTaxaWithData.setValue(MesquiteBoolean.fromTrueFalseString(content));
		if ("whichFlagged".equalsIgnoreCase(tag))
			whichFlagged = MesquiteInteger.fromString(content);
		if ("assumeTranscriptomesConservative".equalsIgnoreCase(tag))
			assumeTranscriptomesConservative.setValue(MesquiteBoolean.fromTrueFalseString(content));
		if ("selectTranscriptomes".equalsIgnoreCase(tag))
			selectTranscriptomes.setValue(MesquiteBoolean.fromTrueFalseString(content));
	}
	/*.................................................................................................................*/
	public String getVersion() {
		return "1.0";
	}

	/* ("@ should these be called windows not blocks?"*/
	IntegerField blockSizeField;
	IntegerField minNucsTField, minNucsGField;
	DoubleField propDiscordField, freqDiffField, relWtGapDiffField;
	Checkbox igEx, cGF, oTWD; //, conservTF;
	SingleLineTextField paramsInfo;
	RadioButtons whichFlaggedField=null;
	RadioButtons toSelectField=null;
	RadioButtons tConserveF=null;
	public boolean queryOptions(Taxa taxa) {
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Criteria for TGZap",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		/* ### UPDATE VERSION NUMBER in index.html ### */
		/*String s = "<h2>TGZap version 0.91</h2>TGZap (Transcriptome-Genome Zap) is a method designed to identify subsequences in transcriptomes that are not homologous with UCE or WGS data, "
				+"e.g. a second exon that is adjacent in the transcriptome sequences but not in the UCE/WGS data. "
				+ "<p>When transcriptomes and genomic sequences are aligned together, the transcriptomes will often show well-aligned blocks of another exon"
				+ " aligned against a ragged flank region in the genomic sequences. TGZap attempts to find such regions."
				+ "<h3>Definitions and Calculations</h3>"
				+"TGZap identifies blocks of contiguous sites that have a high level of discordance between trqnscriptomes and genomes. "
				+"The block discordance is calculated, and if it is above the Block Discordance Threshold, "
				+"the block's matrix cells within either the genomes or transcriptomes are marked (and trimmed if that is the request)."
				+"<p>A block's discordance is defined as the per-site average of the individual discordances of the sites."
				+ "<p>The <strong>discordance at a site</strong> is defined as follows:<ul>"
				+ "<li>The discordance at a site is the frequency difference if gaps are not considered. "
				+"If gaps are considered, it is the frequency difference or the weighted gap difference, whichever is greater.</li>"
				+ "<li>The <strong>frequency difference</strong> at a site is the greater of"
				+"<ul>"
				+"<li><strong>Transcriptome-view frequency difference</strong> = the absolute value of the difference in frequency in the dominant transcriptome nucleotide between the transcriptome and genome taxa."
				+ " Thus, if a proportion 0.8 of the transcriptome taxa have Gs at a site, then that is the dominant nucleotide."
				+ " If the genome taxa have a proportion 0.2 of Gs, then the site frequency difference is 0.6.</li>"
				+"<li><strong>Genome-view frequency difference</strong> = the same but in the reverse direction, "
				+"i.e. the absolute value of the difference in frequency in the dominant genome nucleotide between the genome and transcriptome taxa."
				+" (Note: this is not considered if using the \"transcriptome regions more conservative\" assumption.)</li>"
				+"</ul></li>"
				+ "<li>The <strong>gap difference</strong> is the difference in proportion of gaps in genomes versus transcriptomes. "
				//+ "This is not the absolute value; it is positive only if there are more gaps among the genome taxa. "
				+" (If the \"transcriptome regions more conservative\" assumption is used, "
				+"then gap difference is counted only if the proportion of gaps is greater in the genomes.)</li>"
				+ "For calculating gap proportions, taxa can be ignored if they have no sequence in the matrix. "
				+"Note: if you choose to consider gaps, it might be best to use TGZap locus by locus, rather than on the concatenated matrix.</li>"
				+ "</ul><p>In other words, this is the algorithm to calculate the frequency difference (freqDiff) and gap difference (gapDiff):<ol>"
				+ "<li>Calculate frequencies of nucleotides and gaps in both transcriptome and genome taxa. "
				+"For a nucleotide to be counted, the state needs to be unambiguous. Uncertainties/polymorphisms are not considered.</li>"
				+ "<li>Find the most frequent (= dominant) nucleotide among the transcriptomes. (If two are equal, there is none.)</li>"
				+ "<li>If there is a dominant transcriptome nucleotide, then calculate transcriptome-vew frequency difference = the absolute value of the difference "
				+"between the dominant state's frequency in transcriptomes vs. genomes.</li>"
				+ "<li>If there is no dominant transcriptome nucleotide, the site's transcriptome-view frequency difference is zero.</li>"
				+ "<li>If the option is chosen to treat transcriptomes and genomes symmetrically, then calculate the genome-view frequency as follows:<ul>"
				+"<li>Find the most frequent (= dominant) nucleotide among the genomes. (If two are equal, there is none.)</li>"
				+ "<li>If there is a dominant genome nucleotide, then calculate genome-vew frequency difference = the absolute value of the difference "
				+"between the dominant state's frequency in transcriptomes vs. genomes.</li>"
				+ "<li>If there is no dominant genome nucleotide, the site's genome-view frequency difference is zero.</li></ul></li>"
				+ "<li>These frequency differences are calculated only if there are enough nucleotides to calculate frequencies, "
				+"among the genomes (# nucleotides at least mg) and (if symmetrical treatment) among the transcriptomes (# nucleotides at least mt). "
				+"If there are not enough, the site's frequency discordance is zero.</li>"
				+ "<li>Calculate freqDiff = max (transcriptome-view freq. diff., genome-view freq. diff.).</li>"
				+ "<li>Calculate the gap proportions difference as gapDiff = abs(proportion(gaps in genomes) - proportion(gaps in transcriptomes)).</li>"
				+ "<li>The overall discordance of a site is:<ul>"
				+ "<li>freqDiff if gaps are not considered</li>"
				+"<li>maximum(freqDiff, gapDiff*relativeWeightOfGaps) if gaps are considered.</li></ul></li>"
				+ "</ol>";

		dialog.appendToHelpString(s);
		*/
		dialog.setHelpURL(null, getPath() + "index.html");
	if (taxa != null && !taxa.anySelected()) {
			dialog.addLargeOrSmallTextLabel("TGZap will calculate discordant blocks only if you have some taxa (rows) selected to indicate which are the transcriptome or genome taxa."
					+"\n\nSelect all the rows in the matrix that are from transcriptomes (or all those from genomes, if that is easier), and try again.");
			dialog.addLabel("For explanation touch on link below", Label.LEFT);
			dialog.addBlankLine();
			dialog.addPrimaryButtonRow("OK", null);
			dialog.prepareAndDisplayDialog();  //TODO add just OK
			dialog.dispose();
			return false;
		}
		dialog.addLargeOrSmallTextLabel("TGZap finds regions with big frequency differences in states and gaps between "
				+ "selected and non-selected rows (i.e. transcriptomes and genomes). Lowering the block discordance threshold "
				+"makes it more senstive to differences. "
				+"You must select ALL rows that are transcriptomes (alternatively, all rows that are genomes). "
				+"For explanation of calculations touch on link below.");
		
		dialog.addBlankLine();
		dialog.addBoldLabel("Criteria for discordance");
		dialog.addHorizontalLine(2);
		propDiscordField = dialog.addDoubleField("Block discordance threshold (average site discordance to trigger block selection) (-d)", blockDiscordanceThreshold, 4);
		blockSizeField = dialog.addIntegerField("Block length (number of adjacent sites over which discordance is averaged) (-b)", blockSize, 4);
		igEx = dialog.addCheckBox("Ignore excluded characters (-ie)", ignoreExcluded.getValue());
		
		dialog.addLabel("Treat transcriptomes and genomes (-cT):", Label.LEFT);
		int cons = 0;
		if (assumeTranscriptomesConservative.getValue())
			cons = 1;
		tConserveF = dialog.addRadioButtons (new String[] {"Symmetrically", "Assume transcriptome regions more conservative"}, cons);
		
		dialog.addHorizontalLine(1);
		dialog.addLabel("Nucleotide frequencies");
		dialog.addLabel("Min. # nucleotides (non-gaps) to assess nucleotide frequencies:", Label.LEFT);
		minNucsGField = dialog.addIntegerField("… in genomes (-mg)", minNucsG, 4);
		minNucsTField = dialog.addIntegerField("… in transcriptomes (-mt)", minNucsT, 4);
		JLabel comment = new MQJLabel (" (does not apply if transcriptomes assumed conservative)");

		Container parentOfMT = minNucsTField.getTextField().getParent();
		parentOfMT.add(comment);

		
		dialog.addHorizontalLine(1);
		dialog.addLabel("Gap Proportions");
		//cGF = dialog.addCheckBox("Consider gap proportions as well (-g)", considerGapProps.getValue());
		//oTWD = dialog.addCheckBox("In counting gaps, ignore taxa with no sequence in matrix (-o)", onlyTaxaWithData.getValue());
		Checkbox[] boxes = dialog.addCheckboxRow( new String[] {"Consider gap proportions as well (-g)", "ignore taxa with no sequence in matrix (-o)"}, 
				new boolean[] {considerGapProps.getValue(), onlyTaxaWithData.getValue()});
		cGF = boxes[0];
		oTWD = boxes[1];
		relWtGapDiffField = dialog.addDoubleField("Gap vs. nucleotide weight (1.0 or less; e.g., 0.5 = gaps weighted half as much) (-w)", relWtGapDiff, 4);
		dialog.addHorizontalLine(1);
		dialog.addLabel("Sequences selected by the user are:");
		int toSelect = 1;
		if (selectTranscriptomes.getValue())
			toSelect = 0;
		toSelectField = dialog.addRadioButtons (new String[] {"Transcriptomes", "Non-transcriptomes"}, toSelect);


		if (!whichFlaggedFixed){
			dialog.addLabel("Discordant regions to be indicated by flagging within:");
			whichFlaggedField = dialog.addRadioButtons (new String[] {"Transcriptomes", "Non-transcriptomes", "Both"}, whichFlagged);
		}
		//	int c  = chooseBadSitesRadioButtons.getValue();
		//	chooseBadSites.setValue(c == 0);

		blockSizeField.getTextField().addTextListener(this);
		relWtGapDiffField.getTextField().addTextListener(this);
		propDiscordField.getTextField().addTextListener(this);
		minNucsTField.getTextField().addTextListener(this);
		minNucsGField.getTextField().addTextListener(this);
		cGF.addItemListener(this);
		oTWD.addItemListener(this);
		igEx.addItemListener(this);
		dialog.addHorizontalLine(1);
		//	dialog.addBlankLine();

		/**/
		paramsInfo = dialog.addTextField("Report parameters as:", "", 50);
		paramsInfo.setEditable(false);
		paramsInfo.setBackground(ColorTheme.getInterfaceBackgroundPale());
		resetParamsInfo();

		dialog.setDefaultComponent(propDiscordField.getTextField());
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		Button useDefaultsButton = null;
		useDefaultsButton = dialog.addAListenedButton("Set to Defaults", null, this);
		useDefaultsButton.setActionCommand("setToDefaults");



		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			blockDiscordanceThreshold = propDiscordField.getValue();
			relWtGapDiff = relWtGapDiffField.getValue();
			//	frequencyDifferenceThreshold = freqDiffField.getValue();
			blockSize = blockSizeField.getValue();
			minNucsT = minNucsTField.getValue();
			minNucsG = minNucsGField.getValue();
			ignoreExcluded.setValue(igEx.getState());
			considerGapProps.setValue(cGF.getState());
			
			assumeTranscriptomesConservative.setValue(tConserveF.getValue() == 1);
			onlyTaxaWithData.setValue(oTWD.getState());
			if (whichFlaggedField != null)
				whichFlagged = whichFlaggedField.getValue();
			selectTranscriptomes.setValue(toSelectField.getValue() == 0);
			resetParamsInfo();
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("setToDefaults")) {
			propDiscordField.setValue(blockDiscordanceThresholdDEFAULT);
			relWtGapDiffField.setValue(relWtGapDiffDEFAULT);
			blockSizeField.setValue(blockSizeDEFAULT);
			minNucsTField.setValue(minNucsTDEFAULT);
			minNucsGField.setValue(minNucsGDEFAULT);
			igEx.setState(ignoreExcludedDEFAULT);
			cGF.setState(considerGapPropDEFAULT);
			oTWD.setState(onlyTaxaWithDataDEFAULT);
			tConserveF.setValue(0);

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
		boolean consT = false;
		if (tConserveF.getValue() == 1)
			consT = true;
		String info = "b=" + blockSizeField.getValueAsString() + " d=" + propDiscordField.getValueAsString() + " cT=" + consT
		 + " ie=" + igEx.getState() + " mt=" + minNucsTField.getValueAsString() + " mg=" + minNucsGField.getValueAsString()
		+ " g=" + cGF.getState();
		if (cGF.getState())
			info +=  " w=" + relWtGapDiffField.getValueAsString() + " o=" + oTWD.getState();
		paramsInfo.setText(info);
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
	public void changed(Object caller, Object obj, Notification notification){
		if (Notification.appearsCosmetic(notification))
			return;
		if (obj == taxa)
			parametersChanged();
	}

	/*.................................................................................................................*/
	/*
	MesquiteBoolean treatGapAsState = new MesquiteBoolean(treatGapAsStateDEFAULT);
	 */
	CharInclusionSet inclusionSet = null;
	final static int NOCOUNT = 5;
	final static int GAP = 4;
	static boolean warnedNeedsTaxaSelected = false;
	/*.................................................................................................................*/
	int getEffectiveState(CategoricalData data, int ic, int it) {
		if (considerGapProps.getValue() && data.isInapplicable(ic, it))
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
		boolean isSelected = data.getTaxa().getSelected(it);
		if (selectTranscriptomes.getValue())
			return isSelected;
		else
			return !isSelected;
	}

	/*=========================================================================================================*/
	/*=========================================================================================================*/
	double[] siteDiscordance;
	boolean[] toSelect;
	int[] tsFreqACGT = new int[6];
	int[] gFreqACGT = new int[6];
	boolean[] taxonHasData;

	/*======================================================*/
	/*.................................................................................................................*/
	/** Returns the site discordance, which when gaps are considered is the largest of:
	 *  (a) the difference between the frequency of the dominant state in transcriptomes and its frequency in the genomes
	 *  (b) the difference between the frequency of the dominant state in genomes and its frequency in the transcriptomes
	 *  or (c) the difference in frequency of gaps, as long as gaps are more frequent in the genomes. This is the one asymmetry remaining.
	 * */
	double siteDiscordance(CategoricalData data, int ic) {
		if (ic>=data.getNumChars() || ic <0)
			return 0;

		int tsNumNucs = 0;
		int gNumNucs = 0;
		int tsNumGaps = 0;
		int gNumGaps = 0;
		IntegerArray.zeroArray(tsFreqACGT);
		IntegerArray.zeroArray(gFreqACGT);
		int tsN = 0;
		int tsNWD = 0;
		int gN = 0;
		int gNWD = 0;

		/* Calculate frequencies of nucleotides and gaps in both transcriptome and genome taxa. 
		 * The state needs to be unambiguous. Uncertainties/polymorphisms are not considered.
		 */
		for (int it = 0; it < data.getNumTaxa(); it++) {
			int state = getEffectiveState(data, ic, it);
			boolean countGaps = !onlyTaxaWithData.getValue() || taxonHasData[it];

			if (taxonIsTranscriptome(it, data)){
				tsN++;
				if (countGaps)
					tsNWD++;
				if (state < GAP){  //Observed nucleotide!
					tsFreqACGT[state]++;
					tsNumNucs++;
				}
				else if (state == GAP){ //Gap
					if (countGaps)
						tsNumGaps++;
				}
			}
			else {  //genome, not transcriptome, so caunt those
				gN++;
				if (countGaps)
					gNWD++;
				if (state < GAP){ //Observed nucleotide!
					gFreqACGT[state]++;
					gNumNucs++;
				}
				else if (state == GAP){  //Gap
					if (countGaps)
						gNumGaps++;
				}
			}
		}

		/*	Now we have calculated the frequencies of sites and gaps in transcriptome and genome taxa for this site.
		 * 	Next, compare dominant nucleotide in one group with nucleotides in other.

		 */

		double freqDiff = 0;
		double freqDiffTtoG = 0;
		double freqDiffGtoT = 0;
		/*
		 * If Transcriptomes are assumed more conservative, then site frequency difference is calculated only from
		 *  the perspective of the transcriptomes assessing the genomes (i.e., dominant site in transcriptomes 
		 * 	is compared against the frequencies in genomes. Also, the gap difference is counted only if there are more gaps in genomes.
		 * 
		 * Otherwise, the calculations are symmetrical: site frequency difference is calculated both 
		 * as transciptome looking at genome and vice versa, and highest chosen. Gap difference counted regardless.

		 */
		if (gNumNucs>0 && tsNumNucs>0){ //can compare only if there are nucleotides on both sides

			//First, calculate transctriptome-view difference
			int tsDominant = -1;
			int maxFreq = 0;
			boolean mult = false;
			for (int i = 0; i<4; i++){ //finding dominant state in site among transcriptomes
				if (tsFreqACGT[i]>maxFreq){
					mult = false;
					tsDominant = i;
					maxFreq = tsFreqACGT[i];
				}
				else if (tsFreqACGT[i]==maxFreq)
					mult = true;
			}
			/* We now have the dominant state (tsDominant) and its frequency (maxFreq) among transcriptomes
			If there is a single dominant state (mult == false)
			then calculate freqDiff = the *absolute* value of the difference between its frequency in transcriptomes vs. genomes. */
			if (!mult && tsDominant >=0)
				freqDiffTtoG = Math.abs((1.0*tsFreqACGT[tsDominant]/tsNumNucs) - (1.0*gFreqACGT[tsDominant]/gNumNucs));

			if (assumeTranscriptomesConservative.getValue()){ //use only transcriptome-view difference
				if (gNumNucs>= minNucsG) ////enough data for frequencies among genomes, to be compared against dominant states in transcriptomes
					freqDiff = freqDiffTtoG;
			}
			//Otherwise, also calculate genome-view difference
			else if (tsNumNucs >= minNucsT && gNumNucs>= minNucsG ) { //enough data for frequencies to be compared in both directions
				int gDominant = -1;
				maxFreq = 0;
				mult = false;
				for (int i = 0; i<4; i++){ //finding dominant state in site among genomes
					if (gFreqACGT[i]>maxFreq){
						mult = false;
						gDominant = i;
						maxFreq = gFreqACGT[i];
					}
					else if (gFreqACGT[i]==maxFreq)
						mult = true;
				}

				/* This does the same as the previous block, but this time looking from the genomes toward the transcriptomes */
				if (!mult && gDominant >=0)
					freqDiffGtoT = Math.abs((1.0*gFreqACGT[gDominant]/gNumNucs) - (1.0*tsFreqACGT[gDominant]/tsNumNucs));
				freqDiff = MesquiteDouble.maximum(freqDiffTtoG, freqDiffGtoT);
			}

		}

		//Site discordance is this freqDiff if gaps are not being considered.
		if (!considerGapProps.getValue())
			return freqDiff;

		//If gaps are considered, then calculate the gap proportion difference gapDiff = freq(gaps in genomes) - freq(gaps in transcriptomes). (Not absolute value.)
		double gapDiff = 0;
		if (considerGapProps.getValue()){
			if (onlyTaxaWithData.getValue()){
				tsN = tsNWD;
				gN = gNWD;
			}
			if (tsN>0 && gN>0){
				double fGapTS = tsNumGaps*1.0/tsN;
				double fGapGS = gNumGaps*1.0/gN;
				if (assumeTranscriptomesConservative.getValue()){ //use only if genome gaps greater
					if (fGapGS>fGapTS)  //ASYMMETRY
						gapDiff = fGapGS-fGapTS;
				}
				else //treat symmetrically
					gapDiff = Math.abs(fGapGS-fGapTS);

			}
		}

		//Site discordance is then maximum(freqDiff, gapDiff) if gaps are considered.
		return MesquiteDouble.maximum(freqDiff, gapDiff * relWtGapDiff);
	}

	/*======================================================*/
	/** Marks those characters that have discordant frequencies or gappiness between transcriptomes and genomes*/
	public void assessSiteDiscordances(CategoricalData data){
		if (!data.getTaxa().anySelected())
			return;
		if (siteDiscordance == null || siteDiscordance.length != data.getNumChars()) {
			siteDiscordance = new double[data.getNumChars()];
			toSelect = new boolean[data.getNumChars()];
		}
		for (int ic=0; ic<siteDiscordance.length; ic++) {
			siteDiscordance[ic] = siteDiscordance(data, ic);
			toSelect[ic] = false;

		}
	}
	/*======================================================*/
	/** Now that the site discordances have been calculated, look over blocks of sites to see if they exceed the threshold discordance */

	void selectSpanByProportion(int ic, double[] discordanceBySite, boolean[] toSelect, double proportionDiscord, int spanSize, CharacterData data) {
		if (discordanceBySite[ic] == 0)
			return;
		double blockDiscordance = 0;  //since ic's being conflicted is already considered; was 0 before shift to allow skipping excluded
		int lastHit = -1;
		int firstHit = -1;
		int k =1;  //since the first step of the span is already considered through ic being conflicted; was 0 before shift to allow skipping excluded
		for (int icN=ic; icN>=0 && k<spanSize; icN=getNextCharacter(data, icN), k++) {  //this construction is used in case one is skipping characters
			if (icN < discordanceBySite.length && discordanceBySite[icN]>0) {
				blockDiscordance += discordanceBySite[icN];
				if (discordanceBySite[icN]>= proportionDiscord){ //don't extend block into concordant area
					if (firstHit <0)
						firstHit = icN;
					lastHit = icN;
				}
			}			
		}
		if (blockDiscordance/spanSize >= proportionDiscord) {
			k = 0;
			//Total block discordance is enough to flag, but don't flag until first discordant site, or past last discordant site.

			for (int icN=ic; icN>=0 && k<spanSize; icN=getNextCharacter(data, icN), k++)   //this construction is used in case one is skipping characters
				if (icN<toSelect.length && icN<=lastHit && icN>=firstHit)
					toSelect[icN]=true;

		}

	}
	/*======================================================*/
	public MatrixFlags flagMatrix(CharacterData data, MatrixFlags flags) {
		if (MesquiteThread.isScripting()) //calculation was first done under scripting, so disable warnings for this run
			warnedNeedsTaxaSelected = true;

		if (data!=null && data.getNumChars()>0 && data instanceof CategoricalData){
			if (flags == null)
				flags = new MatrixFlags(data);
			else {
				flags.reset(data);
			}
			Taxa dtaxa = data.getTaxa();
			if (taxa != dtaxa){
				if (taxa != null)
					taxa.removeListener(this);
				taxa = dtaxa;
				taxa.addListener(this);
			}

			if (!data.getTaxa().anySelected()) {
				if (!warnedNeedsTaxaSelected)
					discreetAlert("TGZap will calculate discordant blocks only if you have some taxa (rows) selected to indicate which are the transcriptome or genome taxa."
							+"\n\nSelect all the rows in the matrix that are from transcriptomes (or all those from genomes, if that is easier), and try again.");
				else
					logln("For TGZap to be used, the transcriptome or the genome taxa must be selected");
				warnedNeedsTaxaSelected = true;
				return flags;
			}
			int numTaxa = data.getNumTaxa();
			if (onlyTaxaWithData.getValue()) {  //count how many taxa are all gaps
				if (taxonHasData == null || taxonHasData.length!= numTaxa)
					taxonHasData = new boolean[numTaxa];
				for (int it=0; it<numTaxa; it++){
					taxonHasData[it] = false;
					for (int ic=0; ic<data.getNumChars(); ic++)
						if (!data.isInapplicable(ic,it)){
							taxonHasData[it] = true;
							break;
						}
				}
			}

			//First, assess the discordance of all individual sites
			assessSiteDiscordances((CategoricalData)data);

			//Second, assess block discordances and mark spans for flagging
			for (int ic=getFirstCharacter(data); ic>=0; ic=getNextCharacter(data, ic)) {  //this construction is used in case one is skipping characters
				selectSpanByProportion(ic, siteDiscordance, toSelect, blockDiscordanceThreshold, blockSize, data);
			}

			//Flag the cells according to whether transcriptomes or non-trnascriptomes are to be flagged
			for (int ic=getFirstCharacter(data); ic>=0; ic=getNextCharacter(data, ic)) {  // construction used in case one is skipping characters
				if (toSelect[ic]) {
					for (int it = 0; it<numTaxa; it++){
						boolean select = whichFlagged == FLAG_Both || (taxonIsTranscriptome(it, (CategoricalData)data)==(whichFlagged == FLAG_Transcriptomes));
						if (select)
							flags.addCellFlag( it, ic, ic);
					}
				}
			}


		}
		return flags;
	}
	/*=========================================================================================================*/
	/*=========================================================================================================*/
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
		return "TGZap";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags sites according to TGZap criteria." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
}


