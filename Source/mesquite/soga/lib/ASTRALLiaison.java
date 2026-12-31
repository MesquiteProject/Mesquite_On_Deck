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



import java.awt.*;
import java.awt.event.TextEvent;
import java.awt.event.TextListener;

import javax.swing.JLabel;

import mesquite.lib.*;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.SingleLineTextField;
import mesquite.soga.ASTRALDocs.ASTRALDocs;
import mesquite.externalCommunication.lib.AppChooser;

/* ======================================================================== */
public class ASTRALLiaison implements TextListener, Commandable {  
	boolean useBuiltInIfAvailable = false;
	String builtinVersion;
	String astralPath = ""; 
	String alternativeManualPath ="";
	MesquiteModule ownerModule;
	boolean multiThreaded = false;
	String versionCodeName;
	String versionPublicName;
	public int numThreads = 1;
	public static NameReference q1NR =  NameReference.getNameReference("q1");
	public static NameReference q2NR = NameReference.getNameReference("q2");
	public static NameReference q3NR = NameReference.getNameReference("q3");
	public static NameReference f1NR =  NameReference.getNameReference("f1");
	public static NameReference f2NR = NameReference.getNameReference("f2");
	public static NameReference f3NR = NameReference.getNameReference("f3");
	public static NameReference pp1NR =  NameReference.getNameReference("pp1");
	public static NameReference pp2NR = NameReference.getNameReference("pp2");
	public static NameReference pp3NR = NameReference.getNameReference("pp3");

	public ASTRALLiaison(MesquiteModule ownerModule, String versionCodeName, String versionPublicName, boolean multiThreaded) {
		this.ownerModule = ownerModule;
		this.versionCodeName = versionCodeName;
		this.versionPublicName = versionPublicName;
		this.multiThreaded = multiThreaded;
		ownerModule.addMenuItem("ASTRAL Options...", new MesquiteCommand("queryOptions", this));
	}

	public static String getDocsPath(){
		String URLString = null;
		MesquiteModuleInfo mmi = MesquiteTrunk.mesquiteModulesInfoVector.findModule(ASTRALDocs.class);
		if (mmi != null)
			URLString = mmi.getURLString();
		return URLString;
	}
	public String getASTRALPath() {
		return astralPath;
	}
	
	/*.................................................................................................................*/

