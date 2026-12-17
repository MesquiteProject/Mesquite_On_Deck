/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.FlagTreeByPhyloPyPruner;
/*~~  */

// TODO:   Snapshot?


import java.awt.Button;
import java.awt.Checkbox;
import java.awt.Choice;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.Random;
import java.util.zip.CRC32;

import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.MolecularData;
import mesquite.lib.AssociableWithSpecs;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerField;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteCommandAbsorber;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteListener;
import mesquite.lib.MesquiteMessage;
import mesquite.lib.MesquiteProject;
import mesquite.lib.MesquiteThread;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.Notification;
import mesquite.lib.Parser;
import mesquite.lib.ProcessWatcher;
import mesquite.lib.ShellScriptRunner;
import mesquite.lib.ShellScriptUtil;
import mesquite.lib.Snapshot;
import mesquite.lib.StringArray;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.FileInterpreterI;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.ProgressIndicator;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.secateur.lib.TreeFlagger;
import mesquite.secateur.lib.TreeFlaggerTips;
import mesquite.secateur.lib.TreeFlags;

/* ======================================================================== */
public class FlagTreeByPhyloPyPruner extends TreeFlagger implements  ActionListener, ProcessWatcher, TreeFlaggerTips {
	/* ##########################################*/
	boolean existingPhyloPyPrunerExample = false;
	/* ##########################################*/

	String additionalOptions = "";
	static boolean specifyThreadsDEFAULT = false;

	static boolean useSelectedTaxaAsOutgroupsDEFAULT= false; 
	static boolean maskingMonophylyByPDistDEFAULT= true;
	static boolean useParalogyThresholdDEFAULT = false; 
	static int paralogyFrequencyThresholdDEFAULT = 4; 
	static boolean useDivergentThresholdDEFAULT = false; 
	static double trimDivergentThresholdDEFAULT = 1.25; 
	static double trimLongBranchesDEFAULT = 5; 
	static boolean useMinSupportThresholdDEFAULT = false; 
	static double minimumSupportThresholdDEFAULT = 0.7; 
	static boolean useMidpointRootingDEFAULT = false; 


	MesquiteBoolean useSelectedTaxaAsOutgroups = new MesquiteBoolean(useSelectedTaxaAsOutgroupsDEFAULT);
	boolean maskingMonophylyByPDist= maskingMonophylyByPDistDEFAULT;
	boolean specifyThreads = specifyThreadsDEFAULT;
	int threads = 2;
	boolean useParalogyThreshold = useParalogyThresholdDEFAULT; 
	int paralogyFrequencyThreshold = paralogyFrequencyThresholdDEFAULT; 

	boolean useDivergentThreshold = useDivergentThresholdDEFAULT; 
	double trimDivergentThreshold = trimDivergentThresholdDEFAULT;

	double trimLongBranches = trimLongBranchesDEFAULT; 

	boolean useMinSupportThreshold = useMinSupportThresholdDEFAULT; 
	double minimumSupportThreshold = minimumSupportThresholdDEFAULT; 
	boolean useMidpointRooting = useMidpointRootingDEFAULT; 


	// --min-support <threshold>  collapse nodes with a support value below <threshold>   into polytomies; in percent or in decimal format (0.0-1.0)
	// --trim-lb <factor>  remove sequences with a branch length that is <factor>  times larger than the standard deviation of all  branches within its tree
	//  --root {midpoint}     root trees using this method in case no outgroups were  provided or if outgroup rooting fails

	//--jackknife   leave out each OTU one by one and output statistics    for each OTU left out into the summary file; use the '    --exclude' flag in a subsequent run to remove taxa    deemed as problematic

	static final int pruneLS=0;  //Largest Subtree
	static final int pruneMI=1;  //Maximum Inclusion
	static final int pruneRT=2;
	static final int pruneMO=3;
	static final int prune1to1 = 4;

	static int pruneMethodDEFAULT = pruneLS;
	int pruneMethod = pruneLS;



