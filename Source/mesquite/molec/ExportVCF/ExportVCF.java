/* Mesquite (package mesquite.io).  Copyright 2000 and onward, D. Maddison and W. Maddison. 

Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.molec.ExportVCF;
/*~~  */

import java.util.StringTokenizer;
import java.util.Vector;

import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.CategoricalState;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.lib.Debugg;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteProject;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.MesquiteTrunk;
import mesquite.lib.ParseUtil;
import mesquite.lib.Parser;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.CharactersManager;
import mesquite.lib.duties.FileInterpreterI;
import mesquite.lib.duties.TaxaManager;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.taxa.TaxonNamer;
import mesquite.lib.ui.ProgressIndicator;


/* TO DO: Polymorphic/heterozygote?
 */
public class ExportVCF extends FileInterpreterI {
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;  //make this depend on taxa reader being found?)
	}

	public boolean isPrerelease(){
		return true;
	}
	public boolean isSubstantive(){
		return true;
	}
	/*.................................................................................................................*/
	public String preferredDataFileExtension() {
		return "vcf";
	}
	/*.................................................................................................................*/
	/** Returns wether this interpreter uses a flavour of NEXUS.  Used only to determine whether or not to add "nex" as a file extension to imported files (if already NEXUS, doesn't).**/
	public boolean usesNEXUSflavor(){
		return false;
	}
	/*.................................................................................................................*/
	public boolean canExportEver() {  
		return true;  //
	}
	/*.................................................................................................................*/
	public boolean canExportProject(MesquiteProject project) {  
		return (project.getNumberCharMatricesVisible(DNAState.class) > 0) ;
	}

	/*.................................................................................................................*/
	public boolean canExportData(Class dataClass) {  
		return DNAData.class.isAssignableFrom(dataClass);
	}
	/*.................................................................................................................*/
	public boolean canImport() {  
		return MesquiteTrunk.developmentMode;
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	public void readFile(MesquiteProject mf, MesquiteFile file, String arguments) {
		incrementMenuResetSuppression();
		ProgressIndicator progIndicator = new ProgressIndicator(mf,"Importing File "+ file.getName(), file.existingLength());
		progIndicator.start();
		file.linkProgressIndicator(progIndicator);
		if (file.openReading()) {
			boolean abort = false;

			// ##fileformat=VCFv4.1
			// ##contig=<ID=1,length=49999>
			// ##FORMAT=<ID=GT,Number=1,Type=String,Description="Genotype">
			// #CHROM	POS	ID	REF	ALT	QUAL	FILTER	INFO	FORMAT	t0	t1	t2	t3	t4	t5	t6	t7	t8	t9

			MesquiteStringBuffer sb = new MesquiteStringBuffer(1000);
			String line = file.readNextDarkLine();// ##fileformat=VCFv4.1
			if (StringUtil.blank(line) || !line.contains("VCFv4")){
				finishImport(progIndicator, file, abort);
				return;
			}
		/*	line = file.readNextDarkLine();// ##contig=<ID=1,length=49999>
			if (StringUtil.blank(line) || !line.contains("length")){
				finishImport(progIndicator, file, abort);
				return;
			}
			//here capture length to store in matrix name

			line = file.readNextDarkLine();// ##FORMAT=<ID=GT,Number=1,Type=String,Description="Genotype">
			if (StringUtil.blank(line) || !line.contains("FORMAT")){
				finishImport(progIndicator, file, abort);
				return;
			}*/
			line = file.readNextDarkLine();// #CHROM	POS	ID	REF	ALT	QUAL	FILTER	INFO	FORMAT	t0	t1	t2	t3	t4	t5	t6	t7	t8	t9
			while (!StringUtil.blank(line) && !line.startsWith("#CHROM")){
				line = file.readNextDarkLine();// #CHROM	POS	ID	REF	ALT	QUAL	FILTER	INFO	FORMAT	t0	t1	t2	t3	t4	t5	t6	t7	t8	t9
			Debugg.errln(line);
			}
			if (!line.contains("#CHROM")){
				finishImport(progIndicator, file, abort);
				return;
			}

			Parser parser = new Parser(line);
			String word = parser.getFirstToken(); //#CHROM
			boolean formatFound = false;
			Vector vTaxa = new Vector();
			while (!StringUtil.blank(word)){
				if (formatFound)
					vTaxa.addElement(word);
				if (word.equalsIgnoreCase("FORMAT"))
					formatFound = true;			
				word = parser.getNextToken();
			}
			if (vTaxa.size() == 0){
				finishImport(progIndicator, file, abort);
				return;
			}

			TaxaManager taxaTask = (TaxaManager)findElementManager(Taxa.class);
			CharactersManager charTask = (CharactersManager)findElementManager(CharacterData.class);

			Taxa taxa = taxaTask.makeNewTaxaBlock(getProject().getTaxas().getUniqueName("Taxa"), vTaxa.size(), false);
			for (int it = 0; it<vTaxa.size(); it++)
				taxa.setTaxonName(it, (String) vTaxa.elementAt(it), false);
			taxa.addToFile(file, getProject(), taxaTask);
			DNAData data = (DNAData)charTask.newCharacterData(taxa, 10000,DNAData.DATATYPENAME);
			boolean wassave = data.saveChangeHistory;
			data.saveChangeHistory = false;
			data.addToFile(file, getProject(), null);

			int numTaxa = 0;

			String token;
			data.incrementNotifySuppress();

			//boolean firstLineAreCharacterNames = MesquiteBoolean.yesNoQuery(containerOfModule(), "Does the first line of the file contain character names?");  //post-1.03

			line = file.readNextDarkLine();// ##FORMAT=<ID=GT,Number=1,Type=String,Description="Genotype">
			int numCharsFound = 0;
			while (!StringUtil.blank(line)&& !abort) {
				// CHROM	 POS	ID	REF	ALT	QUAL	FILTER	INFO	FORMAT	t0	t1	t2
				StringTokenizer st = new StringTokenizer(line, "\t", false);
				word = st.nextToken(); //chrom, ignore
				word = st.nextToken(); //site
				int siteNum = MesquiteInteger.fromString(word);
				numCharsFound++;
				if (numCharsFound>data.getNumChars())
					data.addCharacters(data.getNumChars(), 1000, false);
				int ic = numCharsFound-1;
				data.setCharacterName(ic, "original site " + siteNum);
				word = st.nextToken(); //ID, ignore
				String referenceSymbol = st.nextToken(); //REF, reference base
				word = st.nextToken(); //ALT, alternative symbols
				String[] altSymbols = StringUtil.delimitedTokensToStrings(word, ',', false);
				word = st.nextToken(); //QUAL, ignore
				word = st.nextToken(); //FILTER, ignore
				word = st.nextToken(); //INFO, ignore
				word = st.nextToken(); //FORMAT, pay attention
				int it = 0;
				while (st.hasMoreTokens()) {
					word = st.nextToken(); //state of taxon
					long state = statesFromCode(word, referenceSymbol, altSymbols);
					data.setState(ic, it, state);
					it++;
				}
				line = file.readNextDarkLine();// CHROM	 POS	ID	REF	ALT	QUAL	FILTER	INFO	FORMAT	t0	t1	t2
				if (file.getFileAborted()) {
					abort = true;
				}
			}
			data.decrementNotifySuppress();

			data.saveChangeHistory = wassave;
			data.resetCellMetadata();
			finishImport(progIndicator, file, abort);
		}
		decrementMenuResetSuppression();	
	}
	
	long statesFromCode(String code, String ref, String[] alt){
		//break by "/"!
		if (StringUtil.blank(code))
			return CategoricalState.impossible;
		if (code.indexOf("/")>=0){
		StringTokenizer st = new StringTokenizer(code, "/", false);
			long states = 0L;
			while (st.hasMoreTokens()) {
				String word = st.nextToken(); //state of taxon
				states = states | stateFromCode(word, ref, alt);
			}
			return states;
		}
		else if (code.indexOf("|")>=0){
		StringTokenizer st = new StringTokenizer(code, "|", false);
			long states = 0L;
			while (st.hasMoreTokens()) {
				String word = st.nextToken(); //state of taxon
				states = states | stateFromCode(word, ref, alt);
			}
			return states;
		}
		else
		return stateFromCode(code, ref, alt);
	}
	long stateFromCode(String code, String ref, String[] alt){
		//break by "/"!
		if (StringUtil.blank(code))
			return CategoricalState.impossible;
		if (code.charAt(0) == '.')
			return CategoricalState.unassigned;
		int codeValue = MesquiteInteger.fromString(code);
		if (MesquiteInteger.isCombinable(codeValue)){
			char symbol = '-';
			if (codeValue == 0)
				symbol = ref.charAt(0);
			else if (codeValue > 0 && codeValue-1<alt.length)
				symbol = alt[codeValue-1].charAt(0);
			else
				return CategoricalState.impossible;
			if (symbol == '*')
				return DNAState.inapplicable;
			else if (symbol == '-')
				return DNAState.inapplicable;
			
			return DNAState.fromCharStatic(symbol);
		}
		return CategoricalState.impossible;
	}

	/* ============================  exporting ============================*/
	/*.................................................................................................................*/
	String fileName = "untitled.vcf";
	String lineEnding = getLineEnding();

	public CategoricalData findDataToExport(MesquiteFile file, String arguments) { 
		return (CategoricalData)getProject().chooseData(containerOfModule(), file, null, DNAState.class, "Select data to export");
	}

	//returns state as 0 (reference) etc., but also fills a list of symbols, and also reference state
	String getFirstNonStarState(CategoricalData data, int ic){
		for (int it = 0; it< data.getNumTaxa(); it++){
			long st = data.getState(ic, it);
			if (DNAState.isCombinable(st)){
				if (DNAState.hasMultipleStates(st) && !DNAState.isUncertain(st)){ //polymorphic; problematical???
					for (int i=0; i<4; i++){
						if (DNAState.isElement(st, i)){
							long singleState = DNAState.makeSet(i);
							String singleS = DNAData.getIUPACSymbol(singleState);
							return singleS;
						}
					}
				}
				else {
					return DNAData.getIUPACSymbol(st);		
				}
			}
		}
		return null;
	}
	//returns state as 0 (reference) etc., but also fills a list of symbols, and also reference state
	String getStateAsString(CategoricalData data, int ic, int it, StringBuffer symbols){
		long st = data.getState(ic, it);
		String s = "";
		if (DNAState.isCombinable(st)){
			if (DNAState.hasMultipleStates(st) && !DNAState.isUncertain(st)){ //polymorphic; problematical???
				for (int i=0; i<4; i++){
					if (DNAState.isElement(st, i)){
						long singleState = DNAState.makeSet(i);
						String singleS = DNAData.getIUPACSymbol(singleState);
						if (s.length()>0)
							s += "/";
						int sPos = symbols.indexOf(singleS);
						if (sPos<0){
							symbols.append(singleS);
							sPos = symbols.length()-1;
						}
						s += Integer.toString(sPos);
					}
				}
			}
			else {
				String iupacS =DNAData.getIUPACSymbol(st);
				int sPos = symbols.indexOf(iupacS);
				if (sPos<0){
					symbols.append(iupacS);
					sPos = symbols.length()-1;
				}
				s = Integer.toString(sPos);				
			}
		}
		else {
			String sG ="*";
			int sPos = symbols.indexOf(sG);
			if (sPos<0){
				symbols.append(sG);
				sPos = symbols.length()-1;
			}
			s += Integer.toString(sPos);
		}
		return s;
	}
	
	/*.................................................................................................................*/
	public void composeMatrix (DNAData data, MesquiteStringBuffer outputBuffer, int[] taxaToInclude, TaxonNamer namer, boolean verbose) { 
		Taxa taxa = data.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		int numChars = data.getNumChars();
		boolean[] goodTaxa = new boolean[numTaxa];
		for (int it = 0; it<numTaxa; it++)
			if ((taxaToInclude == null || (IntegerArray.indexOf(taxaToInclude, it)>=0)) && (!data.entirelyInapplicableTaxon(it)))
					goodTaxa[it] = true;
		outputBuffer.append("##fileformat=VCFv4.1");
		outputBuffer.append(getLineEnding());
		outputBuffer.append("##contig=<ID=1,length=" + data.getNumChars() + ">");
		outputBuffer.append(getLineEnding());
		outputBuffer.append("##FORMAT=<ID=GT,Number=1,Type=String,Description=\"Genotype\">");
		outputBuffer.append(getLineEnding());
		outputBuffer.append("#CHROM\tPOS\tID\tREF\tALT\tQUAL\tFILTER\tINFO\tFORMAT");
		StringBuffer statesB = new StringBuffer(numChars);
		StringBuffer symbols = new StringBuffer(0);
		for (int it = 0; it<numTaxa; it++)
			if (goodTaxa[it]){
				if (namer != null)
					outputBuffer.append("\t" + namer.getNameToUse(taxa, it));
				else
					outputBuffer.append("\t" + taxa.getTaxonName(it));
			}
		outputBuffer.append(getLineEnding());
		if (verbose)
			log("Exporting matrix to VCF ");
		for (int ic = 0; ic<numChars; ic++) {
			String refS = getFirstNonStarState( data, ic);
			if (refS != null){
				symbols.setLength(0);
				symbols.append(refS); //to make sure it's first
				statesB.setLength(0);
				statesB.append("\t.\t.\t.\tGT");  //Qual, Filter, Info, Format
				//accumulate states
				for (int it = 0; it<numTaxa; it++){
					if (goodTaxa[it]){
						String s = getStateAsString(data, ic, it, symbols);
						statesB.append("\t" + s);
					}
				}
				int numNonStarSymbols = symbols.length();
				if (symbols.indexOf("*")>=0)
					numNonStarSymbols--;
				if (numNonStarSymbols>1){ //yes, it has multiple states observed [### but not necessarily variability -- they could all be heterozygotes!]
					//could also filter for: Is there variability among specimens with observed states? Is it parsimony informative? Is it biallelic?
					outputBuffer.append("1\t" + (ic+1) +"\t.");
					outputBuffer.append("\t" + symbols.charAt(0) + "\t");
					for (int i = 1; i<symbols.length(); i++){
						if (i>1)
							outputBuffer.append(",");

						outputBuffer.append(symbols.charAt(i));
					}
					outputBuffer.append(statesB);
					outputBuffer.append(getLineEnding());
				}
				if (verbose && (ic+1) % 5000 == 0)
					log(".");
			}
		}
		if (verbose)
			logln(".");
	}
	/*.................................................................................................................*/
	public boolean exportFile(MesquiteFile file, String arguments) { //if file is null, consider whole project open to export

		CategoricalData data = findDataToExport(file, arguments);
		if (data == null)
			return false;
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(data.getNumTaxa()*(20));
		if (data instanceof DNAData)
			composeMatrix((DNAData)data, outputBuffer, null, null, true);

		saveExportedFileWithExtension(outputBuffer, arguments, "vcf", false);


		return true;
	}

	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getName() {
		if (MesquiteTrunk.developmentMode)
			return "VCF File";
		return "Export Alignment as VCF File";
	}
	/*.................................................................................................................*/

	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Exports a sequence matrix as a VCF file." ;
	}
	/*.................................................................................................................*/


}


