/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.matrixflagging.FlagSNPs;
/*~~  */


import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.categ.lib.RequiresAnyDNAData;
import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.lib.Bits;
import mesquite.lib.CommandChecker;
import mesquite.lib.CompatibilityTest;
import mesquite.lib.IntegerField;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.characters.MatrixFlags;
import mesquite.lib.duties.MatrixFlaggerForTrimmingSites;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;

/* ======================================================================== */
public class FlagSNPs extends MatrixFlaggerForTrimmingSites {

/** TO DO
 *  Ask if this is to highlight SNPs or Non-SNPs for viewing or trimming
 *  
 * */

	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyDNAData();
	}
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	}
	/*.................................................................................................................*
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "ignoreDataless", ignoreDataless);  
		StringUtil.appendXMLTag(buffer, 2, "siteOccupancyThreshold", siteOccupancyThreshold);  
		StringUtil.appendXMLTag(buffer, 2, "assumeSpecifiedNumber", assumeSpecifiedNumber);  
		return buffer.toString();
	}
	public void processSingleXMLPreference (String tag, String flavor, String content){
		processSingleXMLPreference(tag, null, content);
	}

	/*.................................................................................................................*
	public void processSingleXMLPreference (String tag, String content) {
		if ("siteOccupancyThreshold".equalsIgnoreCase(tag))
			siteOccupancyThreshold = MesquiteDouble.fromString(content);
		if ("ignoreDataless".equalsIgnoreCase(tag))
			ignoreDataless=  MesquiteBoolean.fromTrueFalseString(content);
		if ("assumeSpecifiedNumber".equalsIgnoreCase(tag))
			assumeSpecifiedNumber= MesquiteBoolean.fromTrueFalseString(content);
	}
	/*.................................................................................................................*
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		if (getProject().isProcessDataFilesProject){
			temp.addLine("setAssumeSpecifiedNumber " + assumeSpecifiedNumber);
			if (assumeSpecifiedNumber)
				temp.addLine("setSpecifiedNumTaxa " + MesquiteInteger.toString(specifiedNumTaxa));
		}
		else
			temp.addLine("ignoreDataless " + ignoreDataless);
		temp.addLine("siteOccupancyThreshold " + siteOccupancyThreshold);
		return temp;
	}


	DoubleField pgSField;
	IntegerField sNT;
	Checkbox specifNumCB, ignoreDatalessCB;
	private boolean queryOptions() {
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Criteria for Site Occupancy Filter (Gappy Sites)",buttonPressed);  

		pgSField = dialog.addDoubleField("Minimum occupancy (proportion of non-gaps, i.e. observed states):", siteOccupancyThreshold, 4);
		dialog.addLabelSmallText("Sites with fewer observed states (non-gaps) than this are considered too gappy.");
		dialog.addHorizontalLine(1);
		String s = "<b>Filter of low occupancy sites</b> selects sites with high levels of gaps."
				+ " It is not intended to identify sites that are unreliable or poorly aligned; it is intended simply to find sites"
				+ " where the amount of available data is too sparse to justify inclusion, just as one filters loci for occupancy.<hr>" 
				+"The choice of how to count taxa is relevant especially for data with multiple loci. A locus might have data for only some taxa."
				+ " This could result in different countings of the proportion of gaps depending on whether the trimming is done on individual files for each locus (because each file will know only"
				+" about the number of taxa that have data for that locus) versus in the compiled file (which will know about all of the taxa).";

		if (getProject().isProcessDataFilesProject){
			specifNumCB = dialog.addCheckBox("Assume specified total number of taxa (see Help button)", assumeSpecifiedNumber);
			specifNumCB.addItemListener(this);
			sNT = dialog.addIntegerField("                           Specified total number of taxa", specifiedNumTaxa, 4);
			sNT.setEnabled(assumeSpecifiedNumber);
			s += "<p>When processing separate files for each locus, if you want the proportion of gaps to be assessed over the final set of all taxa," 
					+ " choose \"Assume specified total\", and indicate the total number of taxa in the final compilation."
					+ " Doing so will generally result in a harsher trimming, and can mimic trimming done later in a file of all loci compiled."
					+ "<p><b>Recommendation</b>: if you want to treat this trimming as a site-level occupancy criterion (just like filtering loci for occupancy) then DO select \"Assume specified\" and indicate the total number, OR "
					+ "delay the gappiness trimming until after the loci are compiled into a single file.";
		}
		else {
			ignoreDatalessCB = dialog.addCheckBox("Ignore gaps in taxa with no data in matrix", ignoreDataless);
			s += "<p>To mimic the results you would obtain were you to process the loci individually in separate files (e.g. in a scripted pipeline), choose \"Ignore gaps in taxa with no data in matrix\"." 
					+ " This will result in a more permissive trimming."
					+ "<p><b>Recommendation</b>: if you want to treat this trimming as a site-level occupancy criterion (just like filtering loci for occupancy) then DON'T select \"Ignore\".";
		}
		dialog.appendToHelpString(s);
		dialog.addBlankLine();


		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			siteOccupancyThreshold = pgSField.getValue();
			if (ignoreDatalessCB!=null){
				ignoreDataless = ignoreDatalessCB.getState();
			}
			if (specifNumCB!=null){
				assumeSpecifiedNumber = specifNumCB.getState();
			}
			if (assumeSpecifiedNumber && sNT != null)
				specifiedNumTaxa = sNT.getValue();

			storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}

	public void itemStateChanged(ItemEvent e) {
		if (sNT != null)
			sNT.setEnabled(specifNumCB.getState());

	}
	public void queryLocalOptions () {
		if (queryOptions())
			storePreferences();
	}
	/*.................................................................................................................*
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets options for gappiness", "", commandName, "setOptions")) {
			if (queryOptions()) {
				storePreferences();
				parametersChanged();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to count taxa with no data.", "[true or false]", commandName, "ignoreDataless")) {
			boolean s = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
				ignoreDataless = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			
		}
		else if (checker.compare(this.getClass(), "Sets whether to count taxa as if there were a specified number.", "[true or false]", commandName, "setAssumeSpecifiedNumber")) {
			boolean s = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			assumeSpecifiedNumber = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			
		}
		else if (checker.compare(this.getClass(), "Sets specified number of taxa to count.", "[integer]", commandName, "setSpecifiedNumTaxa")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)){
				specifiedNumTaxa = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 
			}
		}
		else if (checker.compare(this.getClass(), "Sets proportion of taxa with gaps above which site is considered gappy.", "[proportion]", commandName, "siteOccupancyThreshold")) {
			double s = MesquiteDouble.fromString(parser.getFirstToken(arguments));
			if (MesquiteDouble.isCombinable(s)){
				siteOccupancyThreshold = s;
				if (!MesquiteThread.isScripting())
					parametersChanged(); 

			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}

	/*======================================================*
	double[] siteGappiness;
	boolean[] taxonHasData;
	int numTaxaCounted = 0;
	/*======================================================*


	boolean gappySite(int k) {
		return siteGappiness[k]> (1-siteOccupancyThreshold);
	}
	
	boolean ignoreDatalessTaxa(){
		return ignoreDataless && !getProject().isProcessDataFilesProject; //this option available only for stable project open to user
	}
	boolean assumeSpecifiedNumberOfTaxa(){
		return assumeSpecifiedNumber && getProject().isProcessDataFilesProject; //this option available only for stable project open to user
	}

	boolean countTaxon(int it) {
		if (ignoreDatalessTaxa())
			return taxonHasData[it];
		return true;
	}

	int numNegWarnings = 0;
	/*======================================================*/
	public MatrixFlags flagMatrix(CharacterData data, MatrixFlags flags) {
		if (data!=null && data.getNumChars()>0 && data instanceof DNAData){
			if (flags == null)
				flags = new MatrixFlags(data);
			else 
				flags.reset(data);

			Bits charFlags = flags.getCharacterFlags();		
			int numChars = data.getNumChars();
			DNAData ddata = (DNAData)data;
		
			//have interface have choice to highlight non-snps or snps
			for (int ic=0; ic<numChars; ic++) {
				// isSNP(int ic, boolean parsInformOnly, boolean gapsAsStates, boolean prohibitUncertainty)
				// Andermann: true, true, true
				// our default: false, false, true
				if (ddata.isSNP(ic, true, true, true)) {
					charFlags.setBit(ic, true); 			
				}
			}

		}
		return flags;

	}

	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return true;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease() {
		return false;
	}

	/*.................................................................................................................*/
	public boolean showCitation(){
		return false;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "SNPs";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Flags sites that are SNPs." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}

}


