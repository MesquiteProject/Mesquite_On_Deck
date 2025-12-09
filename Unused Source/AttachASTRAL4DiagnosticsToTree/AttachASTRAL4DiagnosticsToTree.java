/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.AttachASTRAL4DiagnosticsToTree;
/*~~  */

import java.util.*;

import java.awt.*;
import java.awt.event.KeyEvent;

import mesquite.lib.*;
import mesquite.lib.characters.*;
import mesquite.lib.duties.*;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.AdjustableTree;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayDrawnExtra;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeUtil;
import mesquite.lib.tree.TreeVector;
import mesquite.pairwise.lib.*;
import mesquite.soga.lib.ASTRALLiaison;

/* ======================================================================== */
public class AttachASTRAL4DiagnosticsToTree extends TreeAlterer {
	/*.................................................................................................................*/
	public boolean loadModule() {
		return false;  //not working because tree comes back with different rooting
	}
	ASTRALLiaison liaison;
	TreeSource treeSourceTask;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		treeSourceTask= (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		if (treeSourceTask == null)
			return false;
		liaison = new ASTRALLiaison(this, "ASTRAL4", "ASTRAL-IV");
		loadPreferences();
		if (!MesquiteThread.isScripting()) {
			if (!liaison.queryOptions())
				return false;
		}
		addMenuItem("Close ASTRAL diagnostics", makeCommand("close",  this));
	return true;
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Attach ASTRAL-IV Diagnostics";
	}
	/*.................................................................................................................*
	public String getName() {
		return "ASTRAL-IV Diagnostics";
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Gives ASTRAL-IV diagnostics based on stored gene trees." ;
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
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("requireCalculate"); 
		temp.addLine("calculate");
		return temp;
	}
	MesquiteInteger pos = new MesquiteInteger();
	boolean requireCalculate = false;
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Turn off astral diagnostics", null, commandName, "close")) {
			iQuit();
			resetContainingMenuBar();
		}
		return null;
	}


	public boolean transformTree(AdjustableTree aTree, MesquiteString resultString, boolean notify){
		Taxa taxa = aTree.getTaxa();
		if (!(aTree instanceof MesquiteTree))
			return false;
		MesquiteTree tree = (MesquiteTree)aTree;
		treeSourceTask.setPreferredTaxa(taxa);
		int numGTrees = treeSourceTask.getNumberOfTrees(taxa);
		if (numGTrees==0)
			return false;
		String rootDir = createSupportDirectory() + MesquiteFile.fileSeparator;  
		String unique = MesquiteFile.massageStringToFilePathSafe(MesquiteTrunk.getUniqueIDBase() + Math.abs((new Random(System.currentTimeMillis())).nextInt()));

		MesquiteStringBuffer outputBuffer = new MesquiteStringBuffer(numGTrees*taxa.getNumTaxa()*10);
		for (int itr = 0; itr<numGTrees; itr++) {
			MesquiteTree geneTree = (MesquiteTree)treeSourceTask.getTree(taxa, itr);
			outputBuffer.append(geneTree.writeTreeByT0Names(true)); 
			outputBuffer.append(StringUtil.lineEnding());
		}
		MesquiteFile.putFileContents(rootDir + unique+"genes.tre", outputBuffer,false);
		MesquiteTree speciesTree = tree.cloneTree();
		speciesTree.deassignAssociated();
		speciesTree.removeAllInternalNodeLabels(speciesTree.getRoot());
		
		//Debugg.println if name as _ or other special, gets quoted, therefore ASTRAL fails. need to use t0!!!!!!!
		MesquiteFile.putFileContents(rootDir + unique+"species.tre", speciesTree.writeTreeByT0Names(true),false);

		String scriptPath = rootDir + "astralScipt" + unique + ".bat";
		String outputPath = rootDir + unique + "output.tre";


		String script = ShellScriptUtil.getChangeDirectoryCommand(rootDir) + "\n";
		//	if (liaison.usingASTRAL_III())
		script += StringUtil.protectFilePath(liaison.getASTRALPath()) + " -u 2  -i " + unique + "genes.tre  -c " + unique+"species.tre -t " + liaison.numThreads + " -o " + unique + "output.tre 2> " + unique + "Astral.log";
		//	else 
		//		script += StringUtil.protectFilePath(liaison.getASTRALPath()) + " -C -c " + unique+"species.tre" + "  -s 0 -u 2 -o " + unique + "output.tre  " + unique + "genes.tre 2> " + unique + "Astral.log";
		MesquiteFile.putFileContents(scriptPath, script, false);
		System.err.println("About to send gene trees to ASTRAL IV");
		boolean success = ShellScriptUtil.shellScriptNoError ==ShellScriptUtil.executeAndWaitForShell(scriptPath);
		NameReference 	q1Ref = NameReference.getNameReference("q1");
		NameReference 	q2Ref = NameReference.getNameReference("q2");
		NameReference 	q3Ref = NameReference.getNameReference("q3");
		NameReference 	colorRGBNameRef = NameReference.getNameReference("!color");
		NameReference 	palenessRef = NameReference.getNameReference("drawPale");
		if (success){
			if (!MesquiteFile.fileExists(outputPath)) {
				//deleteSupportDirectory(); //Debugg.print
				System.err.println("No results recovered from from ASTRAL IV ");
				MesquiteFile.showDirectory(rootDir);
				
				return false;
			}
			System.err.println("Results recovered from ASTRAL IV");
			MesquiteFile outputFile = new MesquiteFile();
			outputFile.setPath(outputPath);
			if (outputFile.openReading()) {
				TreeVector trees = TreeUtil.readNewickTreeFile(outputFile, null, taxa, true, true, null, "@newickDialect.ASTRAL", "ASTRAL");
				if (trees != null) {
					for (int itr = 0; itr<trees.size(); itr++) {
						MesquiteTree treeO = (MesquiteTree)trees.elementAt(itr);
						treeO =	liaison.moveASTRALSupportToAssociated(treeO);
						//Debugg.println("===============incoming======================\n" + treeO.writeTreeSimpleByNames());
						
						//Debugg.println: NOTE: if tree differs in topology
						if (treeO.equalsTopology(tree, false)) {
							tree.transferAssociated(treeO, Associable.DOUBLES, q1Ref);
							tree.transferAssociated(treeO, Associable.DOUBLES, q2Ref);
							tree.transferAssociated(treeO, Associable.DOUBLES, q3Ref);
							tree.transferAssociated(treeO, Associable.STRINGS, colorRGBNameRef);
							tree.transferAssociated(treeO, Associable.DOUBLES, palenessRef);
					}
						else {
							System.err.println("@ returned tree differs in topology!");
						}
						//	Debugg.println("===============current======================\n" + tree.writeTreeSimpleByNames());
						/*	MesquiteTree tree = (MesquiteTree)trees.elementAt(itr);
						tree = liaison.extractASTRALInfo((MesquiteTree)tree);
						treeList.addElement(tree, false);*/
					}
				}
				outputFile.closeReading();
			}
			if (notify)
				tree.notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		}
		else 
			MesquiteMessage.warnUser("ASTRAL communication didn't work!");
		
		if (! MesquiteTrunk.developmentMode)
			deleteSupportDirectory(); //Debugg.print
		return success;
	/*	if (false) {
			MesquiteModule mb = findEmployerWithDuty(TreeWindowMaker.class);
		if (mb != null) {
	  		String commands = "getEmployee #mesquite.ornamental.DrawTree---DONTUSETHIS---AssocDoubles.DrawTree---DONTUSETHIS---AssocDoubles; tell It; setOn on; toggleShow q1; toggleShow q2; toggleShow q3; endTell; ";
			Puppeteer p = new Puppeteer(this);
			MesquiteInteger pos = new MesquiteInteger(0);

			pos.setValue(0);
			CommandRecord cRecord = new CommandRecord(true);
			CommandRecord prevR = MesquiteThread.getCurrentCommandRecord();
			MesquiteThread.setCurrentCommandRecord(cRecord);
			
			p.execute(mb, commands, pos, "", false);
			MesquiteThread.setCurrentCommandRecord(prevR);
		}
		}
*/	}
	/*.................................................................................................................*/
	
	/*.................................................................................................................*/
	public void endJob() {
		super.endJob();
	}
	public boolean isPrerelease(){
		return true;
	} 
	/*.................................................................................................................*/
	public boolean showCitation(){
		return true;
	}

}