	//	String phyloPyPrunerPath = "";
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		loadPreferences();
		if (!MesquiteThread.isScripting())
			if (!queryOptions())
				return false;
		getProject().getCharacterMatrices().addListener(this);
		addMenuItem("PhyloPyPruner Options...", new MesquiteCommand("queryOptions", this));
		//	treeSourceTask = (TreeSourceDefinite)hireNamedEmployee(TreeSourceDefinite.class, "$ #DefiniteTreeSource #StoredTrees");
		return true;
	}
	public String flagToken(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "PhyPyPrun";
	}
	public String explainFlag(){ //the token to put as the suffix to the flag tag in tree descriptions, e.g. "TreeShrink" or "BrLgthR", as in "flag.TreeShrink.1";
		return "PhyloPyPruner";
	}

	public void endJob(){
	if (getProject() != null && getProject().getCharacterMatrices()!= null)
		getProject().getCharacterMatrices().removeListener(this);
	super.endJob();
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		//	StringUtil.appendXMLTag(buffer, 2, "phyloPyPrunerPath", phyloPyPrunerPath);  
		StringUtil.appendXMLTag(buffer, 2, "pruneMethod", pruneMethod);  
		StringUtil.appendXMLTag(buffer, 2, "useSelectedTaxaAsOutgroups", useSelectedTaxaAsOutgroups);  
		StringUtil.appendXMLTag(buffer, 2, "specifyThreads", specifyThreads);  
		StringUtil.appendXMLTag(buffer, 2, "threads", threads);  
		StringUtil.appendXMLTag(buffer, 2, "useParalogyThreshold", useParalogyThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "paralogyFrequencyThreshold", paralogyFrequencyThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "useDivergentThreshold", useDivergentThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "trimDivergentThreshold", trimDivergentThreshold);  

		StringUtil.appendXMLTag(buffer, 2, "useMinSupportThreshold", useMinSupportThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "minimumSupportThreshold", minimumSupportThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "additionalOptions", additionalOptions);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		//		if ("phyloPyPrunerPath".equalsIgnoreCase(tag)){
		//			phyloPyPrunerPath = StringUtil.cleanXMLEscapeCharacters(content);
		//		}
		if ("pruneMethod".equalsIgnoreCase(tag)){
			pruneMethod = MesquiteInteger.fromString(content);
		}
		if ("additionalOptions".equalsIgnoreCase(tag)){
			additionalOptions = StringUtil.cleanXMLEscapeCharacters(content);
		}
		if ("useSelectedTaxaAsOutgroups".equalsIgnoreCase(tag)){
			useSelectedTaxaAsOutgroups.setFromTrueFalseString(content);
		}
		if ("specifyThreads".equalsIgnoreCase(tag)){
			specifyThreads = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("threads".equalsIgnoreCase(tag)){
			threads = MesquiteInteger.fromString(content);
		}
		if ("useParalogyThreshold".equalsIgnoreCase(tag)){
			useParalogyThreshold = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("paralogyFrequencyThreshold".equalsIgnoreCase(tag)){
			paralogyFrequencyThreshold = MesquiteInteger.fromString(content);
		}
		if ("useDivergentThreshold".equalsIgnoreCase(tag)){
			useDivergentThreshold = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("trimDivergentThreshold".equalsIgnoreCase(tag)){
			trimDivergentThreshold = MesquiteDouble.fromString(content);
		}
		if ("useMinSupportThreshold".equalsIgnoreCase(tag)){
			useMinSupportThreshold = MesquiteBoolean.fromTrueFalseString(content);
		}
		if ("minimumSupportThreshold".equalsIgnoreCase(tag)){
			minimumSupportThreshold = MesquiteDouble.fromString(content);
		}
	}
	/*.................................................................................................................*/
	Checkbox specifyThreadsBox = null;
	Choice pruneChoice = null;
	Checkbox paralogyThresholdBox = null;
	IntegerField paralogyThresholdValueField = null;
	Checkbox divergentThresholdBox= null;
	DoubleField divergentThresholdValueField = null;
	Checkbox maskingField = null;
	SingleLineTextField additionalOptionsField = null;
	Checkbox useSelectedTaxaAsOutgroupsField =null;
	Checkbox useMinSupportThresholdField =null;
	DoubleField minSupportValueField = null;


	/*.................................................................................................................*/
	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equalsIgnoreCase("setToDefaults")) {
			specifyThreadsBox.setState(specifyThreadsDEFAULT);
			pruneChoice.select(pruneMethodDEFAULT);
			paralogyThresholdBox.setState(useParalogyThresholdDEFAULT);
			paralogyThresholdValueField.setValue(paralogyFrequencyThresholdDEFAULT);
			divergentThresholdBox.setState(useDivergentThresholdDEFAULT);
			divergentThresholdValueField.setValue(trimDivergentThresholdDEFAULT);
			maskingField.setState(maskingMonophylyByPDistDEFAULT);
			additionalOptionsField.setText("");
			useSelectedTaxaAsOutgroupsField.setState(useSelectedTaxaAsOutgroupsDEFAULT);
			useMinSupportThresholdField.setState(useMinSupportThresholdDEFAULT);
			minSupportValueField.setValue(minimumSupportThresholdDEFAULT);
		} 
	}

	/*.................................................................................................................*/
	boolean queryOptions(){
		if (!okToInteractWithUser(CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "PhyloPyPruner Options",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		/*		dialog.appendToHelpString("From the TreeShrink help system, here are notes about the options.<br> ");
		dialog.appendToHelpString("alpha: The quantile(s) to set threshold. Default is 0.05<br>\n"
				+ "k: The maximum number of leaves that can be removed. Default (which you can choose by entering 0): auto-select based on the data; see also kScaling. <br>\n"
				+ "kScaling: If k is not given, we use k=min(n/a,b*sqrt(n)) by default; using this option, you can set the a,b constants; Default: '5,2'  <br>");
		 */
		dialog.addLabel("PhyloPyPruner Options");
		//		phyloPyPrunerPathField = dialog.addTextField ("Path to PhyloPyPruner:", phyloPyPrunerPath, 40, true);
		//		Button programBrowseButton = dialog.addAListenedButton("Browse...",null, this);
		//		programBrowseButton.setActionCommand("programBrowse");

		specifyThreadsBox = dialog.addCheckBox("Specify number of threads.",specifyThreads);
		dialog.suppressNewPanel();
		IntegerField threadsField = dialog.addIntegerField("Threads: ", threads, 6, 0,  MesquiteInteger.infinite);

		pruneChoice = dialog.addPopUpMenu ("Pruning Methods", new String[]  {"Largest Subtree", "Maximum Inclusion", "Rooted Tree", "Monophyletic Outgroups", "1to1 Orthologs"},  pruneMethod);

		paralogyThresholdBox = dialog.addCheckBox("specify paralogy threshold.",useParalogyThreshold);
		dialog.suppressNewPanel();
		paralogyThresholdValueField = dialog.addIntegerField(" Paralogy threshold:", paralogyFrequencyThreshold, 12, 1, MesquiteInteger.infinite);

		divergentThresholdBox = dialog.addCheckBox("trim divergent sequences.",useDivergentThreshold);
		dialog.suppressNewPanel();
		divergentThresholdValueField = dialog.addDoubleField(" Divergence threshold:", trimDivergentThreshold, 12, 0, MesquiteDouble.infinite);

		useMinSupportThresholdField = dialog.addCheckBox("collapse nodes with lower support values.",useMinSupportThreshold);
		dialog.suppressNewPanel();
		minSupportValueField = dialog.addDoubleField(" Support threshold:", minimumSupportThreshold, 6, 0.0,1.0);


		maskingField = dialog.addCheckBox("mask monophyly using pairwise distance",maskingMonophylyByPDist);
		additionalOptionsField = dialog.addTextField("Additional options:", additionalOptions, 80);
		useSelectedTaxaAsOutgroupsField = dialog.addCheckBox("use selected taxa as outgroups",useSelectedTaxaAsOutgroups.getValue() );

		dialog.addNewDialogPanel();
		Button useDefaultsButton = null;
		useDefaultsButton = dialog.addAListenedButton("Set to Defaults", null, this);
		useDefaultsButton.setActionCommand("setToDefaults");



		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			//			phyloPyPrunerPath = phyloPyPrunerPathField.getText();
			specifyThreads = specifyThreadsBox.getState();
			int temp = threadsField.getValue();
			if (MesquiteInteger.isCombinable(temp))
				threads=temp;

			pruneMethod = pruneChoice.getSelectedIndex();
			additionalOptions = additionalOptionsField.getText();

			useParalogyThreshold = paralogyThresholdBox.getState();
			temp = paralogyThresholdValueField.getValue();
			if (MesquiteInteger.isCombinable(temp))
				paralogyFrequencyThreshold=temp;

			useDivergentThreshold = divergentThresholdBox.getState();
			double doub = divergentThresholdValueField.getValue();
			if (MesquiteDouble.isCombinable(doub))
				trimDivergentThreshold=doub;

			maskingMonophylyByPDist = maskingField.getState();
			useSelectedTaxaAsOutgroups.setValue(useSelectedTaxaAsOutgroupsField.getState());

			useMinSupportThreshold = useMinSupportThresholdField.getState();
			doub = minSupportValueField.getValue();
			if (MesquiteDouble.isCombinable(doub))
				minimumSupportThreshold=doub;


			recalculationNeeded = true;   // this provokes a recalculation
			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		temp.addLine("useSelectedTaxaAsOutgroups " + useSelectedTaxaAsOutgroups.getValue());
		temp.addLine("useParalogyThreshold " + useParalogyThreshold);  
		temp.addLine("paralogyFrequencyThreshold " + paralogyFrequencyThreshold);  
		temp.addLine("useDivergentThreshold " + useDivergentThreshold);  
		temp.addLine("trimDivergentThreshold " + trimDivergentThreshold);  

		temp.addLine("useMinSupportThreshold " + useMinSupportThreshold);  
		temp.addLine("minimumSupportThreshold " + minimumSupportThreshold);  
		temp.addLine("additionalOptions " + additionalOptions);  
		temp.addLine("getExporter", exporter);  
		return temp;
	}

	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Queries options", null, commandName, "queryOptions")) {
			if (queryOptions()){
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Returns the exporter.", "[]", commandName, "getExporter")) {  //merely to consume the snapshot
			return new MesquiteCommandAbsorber();
		}
		else if (checker.compare(this.getClass(), "Sets the pruning method.", "[integer]", commandName, "pruneMethod")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp> 0 && temp != pruneMethod){
				pruneMethod = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets useSelectedTaxaAsOutgroups.", "[boolean]", commandName, "useSelectedTaxaAsOutgroups")) {
			boolean previousValue = useSelectedTaxaAsOutgroups.getValue();
			useSelectedTaxaAsOutgroups.setFromTrueFalseString(arguments);
			double temp = MesquiteDouble.fromString(arguments);
			if (useSelectedTaxaAsOutgroups.getValue() != previousValue){
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets use paralogy threshold boolean.", "[true false]", commandName, "useParalogyThreshold")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(arguments);
			useParalogyThreshold = temp;
			recalculationNeeded = true;
			if (!MesquiteThread.isScripting())
				parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Sets the paralogy frequency threshold.", "[integer]", commandName, "paralogyFrequencyThreshold")) {
			int temp = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(temp) && temp> 0 && temp != paralogyFrequencyThreshold){
				paralogyFrequencyThreshold = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets trim divergence threshold boolean.", "[true false]", commandName, "useDivergentThreshold")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(arguments);
			useDivergentThreshold = temp;
			recalculationNeeded = true;
			if (!MesquiteThread.isScripting())
				parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Sets the divergence threshold.", "[double]", commandName, "trimDivergentThreshold")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp> 0 && temp != trimDivergentThreshold){
				trimDivergentThreshold = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets use minimum support threshold boolean.", "[true false]", commandName, "useMinSupportThreshold")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(arguments);
			useMinSupportThreshold = temp;
			recalculationNeeded = true;
			if (!MesquiteThread.isScripting())
				parametersChanged();
		}
		else if (checker.compare(this.getClass(), "Sets the minimum support threshold.", "[double]", commandName, "minimumSupportThreshold")) {
			double temp = MesquiteDouble.fromString(arguments);
			if (MesquiteDouble.isCombinable(temp) && temp> 0 && temp != minimumSupportThreshold){
				minimumSupportThreshold = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets additional options", "[string]", commandName, "additionalOptions")) {
			String temp = arguments;
			if (temp!=null && temp.equalsIgnoreCase(additionalOptions)){
				additionalOptions = temp; 
				recalculationNeeded = true;
				if (!MesquiteThread.isScripting())
					parametersChanged();
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/*.................................................................................................................*/
	/** passes which object changed, along with optional integer (e.g. for character) (from MesquiteListener interface)*
	public void changed(Object caller, Object obj, Notification notification){
		parametersChanged();
	}
	 */

	Bits[] flaggedTerminals;
	TreeVector treesUsed;
	long treesVersion;
	int whichTree(Tree target, TreeVector trees){
		for (int i = 0; i< trees.size(); i++){
			MesquiteTree treeI = (MesquiteTree)trees.elementAt(i);
			if (treeI.equalsTopology((MesquiteTree)target, true))
				return i;
		}
		return -1;
	}
	boolean recalculationNeeded = true;
	/*======================================================*/
	/* Does any vector-wide calculations, and responses 0 = all ready; 1 = I didn't do it, because it might take a while, and so you should say doImmediately; -1 = sorry, something failed.
	 * The module should feel free to use checksums to determine that nothing that it cares about has changed.
	 * After the employer calls this, it is assumed that the requests to flagTree will happen on the same thread without any changes of data/trees intervening.
	 */
	public int prepareCalculations(TreeVector context, boolean doImmediately){
		recalculationNeeded = true;
		return 0;
	}
	/*.................................................................................................................*/
	private String pruneOptionFromInt(int pruneMethod) {
		switch (pruneMethod) {
		case pruneLS: 
			return "LS";
		case pruneMI:
			return "MI";
		case pruneRT:
			return "RT";
		case pruneMO:
			return "MO";
		case prune1to1:
			return "1to1";
		}
		return "";
	}
	/*.................................................................................................................*/
	private String getPrunerOptions(int pruneMethod) {
		String arguments=" ";
		String prune = pruneOptionFromInt(pruneMethod);
		if (StringUtil.notEmpty(prune))
			arguments += " --prune "+prune;
		if (!maskingMonophylyByPDist)
			arguments += " --mask longest";
		if (specifyThreads)
			arguments += " --threads "+threads;
		//arguments += " --trim-divergent 1.25 --jackknife";
		if (useParalogyThreshold)
			arguments += " --trim-freq-paralogs " +paralogyFrequencyThreshold;
		if (useDivergentThreshold)
			arguments += " --trim-divergent " +trimDivergentThreshold;
		if (useMinSupportThreshold)
			arguments += " --min-support " +minimumSupportThreshold;
		if (StringUtil.notEmpty(additionalOptions))
			arguments += " "+additionalOptions;
		arguments+=" --min-taxa 3  --no-plot ";
		return arguments;
	}

	boolean warningGiven = false;

	/*.................................................................................................................*/
	/** passes which object changed (from MesquiteListener interface)*/
	public void changed(Object caller, Object obj, Notification notification){
		int code = Notification.getCode(notification);
		if ((obj == getProject().getCharacterMatrices() || obj instanceof CharacterData) && !Notification.appearsCosmeticOrSelection(notification)){
			recalculationNeeded = true;
			parametersChanged();
		}
			  
		super.changed(caller, obj, notification);
	}
	//Have MatrixVector instead of listablevector for datas in MesquiteProject; in addElement do addListener, and removeListener for matrices
	/*======================================================*/
	long getChecksumOfLinkedMatrices(TreeVector trees){
		CRC32 crc32 = new CRC32();
		crc32.reset();
		for (int i = 0; i<trees.size(); i++){
			MesquiteTree tree = (MesquiteTree)trees.elementAt(i);
			CharacterData data =  tree.findLinkedMatrix(getProject());
			crc32.update(Long.toString(data.getID()).getBytes());
			crc32.update(Long.toString(data.getVersionNumber()).getBytes());
		}
		return crc32.getValue();
	}

	long previousTreesChecksum=0;
	long previousMatricesChecksum = 0;
	/*======================================================*/
	public TreeFlags flagTree(Tree tree, TreeVector context, TreeFlags flags, MesquiteBoolean userAborted) {
		if (flags == null)
			flags = new TreeFlags(tree);
		else 
			flags.reset(tree);

		if (tree == null) {
			//Debugg.errln("FLAG TREE NO TREE");
			return flags;
		}
		else if ( context == null) {
			//Debugg.errln("FLAG TREE NO VECTOR ");
			return flags;
		}
		/* 
		 * -- if this is a new treevector, add listener 
		 * -- cache results and recalculate only if context changes or tree changes
		 * */
		boolean recalc = recalculationNeeded || flaggedTerminals == null;
		recalc = recalc || treesUsed == null || context != treesUsed;

		long currentTreesChecksum = 0;
		long currentMatricesChecksum = 0;
		if (!recalc){
			currentTreesChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0); //false for error checking; true for speed once confident

			if (currentTreesChecksum != previousTreesChecksum)
				recalc = true;
			else {
				currentMatricesChecksum = getChecksumOfLinkedMatrices(context);

				if (currentMatricesChecksum != previousMatricesChecksum)
					recalc = true;
				previousMatricesChecksum = currentMatricesChecksum;
			}
			previousTreesChecksum = currentTreesChecksum;
		}

		if (recalc) {
			//Debugg.printStackTrace();
			if (currentTreesChecksum == 0) //hadn't been calculated
				previousTreesChecksum = context.getTreeFormsChecksum(context.indexOf(tree) != 0);//false for error checking; true for speed once confident
			if (currentMatricesChecksum == 0) //hadn't been calculated
				previousMatricesChecksum = getChecksumOfLinkedMatrices(context);

			String arguments=getPrunerOptions(pruneMethod);
			arguments += " 1> standardOut.txt 2> standardErr.txt";

			flaggedTerminals = getSequencesToRemoveFromRun(context,  null, arguments, userAborted);
			if (flaggedTerminals==null) {
				if (!warningGiven)
					MesquiteMessage.discreetNotifyUser("Problem with PhyloPyPruner run:  no output files found");  //TODO: abort
				warningGiven = true;
				// pull standard error? Present it to user? 
			}
			else
				logln("PhyloPyPruner analysis completed");
			if (userAborted.getValue())
				return null;
		}
		treesUsed = context;
		treesVersion = context.getVersionNumber();
		if (flaggedTerminals == null){
			Debugg.errln("PhyloPyPruner found nothing ");  //TODO: better messagings
			showSupportDirectory();
		}
		else {
			int wT = context.whichTreeByForm(tree);
			if (wT >=0){

				for (int iT = 0; iT<tree.getNumTaxa(); iT++){
					if (flaggedTerminals[wT].isBitOn(iT)) {
						flags.setTaxonFlag(iT, true);
					}
				}
			}
			else Debugg.errln("TREE NOT FOUND ");
			recalculationNeeded = false;
		}

		return flags;

	}

	/* ###########################################################################################*/
	/* ###########################################################################################*/

	boolean saveFastaFile(FileInterpreterI exporter, CharacterData data, String path, String fileName){
		exporter.doCommand("includeGaps","true", CommandChecker.defaultChecker);
		exporter.doCommand("convertPolyToUnc","true", CommandChecker.defaultChecker);
		if (!existingPhyloPyPrunerExample)
			exporter.doCommand("exportTaxonNamesWithUniqueMatrixTaxonNumberCode","true", CommandChecker.defaultChecker);
		exporter.doCommand("writeExcludedCharacters","false", CommandChecker.defaultChecker);
		boolean success = false;
		if (exporter!=null) {
			success = exporter.writeMatrixToFile(data, path + fileName ); 
		}
		if (!existingPhyloPyPrunerExample)
			exporter.doCommand("exportTaxonNamesWithUniqueMatrixTaxonNumberCode","false", CommandChecker.defaultChecker);
		exporter.doCommand("convertPolyToUnc","false", CommandChecker.defaultChecker);
		return success;
	}

	/*-----------------------------------------*/
	/** Writes a tree description into the StringBuffer using taxon names */
	void writeTreeByPhyloPyPrunerNames(MesquiteTree tree, Taxa taxa, int node, StringBuffer treeDescription, boolean includeBranchLengths, String matrixName) {
		if (tree.nodeIsInternal(node)) {
			treeDescription.append('(');
			int thisSister = tree.firstDaughterOfNode(node);
			writeTreeByPhyloPyPrunerNames(tree, taxa, thisSister, treeDescription, true, matrixName);
			while (tree.nodeExists(thisSister = tree.nextSisterOfNode(thisSister))) {
				treeDescription.append(',');
				writeTreeByPhyloPyPrunerNames(tree, taxa, thisSister, treeDescription,true,matrixName);
			}
			treeDescription.append(')');
			if (tree.nodeHasLabel(node))
				treeDescription.append(StringUtil.tokenize(tree.getNodeLabel(node)));
		}
		else {
			int it = tree.taxonNumberOfNode(node);
			String taxonName;
			if (!existingPhyloPyPrunerExample)
				taxonName = StringUtil.cleanseStringOfFancyChars(taxa.getTaxonName(it),false,true)+"|"+StringUtil.cleanseStringOfFancyChars(matrixName,false,true)+"_"+it;
			else
				taxonName = taxa.getTaxonName(it);
			treeDescription.append(taxonName);
		}
		if ( includeBranchLengths && !tree.branchLengthUnassigned(node)) {
			treeDescription.append(':');
			treeDescription.append(MesquiteDouble.toStringDigitsSpecified(tree.getBranchLength(node), -1)); //add -1 to signal full accuracy 17 Dec 01
		}
	}

	FileInterpreterI exporter=null;	
	/*.................................................................................................................*/
	boolean exportInputFiles(String directoryPath, TreeVector treeVector, MesquiteBoolean userAborted) { 

		Tree tree;
		String matrixFileName = null;
		String treeFileName = null;
		StringBuffer outputBuffer = new StringBuffer();
		boolean exportedSome = false;

		ProgressIndicator progIndicator = new ProgressIndicator(getProject(),getName(), "Exporting data and trees", treeVector.size(), true);
		if (progIndicator!=null){
			progIndicator.start();
		}
		//		return StringUtil.cleanseStringOfFancyChars(taxa.getTaxonName(it),false,true)+"|"+StringUtil.cleanseStringOfFancyChars(data.getName(),false,true)+"_"+it;


		if (treeVector !=null && treeVector.size()>0) {
			for (int iTree = 0; iTree < treeVector.size(); iTree++) {
				tree = (Tree)treeVector.elementAt(iTree);
				if (!(tree instanceof MesquiteTree)) {
					continue;
				}
				MesquiteTree mTree = (MesquiteTree)tree;
				CharacterData cData = mTree.findLinkedMatrix(getProject());
				if (cData== null || !(cData instanceof MolecularData)) {
					continue;
				}
				MolecularData mData = (MolecularData)cData;
				Taxa taxa = mData.getTaxa();
				matrixFileName = mData.getName()+".fas";
				treeFileName = mData.getName()+".tre";
				//	matrixFileName = StringUtil.cleanseStringOfFancyChars(mData.getName(), false, false)+".fas";
				//	treeFileName = StringUtil.cleanseStringOfFancyChars(mData.getName(), false, false)+".tre";
				String treeFilePath =  directoryPath + MesquiteFile.fileSeparator + treeFileName;  // place files in support directory for module
				//			private static void writeTreeByPhyloPyPrunerNames(MesquiteTree tree, Taxa taxa, int node, StringBuffer treeDescription, boolean includeBranchLengths, boolean includeAssociated, boolean associatedUseComments) {
				StringBuffer treeDescription = new StringBuffer();
				writeTreeByPhyloPyPrunerNames(mTree, taxa, tree.getRoot(), treeDescription, true, mData.getName());
				MesquiteFile.putFileContents(treeFilePath, treeDescription.toString()+";"+StringUtil.lineEnding(), true);
				if (exporter == null)
					if (mData instanceof DNAData)
						exporter = (FileInterpreterI)hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaDNA");
					else
						exporter = (FileInterpreterI)hireNamedEmployee(FileInterpreterI.class, "#InterpretFastaProtein");
				saveFastaFile(exporter, mData, directoryPath + MesquiteFile.fileSeparator, matrixFileName); 
				exportedSome=true;
				progIndicator.setCurrentValue(iTree);
				if (progIndicator.isAborted()) {
					if (userAborted !=null)
						userAborted.setValue(true);
					return false;
				}
			}
		}
		if (progIndicator!=null) progIndicator.goAway();
		return exportedSome;
	}
	//	static boolean scriptBased = true;
	/*.................................................................................................................*/
	String runPhyloPyPruner(TreeVector trees, String phyloPyPrunerPath, String arguments, MesquiteBoolean userAborted) {
		Random rng  = new Random(System.currentTimeMillis());
		//existingPhyloPyPrunerExample = true;

		String directoryPath = createSupportDirectory();
		String analysisFolderName = "files" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFolderName = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String filesToAnalyzeDirectoryPath = directoryPath+MesquiteFile.fileSeparator+analysisFolderName;
		String outputDirectoryPath = directoryPath+MesquiteFile.fileSeparator+outputFolderName;
		if (!MesquiteFile.createDirectory(filesToAnalyzeDirectoryPath))
			return null;
		if (!MesquiteFile.createDirectory(outputDirectoryPath))
			return null;
		if (!exportInputFiles(filesToAnalyzeDirectoryPath, trees, userAborted))
			return null;

		String outgroupList = "";
		if (useSelectedTaxaAsOutgroups.getValue() && trees !=null)
			outgroupList = trees.getSelectedTaxaList(" ");


		//	String outputFilePrefix = "output";
		//	String outputFilePrefix = "output" + MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String outputFilePath = null;

		boolean success = false;
		ProgressIndicator progressIndicator = new ProgressIndicator(getProject(), "PhyloPyPruner in progress");
		progressIndicator.start();

		String phyloPyPrunerOptions = "--dir "+analysisFolderName + " --output " + outputFolderName  ;
		if (StringUtil.notEmpty(outgroupList))
			phyloPyPrunerOptions += " --outgroup " + outgroupList;
		phyloPyPrunerOptions += " " + arguments;

		logln("Running PhyloPyPruner with the following command:  phylopypruner " + phyloPyPrunerOptions);

		String[] outputFilePaths = new String[1];
		outputFilePaths[0] = outputFilePath;
		ShellScriptRunner scriptRunner;
		String unique = MesquiteTrunk.getUniqueIDBase() + Math.abs(rng.nextInt());
		String runningFilePath = directoryPath+ MesquiteFile.fileSeparator + "running" + MesquiteFile.massageStringToFilePathSafe(unique);
		StringBuffer shellScript = new StringBuffer(1000);
		shellScript.append(ShellScriptUtil.getChangeDirectoryCommand(MesquiteTrunk.isWindows(), directoryPath));
		shellScript.append("set -e"+StringUtil.lineEnding());

		//			shellScript.append("echo \"hello world\" > hello.txt "+StringUtil.lineEnding());
		shellScript.append("phyloPyPruner "+phyloPyPrunerOptions+StringUtil.lineEnding());
		shellScript.append("echo \"after PhyloPyPruner\" > afterPhyloPyPruner.txt "+StringUtil.lineEnding());
		shellScript.append(ShellScriptUtil.getRemoveCommand(MesquiteTrunk.isWindows(), runningFilePath));
		shellScript.append("echo \"after Remove Command\" > afterRemove.txt "+StringUtil.lineEnding());

		String scriptPath = directoryPath +MesquiteFile.fileSeparator +"phyloPyPrunerScript" + MesquiteFile.massageStringToFilePathSafe(unique) + ".bat";
		MesquiteFile.putFileContents(scriptPath, shellScript.toString(), false);
		//	public ShellScriptRunner(String scriptPath, String runningFilePath, String runningFileMessage, boolean appendRemoveCommand, String name, String[] outputFilePaths, OutputFileProcessor outputFileProcessor, ProcessWatcher watcher, boolean visibleTerminal){

		ProcessWatcher pw= null;
		if (this instanceof ProcessWatcher)
			pw=(ProcessWatcher)this;
		scriptRunner = new ShellScriptRunner(scriptPath, runningFilePath, null, true, "PhyloPyPruner", null, null, pw, false);  //scriptPath, runningFilePath, null, true, name, outputFilePaths, outputFileProcessor, watcher, true
		success = scriptRunner.executeInShell(true);
		if (success)
			success = scriptRunner.monitorAndCleanUpShell(progressIndicator);


		if (success) {
			if (progressIndicator.isAborted()) {
				logln("Stopped by user\n");
				return null;
			}
			progressIndicator.goAway();
			return outputDirectoryPath;
		}
		logln("PhyloPyPruner did not run properly");
		return null;

	}
	int getNumberOfFirstLinkedTree(TreeVector trees, CharacterData data){
		for (int i = 0; i<trees.size(); i++){
			MesquiteTree tree = (MesquiteTree)trees.elementAt(i);
			if (data == tree.findLinkedMatrix(getProject())){
				return i;
			}

		}
		return -1;
	}



	/*.................................................................................................................*/
	Bits[] processOutputFiles(MesquiteProject project, String outputDirectoryPath,TreeVector trees, Taxa taxa, Bits[] flaggedTerminals) {
		if (flaggedTerminals==null || project==null)
			return null;

		String alignmentDirectoryPath = outputDirectoryPath+MesquiteFile.fileSeparator+ "output_alignments";

		File directory = new File(alignmentDirectoryPath);
		boolean foundFiles = false;
		if (directory.exists() && directory.isDirectory()) {
			String[] files = directory.list();

			ProgressIndicator progressIndicator = new ProgressIndicator(getProject(), "Processing PhyloPyPruner output", files.length);
			progressIndicator.start();
			for (int i=0; i<files.length; i++) { // going through the folders and finding the ace files
				if (files[i]!=null ) {

					String locusName = StringUtil.getFirstItem(files[i], "_pruned");
					CharacterData data = project.getCharacterMatrixByReference(null, locusName);  // TODO: ideally have fuzzy match to deal with simplified names!
					if (data==null){
						Debugg.errln("Data null in processOutputFiles; name " + locusName + " in directory " + alignmentDirectoryPath);
						continue;
					}
					int treeNumber = getNumberOfFirstLinkedTree(trees, data); //was data.getNumberOfFirstLinkedTree(project); 
					if (data!=null){ // we've found the matrix corresponding to this alignment  //DAVIDCHECK should be treenumber >=0 ?
						String filePath = alignmentDirectoryPath + MesquiteFile.fileSeparator + files[i];
						String outputMatrix = MesquiteFile.getFileContentsAsString(filePath);
						Parser parser = new Parser(outputMatrix);
						Parser subParser = new Parser();
						if (existingPhyloPyPrunerExample)
							subParser.setConvertUnderscoresToBlanks(false);
						subParser.setWhitespaceString("|");
						subParser.setPunctuationString(">");
						if (progressIndicator.isAborted()) {
							progressIndicator.goAway();
							logln("Stopped by user\n");
							return null;
						}
						//Debugg.println("matrix " + data.getName());
						progressIndicator.setCurrentAndText(i, "Processing " + locusName);
						while (!parser.atEnd()) {
							String line = parser.getRawNextLine();
							if (StringUtil.notEmpty(line)) {
								subParser.setString(line);
								String token = subParser.getFirstToken();
								if (StringUtil.notEmpty(token) && token.equals(">")) {  // a header line
									foundFiles=true;
									token = subParser.getNextToken();  // this should be the taxon name
									//Debugg.println("possible taxon name " + token);
									int taxonNumber = taxa.getTaxonNumberFromName(token);
									if (treeNumber<flaggedTerminals.length && taxonNumber>=0 && taxonNumber<flaggedTerminals[treeNumber].getSize()) {
										flaggedTerminals[treeNumber].setBit(taxonNumber, false);
									}

								}
							}
						}
					}


				}
			}
			if (progressIndicator.isAborted()) {
				progressIndicator.goAway();
				logln("Stopped by user\n");
				return null;
			}
			progressIndicator.goAway();
		}

		if (!foundFiles)
			return null;
		return flaggedTerminals;
	}


	/*.................................................................................................................*/
	Bits[] storeFlaggedTerminals (MesquiteProject project, String outputDirectoryPath, TreeVector trees, Taxa taxa, int numTaxa) {
		int numTrees = trees.getNumberOfTrees();
		if (StringUtil.blank(outputDirectoryPath))
			return null;
		Bits[] flaggedTerminals = new Bits[numTrees];
		for (int i = 0; i<flaggedTerminals.length; i++) {
			flaggedTerminals[i]=new Bits(numTaxa);
			Tree tree = trees.getTree(i);
			for (int it=0; it<numTaxa; it++)
				if (tree.taxonInTree(it))
					flaggedTerminals[i].setBit(it);   // have to set them then unset them if we find the sequence in the output alignment
		}
		return processOutputFiles(project, outputDirectoryPath, trees, taxa, flaggedTerminals);
	}

	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	Bits[] getSequencesToRemoveFromRun(TreeVector trees, String treeShrinkPath, String arguments, MesquiteBoolean userAborted){
		if (trees == null)
			return null;
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();


		String outputFolderPath = runPhyloPyPruner(trees, treeShrinkPath, arguments, userAborted);
		if (userAborted.getValue())
			return null;
		if (StringUtil.blank(outputFolderPath))
			return null;

		logln("PhyloPyPruner calculations completed; about to process results.");
		return storeFlaggedTerminals(getProject(), outputFolderPath+MesquiteFile.fileSeparator+"phylopypruner_output", trees, trees.getTaxa(), numTaxa);

	}

	/* ###########################################################################################*/
	/* ###########################################################################################*/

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
		return "PhyloPyPruner";
	}
	/*.................................................................................................................*/
	public String getVeryShortName() {
		return "PhyloPyPruner";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags taxa according to PhyloPyPruner." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	public boolean continueProcess(Process proc) {
		return true;
	}
	public boolean userAborted() {
		return false;
	}
	@Override
	public boolean fatalErrorDetected() {
		return false;
	}
	public boolean warnIfError() {
		return false;
	}


}



