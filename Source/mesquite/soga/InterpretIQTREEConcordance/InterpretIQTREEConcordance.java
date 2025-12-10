/* Mesquite (package mesquite.io).  Copyright 2000 and onward, D. Maddison and W. Maddison. 

Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.InterpretIQTREEConcordance;
/*~~  */

import mesquite.lib.CommandChecker;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.MesquiteProject;
import mesquite.lib.NameReference;
import mesquite.lib.SimpleNamesTaxonNamer;
import mesquite.lib.StringUtil;
import mesquite.lib.duties.FileInterpreterITree;
import mesquite.lib.duties.TaxaManager;
import mesquite.lib.duties.TreesManager;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.soga.lib.IQTREEUtils;


/* ============  a file interpreter for phylip trees ============*/

public class InterpretIQTREEConcordance extends FileInterpreterITree  {

	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;  
	}

	/*.................................................................................................................*/
	public String getName() {
		return "IQ-TREE .branch file (concordance factor analysis)";
	}
	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Imports concordance factor results." ;
	}
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public boolean isPrerelease(){
		return false;
	}
	/** Returns whether the module can read (import) files with data of class dataClass*/
	public boolean canImport(Class dataClass){
		return dataClass == null;
	}
	/** Returns whether the module can read (import) files */
	public boolean canImport(){
		return true;
	}
	/*........................../*.................................................................................................................*/
	public boolean canExportEver() {  
		return false;  //
	}


	public boolean exportFile(MesquiteFile file, String arguments) {
		return false;
	}
	/*.................................................................................................................*

	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	
	/*.................................................................................................................*/
	public void readTreeFile(MesquiteProject mf, MesquiteFile file, String arguments) {
		boolean enlargeTaxaBlock = false;
		Taxa taxa = getProject().chooseTaxa(containerOfModule(), "From what taxa are these trees composed?");
		if (taxa== null) {
			TaxaManager taxaTask = (TaxaManager)findElementManager(Taxa.class);
			if (taxaTask==null) 
				return;
			taxa = taxaTask.makeNewTaxaBlock("Taxa", 0, false);
			taxa.addToFile(file, getProject(), taxaTask);
			enlargeTaxaBlock = true;
		}
		incrementMenuResetSuppression();
		if (file.openReading()) {
			//SimpleNamesTaxonNamer taxonNamer = new SimpleNamesTaxonNamer();

			TreeVector trees = TreeUtil.readNewickTreeFile(file, null, taxa, enlargeTaxaBlock, null,arguments, "tree");
			if (trees != null) {
				trees.addToFile(file,mf,(TreesManager)findElementManager(TreeVector.class));
				String dir = file.getDirectoryName();
				String treeFileName = file.getFileName();
				String baseName = StringUtil.getAllButLastItem(treeFileName, ".");
				String statsFileName = baseName + ".stat";
				boolean success = false;
				if (MesquiteFile.fileExists(dir + statsFileName)) {
					MesquiteTree tree = (MesquiteTree)trees.getTree(0);
					String[][] table = MesquiteFile.getTabDelimitedTextFile(dir + statsFileName, false, true);
					if (table != null && table.length > 0){

						IQTREEUtils.applyStats(tree, tree.getRoot(), table);
						
						success = true;
					}
				}
				if (!success)
					alert("The .stat file was not found. In order to read the IQ-TREE concordance analysis output properly, please read in the .branch file, and make sure the corresponding .stat file is in the same directory with it.");
			}
			finishImport(null, file, false );
		}
		decrementMenuResetSuppression();
	}
	/*.................................................................................................................*/
	public void readFile(MesquiteProject mf, MesquiteFile file, String arguments) {
		readTreeFile( mf,  file,  arguments);
	}

	public void doCommandToNewTreeWindow(MesquiteModule treeWindowModule){
		treeWindowModule.doCommand("newWindowAssistant", "#ShowConcordanceFactorsIQTREE", CommandChecker.defaultChecker);
	}


}


