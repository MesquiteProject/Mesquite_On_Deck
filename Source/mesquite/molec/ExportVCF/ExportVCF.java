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

import mesquite.categ.lib.CategoricalData;
import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.DNAState;
import mesquite.lib.Debugg;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteProject;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.duties.FileInterpreterI;
import mesquite.lib.taxa.Taxa;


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
		return false;
	}

	/*.................................................................................................................*/
	public void readFile(MesquiteProject mf, MesquiteFile file, String arguments) {
	}


	/* ============================  exporting ============================*/
	/*.................................................................................................................*/
	String fileName = "untitled.vcf";
	String lineEnding = getLineEnding();

	public CategoricalData findDataToExport(MesquiteFile file, String arguments) { 
		return (CategoricalData)getProject().chooseData(containerOfModule(), file, null, DNAState.class, "Select data to export");
	}


	String getStateAsString(CategoricalData data, int ic, int it, StringBuffer symbols){
		long st = data.getState(ic, it);
		String s = "";
		if (DNAState.isCombinable(st)){
			if (DNAState.hasMultipleStates(st) && !DNAState.isUncertain(st)){ //polymorphic; problematical???
				s = "*";
			}
			else
				s =DNAData.getIUPACSymbol(st);
		}
		else
			s ="*";
		return s;
	}
	/*.................................................................................................................*/
	public boolean exportFile(MesquiteFile file, String arguments) { //if file is null, consider whole project open to export

		CategoricalData data = findDataToExport(file, arguments);
		if (data == null)
			return false;

		Taxa taxa = data.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		int numChars = data.getNumChars();
		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numTaxa*(20 + numChars));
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
			if (!data.entirelyInapplicableTaxon(it))
				outputBuffer.append("\t" + taxa.getTaxonName(it));
		outputBuffer.append(getLineEnding());
		log("Exporting matrix to VCF ");
		for (int ic = 0; ic<numChars; ic++) {
			long refState = data.getState(ic, 0);
			String accumulated = "";
			int numDiffCombinable = 0;
			if (DNAState.isCombinable(refState))
				numDiffCombinable = 1;
			statesB.setLength(0);
			statesB.append("\t.\t.\t.\tGT\t0");  //Qual, Filter, Info, Format
			//accumulate states
			for (int it = 1; it<numTaxa; it++){
				long sIT = data.getState(ic, it);
				String s = getStateAsString(data, ic, it, symbols);
				//Debugg.errln("~~ " + s + " " + (accumulated.indexOf(s)<0) + " " + (sIT != refState));
				if (accumulated.indexOf(s)<0 && sIT != refState){
					if (accumulated.length() != 0)
						accumulated += ",";
					accumulated = accumulated + s;
					if (DNAState.isCombinable(sIT))
						numDiffCombinable++;

				}
				if (sIT == refState)
					statesB.append("\t0");
				else 
					statesB.append("\t" + (accumulated.indexOf(s)/2+1));
			}
			//Debugg.println("accumulated " + accumulated);
			if (numDiffCombinable>1){
				outputBuffer.append("1\t" + (ic+1) +"\t.");
				String s = getStateAsString(data, ic, 0, symbols);  //reference state
				outputBuffer.append("\t" + s);
				outputBuffer.append("\t" + accumulated);
				outputBuffer.append(statesB);
				outputBuffer.append(getLineEnding());
			}
			if ((ic+1) % 5000 == 0)
				log(".");
		}
		logln(".");

		/*	
		for (int ic = 0; ic<numChars; ic++) {
		for (int it = 0; it<numTaxa; it++){


					outputBuffer.append(getLineEnding());

			}

		 */
		saveExportedFileWithExtension(outputBuffer, arguments, "vcf");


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
		return "Export Alignment as VCF File";
	}
	/*.................................................................................................................*/

	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Exports a sequence matrix as a VCF file." ;
	}
	/*.................................................................................................................*/


}