	public String getASTRALVersion(){
		if (StringUtil.blank(builtinVersion))
			return versionPublicName;
		return versionPublicName + " " + builtinVersion;
	}
	/*.................................................................................................................*/
	public Snapshot getSnapshot(MesquiteFile file) { 
		Snapshot temp = new Snapshot();
		return temp;
	}
	
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Sets options", "", commandName, "queryOptions")) {
			if (queryOptions()) {
			}
		}
		return null;
	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("alternativeManualPath".equalsIgnoreCase(tag)) 
			alternativeManualPath = content;
		else if ("useBuiltInIfAvailable".equalsIgnoreCase(tag)) 
			useBuiltInIfAvailable = MesquiteBoolean.fromTrueFalseString(content);
		else if ("astralPath".equalsIgnoreCase(tag)) 
			astralPath =content;
		else if ("numThreads".equalsIgnoreCase(tag)) 
			numThreads = MesquiteInteger.fromString(content);

	}
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "START", "word");  
		if (!StringUtil.blank(alternativeManualPath))
			StringUtil.appendXMLTag(buffer, 2, "alternativeManualPath", alternativeManualPath);  
		if (!StringUtil.blank(astralPath))
			StringUtil.appendXMLTag(buffer, 2, "astralPath", astralPath);  
		StringUtil.appendXMLTag(buffer, 2, "useBuiltInIfAvailable", useBuiltInIfAvailable);  
		if (multiThreaded)
			StringUtil.appendXMLTag(buffer, 2, "numThreads", numThreads);  
		StringUtil.appendXMLTag(buffer, 2, "END", "word");  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void queryLocalOptions () {
		if (queryOptions())
			ownerModule.storePreferences();
	}
	/*.................................................................................................................*/
	SingleLineTextField programPathField =  null;
	SingleLineTextField manualOptionsField =  null;
	IntegerField threadsField;
	Object argumentsLabel;
	Checkbox ua3 = null;
	public boolean queryOptions() {
		if (!ownerModule.okToInteractWithUser(ownerModule.CAN_PROCEED_ANYWAY, "Querying Options")) 
			return true;
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(ownerModule.containerOfModule(),  "Options for " + versionPublicName,buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()


		AppChooser appChooser = new AppChooser(versionCodeName, versionPublicName, useBuiltInIfAvailable, alternativeManualPath);
		appChooser.addToDialog(dialog);
		String URLString = getDocsPath();
		if (!StringUtil.blank(URLString)){
			dialog.addLabel("Please see link below for ASTRAL details");
			dialog.setHelpURL(URLString);
	}
		
		if (multiThreaded) {
			dialog.addBlankLine();
			dialog.addHorizontalLine(1);
			threadsField = dialog.addIntegerField("Number of threads:", numThreads, 4);
			TextField threadsText = threadsField.getTextField();
			threadsText.addTextListener(this);
		}
	
		if (ownerModule instanceof ASTRALFromGeneTrees){
			dialog.addBlankLine();
			dialog.addHorizontalLine(1);
			argumentsLabel = dialog.addLargeOrSmallTextLabel("Arguments: " + ((ASTRALFromGeneTrees) ownerModule).executionArguments("[input_file]", "[output_file]"));
		}
		dialog.addBlankLine();

		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			astralPath = appChooser.getPathToUse();
			alternativeManualPath = appChooser.getManualPath(); //for preference writing
			useBuiltInIfAvailable = appChooser.useBuiltInExecutable(); //for preference writing
			builtinVersion = appChooser.getVersion(); //for informing user; only if built-in
			if (multiThreaded)
				numThreads = threadsField.getValue();
			ownerModule.storePreferences();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public void textValueChanged(TextEvent e) {
		/*TextField threadsText = threadsField.getTextField();
		String s = "Arguments: " + ((ASTRALFromGeneTrees) ownerModule).executionArguments("[input_file]", "[output_file]");
		Debugg.errln(" " + threadsText.getText());
		if (argumentsLabel instanceof JLabel){
			((J
		}*/
	}

/*.................................................................................................................*
 	 public String getCommandToShowASTRALDiagnostics (){
  		String extras = "";
  		extras += "getOwnerModule; tell it; ";
  		extras += "getEmployee #mesquite.ornamental.DrawTreeAssocDoubles.DrawTreeAssocDoubles; tell It; setOn on; toggleShow q1; toggleShow q2; toggleShow q3; endTell; ";
  		extras += "getTreeDrawCoordinator #mesquite.trees.BasicTreeDrawCoordinator.BasicTreeDrawCoordinator; tell It;";
  		extras +="getEmployee #mesquite.trees.BasicDrawTaxonNames.BasicDrawTaxonNames; tell It; toggleNodeLabels off; endTell;";
  		extras += "setTreeDrawer  #mesquite.trees.SquareLineTree.SquareLineTree; tell It; setEdgeWidth 6; endTell;";
 		extras += "endTell;";
  		extras += "endTell;";
 		return extras;
	 }

	/*.................................................................................................................*/
	/*NameReference widthNameReference = NameReference.getNameReference("width");  //instead, possibly use drawWMult
	NameReference 	q1Ref = NameReference.getNameReference("q1");
	NameReference 	q2Ref = NameReference.getNameReference("q2");
	NameReference 	q3Ref = NameReference.getNameReference("q3");
	NameReference 	colorRGBNameRef = NameReference.getNameReference("!color"); */
	Parser parser = new Parser();
	MesquiteInteger pos = new MesquiteInteger(0);

	double getParameter(String s, String tag) {
		parser.setAllowComments(false);
		parser.setString(s);
		String token = parser.getFirstToken(); // [
		token = parser.getNextToken();  // param name
		while (!StringUtil.blank(token)) {
			if (tag.equalsIgnoreCase(token)) {
				parser.getNextToken(); // =
				return MesquiteDouble.fromString(parser); // value of parameter
			}
			parser.getNextToken(); // =
			parser.getNextToken(); // value
			parser.getNextToken(); // ,
			token = parser.getNextToken(); // ,
		}
		return MesquiteDouble.unassigned;
	}
	/*
	void  captureASTRALSupportAtNode(MesquiteTree tree, int node) {
		if (tree.nodeIsInternal(node)) {
			String label = tree.getNodeLabel(node);
			double q1= tree.getAssociatedDouble(q1Ref, node);
			double q2= tree.getAssociatedDouble(q2Ref, node);
			double q3= tree.getAssociatedDouble(q3Ref, node);
			if (MesquiteDouble.isCombinable(q1)){
				double R = 2.0; //imbalance factor of q2, q3 to deserve colour
				//NOTE: Details here are temporary! Set green/blue/black, but then e.g. brDrWdMult for branch draw with multiplier, and drawPale to brighten the base colour
				double secondary = q2;
				if (q3>q2)
					secondary = q3;
				long colorNum =0;
				String colorRGB =null;
				if (q2>q1 || q3>q1) {
					colorNum = 5;  
					colorRGB = "#c80546";  //red
				}
				else if (q2>q3*R && q2>=0.15) {
					colorNum = 11;  
					colorRGB = "#00c832";  //green
				}
				else	if (q3 > q2*R && q3 >=0.15) {
					colorNum = 14; // blue
					colorRGB = "#0000ff";
				}
				double palenessMultiplier = (q1-secondary)+0.1;
				if (q2>q1 || q3>q1) {
					if (q2>q3)
						palenessMultiplier = (q2-q1)+0.2;
					else 
						palenessMultiplier = (q3-q1)+0.2;
				}
				if (palenessMultiplier>1.0)
					palenessMultiplier=1.0;
				tree.setAssociatedDouble(palenessRef, node, palenessMultiplier);
				tree.setAssociatedString(colorRGBNameRef, node, colorRGB);
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			captureASTRALSupportAtNode(tree, d);
	}
	 */
	static void setDoublesNotBetween(MesquiteTree tree, NameReference nr){
		DoubleArray d = tree.getAssociatedDoubles(nr);
		if (d != null){ 
			d.setBetweenness(false);
		}
	}
	public static void adjustASTRALAssociated(MesquiteTree tree) {
		setDoublesNotBetween(tree, q1NR);
		setDoublesNotBetween(tree, q2NR);
		setDoublesNotBetween(tree, q3NR);
		setDoublesNotBetween(tree, pp1NR);
		setDoublesNotBetween(tree, pp2NR);
		setDoublesNotBetween(tree, pp3NR);
		setDoublesNotBetween(tree, f1NR);
		setDoublesNotBetween(tree, f2NR);
		setDoublesNotBetween(tree, f3NR);
		tree.stampRootIfNodeOrientedProperties();
	}
	public static boolean anyASTRALInfo(MesquiteTree tree) {
		if (tree == null)
			return false;
		if (tree.getAssociatedDoubles(q1NR) != null)
			return true;
		if (tree.getAssociatedDoubles(q2NR) != null)
			return true;
		if (tree.getAssociatedDoubles(q3NR) != null)
			return true;
		if (tree.getAssociatedDoubles(pp1NR) != null)
			return true;
		if (tree.getAssociatedDoubles(pp2NR) != null)
			return true;
		if (tree.getAssociatedDoubles(pp3NR) != null)
			return true;
		if (tree.getAssociatedDoubles(f1NR) != null)
			return true;
		if (tree.getAssociatedDoubles(f2NR) != null)
			return true;
		if (tree.getAssociatedDoubles(f3NR) != null)
			return true;
		return false;
	}

	public static boolean anyUpsideDown(MesquiteTree tree) {
		if (tree == null)
			return false;
		if (tree.hasTreeBeenRerootedSinceStamped())
			return true;
		if (tree.isPropertyUpsideDown(q1NR))
			return true;
		if (tree.isPropertyUpsideDown(q2NR))
			return true;
		if (tree.isPropertyUpsideDown(q3NR))
			return true;
		if (tree.isPropertyUpsideDown(pp1NR))
			return true;
		if (tree.isPropertyUpsideDown(pp2NR))
			return true;
		if (tree.isPropertyUpsideDown(pp3NR))
			return true;
		if (tree.isPropertyUpsideDown(f1NR))
			return true;
		if (tree.isPropertyUpsideDown(f2NR))
			return true;
		if (tree.isPropertyUpsideDown(f3NR))
			return true;
		return false;
	}


}


