/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.secateur.LineageOfTopBlastMatchOfTaxon;

import java.awt.Color;

import mesquite.categ.lib.DNAData;
import mesquite.categ.lib.MolecularData;
import mesquite.categ.lib.ProteinData;
import mesquite.lib.CommandChecker;
import mesquite.lib.EmployeeNeed;
import mesquite.lib.Listable;
import mesquite.lib.ListableVector;
import mesquite.lib.MesquiteBoolean;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteLong;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.MesquiteStringBuffer;
import mesquite.lib.MesquiteThread;
import mesquite.lib.Snapshot;
import mesquite.lib.StringUtil;
import mesquite.lib.characters.CharacterData;
import mesquite.lib.duties.BranchLengthStatistic;
import mesquite.lib.duties.DependsOnlyOnTreeForm;
import mesquite.lib.duties.NumberForTree;
import mesquite.lib.table.MesquiteTable;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.ListDialog;
import mesquite.lists.lib.TreeListAssistant;
import mesquite.lists.lib.TreeListUtility;
import mesquite.molec.lib.BLASTResults;
import mesquite.molec.lib.BLASTResultsArray;
import mesquite.molec.lib.Blaster;
import mesquite.molec.lib.NCBIUtil;
import mesquite.lib.taxa.Taxon;


public class LineageOfTopBlastMatchOfTaxon extends TreeListUtility {
	TreeVector treesBlock;
	MesquiteTable treeListTable;
	int taxonNumber = MesquiteInteger.unassigned;
	Blaster blasterTask;
	int blastType = Blaster.BLAST;
	StringBuffer results;

	public void getEmployeeNeeds(){  //This gets called on startup to harvest information; override this and inside, call registerEmployeeNeed
		EmployeeNeed e = registerEmployeeNeed(Blaster.class, getName() + "  needs a BLAST module.","");
	}

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		blasterTask = (Blaster)hireEmployee(Blaster.class, "BLASTer (for " + getName() + ")"); 
		if (blasterTask==null)
			return sorry(getName() + " couldn't start because no BLAST module could be obtained.");
		else if (!blasterTask.initialize())
			return false;
		results = new StringBuffer();
		loadPreferences();
		return true;
	}
	/*.................................................................................................................*/
	public boolean isSubstantive(){
		return false;
	}
	/*.................................................................................................................*/
	public boolean requestPrimaryChoice(){
		return false;
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return true;
	}
   	/** if returns true, then requests to remain on even after operateData is called.  Default is false*/
   	public boolean pleaseLeaveMeOn(){
   		return false;
   	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("taxonNumber " + taxonNumber);
		return temp;
	}


	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		 if (checker.compare(this.getClass(), "specifies taxon number", null, commandName, "taxonNumber")) {
			int it = MesquiteInteger.fromString(arguments);
			if (MesquiteInteger.isCombinable(it)){
				taxonNumber = it;
				parametersChanged();
			}
		 } 
		 else
			 return  super.doCommand(commandName, arguments, checker);
		 return null;
	}
	boolean blastAsProtein = false;
	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public String getLineage (CharacterData data, int it){
		if (data==null || blasterTask==null)
			return null;
		MesquiteStringBuffer sequence = null;
		boolean blastProtein = data instanceof ProteinData || blastAsProtein;
		if (data instanceof DNAData) {
			if (blastAsProtein) {
				ProteinData pData = ((DNAData) data).getProteinData(null, true, false);
				sequence = new MesquiteStringBuffer(pData.getNumChars());
				for (int ic = 0; ic<=pData.getNumChars(); ic++) {  // let's get the querySequence
					pData.statesIntoStringBuffer(ic, it, sequence, false, false, false);
				}
			} else {
				 sequence = new MesquiteStringBuffer(data.getNumChars());
					for (int ic = 0; ic<=data.getNumChars(); ic++) {  // let's get the querySequence
						data.statesIntoStringBuffer(ic, it, sequence, false, false, false);
					}
			}
		} else {
			 sequence = new MesquiteStringBuffer(data.getNumChars());
			for (int ic = 0; ic<=data.getNumChars(); ic++) {  // let's get the querySequence
				data.statesIntoStringBuffer(ic, it, sequence, false, false, false);
			}
		}
		blasterTask.setBlastType(blastType);		
		StringBuffer response = new StringBuffer();
		int numDatabases = blasterTask.getNumDatabases();
		if (numDatabases==0)
			return null;
		int iDatabase=0;

		//blasterTask.setBlastx(blastx);
		String errorMessage = "";
		String database = blasterTask.getDatabase(iDatabase);
		int maxTime = 30000;
		//	static int upperMaxHits = 30;

		double eValueCutoff = 0.0000001;
		int wordSize  = 11;


		if (data instanceof ProteinData || blastAsProtein)
			blasterTask.blastForMatches(database, "blastp", "", sequence.toString(), true, 1, maxTime, eValueCutoff,wordSize, response, true);
		else {	
			blasterTask.basicDNABlastForMatches(database, blastType, "", sequence.toString(), 1, maxTime, eValueCutoff, wordSize, response, true);
			String singleErrorMessage = blasterTask.getBlastErrorMessage();
			if (StringUtil.notEmpty(singleErrorMessage))
				errorMessage = singleErrorMessage;
		}

		BLASTResults blastResults = new BLASTResults(1);
		blastResults.processResultsFromBLAST(response.toString(), false, eValueCutoff);
		if (blastResults.someHits()) {
			String tax = NCBIUtil.fetchTaxonomyFromAccession(blastResults.getAccession(0), data instanceof DNAData, true, null);
			tax+= " [percent identity: " + blastResults.getHitPercentIdentityAsString(0)+ "]";
			return tax;
		} else



//		blasterTask.postProcessingCleanup(blastResults);

		
		
		
		
		return "*";
	}
	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnTrees(TreeVector trees){
		if (trees == null)
			return false;
		if (!trees.anySelected()) {
			discreetAlert( "Sorry, no trees are selected.");
			return false;
		}
		Taxa taxa = trees.getTaxa();

		if (!MesquiteInteger.isCombinable(taxonNumber)) {
			Taxon taxon = taxa.userChooseTaxon(containerOfModule(), "Choose taxon");
			taxonNumber = taxa.whichTaxonNumber(taxon);
		}
		if (!MesquiteInteger.isCombinable(taxonNumber)) 
			return false;

		logln("Lineage of top BLAST hits for taxon " + taxa.getTaxonName(taxonNumber));

		for (int j=0; j<trees.size(); j++){
			if (trees.getSelected(j)){
				Tree tree = trees.getTree(j);
				if (tree!=null && tree instanceof MesquiteTree) {
					CharacterData data = ((MesquiteTree)tree).findLinkedMatrix(getProject());
					if (data instanceof MolecularData)
						logln("Matrix " + data.getName() + ": " + getLineage(data, taxonNumber));
				}
			}
		}
		return true;
		
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Lineage of Top BLAST Match of Taxon";
	}
	public String getNameForMenuItem() {
		return "Lineage of Top BLAST Match of Taxon...";
	}
/*.................................................................................................................*/
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Gets the lineage of the top BLAST match the chosen taxon within the NCBI database." ;
	}

}

