/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.lib;
/*~~  */

import java.util.*;

import mesquite.assoc.lib.TaxaAssociation;
import mesquite.lib.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.BasicTaxonNamer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.soga.ASTRALDocs.ASTRALDocs;

/* ======================================================================== */
public abstract class ASTRALFromGeneTrees extends TreeSearcher implements SpeciesTreeGeneTreeAnalysis {  
	protected ASTRALLiaison liaison;
	protected TaxonNamerByContaining namer;
	TreeSource treeSourceTask;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		treeSourceTask= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		if (treeSourceTask == null)
			return false;
		liaison = new ASTRALLiaison(this, getOfficialAppNameInAppInfo(), getProgramNameForDisplay(), multiThreaded());
		loadPreferences();
		namer = new TaxonNamerByContaining();
		namer.setUseT0(true);
		if (!MesquiteThread.isScripting()) {
			if (!liaison.queryOptions())
				return false;
		}
		return true;
	}
	public String getURLString(){
		return ASTRALLiaison.getDocsPath();
	}
	public String getASTRALVersion(){
		return liaison.getASTRALVersion();
	}

	public String purposeOfEmployee(MesquiteModule mb){
		if (mb == treeSourceTask)
			return "to supply gene trees for ASTRAL";
		return super.purposeOfEmployee(mb);
	}
	protected abstract String getOfficialAppNameInAppInfo();
	protected abstract String getProgramNameForDisplay();
	protected abstract String executionCommand(String ASTRALPath);
	protected abstract String executionArguments(String geneTreesPath, String outputPath);
	
	protected String getTreeString(MesquiteTree geneTree, Taxa speciesTaxa){
		return geneTree.writeTreeByT0Names(true) + ";";
	}
	protected abstract Taxa getGeneTaxa(Taxa speciesTaxa);
	protected void writeExtraFiles(String pathStart, Taxa speciesTaxa, Taxa geneTaxa){
	}

	public boolean isReconnectable(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean requestPrimaryChoice(){
		return false;  
	}
	public void employeeQuit(MesquiteModule m){
		iQuit();
	}
	/*.................................................................................................................*/
	/** Called to provoke any necessary initialization.  This helps prevent the module's intialization queries to the user from
   	happening at inopportune times (e.g., while a long chart calculation is in mid-progress)*/
	public boolean initialize(Taxa taxa){
		return true;
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if (liaison != null)
			liaison.processSingleXMLPreference(tag, content);


		super.processSingleXMLPreference(tag, content);
	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		return super.preparePreferencesForXML()+liaison.preparePreferencesForXML();
	}
	/*.................................................................................................................*/
	public void queryLocalOptions () {
		if (liaison.queryOptions())
			storePreferences();
	}
	/*.................................................................................................................*/
	protected boolean multiThreaded(){
		return true;
	}

	/*.................................................................................................................*/
	protected int getNumThreads(){
		if (liaison == null)
			return 1;
		return liaison.numThreads;
	}
	/*.................................................................................................................*/
   /** TreeBlockFillers should override this if they want special commands to be sent to a tree window if a tree window is created after they are used. */
 	 public String getExtraTreeWindowCommands (boolean finalTree, long treeBlockID){
  		String extras = super.getExtraTreeWindowCommands(finalTree, treeBlockID);
  		extras += "newAssistant  #ASTRALConcordanceDisplayer;";
 		
  		/*
  		extras += "getOwnerModule; tell it; ";
  		extras += "getEmployee #mesquite.trees.BranchPropertyDisplayControl.BranchPropertyDisplayControl; tell It;";
		extras += "showAssociate q1 2 true; setBooleans q1 2  false false false true false false false true; setNumbers q1 2  10 0 0 4 0 ?;";
		extras += "showAssociate q2 2 true; setBooleans q2 2  false false false true false false false true; setNumbers q2 2  10 0 0 4 0 ?;";
		extras += "showAssociate q3 2 true; setBooleans q3 2  false false false true false false false true; setNumbers q3 2  10 0 0 4 0 ?;";
  		extras += "endTell;";
		extras += "getTreeDrawCoordinator #mesquite.trees.BasicTreeDrawCoordinator.BasicTreeDrawCoordinator; tell It;";
  		extras +="getEmployee #mesquite.trees.BasicDrawTaxonNames.BasicDrawTaxonNames; tell It; toggleNodeLabels off; endTell;";
  		extras += "setTreeDrawer  #mesquite.trees.SquareLineTree.SquareLineTree; tell It; setEdgeWidth 6; endTell;";
 		extras += "endTell;";
  		extras += "endTell;";
  		extras += "newWindowAssistant  #mesquite.soga.ShowConcordanceFactorsASTRAL.ShowConcordanceFactorsASTRAL;";
  		*/

 		return extras;
	 }
	/*.................................................................................................................*/
 	public int fillTreeBlock(TreeVector treeList) {
		if (treeList==null)
			return ResultCodes.INPUT_NULL;
		Taxa speciesTaxa = treeList.getTaxa();
		Taxa geneTaxa = getGeneTaxa(speciesTaxa);
		treeSourceTask.setPreferredTaxa(geneTaxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(geneTaxa);
		if (numGTrees==0)
			return ResultCodes.INPUT_NULL;
		String rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*geneTaxa.getNumTaxa()*10);
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(geneTaxa, itr);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>2){
			outputBuffer.append(getTreeString(geneTree, speciesTaxa)); 
			outputBuffer.append(StringUtil.lineEnding());
			}
		}
		MesquiteFile.putFileContents(rootDir + unique+"genes.tre", outputBuffer,false);
		writeExtraFiles(rootDir + unique, speciesTaxa, geneTaxa);
		String scriptPath = rootDir + "astralScipt" + unique + ".bat";
		String outputPath = rootDir + unique + "output.tre";

		
		String script = ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		String command = executionCommand(liaison.getASTRALPath());
		String commandForAnnotation = executionCommand("") + executionArguments("", "");
		command += executionArguments(unique + "genes.tre", unique + "output.tre ");
		if (MesquiteTrunk.debugMode) System.err.println("@ASTRAL script: " + command);
		script +=  command + " 2> " +unique + "Astral.log" + "\n";
		MesquiteFile.putFileContents(scriptPath, script, false);
		logln("Sending gene trees to ASTRAL for analysis.");
		boolean success = ShellScriptUtil.shellScriptNoError ==ShellScriptUtil.executeAndWaitForShell(scriptPath);
		if (success){
			logln("ASTRAL finished; harvesting results.");
			if (!MesquiteFile.fileExists(outputPath) && !MesquiteTrunk.developmentMode) {
				showSupportDirectory();
				return ResultCodes.NOTHING_RETURNED;
			}
			MesquiteFile outputFile = new MesquiteFile();
			outputFile.setPath(outputPath);
			if (outputFile.openReading()) {
				TreeVector trees = TreeUtil.readNewickTreeFile(outputFile, null, speciesTaxa, true, true, null, "@newickDialect.ASTRAL", "ASTRAL");
				if (trees == null){
					outputFile.closeReading();
					showSupportDirectory();
					logln("No trees recovered from file " + outputFile);
					return ResultCodes.NOTHING_RETURNED;
				}
				for (int itr = 0; itr<trees.size(); itr++) {
						MesquiteTree tree = (MesquiteTree)trees.elementAt(itr);
						liaison.adjustASTRALAssociated(tree);
						if (!StringUtil.blank(liaison.getASTRALVersion()))
							tree.attach(new MesquiteString("ASTRALVersion", liaison.getASTRALVersion()));
						treeList.addElement(tree, false);
					}
				outputFile.closeReading();
			}
			else
				showSupportDirectory();
			
			logln("ASTRAL results harvested.");

			if (!MesquiteTrunk.developmentMode)
				deleteSupportDirectory(); 
		}
		else
			showSupportDirectory();
	//	showSupportDirectory();

		treeList.setName("Trees from " + getProgramNameForDisplay());
		treeList.setAnnotation ("Using " + liaison.getASTRALVersion() + "\nParameters: " + commandForAnnotation + "\nLocation of ASTRAL: " + liaison.getASTRALPath() , false);
		return ResultCodes.NO_ERROR;
	}
	/*.................................................................................................................*/
	
	/*.................................................................................................................*/
	public boolean hasLimitedTrees(Taxa taxa){
		return true;
	}
	/*.................................................................................................................*/
	public String getName() {
		return getProgramNameForDisplay() + " Tree from Gene Trees";
	}
	public String getNameForMenuItem() {
		return getProgramNameForDisplay() + " Tree from Gene Trees...";
	}
	/*.................................................................................................................*/
	public String getExplanation() {
		return "Supplies species tree from " + getProgramNameForDisplay() + " obtained from available gene trees.";
	}

	public boolean isPrerelease(){
		return true;
	}
	/*.................................................................................................................*/
	public boolean showCitation(){
		return true;
	}

	public Class getCharacterClass() {
		return null;
	}

}



