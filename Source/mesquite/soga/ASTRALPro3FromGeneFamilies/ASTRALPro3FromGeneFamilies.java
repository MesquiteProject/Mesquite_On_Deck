/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.ASTRALPro3FromGeneFamilies;
/*~~  */

import java.util.*;

import java.awt.*;
import java.awt.image.ImageObserver;

import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.tree.MesquiteTree;
import mesquite.soga.SpeciesTreeGeneTreeSearcher.SpeciesTreeGeneTreeSearcher;
import mesquite.soga.lib.ASTRALFromGeneTrees;
import mesquite.soga.lib.ASTRALLiaison;
import mesquite.soga.lib.SpeciesTreeGeneTreeAnalysis;
import mesquite.assoc.lib.AssociationSource;
import mesquite.assoc.lib.AssociationsManager;
import mesquite.assoc.lib.TaxaAssociation;
import mesquite.distance.lib.*;
import mesquite.externalCommunication.lib.AppChooser;

/* ======================================================================== */
public class ASTRALPro3FromGeneFamilies extends ASTRALFromGeneTrees {  
	AssociationSource assocSource;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		assocSource = (AssociationSource)hireEmployee(AssociationSource.class, "Source of association");
		if (assocSource == null) {
			MesquiteTrunk.mesquiteTrunk.alert("An association between two taxa blocks, one for species and one for gene copies, is required. None was found") ;
			return false;
		}
		if (assocSource.isDoomed()) {
			MesquiteTrunk.mesquiteTrunk.alert("An association between two taxa blocks, one for species and one for gene copies, is required. None was found") ;
			return false;
		}			
		return super.startJob(arguments, condition, hiredByName);
	}

	protected  String getOfficialAppNameInAppInfo() {
		return "ASTRAL-Pro3";
	}
	protected  String getProgramNameForDisplay() {
		return "ASTRAL-Pro3";
	}
	/*.................................................................................................................*/
	public String getName() {
		return getProgramNameForDisplay() + " Tree from Gene Families";
	}
	public String getNameForMenuItem() {
		return getProgramNameForDisplay() + " Tree from Gene Families...";
	}
	/*.................................................................................................................*/
	protected String executionCommand(String ASTRALPath) {
		String command = StringUtil.protectFilePath(ASTRALPath);
		return command;
	}
	protected String executionArguments(String geneTreesPath, String outputPath) {
		String command = "  -i " + geneTreesPath + " -a " + assocPath + " -t " + getNumThreads() + " -o " + outputPath;
		return command;
	}

	protected String getTreeString(MesquiteTree geneTree){
		return geneTree.writeTreeByT0Names(true);
	}
	protected Taxa getGeneTaxa(Taxa speciesTaxa){
		TaxaAssociation assoc = assocSource.getCurrentAssociation(speciesTaxa);
		if (assoc == null){
			alert("For ASTRAL-Pro3 to work, there must be two levels of taxa, species and gene copies, and a Taxa Association block linking them");
		}
		Taxa taxa = assoc.getOtherTaxa(speciesTaxa);
		return taxa;
	}
	
	String assocPath = "";
	protected void writeExtraFiles(String pathStart, Taxa speciesTaxa, Taxa geneTaxa){
		String assocS = "";
		TaxaAssociation assoc = assocSource.getCurrentAssociation(speciesTaxa);
	
		for (int iS = 0; iS<speciesTaxa.getNumTaxa(); iS++){
			Taxon[] gTs = assoc.getAssociates(speciesTaxa.getTaxon(iS));
			if (gTs != null)
				for (int iG = 0; iG < gTs.length; iG++)
					assocS += "t" + gTs[iG].getNumber() + "\tt" + iS + "\n"; //not using t0 t1 etc for returned tree
		}
		assocPath = pathStart +"assoc.txt"; // a bit dicey this! (in terms of reentrancy
		MesquiteFile.putFileContents(assocPath, assocS,false);

	}

}


