/* Mesquite source code.  Copyright 1997 and onward, W. Maddison and D. Maddison. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.soga.Thicket;
/*~~  */

import java.awt.AlphaComposite;
import java.awt.Checkbox;
import java.awt.Choice;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Label;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.Vector;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;
import java.awt.GraphicsConfiguration;

import mesquite.gtreeAssess.lib.TreeFlagger;
import mesquite.lib.*;
import mesquite.lib.duties.TreeDisplayAssistantA;
import mesquite.lib.duties.TreeSource;
import mesquite.lib.duties.TreeSourceDefinite;
import mesquite.lib.duties.TreeVectorHolder;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.*;
import mesquite.lib.ui.AlertDialog;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.DoubleField;
import mesquite.lib.ui.ExtensibleDialog;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquiteMenuItemSpec;
import mesquite.lib.ui.MesquitePopup;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MesquiteWindow;
import mesquite.lib.ui.QueryDialogs;
import mesquite.lib.ui.RadioButtons;
import mesquite.lib.ui.RepaintListener;
import mesquite.soga.ArcToolManager.ArcToolManager;
import mesquite.soga.lib.AdjustTreeToMatchTree;
import mesquite.soga.lib.ArcToolsClient;
import mesquite.soga.lib.ArcUtils;
import mesquite.soga.lib.ThicketRenderingPackage;
import mesquite.soga.lib.TreeClumper;
import mesquite.soga.lib.TreeClumps;
import mesquite.soga.lib.RerootTreeToMatchTree;
import mesquite.soga.lib.SogaLegend;
import mesquite.soga.lib.SogaUtil;

/* ======================================================================== */
public class Thicket extends TreeDisplayAssistantA { //SHOULD BE ONE TREE ONLY
	ThicketExtra thicketExtra;
	//	AdjustTreeToMatchTree rotateTask;
	private TreeSource extraTreeSource;
	MesquiteMenuItemSpec nextTreeMMS, prevTreeMMS;
	MesquiteMenuItemSpec nextClumpMMS, prevClumpMMS;
	int lineStyle = 0; //0 automatic, 1 curved, 2 straight
	boolean showOnTop = false;  //disabled as can't be turned on
	double proximityEmphasis = 2.0;
	boolean hideUnhighlighted = false;
	//boolean showSisterhoodSpots = true;
	int whichColorNeutral = 2;
	int whichColorAncestry = 14;
	int whichColorSister = 16;
	int whichColorAltSister = 7;

	TreeClumper treeClumper;
	MesquiteMenuItemSpec showClumpsMenuItem, showAllTreesMenuItem, showSisterhoodSpotsMenuItem, clumpMethodMenuItem;
	MesquiteBoolean showClumps, showSisterhoodSpots;
	//boolean reselectWithChangeInYellow = false;
	//int selectionCriterion = -1;

	// ##########  Control over recalculation and repainting #############
	boolean suppressed = false;
	boolean fileReadFinished = true;
	boolean userStarting = false;

	MesquiteBoolean calculateAutomatically = new MesquiteBoolean(true); //always true for now
	boolean redrawAutomatically = true; //always true for now
	boolean renderOffscreen = true;//always true for now

	int numThreads = 2;
	MesquiteCommand redrawCommand;
	// #####################################################

	/* TO DO:
	 * CALCULATIONS
	 * calculations option dialog
	 * live updating
	 * parallelization (# threads)
	 * hiring menu for rerooter, etc
	 * allow menu items for employees
	 * snapshot of rerooter, etc.
	 * parallelization
	 * DISPLAY
	 * display options:
	 * use "gene" tree branch lengths
	 * darkness, width, etc.
	 * options for tree muting
	 * adjust floating above branch so as not to leave artifact spur?
	 * */
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		showClumps = new MesquiteBoolean(false);
		showSisterhoodSpots = new MesquiteBoolean(true);
		loadPreferences();
		extraTreeSource = (TreeSource)hireNamedEmployee(TreeSource.class, "#StoredTrees");
		//	rerootTask = (AdjustTreeToMatchTree)hireNamedEmployee(RerootTreeToMatchTree.class, "#RerootToMatchTPCSS");
		//rotateTask = (AdjustTreeToMatchTree)hireNamedEmployee(AdjustTreeToMatchTree.class, "#SimpleTreeRotateToMatch");
		if (extraTreeSource == null)
			return sorry("Thicket could not start because needed modules weren't found.");
		if (!MesquiteThread.isScripting()){
			if (!queryDisplay(true))
				return false;
		}
		if (MesquiteThread.isScripting()){
			suppressed = true;
			fileReadFinished = false;
		}
		else
			userStarting = true;
		makeMenu("Thicket");
		MesquiteMenuItemSpec mmis = addMenuItem("Calculate & Draw", new MesquiteCommand("calculate", this)); 
		addMenuItem("Documentation...", new MesquiteCommand("explain", this));
		mmis.setShortcut(KeyEvent.VK_R); // all
		mmis.setShortcutNeedsShift(true);
		redrawCommand = makeCommand("redraw",  this);
		mmis = addMenuItem( "Redraw Thicket", redrawCommand);
		mmis.setShortcut(KeyEvent.VK_D); // all
		mmis.setShortcutNeedsShift(true);
		addMenuSeparator( );
		addMenuItem( "Close Thicket", makeCommand("closeThicket",  this));
		addMenuSeparator( );
		//addMenuItem("Select Trees/Matrices with Yellow in Sister to Blue...", new MesquiteCommand("querySelectOrGroup", this));
		addMenuItem("Display Options...", new MesquiteCommand("queryDisplay", this));
		showSisterhoodSpotsMenuItem = addCheckMenuItem(null, "Show Sisterhood Frequency Spots", makeCommand("showSisterhoodSpots", this), showSisterhoodSpots);
		//& addMenuItem("Calculation efficiency...", new MesquiteCommand("queryEfficiency", this));
		addMenuItem("Number of parallel calculations threads...", new MesquiteCommand("queryEfficiency", this));
		addMenuSeparator( );
		showClumpsMenuItem = addCheckMenuItem(null, "Show Separate Tree Clumps", makeCommand("showClumps", this), showClumps);
		clumpMethodMenuItem = addMenuItem(null, "Method to Divide Trees into Clumps...", makeCommand("treeClumper", this));
		clumpMethodMenuItem.setEnabled(false);
		nextClumpMMS = addMenuItem("Next Clump", new MesquiteCommand("nextClump", this));
		nextClumpMMS.setShortcut(KeyEvent.VK_RIGHT); // right
		//nextClumpMMS.setShortcutNeedsShift(true);
		prevClumpMMS = addMenuItem("Previous Clump", new MesquiteCommand("prevClump", this));
		prevClumpMMS.setShortcut(KeyEvent.VK_LEFT); // left
		//prevClumpMMS.setShortcutNeedsShift(true);
		addMenuSeparator( );
		nextTreeMMS = addMenuItem("Show Individual Trees", new MesquiteCommand("nextTree", this));
		nextTreeMMS.setShortcut(KeyEvent.VK_CLOSE_BRACKET); // right
		prevTreeMMS = addMenuItem("Previous Tree", new MesquiteCommand("prevTree", this));
		prevTreeMMS.setShortcut(KeyEvent.VK_OPEN_BRACKET); // left
		showAllTreesMenuItem = addMenuItem("Show All Trees", new MesquiteCommand("showAll", this)); //###### MUST ALSO show all
		showAllTreesMenuItem.setShortcut(KeyEvent.VK_A); // all
		showAllTreesMenuItem.setShortcutNeedsShift(true);
		addMenuSeparator( );
		return true;
	} 

	/*.................................................................................................................*/
	public String getName() {
		return "Thicket";
	}

	/*.................................................................................................................*/
	/** returns an explanation of what the module does.*/
	public String getExplanation() {
		return "Shows thicket of trees (e.g., of gene trees) with the tree." ;
	}
	/*.................................................................................................................*/

	public boolean queryDisplay(boolean startup){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Thicket display",buttonPressed); 
		IntegerField threadsField = null;
		Checkbox[] cbr = null;
	//	if (startup){
			dialog.addLargeOrSmallTextLabel("Thicket shows the diversity of trees in a tree block by overlaying them on top of one another. See link below for documentation."
					+"\n\nUse Blue Ancestry Tool to designate taxa for whom to highlight ancestry and sister lineages."
					+" Use Yellow Sister Tool to mark taxa to distinguish when in sister group to blue taxa.");
			//& cbr = dialog.addCheckboxRow( new String[] {"Recalculate automatically", "Redraw automatically", "Render offscreen"},  new boolean[] {calculateAutomatically.getValue(), redrawAutomatically, renderOffscreen});
			//& threadsField = dialog.addIntegerField("If rendered offscreen, number of parallel calculations (threads)", numThreads, 4, 1, 256);

			//dialog.addHorizontalLine(1);
	//	}
		dialog.setHelpURL(null, getPath() + "index.html");

		/*
		(Checkbox onTopCB = dialog.addCheckBox("Layer over primary tree", showOnTop);
		DoubleField proxEmphDF = dialog.addDoubleField("Proximity emphasis (default 2.0)", proximityEmphasis, 4, 0.01, 10);
		dialog.addHorizontalLine(1);
		*/
		dialog.addLabel("Line style:", Label.LEFT);
		RadioButtons rb = dialog.addRadioButtons(new String[] { "Choose line style automatically", "Use curved lines (best if branch lengths)", "Use straight lines" }, lineStyle);
		dialog.addHorizontalLine(1);
		String[] colorNames = ColorDistribution.standardColorNames.getStrings();
		//gray 2, lightGray 3, 14 blue , 16 magenta
		dialog.addLabel("Color:", Label.LEFT);
		Choice colorsNeutral = dialog.addPopUpMenu("                 of neutral lineages", colorNames, whichColorNeutral);
		Choice colorAncestral = dialog.addPopUpMenu("             of ancestral lineages", colorNames, whichColorAncestry);
		Choice colorsSister = dialog.addPopUpMenu("             of sister to ancestral", colorNames, whichColorSister);
		Choice colorsAltSister = dialog.addPopUpMenu("of marked sister to ancestral", colorNames, whichColorAltSister);
		dialog.addLabel("(Defaults: Gray, Blue, Magenta, Yellow)", Label.RIGHT);
		dialog.addBlankLine();
		dialog.addHorizontalLine(1);
		dialog.addLabel("If there are taxa marked blue to follow ancestry:", Label.LEFT);
		Checkbox[] highlightCBs = dialog.addCheckboxRow( new String[] {"Show spots for sisterhood frequency", "Hide neutral lineages"}, 
				new boolean[] {showSisterhoodSpots.getValue(), hideUnhighlighted});

		dialog.addHorizontalLine(1);
		if (startup){
			threadsField = dialog.addIntegerField("Number of parallel calculations (threads)", numThreads, 4, 1, 256);

			dialog.addHorizontalLine(1);
		}

		dialog.addBlankLine();
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			lineStyle = rb.getValue();
			//proximityEmphasis = proxEmphDF.getValue();
			hideUnhighlighted = highlightCBs[1].getState();
			showSisterhoodSpots.setValue(highlightCBs[0].getState());
			whichColorNeutral = colorsNeutral.getSelectedIndex();
			whichColorAncestry = colorAncestral.getSelectedIndex();
			whichColorSister = colorsSister.getSelectedIndex();
			whichColorAltSister = colorsAltSister.getSelectedIndex();
			if (startup){

				//& calculateAutomatically.setValue(cbr[0].getState());
				//& redrawAutomatically = cbr[1].getState();
				//&renderOffscreen = cbr[2].getState();
				numThreads = threadsField.getValue();
				storePreferences();


			}
			//		showOnTop = onTopCB.getState();  //IF SO NEED TO REDO CALCULATIONS OF TREE WINDOW
			if (thicketExtra != null)
				thicketExtra.refresh();
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/
	public boolean querySelectOrGroup(){
		if (!thicketExtra.yellowMarkShowing()){
			alert("This option is available only when tips have been highlighted with the blue spot to trace their ancestry, and one other tip marked with the yellow spot (marked sister)");
			return false;
		}
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(containerOfModule(),  "Select Trees/Matrices",buttonPressed); 
		dialog.addLargeOrSmallTextLabel("Notice that there are tips on the primary tree highlighted with blue spots, and one tip is marked with a yellow spot.\n\n"
				+"In some secondary trees (e.g., the gene trees), a tip or clade that is blue-highlighted is the sister group to a clade that has no blue-highlighted tips. "
				+"If that sister clade contains a tip marked with a yellow spot, then the tree is said to have \"yellow in sister to blue\"."
				+ "\n\nExploring such trees might help you diagnose alternative relationships of the blue tips.");

		RadioButtons rb = dialog.addRadioButtons(new String[] { "Select trees with yellow in sister to blue", "Select trees with yellow NOT in sister to blue)", "Deselect all trees", 
		"Select matrices linked to trees with yellow in sister to blue"}, 0);

		//Checkbox cb = dialog.addCheckBox("Update selection if Yellow Spot changes", reselectWithChangeInYellow);
		dialog.addHorizontalLine(1);
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			//	reselectWithChangeInYellow = cb.getState();
			//	selectionCriterion = rb.getValue();
			thicketExtra.selectOrGroup(rb.getValue());
		}
		dialog.dispose();
		return (buttonPressed.getValue()==0);
	}
	/*.................................................................................................................*/	public void fileReadIn(MesquiteFile file){
		if (file == getProject().getHomeFile() && !fileReadFinished){
			fileReadFinished = true;
			if (!suppressed){
				redrawCommand.doItMainThread(null, null, this);
			}
		}
	}

	boolean queryEfficiency(){
		MesquiteInteger buttonPressed = new MesquiteInteger(1);
		ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Number of parallel calculations",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()
		//& ExtensibleDialog dialog = new ExtensibleDialog(module.containerOfModule(), "Calculation efficiency",buttonPressed);  //MesquiteTrunk.mesquiteTrunk.containerOfModule()

		IntegerField threadsField = dialog.addIntegerField("Number of parallel calculations (threads)", numThreads, 4, 1, 256);
		//& Checkbox recalcCB = dialog.addCheckBox("Recalculate automatically", calculateAutomatically.getValue());
		//& Checkbox redrawCB = dialog.addCheckBox("Redraw automatically", redrawAutomatically);
		//& Checkbox offscreenCB = dialog.addCheckBox("Render offscreen", renderOffscreen);
		dialog.addBlankLine();
		dialog.completeAndShowDialog(true);
		if (buttonPressed.getValue()==0)  {
			numThreads = threadsField.getValue();
			//& 	calculateAutomatically.setValue(recalcCB.getState());
			//& renderOffscreen = offscreenCB.getState();
			//& redrawAutomatically = redrawCB.getState();
			storePreferences();
		}
		dialog.dispose();
		return buttonPressed.getValue()==0;
	}	
	/*.................................................................................................................*/
	public String preparePreferencesForXML () {
		StringBuffer buffer = new StringBuffer(200);
		StringUtil.appendXMLTag(buffer, 2, "numThreads", numThreads);  
		return buffer.toString();
	}
	/*.................................................................................................................*/
	public void processSingleXMLPreference (String tag, String content) {
		if ("numThreads".equalsIgnoreCase(tag))
			numThreads = MesquiteInteger.fromString(content);
	}
	/* ................................................................................................................. */
	public Snapshot getSnapshot(MesquiteFile file) {
		Snapshot temp = new Snapshot();
		temp.addLine("getTreeSource", extraTreeSource);
		if (treeClumper != null) temp.addLine("treeClumper", treeClumper);
		temp.addLine("lineStyle " + lineStyle);
		temp.addLine("whichColorNeutral " + whichColorNeutral);
		temp.addLine("whichColorAncestry " + whichColorAncestry);
		temp.addLine("whichColorSister " + whichColorSister);
		temp.addLine("whichColorAltSister " + whichColorAltSister);
		//temp.addLine("showOnTop " + showOnTop);
		temp.addLine("proximityEmphasis " + proximityEmphasis);
		temp.addLine("hideUnhighlighted " + hideUnhighlighted);
		temp.addLine("showSisterhoodSpots " + showSisterhoodSpots);
		//	temp.addLine("reselectWithChangeInYellow " + reselectWithChangeInYellow);

		//& temp.addLine("calculateAutomatically " + calculateAutomatically.getValue());
		temp.addLine("showClumps " + showClumps.toOffOnString());
		//	temp.addLine("selectionCriterion " + selectionCriterion);
		if (thicketExtra != null && ((MesquiteWindow)containerOfModule()).getCurrentTool() == thicketExtra.blueAncestryTool)
			temp.addLine("setBlueAncestryAsCurrentTool");
		if (thicketExtra != null && ((MesquiteWindow)containerOfModule()).getCurrentTool() == thicketExtra.altSisterTool)
			temp.addLine("setAltSisterAsCurrentTool");
		//&& temp.addLine("redrawAutomatically " + redrawAutomatically);
		temp.addLine("desuppress");
		return temp;
	}
	/*.................................................................................................................*/
	MesquiteInteger pos = new MesquiteInteger();
	/*.................................................................................................................*/
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Closes display of thicket", "[on or off]", commandName, "closeThicket")) {
			iQuit();
		}
		else if (checker.compare(this.getClass(), "Gets the tree source", null, commandName, "getTreeSource")) {
			return extraTreeSource;
		}
		else if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "queryEfficiency")) {
			boolean oldOffscreen = renderOffscreen;
			if (queryEfficiency()){
				if (!MesquiteThread.isScripting() && oldOffscreen != renderOffscreen){
					thicketExtra.commandedToDraw = true;
					thicketExtra.forgive(true);
					thicketExtra.renderThicket();
					thicketExtra.repaintsRequested = 0;
					thicketExtra.refresh();
				}

			}
		}
		else if (checker.compare(this.getClass(), "Queries options for calculations", null, commandName, "querySelectOrGroup")) {
			querySelectOrGroup();

		}
		else if (checker.compare(this.getClass(), "Sets proximity emphasis", "[double]", commandName, "proximityEmphasis")) {
			proximityEmphasis = MesquiteDouble.fromString(arguments);
			if (!MesquiteThread.isScripting()){
				thicketExtra.commandedToDraw = true;
				thicketExtra.refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether or not to show clumps of trees", "[on; off]", commandName, "showClumps")) {
			boolean oldValue = showClumps.getValue();
			showClumps.toggleValue(parser.getFirstToken(arguments));
			clumpMethodMenuItem.setEnabled(showClumps.getValue());
			if (showClumps.getValue() && !oldValue)
				thicketExtra.clumpShown =0;
			thicketExtra.resetMenuItems();
			if (!MesquiteThread.isScripting()){
				if (showClumps.getValue() && !oldValue){
					treeClumper = (TreeClumper)replaceEmployee(TreeClumper.class, null, "Method to divide the trees into clumps", treeClumper);
					if (treeClumper == null) {
						showClumps.setValue(false);
						clumpMethodMenuItem.setEnabled(showClumps.getValue());
						thicketExtra.resetMenuItems();
					}

				}
				if (calculateAutomatically.getValue())
					thicketExtra.doCalcs(false);
				thicketExtra.clumpShown = 0;
				thicketExtra.commandedToDraw = true;
				thicketExtra.thicketImage = null;
				thicketExtra.refresh();
			}
		}
		else if (checker.compare(this.getClass(), "Sets clumper", "[name of module]", commandName, "treeClumper")) {
			TreeClumper temp = (TreeClumper)replaceEmployee(TreeClumper.class, arguments, "Method to divide the trees into clumps", treeClumper);
			if (temp != null){
				treeClumper = temp;
				if (!MesquiteThread.isScripting()){
					if (showClumps.getValue()){
						thicketExtra.commandedToDraw = true;
						thicketExtra.clumpShown = 0;
						thicketExtra.thicketImage = null;
						thicketExtra.refresh();
					}
				}
				return treeClumper;
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to hide the unhighlighted", "[true or false]", commandName, "hideUnhighlighted")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != hideUnhighlighted) {
				hideUnhighlighted = temp;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}		}
		else if (checker.compare(this.getClass(), "Sets whether to show spots for the frequency of sisterhood", "[true or false]", commandName, "showSisterhoodSpots")) {
			boolean oldValue = showSisterhoodSpots.getValue();
			showSisterhoodSpots.toggleValue(parser.getFirstToken(arguments));
			if (!MesquiteThread.isScripting()) {
				thicketExtra.commandedToDraw = true;
				thicketExtra.thicketImage = null;
				thicketExtra.refresh();
			}

		}
		/*else if (checker.compare(this.getClass(), "Sets whether to show spots for the frequency of sisterhood", "[true or false]", commandName, "reselectWithChangeInYellow")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != reselectWithChangeInYellow) {
				reselectWithChangeInYellow = temp;
				if (reselectWithChangeInYellow)
					thicketExtra.updateSelection(selectionCriterion, false);
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}		}*/
		else if (checker.compare(this.getClass(), "Explains the visualization", null, commandName, "explain")) {
			showWebPage(getURLString(),  false);
		}
		else if (checker.compare(this.getClass(), "Repaint the thicket", "[]", commandName, "redraw")) {
			if (thicketExtra.calculationsStale){
				if (calculateAutomatically.getValue())
					thicketExtra.doCalcs(false);
				else if (!MesquiteThread.isScripting()) {
					alert("Calculations have not yet been done, and they are not set to be done automatically. Please choose the menu item to calculate.");
					return null;
				}
			}
			thicketExtra.commandedToDraw = true;
			thicketExtra.forgive(true);
			thicketExtra.renderThicket();
			thicketExtra.repaintsRequested = 0;
			thicketExtra.refresh();
		}
		else if (checker.compare(this.getClass(), "Desuppress", "[]", commandName, "desuppress")) {
			suppressed = false;
		}
		else if (checker.compare(this.getClass(), "Recalculate the thicket", "[]", commandName, "calculate")) {
			suppressed = false;
			fileReadFinished = true;
			thicketExtra.commandedToDraw = true;
			thicketExtra.forgive(true);
			thicketExtra.doCalcs(true);
		}
		else if (checker.compare(this.getClass(), "Queries options for display", null, commandName, "queryDisplay")) {
			if (queryDisplay(false)){
				if (!MesquiteThread.isScripting()){
					thicketExtra.treeDisplay.redoCalculations(8828);
					thicketExtra.renderThicket();

					thicketExtra.forgive(true);
					thicketExtra.commandedToDraw = redrawAutomatically;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Shows previous tree", null, commandName, "prevTree")) {
			thicketExtra.prevTree();
		}
		else if (checker.compare(this.getClass(), "Shows next tree", null, commandName, "nextTree")) {
			thicketExtra.nextTree();
		}
		else if (checker.compare(this.getClass(), "Shows previous clump", null, commandName, "prevClump")) {
			thicketExtra.prevClump();
		}
		else if (checker.compare(this.getClass(), "Shows next clump", null, commandName, "nextClump")) {
			Debugg.errln("next clump");
			thicketExtra.nextClump();
		}
		else if (checker.compare(this.getClass(), "Show all alarms", null, commandName, "showAll")) {
			thicketExtra.showAll();
		}
		else if (checker.compare(this.getClass(), "Sets which color to use for neutral lineages.", "[integer]", commandName, "whichColorNeutral")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				whichColorNeutral = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets which color to use for blue ancestry lineages.", "[integer]", commandName, "whichColorAncestry")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				whichColorAncestry = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		/*	else if (checker.compare(this.getClass(), "Sets which color to use for highlighted lineages.", "[integer]", commandName, "selectionCriterion")) {
			parser.setString(arguments);
			int s = MesquiteInteger.fromString(parser);
			if (MesquiteInteger.isCombinable(s)) {
				selectionCriterion = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		 */
		else if (checker.compare(this.getClass(), "Sets which color to use for sister to blue ancestry lineages.", "[integer]", commandName, "whichColorSister")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				whichColorSister = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets which color to use for marked sister to blue-highlighted lineages.", "[integer]", commandName, "whichColorAltSister")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				whichColorAltSister = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets which line style to use.", "[integer]", commandName, "lineStyle")) {
			int s = MesquiteInteger.fromString(parser.getFirstToken(arguments));
			if (MesquiteInteger.isCombinable(s)) {
				lineStyle = s;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets blue ancestry tool as window's current tool", null, commandName, "setBlueAncestryAsCurrentTool")) {
			if (thicketExtra != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(thicketExtra.blueAncestryTool);
			return null;
		}
		else if (checker.compare(this.getClass(), "Sets alt sister tool as window's current tool", null, commandName, "setAltSisterAsCurrentTool")) {
			if (thicketExtra != null)
				((MesquiteWindow)containerOfModule()).setCurrentTool(thicketExtra.altSisterTool);
			return null;
		}
		/*	else if (checker.compare(this.getClass(), "Sets whether to layer over the tree.", "[true or false]", commandName, "showOnTop")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != showOnTop) {
				showOnTop = temp;
				if (!MesquiteThread.isScripting()) {
					thicketExtra.commandedToDraw = true;
					thicketExtra.refresh();
				}
			}
		} */
		else if (checker.compare(this.getClass(), "Sets whether to redraw automatically.", "[true or false]", commandName, "redrawAutomatically")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != redrawAutomatically) {
				redrawAutomatically = temp;
				Debugg.printStackTrace("accessible only by scripting");
				if (!MesquiteThread.isScripting()) {
					thicketExtra.refresh();
				}
			}
		}
		else if (checker.compare(this.getClass(), "Sets whether to calculate automatically.", "[true or false]", commandName, "calculateAutomatically")) {
			boolean temp = MesquiteBoolean.fromTrueFalseString(parser.getFirstToken(arguments));
			if (temp != calculateAutomatically.getValue()) {
				calculateAutomatically.setValue(temp);
				Debugg.printStackTrace("accessible only by scripting");
				if (!MesquiteThread.isScripting()) {
					if (thicketExtra.calculationsStale && calculateAutomatically.getValue())
						thicketExtra.doCalcs(true);
				}
			}
		}
		else
			return  super.doCommand(commandName, arguments, checker);
		return null;
	}
	/*.................................................................................................................*/
	public   TreeDisplayExtra createTreeDisplayExtra(TreeDisplay treeDisplay) {
		thicketExtra = new ThicketExtra(this, treeDisplay);
		//	extraTreeSource.setPreferredTaxa(treeDisplay.getTaxa());
		MesquiteTree gT = (MesquiteTree)extraTreeSource.getTree(treeDisplay.getTaxa(), 0);
		if (fileReadFinished) suppressed = false;
		thicketExtra.resetMenuItems();
		return thicketExtra;
	}
	public void addPausables(Vector pausables) {
		if (thicketExtra != null)
			pausables.addElement(thicketExtra);
	}

	String getTreesParameters(){
		return extraTreeSource.getParameters();
	}
	TreeVector getTreeVector(Taxa taxa){
		return ((TreeVectorHolder)extraTreeSource).getCurrentTreeVector(taxa);
	}
	/*.................................................................................................................*/
	public void endJob() {
		if (thicketExtra != null)
			thicketExtra.turnOff();
		super.endJob();
	}
	/* ................................................................................................................. */
	public void employeeParametersChanged(MesquiteModule employee, MesquiteModule source, Notification notification) {
		if (employee == extraTreeSource && thicketExtra != null){  //unless just showing selected!
			if (notification == null ||  (notification.getCode() != MesquiteListener.SELECTION_CHANGED)){
				if (calculateAutomatically.getValue()){
					thicketExtra.doCalcs(redrawAutomatically);
					if (!redrawAutomatically)
						thicketExtra.refresh();

				}
				else {
					thicketExtra.calculationsStale = true;
					Debugg.errln("EPC STALE");
					thicketExtra.refresh();
				}
			}
			else if (showClumps.getValue()){ //ONLY if selection shown
				Debugg.errln("selection change");
				//	if (reselectWithChangeInYellow)
				//		thicketExtra.updateSelection(selectionCriterion, false);
				thicketExtra.doCalcs(redrawAutomatically);
				thicketExtra.thicketImage = null;
				thicketExtra.refresh();
			}

		}
		else if (employee == treeClumper && thicketExtra != null){  //unless just showing selected!
			thicketExtra.thicketImage = null;
			thicketExtra.refresh();
		}
	}

	/*.................................................................................................................*/
	public boolean isSubstantive(){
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
	public boolean isPrerelease(){
		return true;
	}
	public void setTree(Tree tree) {
	}

	/** Returns a String containing the URL for this module */
	public String getURLString(){
		return getPath() + "index.html";
	}


}
/* ======================================================================== */
class ThicketExtra extends TreeDisplayExtra implements TreeDisplayBkgdExtra, Commandable, ArcToolsClient, RepaintListener, Pausable   {
	Thicket module;
	ArcToolManager atManager;

	// ##########  Control over recalculation and repainting #############
	boolean calculationsStale =true;
	int repaintsRequested = 0;
	private boolean forgiveTooManyRepaints = true;
	boolean commandedToDraw = true;
	boolean ignoreSetTree = false;
	MesquiteCommand renderCommand = new MesquiteCommand("render", this);
	// #####################################################


	TreeDisplayRequests borders = new TreeDisplayRequests(0,0,0,0, 0, 0);
	boolean naiveFieldWidth = true;
	TreeTool blueAncestryTool, altSisterTool;

	int treeShown = -1;  //set to 0 to start with single tree
	int clumpShown = 0;

	MesquiteTree originalTree;
	MesquiteTree rememberedCleanedSpeciesTree;
	ThSogaLegend legend;
	String legendMessage = "";



	/*For direct painting
	double[] gx, gy;
	int[] highlightedTipsInSpeciesTree =null;
	int[] representingNodes;
	//MesquiteTree speciesTree;
	 */

	//================================================================================
	//shared by all threads
	ListableVector modifiedTreeVector;
	TreeVector originalTreeVector;
	int numGeneTreesDrawn = 0;
	float rootDaughterThickness, focalThickness, outerThickness;
	int originalNumGeneTrees = 0;
	int[] sisterhood, altSisterhood;
	int[] countOfTreesWithTip;
	TreeClumps treeClumps;  //based on original sequence of trees, even if only some shown for selection
	boolean[] treesDrawn;  //drawn trees
	//================================================================================


	public ThicketExtra (Thicket ownerModule, TreeDisplay treeDisplay) {
		super(ownerModule, treeDisplay);
		module = ownerModule;
		//excludeNR = ArcUtils.excludeNR;
		atManager = (ArcToolManager)ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		if (atManager != null)
			atManager.registerToListen(this);
		legend = new ThSogaLegend(treeDisplay, module, this, 320, 80, 86);
		legend.setTitleText("Thicket");
		legend.setQueryURL(module.getURLString());

		//legend.setSize(600, 400);
		resetLegend();
		addPanelPlease(legend);
		legend.setVisible(true);
		blueAncestryTool = new TreeTool(this, "Thicket: Designate tips for blue ancestry", ownerModule.getPath(), "blueAncestry.gif", 1,1,"Blue Ancestry for Thicket", "This tool designates taxa whose ancestry to follow in blue, in Thicket. ");
		blueAncestryTool.setTouchedTaxonCommand(new MesquiteCommand("touchBlueAncestryTaxon",  this));
		blueAncestryTool.setTouchedCommand(new MesquiteCommand("touchBlueAncestryNode",  this));
		blueAncestryTool.setTouchedFieldCommand(new MesquiteCommand("touchBlueAncestryField",  this));
		altSisterTool = new TreeTool(this, "Thicket: Sister Focus", ownerModule.getPath(), "altSister.gif", 1,1,"Yellow (Marked) Sister for Thicket", "This tool designates taxa as a marked sister in Thicket.");
		altSisterTool.setTouchedTaxonCommand(new MesquiteCommand("touchAltSisterTaxon",  this));
		altSisterTool.setTouchedCommand(new MesquiteCommand("touchAltSisterNode",  this));
		altSisterTool.setTouchedFieldCommand(new MesquiteCommand("touchAltSisterOff",  this));
		((MesquiteWindow)ownerModule.containerOfModule()).addTool(blueAncestryTool);
		((MesquiteWindow)ownerModule.containerOfModule()).addTool(altSisterTool);
		treeDisplay.addRepaintListener(this);
		previousOrientation = treeDisplay.getOrientation();
		// treeDisplay.errRepaints = true;
	}
	public void changed(NameReference whatChangedNR, boolean notify) {
		if (whatChangedNR.equals(ThicketRenderingPackage.blueAncestryNR) || whatChangedNR.equals(ThicketRenderingPackage.altSisterNR)){
			repaintsRequested=0;
			resetRememberedTree();

			if (module.redrawAutomatically){
				/*if (module.reselectWithChangeInYellow){
					Debugg.errln("spots changed, about to update selection");
					deselectAll(module.selectionCriterion);
					renderThicket();

					updateSelection(module.selectionCriterion, false);
					renderThicket();
				}
				else*/
				renderThicket();

			}
		}
		if (notify){
			displayTree().notifyListeners(this, new Notification(MesquiteListener.ASSOCIATED_CHANGED));
		}
		refresh();
		//forgive(module.redrawAutomatically);
		ignoreSetTree = false;
	}
	public void aboutToChange(NameReference whatChangedNR, boolean live) {
		if (live){
			ignoreSetTree = true;
			return;
		}
		ignoreSetTree = true;

	}
	boolean paused = false;
	public void pause() {
		paused = true;

	}

	public void unpause() {
		paused = false;
		repaintsRequested=0;
		refresh();
	}

	public boolean isPaused() {
		return paused;
	}
	public boolean focalRespondsLive(){ return false; }
	public boolean usesOutgroups(){ return false; }
	public boolean usesExcluded(){ return false; }
	public boolean permitFocalNode(){ return false; }
	public boolean permitFocalClade(){ return false; }
	public boolean permitFocalCladeAsTip(){ return false; }
	public boolean permitFocalNodeAsInternal(){return false;}
	public boolean usesLock(){ return false; }
	public boolean usesHighlights(){ return false; }

	public boolean permitHidden(){ return false; }
	public TreeDisplayExtra getOperator(){ return this;}
	public TreeDisplayRequests getRequestsOfTreeDisplay(Tree tree, TreeDrawing treeDrawing){
		borders.rightBorder = 0;
		borders.leftBorder = 0;
		borders.topBorder = 0;
		borders.bottomBorder = 0;
		naiveFieldWidth = false;
		if (!module.showOnTop){
			if (treeDisplay.isUp()) { // x y w h
				borders.topBorder = treeDisplay.getHeight()*4/10;
			}
			else if (treeDisplay.isDown()) {  // x y w h
				borders.bottomBorder = treeDisplay.getHeight()*4/10;
			}
			else if (treeDisplay.isRight()) { // x y w h
				borders.rightBorder = treeDisplay.getWidth()*4/10;
			}
			else if (treeDisplay.isLeft()) {  // x y w h
				borders.leftBorder = treeDisplay.getWidth()*4/10;
			}
		}
		return borders;
	}

	/* ................................................................................................................. */
	void resetLegend(){
		legend.setShowingText(module.getTreesParameters());
		String s = "Trees placed on primary tree by approximate matches of clade composition, not based on evolutionary theory.";
		boolean w = false;
		if (treeShown <0){
			if (repaintsRequested>0){
				w = true;
				if (!module.redrawAutomatically) s += "\n\nTo show thicket of trees, select Draw Thicket from Thicket menu.";
			}
			else if (calculationsStale){
				w = true;
				s += "\n\nTree fitting needs to be calculated. Select Calculate & Draw from Thicket menu.";
			}
		}
		if (!w && repaintsRequested>0)
			s += "\n\nIf no tree thicket is showing, select Draw Thicket from Thicket menu.";
		legend.setParamsText(s);
		legend.checkSize();
		legend.repaint();
	}
	/*.................................................................................................................*/
	void cladeMembership(MesquiteTree tree,int node, boolean[][] members) {
		if (tree.nodeIsTerminal(node))
			members[node][tree.taxonNumberOfNode(node)] = true;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			cladeMembership(tree,d, members);
			Bits.unionInto(members[node], members[d]);
		}	
	}
	/*.................................................................................................................*/
	void compareMembership(MesquiteTree geneTree,int node, boolean[][] geneMembers, boolean[][] speciesMembers, Double2DArray proximities) {
		//should do something quicker for terminals!
		for (int speciesClade = 0; speciesClade<speciesMembers.length; speciesClade++){
			int nonOverlapping = 0;
			int overlapping = 0;
			for (int it = 0; it<geneMembers[node].length; it++){
				if (geneMembers[node][it] != speciesMembers[speciesClade][it]) //taxon in one but not other
					nonOverlapping++;
				else if (geneMembers[node][it])  //same, and gene node has it, so overlapping
					overlapping++;
			}
			double proximity = 0.0;
			if (nonOverlapping + overlapping > 0)
				proximity = ( overlapping)*1.0/(nonOverlapping +overlapping);
			proximities.setValue(node, speciesClade, proximity);
		}
		for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			compareMembership(geneTree,d, geneMembers, speciesMembers, proximities);
		}	
	}

	//calculate Double2DArray of nodeNumSpacesGeneTree x nodeNumSpacesSpeciesTree, for each node in the gene tree, the overlap between its clade copmposition and eery clade in the species tree
	Double2DArray calculateProximities(MesquiteTree geneTree, MesquiteTree speciesTree, boolean[][] speciesCladeMembership){
		Double2DArray prox = new Double2DArray(geneTree.getNumNodeSpaces(), speciesTree.getNumNodeSpaces());
		prox.zeroArray();
		boolean[][] geneCladeMembership = new boolean[geneTree.getNumNodeSpaces()][geneTree.getTaxa().getNumTaxa()];
		cladeMembership(geneTree, geneTree.getRoot(), geneCladeMembership);
		compareMembership(geneTree, geneTree.getRoot(), geneCladeMembership, speciesCladeMembership, prox);
		return prox;
	}
	/*.....#####################################################...*/
	void ooooooooCALCSooooooooooooooooooo(){
	}
	/*.....#####################################################...*/
	int recalcCount = 0;
	int redrawCount = 0;
	long maxMemoryUsed = 0;
	boolean pleaseRender = false;

	long estimatedMemoryPerThread(int numTaxa){
		int numNS = numTaxa*2+10; //Whould be standard numTaxa*3+5, except see cloneToCompact
		long memForSogaUtil = 3 * ((long)numTaxa * numTaxa * (numNS)) * 2; //three cladeSizes short arrays
		memForSogaUtil += 16*numNS*numTaxa;

		return memForSogaUtil;
	}
	long estimatedMemoryPerTree(int numTaxa, int numGeneTrees){
		int numNS = numTaxa*2+10; //Whould be standard numTaxa*3+5, except see cloneToCompact
		long numForProximities = 8* (numNS) * (numNS)*numGeneTrees;

		return numForProximities + 16*numNS*numGeneTrees; //wild guess for tree itself
	}


	public double estimatedJVMExtraAllocationNeededGb(double numThreads, double numTrees, double numTaxa) {
		/*this is a formula fit by Google Gemini from a table of 46 points of Gb used by Mesquite (highest usage in Activity monitor) to calculate and render
		 * for threads from 2 to 16 (linear), numTaxa 64 to 512 (cubic), numTrees from 128 to 2048 (linear). This is Mesquite's total usage, but Mesquite was doing nothing else but this.
		 * Since this was total usage of Mesquite, it might reflect real-world usage more than a byte by byte calculation of just this memory requested explicitly here.
		 */
		double z2 = numTaxa * numTaxa;
		double z3 = z2 * numTaxa;
		double xy = numThreads * numTrees;

		//estimate Gb memory total used by Mesquite 
		double estJVMallocNeededMatinta = 2.4761931098e-01
				+ 2.7863180724e-02 * numThreads
				+ 8.8076531267e-04 * numTrees
				+ 7.3016196776e-03 * numTaxa
				- 1.3262937927e-05 * z2
				+ 4.0702488404e-09 * z3
				- 1.2418255259e-04 * xy
				- 6.6219066390e-04 * numThreads * numTaxa
				+ 1.0391422073e-06 * numThreads * z2
				+ 1.1970945138e-08 * numThreads * z3
				- 6.8752984071e-06 * numTrees * numTaxa
				+ 3.9085796760e-08 * numTrees * z2
				+ 4.5206460103e-12 * numTrees * z3
				+ 1.0555553094e-06 * xy * numTaxa
				- 1.2093860869e-09 * xy * z2
				- 3.1016855750e-13 * xy * z3;
		return (estJVMallocNeededMatinta-0.6); //0.6 G
	}


	/* -------------------------- */
	int getShownOriginalNumber(int nTree){
		//using shown[], gives original number of tree n
		int count = 0;
		for (int i = 0; i< treesDrawn.length; i++){
			if (treesDrawn[i]){
				if (count == nTree)
					return i;
				count++;
			}
		}
		return -1;
	}
	/* -------------------------- */
	long startCalcTime;
	int nextAnnouncedNumCalculated = 100;
	int nextPeriodNumCalculated = 10;

	void doCalcs(boolean andDraw){
		calculationsStale = true;
		if (module.suppressed || !module.fileReadFinished || paused)
			return;
		thicketImage = null;
		numGeneTreesDrawn = 0;
		//Debugg.printStackTrace("=====================");
		nextAnnouncedNumCalculated = 100;
		nextPeriodNumCalculated = 10;
		MesquiteWindow.tickClock("Calculating thicket");
		MesquiteTree tree = rememberedCleanedSpeciesTree;
		//Debugg.errln("rememberedCleanedSpeciesTree " + rememberedCleanedSpeciesTree.writeTree());
		Taxa taxa = tree.getTaxa();
		/* */
		MesquiteTree speciesTreeCloneTemp = tree.cloneTree();
		int drawnRoot = treeDisplay.getTreeDrawing().getDrawnRoot();
		int rootOfDisplayTree = treeDisplay.getTree().getRoot();
		//Debugg.errln("drawnRoot " + drawnRoot + " rootOfDisplayTree " + rootOfDisplayTree);
		if (drawnRoot >0 && drawnRoot != rootOfDisplayTree){
			speciesTreeCloneTemp.pruneTaxaOutsideClade(drawnRoot, false);
		}
		//Debugg.errln("speciesTreeCloneTemp1 " + speciesTreeCloneTemp.writeTree());
		MesquiteTree speciesTree = SogaUtil.cloneCompact(speciesTreeCloneTemp); //make clone just in case
		//Debugg.errln("speciesTreeCloneTemp2 " + speciesTree.writeTree());
		int newDrawnRoot = speciesTree.getRoot();
		/* *

		MesquiteTree speciesTree = cloneCompact(myTree); //make clone just in case
		int newDrawnRoot = drawnRoot;

	/* */
		originalTreeVector = module.getTreeVector(taxa);
		originalNumGeneTrees = originalTreeVector.size();
		treesDrawn = Bits.resetArrayAtLeast(treesDrawn, originalNumGeneTrees);
		modifiedTreeVector = new ListableVector();
		for (int i = 0; i<originalNumGeneTrees; i++)
			modifiedTreeVector.addElement(originalTreeVector.elementAt(i), false); // Note, still using original tree objects!
		int numTaxa = taxa.getNumTaxa();
		maxMemoryUsed = 0;
		//	int numNS = numTaxa*2+10; //Whould be standard numTaxa*3+5, except see cloneToCompact
		//	long memoryNeededPerThreadForReroot = estimatedMemoryPerThread(numTaxa);
		//	long memoryNeededPerThreadForTrees = estimatedMemoryPerTree(numTaxa, numGeneTrees);

		startCalcTime = System.currentTimeMillis();

		numCalculatedSoFar = 0;
		/*	if (treeShown>=0){
			double gBExtraNeeded = estimatedJVMExtraAllocationNeededGb(1, 1, numTaxa);
			double gBExtraAvailable = MesquiteTrunk.getMaxAvailableMemoryGB();
			Debugg.println(MesquiteTrunk.getMaxAvailableMemoryReport());
			if (gBExtraNeeded*1.2>gBExtraAvailable){
				String warning = "Mesquite estimates there will be insufficient memory for Thicket, which may cause Mesquite to crash. "
						+ " (" + MesquiteDouble.toString4(gBExtraAvailable) + " GB available, about " + MesquiteDouble.toString4(gBExtraNeeded) + " GB needed.)\n\nDo you want to try regardless?";
				if (AlertDialog.query(module.containerOfModule(), "Memory limited", warning, "Cancel", "Continue (Good luck!)", 1))
					return;
			}
			int originalNumber = getShownOriginalNumber(treeShown);
			MesquiteTree gT = (MesquiteTree)modifiedTreeVector.elementAt(getShownOriginalNumber(treeShown));
			//MesquiteTree geneTree = new MesquiteTree(taxa);
			//geneTree.setToClone(gT); //clone gene tree because we don't want to change it
			if (gT == null){
				module.discreetAlert("No gene tree is available");
				return;
			}
			MesquiteTree geneTree = cloneCompact(gT);
			SogaUtil sogaUtil = new SogaUtil();
			boolean[][] speciesCladeMembership = new boolean[speciesTree.getNumNodeSpaces()][speciesTree.getTaxa().getNumTaxa()];
			cladeMembership(speciesTree, speciesTree.getRoot(), speciesCladeMembership);

			geneTree.pruneTaxaNotInCommon(speciesTree, false);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
				geneTree.detachAllObjects();
				sogaUtil.rerootToMatchByTPCSS((MesquiteTree)geneTree, (MesquiteTree)speciesTree, false, false);
				TreeUtil.rotateToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, false);
				Double2DArray proximities = calculateProximities((MesquiteTree)geneTree, (MesquiteTree)speciesTree, speciesCladeMembership);
				proximities.setName("Proximities");
				geneTree.detachAllObjectsOfName("Proximities");
				geneTree.attach(proximities);
				modifiedTreeVector.insertElementAt(geneTree, originalNumber);  //replaceElement
				modifiedTreeVector.removeElement(originalNumber+1);
			}
		}
		else {
			if (module.numThreads <=1){
				double gBExtraNeeded = estimatedJVMExtraAllocationNeededGb(1, originalNumGeneTrees, numTaxa);
				double gBExtraAvailable = MesquiteTrunk.getMaxAvailableMemoryGB();

				boolean[][] speciesCladeMembership = new boolean[speciesTree.getNumNodeSpaces()][speciesTree.getTaxa().getNumTaxa()];
				cladeMembership(speciesTree, speciesTree.getRoot(), speciesCladeMembership);

				if (gBExtraNeeded*1.2>gBExtraAvailable){
					String warning = "Mesquite estimates there will be insufficient memory for Thicket, which may cause Mesquite to crash. "
							+ " (" + MesquiteDouble.toString4(gBExtraAvailable) + " GB available, about " + MesquiteDouble.toString4(gBExtraNeeded) + " GB needed.)\n\nDo you want to try regardless?";
					if (AlertDialog.query(module.containerOfModule(), "Memory limited", warning, "Cancel", "Continue (Good luck!)", 1))
						return;
				}
				//	long memNeeded = memoryNeededPerThreadForReroot + memoryNeededPerThreadForTrees;
				if (gBExtraNeeded>1)
					module.logln("\nEstimated memory needed: " + MesquiteDouble.toString4(gBExtraNeeded) + " GB; available: " + MesquiteDouble.toString4(gBExtraAvailable) + "\n");
				if (originalNumGeneTrees>100)
					module.logln("Calculating fit of trees into primary tree on one thread");
				SogaUtil sogaUtil = new SogaUtil();

				for (int ig = 0; ig< originalNumGeneTrees; ig++){
					MesquiteTree gT = (MesquiteTree)originalTreeVector.getTree(ig);
					//MesquiteTree geneTree = new MesquiteTree(taxa);
					//geneTree.setToClone(gT); //clone gene tree because we don't want to change it

					MesquiteTree geneTree = cloneCompact(gT);
					geneTree.pruneTaxaNotInCommon(speciesTree, false);
					if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
						geneTree.detachAllObjects();
						//Reroot tree to approximate species tree. Via module would be module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
						sogaUtil.rerootToMatchByTPCSS((MesquiteTree)geneTree, (MesquiteTree)speciesTree, false, false);

						//Rotate nodes to appoximate sequence in species tree. Via module would be module.rotateTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
						TreeUtil.rotateToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, false);

						//Calculate the proximities of each node in the gene tree to each of the nodes in the species tree
						Double2DArray proximities = calculateProximities((MesquiteTree)geneTree, (MesquiteTree)speciesTree, speciesCladeMembership);
						proximities.setName("Proximities");
						geneTree.detachAllObjectsOfName("Proximities");
						geneTree.attach(proximities);


						modifiedTreeVector.addElement(geneTree);
						//Debugg.errln("System.currentTimeMillis()-startCalcTime " + (System.currentTimeMillis()-startCalcTime) + " numGeneTrees " +numGeneTrees + " ig ");
						if (System.currentTimeMillis()-startCalcTime>5000 && originalNumGeneTrees>100 && ig != 0) {
							if ((ig+1) % 100 == 0)
								module.log(" " + (ig+1));
							else if ((ig+1)  % 10 == 0)
								module.log(".");
						}
					}
				}
				if (originalNumGeneTrees>100)
					module.logln(" ");
			}
			else { //multi-threaded
		 */
		double gBExtraNeeded = estimatedJVMExtraAllocationNeededGb(module.numThreads, originalNumGeneTrees, numTaxa);
		double gBExtraAvailable = MesquiteTrunk.getMaxAvailableMemoryGB();
		if (gBExtraNeeded>1)
			module.logln("\nEstimated memory needed: " + MesquiteDouble.toString4(gBExtraNeeded) + " GB; available: " + MesquiteDouble.toString4(gBExtraAvailable) + "\n");
		//	module.logln("\nEstimated memory available: " + MesquiteDouble.toString4(gBExtraAvailable) + " GB\n");
		if (gBExtraNeeded*1.2>gBExtraAvailable){
			String warning = "Mesquite estimates there will be insufficient memory for Thicket, which may cause Mesquite to crash. ";
			warning += " (" + MesquiteDouble.toString4(gBExtraAvailable) + " GB available, about " + MesquiteDouble.toString4(gBExtraNeeded) + " GB needed.) ";

			warning += "You may be able to reduce memory needed by lowering the number of calculation threads.\n\nDo you want to try regardless, with current settings?";
			if (AlertDialog.query(module.containerOfModule(), "Memory limited", warning, "Cancel", "Continue (Good luck!)", 1))
				return;
		}
		if (originalNumGeneTrees>100){
			module.logln("Calculating fit of trees into primary tree on " + module.numThreads + " threads ");
		}
		ThicketCalcThread[] threads = new ThicketCalcThread[module.numThreads];
		numCalculatedSoFar = 0;
		int numPerThread = originalTreeVector.size()/module.numThreads;
		for (int thread = 0; thread < module.numThreads; thread++){
			int first = thread*numPerThread;
			int last = (thread+1)*numPerThread-1;
			if (thread == module.numThreads -1)
				last = originalTreeVector.size()-1;
			threads[thread] = new ThicketCalcThread(modifiedTreeVector, first, last, speciesTree);
			threads[thread].start();
		}
		boolean done = false;
		while (!done){
			try{
				Thread.sleep(10);
			}
			catch (Exception e){
				Debugg.errln("EXCEPTION " + e);
				done = true;
			}
			boolean anyContinuing = false;
			for (int thread = 0; thread < module.numThreads && !anyContinuing; thread++){
				if (!threads[thread].done)
					anyContinuing = true;
			}
			done = !anyContinuing;
		}
		if (originalNumGeneTrees>100)
			module.logln(" ");
		//} //multi threaded
		//}  // multiple trees
		//Debugg.errln("System.currentTimeMillis()-startCalcTime " + (System.currentTimeMillis()-startCalcTime) + " numGeneTrees " +numGeneTrees);
		//if (System.currentTimeMillis()-startCalcTime>10000) {
		module.logln("Thicket calculations completed in "+ MesquiteTimer.getDayHoursMinutesSecondsFromMilliseconds(System.currentTimeMillis() - startCalcTime));
		//}

		pleaseRender = true;
		commandedToDraw = andDraw;

		calculationsStale = false;

		refresh();
	}

	int numCalculatedSoFar = 0;
	class ThicketCalcThread extends Thread {
		int first, last;
		boolean done = false;
		MesquiteTree speciesTree; 
		ListableVector trees;
		boolean[][] speciesCladeMembership;
		public ThicketCalcThread(ListableVector trees, int first, int last, MesquiteTree speciesTree){
			this.first = first; this.last = last;
			//Debugg.errln("speciesTree before clone " + speciesTree.writeTree());
			this.speciesTree = speciesTree.cloneTree();

			speciesCladeMembership = new boolean[speciesTree.getNumNodeSpaces()][speciesTree.getTaxa().getNumTaxa()];
			cladeMembership(speciesTree, speciesTree.getRoot(), speciesCladeMembership);
			this.trees = trees;
		}
		MesquiteTimer[] timers = MesquiteTimer.makeTimers(8);
		public void run(){
			Taxa taxa = speciesTree.getTaxa();
			//	Debugg.errln("speciesTree before prune " + speciesTree.writeTree());

			SogaUtil sogaUtil = new SogaUtil();
			timers[7].start();
			for (int ig = first; ig<=last; ig++){
				MesquiteTree gT = (MesquiteTree)trees.elementAt(ig);

				//MesquiteTree geneTree = new MesquiteTree(taxa);
				//geneTree.setToClone(gT); //clone gene tree because we don't want to change it
				timers[0].start();
				MesquiteTree geneTree = SogaUtil.cloneCompact(gT);
				timers[0].end();
				timers[1].start();
				//Debugg.errln("geneTree before prune " + geneTree.writeTree());

				geneTree.pruneTaxaNotInCommon(speciesTree, false);
				timers[1].end();
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
					geneTree.detachAllObjects();
					//Reroot tree to approximate species tree. Via module would be module.rerootTask.adjustTreeToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, null, null, null);
					timers[2].start();
					sogaUtil.rerootToMatchByTPCSS((MesquiteTree)geneTree, (MesquiteTree)speciesTree, false, false);
					timers[2].end();
					timers[3].start();

					//Rotate nodes to appoximate sequence in species tree
					TreeUtil.rotateToMatch((MesquiteTree)geneTree, (MesquiteTree)speciesTree, false);
					timers[3].end();

					timers[4].start();
					//	Debugg.errln("PROXIMITIES " + ig);
					//Calculate the proximities of each node in the gene tree to each of the nodes in the species tree
					Double2DArray proximities = calculateProximities((MesquiteTree)geneTree, (MesquiteTree)speciesTree, speciesCladeMembership);
					timers[4].end();
					proximities.setName("Proximities");

					timers[5].start();
					geneTree.detachAllObjectsOfName("Proximities");
					geneTree.attach(proximities);
					numCalculatedSoFar++;
					int	 localRecordOfNumCalc = numCalculatedSoFar;
					/*
					long memoryUsedAtTheMoment = MesquiteTrunk.getMemoryUsed();
					if (memoryUsedAtTheMoment > maxMemoryUsed){
						maxMemoryUsed = memoryUsedAtTheMoment;
					}
					 */
					timers[5].end();
					timers[6].start();

					modifiedTreeVector.replaceElementAt(geneTree, ig, false);
					if (System.currentTimeMillis()-startCalcTime>5000 && ig != 0) {
						//						module.logln(" " + (localRecordOfNumCalc+1) + " " + nextAnnouncedNumCalculated);
						if ((localRecordOfNumCalc+1) > nextAnnouncedNumCalculated){
							module.log(" " + (nextAnnouncedNumCalculated));
							nextAnnouncedNumCalculated += 100;
						}
						else if ((localRecordOfNumCalc+1) > nextPeriodNumCalculated){
							module.log(".");
							nextPeriodNumCalculated += 10;
						}
					}
					timers[6].end();
				}
				//	else
				//		Debugg.errln("tree too small " + geneTree.writeTree());

			}
			timers[7].end();
			done = true;
			//	Debugg.errln(MesquiteTimer.summarize(timers));
		}
	}

	/*.....#####################################################...*/
	/*.....#####################################################...*/
	/*.....#####################################################...*/
	/*.....#####################################################...*/
	void ooooooooDRAWINGoooooooooooooooooooooooooo(){
	}
	/*.....#####################################################...*/

	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	void setBounds(ThicketRenderingPackage rpkg, boolean screen){
		if (screen){
			if (treeDisplay.isUp()){
				rpkg.top = 0;
				rpkg.left = treeDisplay.effectiveFieldLeftMargin();
				rpkg.bottom = borders.topBorder;
				rpkg.right = treeDisplay.effectiveFieldWidth();
			}
			else if (treeDisplay.isDown()){
				rpkg.top = treeDisplay.effectiveFieldTopMargin() + treeDisplay.effectiveFieldHeight();
				rpkg.left = treeDisplay.effectiveFieldLeftMargin();
				rpkg.bottom = treeDisplay.getFieldHeight();
				rpkg.right = treeDisplay.effectiveFieldWidth();
			}
			else if (treeDisplay.isRight()){
				rpkg.top = treeDisplay.effectiveFieldTopMargin();
				rpkg.left = treeDisplay.effectiveFieldLeftMargin() + treeDisplay.effectiveFieldWidth();
				rpkg.right = treeDisplay.getFieldWidth();
				rpkg.bottom = treeDisplay.effectiveFieldHeight();
			}
			else if ( treeDisplay.isLeft()){
				rpkg.top = treeDisplay.effectiveFieldTopMargin();
				rpkg.left = 0;
				rpkg.right = borders.leftBorder;
				rpkg.bottom = treeDisplay.effectiveFieldHeight();
			}	
		}
		else {
			rpkg.top = 0;
			rpkg.left = 0;
			if (treeDisplay.isUp()){
				rpkg.bottom = borders.topBorder;
				rpkg.right = treeDisplay.effectiveFieldWidth()-treeDisplay.effectiveFieldLeftMargin();
			}
			else if (treeDisplay.isDown()){
				rpkg.bottom = treeDisplay.getFieldHeight()-treeDisplay.effectiveFieldTopMargin() - treeDisplay.effectiveFieldHeight();
				rpkg.right = treeDisplay.effectiveFieldWidth()-treeDisplay.effectiveFieldLeftMargin();
			}
			else if (treeDisplay.isRight()){
				rpkg.right = treeDisplay.getFieldWidth()- treeDisplay.effectiveFieldLeftMargin() - treeDisplay.effectiveFieldWidth();
				rpkg.bottom = treeDisplay.effectiveFieldHeight()-treeDisplay.effectiveFieldTopMargin();
			}
			else if ( treeDisplay.isLeft()){
				rpkg.right = borders.leftBorder;
				rpkg.bottom = treeDisplay.effectiveFieldHeight()-treeDisplay.effectiveFieldTopMargin();
			}			
		}
	}

	boolean rpkgBigEnough(ThicketRenderingPackage rpkg){
		if (treeDisplay.isUp()){
			if ((rpkg.right-rpkg.left>= treeDisplay.effectiveFieldWidth()-treeDisplay.effectiveFieldLeftMargin())
					&& (rpkg.bottom-rpkg.top>= borders.topBorder))
				return true;
		}
		else if (treeDisplay.isDown()){
			if ( (rpkg.right-rpkg.left>= treeDisplay.effectiveFieldWidth()-treeDisplay.effectiveFieldLeftMargin())
					&& (rpkg.bottom-rpkg.top>= treeDisplay.getFieldHeight()-treeDisplay.effectiveFieldTopMargin() - treeDisplay.effectiveFieldHeight()))
				return true;
		}
		else if (treeDisplay.isRight()){
			if ((rpkg.right-rpkg.left>= treeDisplay.getFieldWidth()- treeDisplay.effectiveFieldLeftMargin() - treeDisplay.effectiveFieldWidth())
					&& (rpkg.bottom-rpkg.top>=  treeDisplay.effectiveFieldHeight()-treeDisplay.effectiveFieldTopMargin()))
				return true;
		}
		else if ( treeDisplay.isLeft()){
			if ( (rpkg.right-rpkg.left>=borders.leftBorder)
					&& (rpkg.bottom-rpkg.top>= treeDisplay.effectiveFieldHeight()-treeDisplay.effectiveFieldTopMargin()))
				return true;
		}			
		return (rpkg.right-rpkg.left>= 300)
				&& (rpkg.bottom-rpkg.top>= 300);
	}
	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/

	void resetNodeLocStorage(int numNodeSpacesG, ThicketRenderingPackage rp){
		if (rp.gx == null || rp.gx.length<numNodeSpacesG){
			rp.gx = new double[numNodeSpacesG];
			rp.gy = new double[numNodeSpacesG];
		}
		for (int i = 0; i<rp.gx.length; i++){
			rp.gx[i] = MesquiteDouble.unassigned;
			rp.gy[i] = MesquiteDouble.unassigned;
		}	
		rp.blueDistance = IntegerArray.resetArrayAtLeast(rp.blueDistance, numNodeSpacesG);
		rp.yellowLine = Bits.resetArrayAtLeast(rp.yellowLine, numNodeSpacesG);
	}

	/*.................................................................................................................*/

	float minMax(float current, float min, float max){
		if (current>max)
			return max;
		if (current<min)
			return min;
		return current;
	}
	/*.................................................................................................................*/
	Random rng = new Random();
	double choose(double current, double option, boolean LT){
		if (LT){
			if (current == MesquiteDouble.unassigned || current<option)
				return option;
		}
		else {
			if (current == MesquiteDouble.unassigned || current>option)
				return option;
		}
		return current;
	}
	/*.................................................................................................................*/

	int randomBlock = 20;
	double randomJiggle(boolean isX, boolean isTerminal){
		if (treeShown>=0)
			return 0;
		//jiggle unless it's terminal, updown, and Y, or terminal, rightleft, and X
		if (isTerminal){
			if (!isX && (treeDisplay.isUp() || treeDisplay.isDown()))
				return 0;
			if (isX && (treeDisplay.isRight() || treeDisplay.isLeft()))
				return 0;
		}
		return (rng.nextDouble()-0.5)*randomBlock;
	}
	/*.................................................................................................................*/

	public void nodeLocsGeneTreeWithoutLengths(MesquiteTree geneTree, int geneNode, Tree speciesTree, int drawnSpeciesRoot, Double2DArray proximities, TreeDrawing treeDrawing, ThicketRenderingPackage rpkg) {
		for (int d = geneTree.firstDaughterOfNode(geneNode); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			nodeLocsGeneTreeWithoutLengths(geneTree, d, speciesTree, drawnSpeciesRoot, proximities, treeDrawing, rpkg);
		}
		if (geneNode == geneTree.getRoot()){ // && speciesTree.getRoot() == drawnSpeciesRoot){
			rpkg.gx[geneNode] = treeDrawing.x[rpkg.originalFromLocalSpeciesNodes[drawnSpeciesRoot]];
			rpkg.gy[geneNode] = treeDrawing.y[rpkg.originalFromLocalSpeciesNodes[drawnSpeciesRoot]];
		}
		else {
			double xNode = 0;
			double yNode = 0;
			double totalWeight = 0;
			boolean exactFound = false;
			for (int otherNode = 0; otherNode<proximities.getSizeC() && !exactFound; otherNode++){
				if (otherNode == drawnSpeciesRoot || speciesTree.isAncestor(drawnSpeciesRoot,otherNode)){
					double prox = proximities.getValue(geneNode, otherNode);
					if (prox > 0.999999){
						xNode = treeDrawing.x[rpkg.originalFromLocalSpeciesNodes[otherNode]];
						yNode = treeDrawing.y[rpkg.originalFromLocalSpeciesNodes[otherNode]];
						exactFound = true;
					}
					else if (prox>0){
						prox = Math.pow(prox, module.proximityEmphasis); //to emphasize closer  //Debugg.println offer options?
						xNode += prox* treeDrawing.x[rpkg.originalFromLocalSpeciesNodes[otherNode]];
						yNode += prox* treeDrawing.y[rpkg.originalFromLocalSpeciesNodes[otherNode]];
						totalWeight += prox;
					}
				}
			}
			if (exactFound){
				rpkg.gx[geneNode] = xNode + randomJiggle(true, geneTree.nodeIsTerminal(geneNode));
				rpkg.gy[geneNode] = yNode + randomJiggle(false, geneTree.nodeIsTerminal(geneNode));
			}
			else if (totalWeight >0){
				rpkg.gx[geneNode] = xNode/totalWeight;
				rpkg.gy[geneNode] = yNode/totalWeight;
			}
			else {
				rpkg.gx[geneNode] = MesquiteDouble.unassigned;
				rpkg.gy[geneNode] = MesquiteDouble.unassigned;
			}
		}

	}
	/*.................................................................................................................*/

	void drawBranch(Graphics2D g, double xN, double yN, double xD, double yD, float thickness){
		if (module.lineStyle == 2 || (module.lineStyle == 0 && !treeDisplay.showBranchLengths()))
			GraphicsUtil.drawLine(g, xN, yN, xD, yD, thickness);
		else {
			if ((treeDisplay.isUp() && module.showOnTop) || (treeDisplay.isDown() && !module.showOnTop)){
				if (xD<xN)
					GraphicsUtil.drawArc( g, xD, yD-(yN-yD), (xN-xD)*2, (yN-yD)*2, 180, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN - (xD-xN), yD-(yN-yD), (xD-xN)*2, (yN-yD)*2, 0, -90, thickness);
			}
			else if ((treeDisplay.isDown() && module.showOnTop) || (treeDisplay.isUp() && !module.showOnTop)){
				if (xD<xN)
					GraphicsUtil.drawArc( g, xD, yN, (xN-xD)*2, (yD-yN)*2, 90, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN - (xD-xN), yN, (xD-xN)*2, (yD-yN)*2, 0, 90, thickness);
			}
			else if ((treeDisplay.isRight() &&  module.showOnTop) || (treeDisplay.isLeft() && !module.showOnTop)){
				if (yD<yN)
					GraphicsUtil.drawArc( g, xN, yD, (xD-xN)*2, (yN-yD)*2, 90, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xN, yN-(yD-yN), (xD-xN)*2, (yD-yN)*2, 180, 90, thickness);

			}
			else if (( treeDisplay.isLeft() && module.showOnTop) || (treeDisplay.isRight() && !module.showOnTop)){
				if (yD<yN)
					GraphicsUtil.drawArc( g, xD-(xN-xD), yD, (xN-xD)*2, (yN-yD)*2, 0, 90, thickness);
				else
					GraphicsUtil.drawArc( g, xD-(xN-xD), yN-(yD-yN),  (xN-xD)*2, (yD-yN)*2, 0, -90, thickness);
			}
		}
	}

	/*.................................................................................................................*/
	double maxSisterSpot = 30;
	void drawSisterhoodSpots(MesquiteTree speciesTree,  int node, int[] sisterhood, double maxSisterhoodRatio, int maxCountOfTipInTree, Graphics g, ThicketRenderingPackage rpkg) {
		if (speciesTree.nodeIsTerminal(node)){
			int taxon = speciesTree.taxonNumberOfNode(node);
			if (sisterhood[taxon]>0){

				double size = maxSisterSpot*((1.0*sisterhood[taxon]/countOfTreesWithTip[taxon])/maxSisterhoodRatio);
				//Debugg.errln("sisterhood " + sisterhood[taxon] + " count " + countOfTipInTree[taxon] + " size " + size);
				double xNode = treeDisplay.getTreeDrawing().x[rpkg.originalFromLocalSpeciesNodes[node]];
				double yNode = treeDisplay.getTreeDrawing().y[rpkg.originalFromLocalSpeciesNodes[node]];
				if (!module.showOnTop && (treeDisplay.isUpDownRightLeft())){
					double offset = 0; //maxSisterSpot/2.0;
					if (treeDisplay.isUp()){
						yNode = rpkg.bottom-offset;
					}
					else if (treeDisplay.isDown()){
						yNode = rpkg.top+offset;
					}
					else if (treeDisplay.isRight()){
						xNode = rpkg.left + offset;
					}
					else if ( treeDisplay.isLeft()){
						xNode = rpkg.right -offset;
					}
				}
				Composite composite = ColorDistribution.getComposite(g);
				ColorDistribution.setTransparentGraphics(g, (float)(countOfTreesWithTip[taxon]*1.0/maxCountOfTipInTree));
				Color c = g.getColor();
				if (showingClumps() && treeClumps != null && treeClumps.notableSisterTaxon[clumpShown]==taxon)
					g.setColor(Color.black);
				else
					g.setColor(colorSister);
				GraphicsUtil.fillOval(g, (int)(xNode-size/2.0), (int)(yNode-size/2.0), size, size);
				g.setColor(Color.black);
				GraphicsUtil.drawOval(g, (int)(xNode-size/2.0), (int)(yNode-size/2.0), size, size, 0.4F);
				if (altSisterhood[taxon]>0){
					size = maxSisterSpot*((1.0*altSisterhood[taxon]/countOfTreesWithTip[taxon])/maxSisterhoodRatio);
					g.setColor(colorAltSister);
					GraphicsUtil.fillOval(g, (int)(xNode-size/2.0), (int)(yNode-size/2.0), size, size);
					g.setColor(Color.black);
					GraphicsUtil.drawOval(g, (int)(xNode-size/2.0), (int)(yNode-size/2.0), size, size, 0.4F);
				}
				g.setColor(c);
				ColorDistribution.setComposite(g, composite);
			}
		}
		else {
			for (int d = speciesTree.firstDaughterOfNode(node); speciesTree.nodeExists(d); d = speciesTree.nextSisterOfNode(d))
				drawSisterhoodSpots(speciesTree,d,sisterhood, maxSisterhoodRatio, maxCountOfTipInTree, g, rpkg);
		}
	}
	/*.................................................................................................................*
	static boolean highlightedLineage(Tree geneTree, int node, Tree speciesTree, ThicketRenderingPackage rpkg){
		if (rpkg.blueAncestryTipsInSpeciesTree == null)
			return false;
		for (int i= 0; i<rpkg.blueAncestryTipsInSpeciesTree.length; i++){
			int taxon = speciesTree.taxonNumberOfNode(rpkg.blueAncestryTipsInSpeciesTree[i]);
			int nodeOfTaxonInGeneTree = geneTree.nodeOfTaxonNumber(taxon);
			if (node == nodeOfTaxonInGeneTree || geneTree.isAncestor(node, nodeOfTaxonInGeneTree))
				return true;
		}
		return false;
	}

	/*.................................................................................................................*
	//returns last node with multiple descendants in species tree, or terminal present
	void findRepresentingNodeAndMarkBlueYellow(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  int drawnSpeciesRoot, int[] numTreesWithTip, ThicketRenderingPackage rpkg, NameReference yellowNR) {
		if (geneTree.nodeIsTerminal(node)){
			int taxon = geneTree.taxonNumberOfNode(node);
			if (speciesTree.taxonInClade(drawnSpeciesRoot, taxon))
				rpkg.representingNodes[node] = node;
			else 
				rpkg.representingNodes[node] = 0;
			if (ThicketRenderingPackage.highlightedLineage(geneTree, node, speciesTree, rpkg))  //a blue tip!
				rpkg.blueDistance[node] = 0;
			else
				rpkg.blueDistance[node] = -1;
			if (ArcUtils.isDesignatedNode(speciesTree, speciesTree.nodeOfTaxonNumber(taxon), yellowNR))
				rpkg.yellowLine[node]= true;
			numTreesWithTip[taxon]++;
		}
		else {

			int numFound = 0;
			int lastFound = 0;
			int toBlue = -1;
			boolean allDaughtersBlue = true;
			boolean anyBlue = false;
			boolean anyYellow = false;
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				findRepresentingNodeAndMarkBlueYellow(geneTree,d, speciesTree, drawnSpeciesRoot, numTreesWithTip, rpkg, yellowNR);
				if (rpkg.blueDistance[d] != 0){ //the daughter isn't blue
					allDaughtersBlue = false;
				}
				if (rpkg.blueDistance[d] != -1)
					anyBlue = true;
				if (rpkg.yellowLine[d])
					anyYellow = true;

				if (rpkg.blueDistance[d]>-1){ //there is a daughter that has a blue descendant!
					int upD = rpkg.blueDistance[d] +1;
					if (toBlue == -1) //this is the first daughter found with blue, so use its
						toBlue = upD;
					else toBlue = MesquiteInteger.minimum(upD, toBlue); //or see if this has a closer blue
				}
				if (rpkg.representingNodes[d]>0){
					numFound++;
					lastFound= rpkg.representingNodes[d];
				}
			}
			if (allDaughtersBlue)
				rpkg.blueDistance[node] = 0;
			else
				rpkg.blueDistance[node] = toBlue;
			if (anyYellow && !anyBlue){
				rpkg.yellowLine[node] = true;
			}
			if (numFound == 0)
				rpkg.representingNodes[node] = 0;
			else if (numFound == 1)
				rpkg.representingNodes[node] = lastFound;
			else
				rpkg.representingNodes[node] = node;

		}
	}

	/*
	  //0 = not in sister group of blue clade; 1 = in regular sister;  2 = in alt sister

	static int inSister(MesquiteTree geneTree, int node, ThicketRenderingPackage rpkg, int mode){
		boolean inSister = false;
		boolean isYellow = false;
		if (mode == -1 || mode == 1 || mode == 3){ //don't bother to look if green mode or blue mode
			if (rpkg.yellowLine[node])
				isYellow = true;
			int mother = geneTree.motherOfNode(node);
			while (mother != geneTree.getRoot()){
				if (rpkg.blueDistance[mother] >=0){ //the mother has blue there or above
					if (rpkg.blueDistance[mother] == 1)
						inSister = true;
					if (rpkg.blueDistance[mother] == 0) Debugg.errln("should happen! Nonblue daughter has blue ancestor of distance 0");
					break;
				}
				if (rpkg.yellowLine[mother])
					isYellow = true;
				mother = geneTree.motherOfNode(mother);
			}
		}
		if (inSister){
			if (isYellow)
				return 2;
			return 1;
		}
		return 0;
	}
	/**/
	//Draws gene tree. If mode is -1, draws everything; mode 0, draws green. Mode 1, just blue and magenta, mode 2, just blue, mode 3, just magenta
	void drawGeneTree(MesquiteTree geneTree,int node, Graphics2D g, MesquiteTree speciesTree,  ThicketRenderingPackage rpkg, int mode) {
		if (mode >0 && rpkg.blueAncestryTipsInSpeciesTree==null)
			return;
		if (geneTree.nodeIsInternal(node)){
			/*======== for diagnosis *
			Color cccc = g.getColor();
			g.setColor(Color.red);
			g.drawString("" + node, (int)rpkg.gx[node]+2+node, (int)rpkg.gy[node]+node);
			//g.drawOval((int)rpkg.gx[node]-2, (int)rpkg.gy[node]-2, 4, 4);
			//g.drawString("" + blueDistance[node], (int)rpkg.gx[node], (int)rpkg.gy[node]);
			g.setColor(cccc);
			//========*/
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				drawGeneTree(geneTree,d, g, speciesTree, rpkg, mode);
				if (rpkg.representingNodes[node] == node && rpkg.representingNodes[d]>0) {
					int rD = rpkg.representingNodes[d];
					if (MesquiteDouble.isCombinable(rpkg.gx[node]) && MesquiteDouble.isCombinable(rpkg.gy[node]) && MesquiteDouble.isCombinable(rpkg.gx[rD]) && MesquiteDouble.isCombinable(rpkg.gy[rD])) {


						if (rpkg.blueAncestryTipsInSpeciesTree==null)
							drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], outerThickness);
						else {
							if (ThicketRenderingPackage.blueAncestralLineage(geneTree, rD, speciesTree, rpkg)){ //d == nodeOfTaxonInGeneTree || geneTree.isAncestor(d, nodeOfTaxonInGeneTree)){
								if (mode == -1 || mode == 1 || mode == 2){ // ancestral to blue tip. Draw BLUE
									Color c = g.getColor();
									g.setColor(colorAncestry);
									drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], focalThickness);
									g.setColor(c);
								}
							}
							else {
								//To highlight sister groups to blue clades.
								//blueDistance stores at each node the number of nodes below a pure blue clade. 
								//A node in a pure blue clade will have a distance of 0. If there is no blue in its clade, its distance with be -1.
								//Here we go in the daughter's ancestry to find the first blueDistance that is 0 or above.
								//If it finds that an ancestor has pure blue clade distance of 1, then the daughter will get a colour magenta. 

								int sh = ThicketRenderingPackage.inSister(geneTree, d, rpkg, mode);
								if (sh >0){// In sister to blue. Draw MAGENTA by default
									Color c = g.getColor();
									if (sh == 1)
										g.setColor(colorSister);
									else {
										g.setColor(colorAltSisterDarker);
										//rpkg.hasYellowInSister = true;
									}
									drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], focalThickness);
									g.setColor(c);
								}
								else if (mode <=0) // Normal branch. Draw GREEN
									drawBranch(g, rpkg.gx[node], rpkg.gy[node], rpkg.gx[rD], rpkg.gy[rD], outerThickness);
							}
						}
					}
				}
			}
		}
		else if (rpkg.blueAncestryTipsInSpeciesTree != null){  //terminal node; just count for sisterhoods
			int rNode = rpkg.representingNodes[node];
			if (!ThicketRenderingPackage.blueAncestralLineage(geneTree, rNode, speciesTree, rpkg)){
				int sh = ThicketRenderingPackage.inSister(geneTree, node, rpkg, mode);
				if (sh >0){// In sister to blue. Draw MAGENTA by default
					sisterhood[geneTree.taxonNumberOfNode(node)]++;
					if (sh > 1)
						altSisterhood[geneTree.taxonNumberOfNode(node)]++;

				}
			}

		}
	}

	/*.................................................................................................................*/



	void drawName(Graphics g, String name, int x, int y){
		Composite aC = ((Graphics2D)g).getComposite();
		((Graphics2D)g).setComposite(AlphaComposite.Src);
		g.drawString(name, x, y);
		((Graphics2D)g).setComposite(aC);

	}
	/*....##############################################################################....*/
	void flipTree(MesquiteTree speciesTree, Tree geneTree, Graphics g, boolean singleTree, ThicketRenderingPackage rpkg){
		if (treeDisplay.isUp()){
			//x's can state the same; y's need to be flipped over border
			//int newDepth = borders.topBorder;
			//int newTipsPos = treeDisplay.effectiveFieldTopMargin();
			int newDepth = rpkg.bottom-rpkg.top;
			int newTipsPos = rpkg.bottom;

			int oldTipsPos = treeDisplay.effectiveFieldTopMargin()+treeDisplay.getTipsMargin();
			double oldDepth = treeDisplay.getTreeDrawing().y[speciesTree.getRoot()]-oldTipsPos;

			for (int gNode = 0; gNode<rpkg.gy.length; gNode++){
				if (rpkg.gy[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gy[gNode])){
					rpkg.gy[gNode] = newTipsPos-((rpkg.gy[gNode]-oldTipsPos)*newDepth/oldDepth);
				}
			}

			if (singleTree) drawName(g, "Tree " + treeShown + ": " + geneTree.getName(), treeDisplay.effectiveFieldLeftMargin(), 20);
			//DRAW NAME IF SINGLE
		}
		else if (treeDisplay.isDown()){
			//x's can state the same; y's need to be flipped over border
			//int newTipsPos = treeDisplay.effectiveFieldTopMargin() + treeDisplay.effectiveFieldHeight();
			//int newDepth = treeDisplay.getFieldHeight() - newTipsPos;
			int newTipsPos = rpkg.top;
			int newDepth = rpkg.bottom-rpkg.top;

			int oldTipsPos = treeDisplay.effectiveFieldHeight()+treeDisplay.effectiveFieldTopMargin()-treeDisplay.getTipsMargin();
			double oldDepth = oldTipsPos-treeDisplay.getTreeDrawing().y[speciesTree.getRoot()];
			for (int gNode = 0; gNode<rpkg.gy.length; gNode++){
				if (rpkg.gy[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gy[gNode])){
					rpkg.gy[gNode] = newTipsPos+((oldTipsPos-rpkg.gy[gNode])*newDepth/oldDepth);

				}
			}
			if (singleTree) drawName(g,"Tree " + treeShown + ": " + geneTree.getName(), treeDisplay.effectiveFieldLeftMargin(), newTipsPos-20);

		}
		else if (treeDisplay.isRight()){
			//y's can state the same; x's need to be flipped over border
			//	int newTipsPos = treeDisplay.effectiveFieldLeftMargin() + treeDisplay.effectiveFieldWidth();
			//	int newDepth = treeDisplay.getFieldWidth() - newTipsPos;
			int newTipsPos = rpkg.left;
			int newDepth =rpkg.right - rpkg.left;

			int oldTipsPos = treeDisplay.effectiveFieldWidth()+treeDisplay.effectiveFieldLeftMargin()-treeDisplay.getTipsMargin();
			double oldDepth = oldTipsPos-treeDisplay.getTreeDrawing().x[speciesTree.getRoot()];

			for (int gNode = 0; gNode<rpkg.gx.length; gNode++){
				if (rpkg.gx[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gx[gNode])){
					rpkg.gx[gNode] = newTipsPos+((oldTipsPos-rpkg.gx[gNode])*newDepth/oldDepth);

				}
			}
			if (singleTree) drawName(g,"Tree " + treeShown + ": " + geneTree.getName(), newTipsPos, treeDisplay.effectiveFieldTopMargin()+10);

		}
		else if ( treeDisplay.isLeft()){
			//y's can state the same; x's need to be flipped over border
			//int newTipsPos = treeDisplay.effectiveFieldLeftMargin();
			//int newDepth = borders.leftBorder;
			int newTipsPos = rpkg.right;
			int newDepth =rpkg.right - rpkg.left;

			int oldTipsPos = treeDisplay.effectiveFieldLeftMargin()+treeDisplay.getTipsMargin();
			double oldDepth = treeDisplay.getTreeDrawing().x[speciesTree.getRoot()]-oldTipsPos;

			for (int gNode = 0; gNode<rpkg.gx.length; gNode++){
				if (rpkg.gx[gNode]>0 && MesquiteDouble.isCombinable(rpkg.gx[gNode])){
					rpkg.gx[gNode] = newTipsPos-((rpkg.gx[gNode]-oldTipsPos)*newDepth/oldDepth);
				}
			}
			if (singleTree) drawName(g,"Tree " + treeShown + ": " + geneTree.getName(), newTipsPos, treeDisplay.effectiveFieldBottomMargin()+10);
		}
	}

	/*
	 * void speciesTip(MesquiteTree speciesTree, Graphics g, boolean singleTree, RenderingPackage rpkg){
		if (treeDisplay.isUp()){
			int newTipsPos = rpkg.bottom;
		}
		else if (treeDisplay.isDown()){
			int newTipsPos = rpkg.top;
		}
		else if (treeDisplay.isRight()){
			int newTipsPos = rpkg.left;
		}
		else if ( treeDisplay.isLeft()){
			int newTipsPos = rpkg.right;
		}
	}
	 */

	/*.................................................................................................................*/

	/*	void groupTrees(Taxa taxa, MesquiteTree speciesTree, int drawnSpeciesRoot, MesquiteTree geneTree, RenderingPackage rpkg){
		rpkg.hasYellowInSister = false;
		//then using current tip places, do simply draw down diagonal tree
		resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
		findRepresentingNode(geneTree, geneTree.getRoot(), speciesTree, drawnSpeciesRoot, rpkg);
		//paintYellowBlue(geneTree, geneTree.getRoot(), speciesTree, drawnSpeciesRoot, rpkg);
	}

	/*....##############################################################################....*/
	Color colorNeutral, colorAncestry, colorSister, colorAltSister, colorNeutralSoft, colorAltSisterDarker;

	void placeAndDrawGeneTree(Taxa taxa, MesquiteTree speciesTree, int drawnSpeciesRoot, MesquiteTree geneTree, Graphics g, boolean singleTree, ThicketRenderingPackage rpkg){
		colorNeutral = ColorDistribution.getStandardColor(module.whichColorNeutral);
		colorAncestry = ColorDistribution.getStandardColor(module.whichColorAncestry);
		colorSister = ColorDistribution.getStandardColor(module.whichColorSister);
		colorAltSister = ColorDistribution.getStandardColor(module.whichColorAltSister);
		colorAltSisterDarker = ColorDistribution.darker(colorAltSister, 0.7);
		colorNeutralSoft = ColorDistribution.brighter(colorNeutral, 0.3);
		//rpkg.hasYellowInSister = false;
		//then using current tip places, do simply draw down diagonal tree
		resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
		Double2DArray proximities = (Double2DArray)geneTree.getAttachment("Proximities");
		if (proximities == null){
			if (geneTree.countTaxaInCommon(speciesTree)>=3) Debugg.errln("NO PROXIMITIES ############ " + geneTree.writeTreeByNodeNumbers());
		}
		else {
			rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());

			ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, drawnSpeciesRoot, countOfTreesWithTip, rpkg, ThicketRenderingPackage.altSisterNR);

			nodeLocsGeneTreeWithoutLengths(geneTree, geneTree.getRoot(), speciesTree, drawnSpeciesRoot, proximities, treeDisplay.getTreeDrawing(), rpkg);
			if (!module.showOnTop && (treeDisplay.isUpDownRightLeft())){
				flipTree(speciesTree, geneTree, g, singleTree, rpkg);
			}
			//Draws gene tree. If mode is -1, draws everything; mode 0, draws green. Mode 1, just blue and magenta, mode 2, just blue, mode 3, just magenta
			if (rpkg.blueAncestryTipsInSpeciesTree==null){
				g.setColor(colorNeutral);
				drawGeneTree(geneTree, geneTree.getRoot(), (Graphics2D)g, speciesTree, rpkg, -1);
			}
			else {
				if (treeShown>=0)
					g.setColor(colorNeutral); //just one tree, a bit stronger
				else
					g.setColor(colorNeutralSoft);
				if (module.hideUnhighlighted){
					drawGeneTree(geneTree, geneTree.getRoot(), (Graphics2D)g, speciesTree, rpkg, 1);
				}
				else {
					drawGeneTree(geneTree, geneTree.getRoot(), (Graphics2D)g, speciesTree, rpkg, -1);
				}
			}
			//	boolean separateYellow = isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg);
			//	if (separateYellow != rpkg.hasYellowInSister)
			//		Debugg.errln("yellow clash -- rpkg.hasYellowInSister " + rpkg.hasYellowInSister  + " separateYellow " + separateYellow + " " + geneTree.getName());
		}

	}
	/*....##############################################################################....*/
	/*....#############################  FILTERING  ######################################....*/
	/*....##############################################################################....*
	//Does the tree have the yellow spot in the sister?
	static boolean isYellowInSister(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  ThicketRenderingPackage rpkg) {
		if (geneTree.nodeIsInternal(node)){
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				boolean yes = isYellowInSister(geneTree,d, speciesTree, rpkg);
				if (yes)
					return true;
				if (rpkg.representingNodes[node] == node && rpkg.representingNodes[d]>0) {
					int rD = rpkg.representingNodes[d];
					if (rpkg.blueAncestryTipsInSpeciesTree !=null){
						if (!ThicketRenderingPackage.highlightedLineage(geneTree, rD, speciesTree, rpkg)){
							int sh = ThicketRenderingPackage.inSister(geneTree, d, rpkg, -1);
							if (sh >1)// In yellow sister to blue
								return true;
						}
					}
				}
			}
		}
		return false;
	}
	/*....##############################################################################....*/
	/*....##############################################################################....*/
	/*....##############################################################################....*/
/*
	//MesquiteTree geneTree = new MesquiteTree(taxa);
	//geneTree.setToClone(gT); //clone gene tree because we don't want to change it
	int getNumGeneTreesToDraw(){
		int numGeneTreesToDraw = 0;
		boolean useSelection = originalTreeVector.anySelected() && module.showClumps.getValue();
		for (int i = 0; i< modifiedTreeVector.size(); i++){
			Tree geneTreeModified = (Tree)modifiedTreeVector.elementAt(i);
			if ((!useSelection || originalTreeVector.isSelected(i)) && geneTreeModified.numberOfTerminalsInClade(geneTreeModified.getRoot())>=3)
				numGeneTreesToDraw++;
		}
		return numGeneTreesToDraw;
	}
/**/

	int drawOnTreeInner(Tree tree, int drawnRoot, Graphics g, boolean printing) {
		int bail = bailoutCondition('*');
		if (bail != 0)
			return bail;
	//	numGeneTreesDrawn = 0;
		Taxa taxa = tree.getTaxa();
		/* */
		MesquiteTree speciesTreeCloneTemp = tree.cloneTree();
		if (drawnRoot >0 && drawnRoot != tree.getRoot())
			speciesTreeCloneTemp.pruneTaxaOutsideClade(drawnRoot, false);
		MesquiteTree speciesTree = SogaUtil.cloneCompact(speciesTreeCloneTemp); //make clone just in case
		int newDrawnRoot = speciesTree.getRoot();
		/*	*
		MesquiteTree speciesTree = cloneCompact(tree); //make clone just in case
		int newDrawnRoot = drawnRoot;
		/* */

	//	int numGeneTreesToDraw = getNumGeneTreesToDraw();



		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree =  ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ThicketRenderingPackage.blueAncestryNR);
		rpkg.speciesTree = speciesTree;
		rpkg.drawnRoot = newDrawnRoot;
		//		/** Returns array of correspondences, in Nth place being the node number of the second tree that corresponds to node N in the first tree */
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, tree);

		if (treeDisplay.isUp()){
			rpkg.top = 0;
			rpkg.left = treeDisplay.effectiveFieldLeftMargin();
			rpkg.bottom = borders.topBorder;
			rpkg.right = treeDisplay.effectiveFieldWidth();
		}
		else if (treeDisplay.isDown()){
			rpkg.top = treeDisplay.effectiveFieldTopMargin() + treeDisplay.effectiveFieldHeight();
			rpkg.left = treeDisplay.effectiveFieldLeftMargin();
			rpkg.bottom = treeDisplay.getFieldHeight();
			rpkg.right = treeDisplay.effectiveFieldWidth();
		}
		else if (treeDisplay.isRight()){
			rpkg.top = treeDisplay.effectiveFieldTopMargin();
			rpkg.left = treeDisplay.effectiveFieldLeftMargin() + treeDisplay.effectiveFieldWidth();
			rpkg.right = treeDisplay.getFieldWidth();
			rpkg.bottom = treeDisplay.effectiveFieldHeight();
		}
		else if ( treeDisplay.isLeft()){
			rpkg.top = treeDisplay.effectiveFieldTopMargin();
			rpkg.left = 0;
			rpkg.right = borders.leftBorder;
			rpkg.bottom = treeDisplay.effectiveFieldHeight();
		}			

		//anyExcluded = ArcUtils.anyDesignatedNodes((MesquiteTree)speciesTree, excludeNR);
		Composite composite = ColorDistribution.getComposite(g);
		/*if (treeShown>=0){
		}
		else {
			if (numGeneTreesToDraw >1000)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite01);  //01  good for 1000
			else if (numGeneTreesToDraw >500)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite03);  //005
			else if (numGeneTreesToDraw >100)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite05);  //03  good for 400
			else if (numGeneTreesToDraw >20)
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite1);  
			else
				ColorDistribution.setComposite(g, ColorDistribution.alphaComposite5);
			focalThickness = minMax((float)(300.0/numGeneTreesToDraw), 1f, 4f); //  good for 400
			rootDaughterThickness = minMax((float)(200.0/numGeneTreesToDraw), 0.1f, 3f);
			outerThickness = minMax((float)(50.0/numGeneTreesToDraw), 0.1f, 1f);
			if (printing)
				focalThickness = 1;
			focalThickness = 1;
			rootDaughterThickness = 1;
			outerThickness = 1;
		}*/
		Color c = g.getColor();
		if (treeShown>=0){
			ColorDistribution.setComposite(g, ColorDistribution.alphaComposite5);
			focalThickness = 6;
			rootDaughterThickness = 4;
			outerThickness = 2;
			if (getShownOriginalNumber(treeShown)<modifiedTreeVector.size()){
				sisterhood = IntegerArray.resetArrayAtLeast(sisterhood, taxa.getNumTaxa());
				altSisterhood = IntegerArray.resetArrayAtLeast(altSisterhood, taxa.getNumTaxa());
				countOfTreesWithTip = IntegerArray.resetArrayAtLeast(countOfTreesWithTip, taxa.getNumTaxa());
				int ig = getShownOriginalNumber(treeShown);
				if (ig<0 || ig > modifiedTreeVector.size()){ //should have checked and recalculated!
					if (ig<0)
						ig = 0;
					else
						ig = modifiedTreeVector.size()-1;
				}
				MesquiteTree geneTree = (MesquiteTree)modifiedTreeVector.elementAt(ig);
				if (geneTree == null)
					Debugg.errln("gene tree null");
				else
					placeAndDrawGeneTree(taxa, speciesTree, newDrawnRoot, geneTree, g, true, rpkg);
			}
		}
		else { //thicketImage is ready (checked in bailoutCondition) OR we are drawing directly
			//if (module.renderOffscreen){
			Composite ccomp = ColorDistribution.getComposite(g);
			Graphics2D g2d = (Graphics2D)g;
			g2d.setComposite(AlphaComposite.Src); 
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g2d.setClip(null);
			/*	Color cc = g.getColor();
				g.setColor(treeDisplay.getBackground());
				g.fillRect(rpkg.left, rpkg.top, rpkg.right-rpkg.left, rpkg.bottom-rpkg.top);
				g.setColor(cc);*/
			g.drawImage(thicketImage, rpkg.left, rpkg.top, treeDisplay);
			((Graphics2D)g).setComposite(ccomp);
		}
		/*	else { //Draw directly
				sisterhood = IntegerArray.resetArrayAtLeast(sisterhood, taxa.getNumTaxa());
				altSisterhood = IntegerArray.resetArrayAtLeast(altSisterhood, taxa.getNumTaxa());
				countOfTipInTree = IntegerArray.resetArrayAtLeast(countOfTipInTree, taxa.getNumTaxa());
				for (int ig = 0; ig< numGeneTreesToDraw; ig++){
					bail = bailoutCondition('.');
					if (bail != 0)
						return bail;
					MesquiteTree geneTree = (MesquiteTree)modifiedTreeVector.elementAt(ig);
					MesquiteWindow.tickClock("Drawing thicket, tree " + (ig+1), true);
					placeAndDrawGeneTree(taxa, speciesTree, newDrawnRoot,geneTree, g, false, rpkg);
					numGeneTreesDrawn ++;
				}
				if (module.showSisterhoodSpots){
					//int maxSisterhood = IntegerArray.maximum(sisterhood);
					int maxCount = IntegerArray.maximum(countOfTipInTree);
					double maxRatio = 0;
					for (int i=0; i<sisterhood.length; i++){
						if (countOfTipInTree[i]>0 && (1.0*sisterhood[i])/countOfTipInTree[i]>maxRatio)
							maxRatio = (1.0*sisterhood[i])/countOfTipInTree[i];
					}
					if (maxRatio>0)
						drawSisterhoodSpots(speciesTree, speciesTree.getRoot(), sisterhood, maxRatio, maxCount, g,  rpkg);
				}

			}

		}*/

		MesquiteWindow.hideClock();
		//	ColorDistribution.setComposite(g, composite);
		//	g.setColor(c);

		legendMessage = "Trees placed by approximate matches of clade composition with primary tree , NOT based on evolutionary theory.";
		if (numGeneTreesDrawn>0)
			legendMessage += "\n" + numGeneTreesDrawn + " trees drawn";
		return 0;
	}

	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	BufferedImage thicketImage = null;
	int previousOrientation = -120;
	ThicketRenderingPackage lastRendered = null;
	boolean thicketImageIsReady(){
		if (oldDrawnRoot != treeDisplay.getTreeDrawing().getDrawnRoot()){
			Debugg.errln("change in drawnRoot");
			thicketImage = null;
			numGeneTreesDrawn = 0;
			return false;
		}
		if (thicketImage == null)
			return false;
		if (lastRendered == null) {
			numGeneTreesDrawn = 0;
			return false;
		}
		return (rpkgBigEnough(lastRendered));

	}
	
	boolean showingClumps(){
		return module.showClumps.getValue() && ArcUtils.anyDesignatedRec(displayTree(), treeDisplay.getTreeDrawing().getDrawnRoot(), ThicketRenderingPackage.blueAncestryNR);
		
	}

	boolean calculatePassesFilter(MesquiteTree geneTree, int ig, MesquiteTree speciesTree, ThicketRenderingPackage rpkg){
		if (!showingClumps())
			return true;
		if (false)
			return originalTreeVector.isSelected(ig);
		else {
			resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
			rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
			ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), countOfTreesWithTip, rpkg, ThicketRenderingPackage.altSisterNR);
			return ThicketRenderingPackage.isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg);
		}
	}


	TreeClumps findTreesWithAtLeast3(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree speciesTree){
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(), speciesTree.getTaxa().getNumTaxa());
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3)
				clumps.assignments[ig]= 0;
			else
				clumps.assignments[ig] = -2; //too small
		}
		return clumps;
	}
	TreeClumps findClumpsSelection(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree speciesTree){
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(),  speciesTree.getTaxa().getNumTaxa());
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
				if (originalTreeVector.isSelected(ig))
					clumps.assignments[ig] = 0;
				else 
					clumps.assignments[ig]= 1;
			}
			else
				clumps.assignments[ig] = -2; //too small
		}
		return clumps;
	}
	TreeClumps findClumpsYellow(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree speciesTree){
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(), speciesTree.getTaxa().getNumTaxa());
		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree = ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ThicketRenderingPackage.blueAncestryNR);
		rpkg.speciesTree = speciesTree;
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, originalTree);
		rpkg.drawnRoot = speciesTree.getRoot();
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
				resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
				rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
				ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), countOfTreesWithTip, rpkg, ThicketRenderingPackage.altSisterNR);
				if (ThicketRenderingPackage.isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg))
					clumps.assignments[ig] = 0;
				else 
					clumps.assignments[ig]= 1;
			}
			else clumps.assignments[ig] = -2; //too small
		}
		return clumps;
	}

	void countMoons(MesquiteTree geneTree,int node, MesquiteTree speciesTree,  ThicketRenderingPackage rpkg, int[] sisterPopularity) {
		if (rpkg.blueAncestryTipsInSpeciesTree==null)
			return;
		if (geneTree.nodeIsInternal(node)){			
			for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
				countMoons(geneTree,d, speciesTree, rpkg, sisterPopularity);
			}
		}
		else if (rpkg.blueAncestryTipsInSpeciesTree != null){  //terminal node; just count for sisterhoods
			int rNode = rpkg.representingNodes[node];
			if (!ThicketRenderingPackage.blueAncestralLineage(geneTree, rNode, speciesTree, rpkg)){
				int sh = ThicketRenderingPackage.inSister(geneTree, node, rpkg, -1);
				if (sh >0)
					sisterPopularity[geneTree.taxonNumberOfNode(node)]++;
			}

		}
	}

	NameReference popularSisterNR = NameReference.getNameReference("popularSisterThicket");
	TreeClumps findClumpsMostPopularSisters(TreeClumps clumps, ListableVector geneTrees, TreeVector originalTreeVector, MesquiteTree speciesTree){
		Debugg.errln("findClumpsMostPopularSisters ============");
		if (clumps == null)
			clumps = new TreeClumps();
		clumps.reset(geneTrees.size(),speciesTree.getTaxa().getNumTaxa());
		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree = ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ThicketRenderingPackage.blueAncestryNR);
		rpkg.speciesTree = speciesTree;
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, originalTree);
		rpkg.drawnRoot = speciesTree.getRoot();
		int[] sisterPopularity = new int[speciesTree.getTaxa().getNumTaxa()];
		int atLeast3 = 0;
		//first, get count of number of trees with at least 3
		for (int ig = 0; ig< geneTrees.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3)
				atLeast3++;
			else
				clumps.assignments[ig] = -2;

		}
		//loop for popularity
		short iClump = 0;
		int oldNumInAnyClump = 0;
		while (iClump == 0 || (clumps.numInAnyClump() > oldNumInAnyClump)){
			oldNumInAnyClump = clumps.numInAnyClump();
			Debugg.errln("iClump " + iClump + " in any " + clumps.numInAnyClump() + " " + atLeast3);
			IntegerArray.zeroArray(sisterPopularity);

			//first, count sisterhood in all tips in all gene trees
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3 && clumps.assignments[ig]<0){
					resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
					rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
					ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), countOfTreesWithTip, rpkg, ThicketRenderingPackage.altSisterNR);
					countMoons(geneTree, geneTree.getRoot(), speciesTree, rpkg, sisterPopularity);
				}
			}
			int bestSister = IntegerArray.indexOfMaximum(sisterPopularity);
			clumps.notableSisterTaxon[iClump] = bestSister;
			Debugg.errln("bestsister taxn" + bestSister + " node " + speciesTree.nodeOfTaxonNumber(bestSister));
			speciesTree.setAssociatedBit(popularSisterNR, speciesTree.nodeOfTaxonNumber(bestSister), true);

			//second, find tip with greatest sisterhood, designate as marked yellow, then find clump of trees
			for (int ig = 0; ig< geneTrees.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)geneTrees.elementAt(ig);
				if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3 && clumps.assignments[ig]<0){
					resetNodeLocStorage(geneTree.getNumNodeSpaces(), rpkg);
					rpkg.representingNodes = IntegerArray.resetArrayAtLeast(rpkg.representingNodes, geneTree.getNumNodeSpaces());
					ThicketRenderingPackage.findRepresentingNodeAndMarkBlueYellow(geneTree, geneTree.getRoot(), speciesTree, speciesTree.getRoot(), countOfTreesWithTip, rpkg, popularSisterNR);
					if (ThicketRenderingPackage.isYellowInSister(geneTree, geneTree.getRoot(), speciesTree, rpkg))
						clumps.assignments[ig] = iClump;
				}
				//	else clumps.assignments[ig] = -2; //too small
			}
			speciesTree.setAssociatedBit(popularSisterNR, bestSister, false);
			Debugg.errln("inAny " + clumps.numInAnyClump() + " >=3 " + clumps.numWithAtLeast3() + " atLeast3 " +  atLeast3 +"  vclump0  " + clumps.numInClump((short)0) + " clump1 " + clumps.numInClump((short)1) );
			iClump++;
		}
		//	}
		return clumps;
	}


	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	/* ~ TTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTTT ~*/
	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/
	long startRender;
	void renderThicket(){
		if (module.userStarting){
			treeDisplay.accumulateRequestsFromExtras(rememberedCleanedSpeciesTree);
			treeDisplay.redoCalculations(135518);
			module.userStarting = false;
		}
		thicketImage = null;
		numGeneTreesDrawn = 0;
		if (!module.renderOffscreen || calculationsStale || paused)
			return;


		//Debugg.errln(" @@@@@@ RENDERING THICKET @@@@@");
		//Debugg.errStackTrace();
		startRender = System.currentTimeMillis();
		/**/
		Taxa taxa = rememberedCleanedSpeciesTree.getTaxa();
		int drawnRoot = treeDisplay.getTreeDrawing().getDrawnRoot();
		oldDrawnRoot = drawnRoot;

		/* */	
		MesquiteTree speciesTreeCloneTemp = rememberedCleanedSpeciesTree.cloneTree();
		if (drawnRoot >0 && drawnRoot != rememberedCleanedSpeciesTree.getRoot())
			speciesTreeCloneTemp.pruneTaxaOutsideClade(drawnRoot, false);
		MesquiteTree speciesTree = SogaUtil.cloneCompact(speciesTreeCloneTemp); //make clone just in case

		int newDrawnRoot = speciesTree.getRoot();
		/* *
		MesquiteTree speciesTree = cloneCompact(myTree); //make clone just in case
		int newDrawnRoot = drawnRoot;
/**/


		ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
		rpkg.blueAncestryTipsInSpeciesTree = ArcUtils.findDesignatedNodes((MesquiteTree)speciesTree, ThicketRenderingPackage.blueAncestryNR);
		rpkg.speciesTree = speciesTree;
		rpkg.originalFromLocalSpeciesNodes = TreeUtil.getNodeCorrespondenceWithOther(speciesTree, originalTree);
		rpkg.drawnRoot = newDrawnRoot;
		setBounds(rpkg, false);
		lastRendered = rpkg.cloneRP();
		focalThickness = 1;
		rootDaughterThickness = 1;
		outerThickness = 1;


		java.awt.GraphicsConfiguration gc = treeDisplay.getGraphicsConfiguration();
		if (gc == null) {
			gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
					.getDefaultScreenDevice().getDefaultConfiguration();
		}
		int numThreads = module.numThreads;

		numGeneTreesDrawn = 0;
		sisterhood = IntegerArray.resetArrayAtLeast(sisterhood, taxa.getNumTaxa());
		altSisterhood = IntegerArray.resetArrayAtLeast(altSisterhood, taxa.getNumTaxa());
		countOfTreesWithTip = IntegerArray.resetArrayAtLeast(countOfTreesWithTip, taxa.getNumTaxa());

		//========  FILTER ===================

		if (showingClumps() && module.treeClumper != null){
			treeClumps = module.treeClumper.findClumps(treeClumps, modifiedTreeVector, originalTreeVector, originalTree, speciesTree);
		}
		else
			treeClumps = findTreesWithAtLeast3(treeClumps, modifiedTreeVector, originalTreeVector, speciesTree);
		/*Bits.resetArrayAtLeast(treePassesFilter, originalNumGeneTrees);
		for (int ig = 0; ig< modifiedTreeVector.size(); ig++){
			MesquiteTree geneTree = (MesquiteTree)modifiedTreeVector.elementAt(ig);
			if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
				numGeneTreesAtLeast3++;
				treePassesFilter[ig] = calculatePassesFilter(geneTree, ig, speciesTree, rpkg);
				if (treePassesFilter[ig])
					numGeneTreesToDraw++;
			}
		}*/
		//Debugg.errln("highest clump " + treeClumps.getHighestClumpValue() + " clumpShown " + clumpShown);
		int numGeneTreesToDraw = treeClumps.numWithAtLeast3();
		if (showingClumps())
			numGeneTreesToDraw = treeClumps.numInClump((short)clumpShown);
		setDefaultScrollText();
		//=============================================

		if (taxa.getNumTaxa()>200)
			module.logln("Rendering " + numGeneTreesToDraw + " trees");
		Composite composite = ColorDistribution.alphaComposite02;
		if (numGeneTreesToDraw >1000)
			composite = ColorDistribution.alphaComposite02;  //01  good for 1000
		else if (numGeneTreesToDraw >500)
			composite = ColorDistribution.alphaComposite03;  //005
		else if (numGeneTreesToDraw >100)
			composite = ColorDistribution.alphaComposite03;  //03  good for 400
		else if (numGeneTreesToDraw >20)
			composite =  ColorDistribution.alphaComposite1;  
		else
			composite = ColorDistribution.alphaComposite5;

		int totalDrawn = 0;

		if (numThreads <=1){  //single thread; just render
			BufferedImage bufferedImage = gc.createCompatibleImage(rpkg.right-rpkg.left, rpkg.bottom-rpkg.top, Transparency.TRANSLUCENT);
			Graphics2D g2d = bufferedImage.createGraphics();
			g2d.setComposite(composite); 
			g2d.setClip(null);
			// Optional: Enable anti-aliasing for smoother shapes and text
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
			g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2d.setBackground(new Color(0, true));
			g2d.clearRect(0, 0, rpkg.right-rpkg.left, rpkg.bottom-rpkg.top);
			Bits.allFalse(treesDrawn);
			for (int ig = 0; ig< modifiedTreeVector.size(); ig++){
				MesquiteTree geneTree = (MesquiteTree)modifiedTreeVector.elementAt(ig);
				if ((!showingClumps() || treeClumps == null || treeClumps.assignments == null ||ig >= treeClumps.assignments.length  ||  treeClumps.assignments[ig]== clumpShown) && geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
					MesquiteWindow.tickClock("Drawing thicket, tree " + (ig+1), true);
					placeAndDrawGeneTree(taxa, speciesTree, newDrawnRoot,geneTree, g2d, false, rpkg);
					treesDrawn[ig] = true;		}
				numGeneTreesDrawn ++;
			}
			if (module.showSisterhoodSpots.getValue()){
				//int maxSisterhood = IntegerArray.maximum(sisterhood);
				int maxCount = IntegerArray.maximum(countOfTreesWithTip);
				double maxRatio = 0;
				for (int i=0; i<sisterhood.length; i++){
					if (countOfTreesWithTip[i]>0 && (1.0*sisterhood[i])/countOfTreesWithTip[i]>maxRatio)
						maxRatio = (1.0*sisterhood[i])/countOfTreesWithTip[i];
				}
				maxSisterSpot = 30;
				if (maxSisterSpot>treeDisplay.getTaxonSpacing()*1.5)
					maxSisterSpot = treeDisplay.getTaxonSpacing()*1.5;
				if (maxRatio>0)
					drawSisterhoodSpots(speciesTree, speciesTree.getRoot(), sisterhood, maxRatio, maxCount, g2d,  rpkg);
			}
			totalDrawn = numGeneTreesDrawn;
			g2d.dispose();
			thicketImage =  bufferedImage;
			/* ------------------- */	
		}
		else { // multithreaded #########################################################
			int numPerThread = modifiedTreeVector.size()/numThreads;
			if (modifiedTreeVector.size()>100){
				module.logln("Rendering thicket on " + numThreads + " threads");
			}
			ThicketRenderThread[] threads = new ThicketRenderThread[numThreads];
			BufferedImage[] threadImages = new BufferedImage[numThreads];
			for (int thread = 0; thread < numThreads; thread++){
				BufferedImage bufferedImage = gc.createCompatibleImage(rpkg.right-rpkg.left, rpkg.bottom-rpkg.top, Transparency.TRANSLUCENT);
				threadImages[thread] = bufferedImage;
			}
			Bits.allFalse(treesDrawn);
			for (int thread = 0; thread < numThreads; thread++){
				BufferedImage bufferedImage = threadImages[thread];
				int first = thread*numPerThread;
				int last = (thread+1)*numPerThread-1;
				if (thread == numThreads-1)
					last = modifiedTreeVector.size()-1;
				threads[thread] = new ThicketRenderThread(bufferedImage, composite, rpkg.cloneRP(), first, last);

				threads[thread].start();
			}
			boolean done = false;
			while (!done){
				try{
					Thread.sleep(10);
				}
				catch (Exception e){
					Debugg.errln("EXCEPTION " + e);
					done = true;
				}
				boolean anyContinuing = false;
				for (int thread = 0; thread < numThreads && !anyContinuing; thread++){
					if (!threads[thread].done)
						anyContinuing = true;
				}
				done = !anyContinuing;
			}
			totalDrawn = 0;
			for (int thread = 0; thread < numThreads; thread++)
				totalDrawn += threads[thread].localNumTreesDrawn;

			BufferedImage tempThicket = gc.createCompatibleImage(rpkg.right-rpkg.left, rpkg.bottom-rpkg.top, Transparency.TRANSLUCENT);
			Graphics2D gThicket = tempThicket.createGraphics();
			// Optional: configure quality rendering hints
			gThicket.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			gThicket.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

			// Draw the thread images
			for (int thread = 0; thread < numThreads; thread++){
				gThicket.drawImage(threadImages[thread], 0, 0, null);
			}
			if (module.showSisterhoodSpots.getValue()){
				//int maxSisterhood = IntegerArray.maximum(sisterhood);
				int maxCount = IntegerArray.maximum(countOfTreesWithTip);
				double maxRatio = 0;
				for (int i=0; i<sisterhood.length; i++){
					if (countOfTreesWithTip[i]>0 && (1.0*sisterhood[i])/countOfTreesWithTip[i]>maxRatio)
						maxRatio = (1.0*sisterhood[i])/countOfTreesWithTip[i];
				}
				maxSisterSpot = 30;
				if (maxSisterSpot>treeDisplay.getTaxonSpacing()*1.5)
					maxSisterSpot = treeDisplay.getTaxonSpacing()*1.5;
				if (maxRatio>0)
					drawSisterhoodSpots(speciesTree, speciesTree.getRoot(), sisterhood, maxRatio, maxCount, gThicket,  rpkg);
			}
			gThicket.dispose();
			if (System.currentTimeMillis()-startRender>100000)
				MesquiteMessage.beep();
			thicketImage = tempThicket;
		}//#########################################################  multithreaded 

		long totalTime = System.currentTimeMillis() - startRender;
		//if (totalTime>1000)
		module.logln("Rendered " + totalDrawn  + " trees in " + MesquiteDouble.toString4(totalTime/1000.0) + " seconds");
		previousOrientation = treeDisplay.getOrientation();
		numGeneTreesDrawn = totalDrawn;
		setDefaultScrollText();
		/* *
		BufferedImage bufferedImage2 = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2d2 = bufferedImage2.createGraphics();
		// Optional: Enable anti-aliasing for smoother shapes and text
		g2d2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2d2.setBackground(Color.WHITE);
		g2d2.clearRect(0, 0, 100, 100);
		g2d2.setColor(Color.red);
		g2d2.fillOval(0, 0, 100, 100);
		g2d2.dispose(); 
		return bufferedImage2;
		/**/
		/*if (pleaseUpdateSelection){
			updateSelection(module.selectionCriterion, true);
			pleaseUpdateSelection = false;
			treeDisplay.repaint();
		}*/
	}
	int numRenderedSoFar = 0;

	class ThicketRenderThread extends Thread {
		BufferedImage bufferedImage;
		Composite composite;
		ThicketRenderingPackage rpkg;
		int first, last;
		boolean done = false;
		int localNumTreesDrawn = 0;
		public ThicketRenderThread(BufferedImage bufferedImage, Composite composite, ThicketRenderingPackage rpkg, int first, int last){
			super();
			this.bufferedImage = bufferedImage;
			this.composite = composite;
			this.rpkg = rpkg;
			this.first = first;
			this.last = last;
			//Debugg.errln(">>>>>>RENDER rpkg dr " + rpkg.drawnRoot + " sptree " + rpkg.speciesTree.writeTreeWithNodeNumbers());
		}

		public void run(){
			//Debugg.errln("Rendering thread with trees " + first + " to " + last);
			Graphics2D g2d = bufferedImage.createGraphics();
			g2d.setComposite(composite); 
			g2d.setClip(null);
			// Optional: Enable anti-aliasing for smoother shapes and text
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
			g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2d.setBackground(new Color(0, true));
			g2d.clearRect(0, 0, rpkg.right-rpkg.left, rpkg.bottom-rpkg.top);

			//do not reset sisterhood  & altSisterhood because shared by all threads
			localNumTreesDrawn = 0;

			//	boolean filterPresent = Bits.anyBitsOn(treeClumps);
			//boolean useSelection = originalTreeVector.anySelected() && module.showClumps.getValue();
			for (int ig = first; ig<=last; ig++){
				if (!showingClumps() || treeClumps == null || treeClumps.assignments == null || ig >= treeClumps.assignments.length  || treeClumps.assignments[ig] == clumpShown){
					MesquiteTree geneTree = (MesquiteTree)modifiedTreeVector.elementAt(ig);
					if (geneTree.numberOfTerminalsInClade(geneTree.getRoot())>=3){
						MesquiteWindow.tickClock("Drawing thicket, tree " + (ig+1), true);
						placeAndDrawGeneTree(rpkg.speciesTree.getTaxa(), rpkg.speciesTree, rpkg.drawnRoot,geneTree, g2d, false, rpkg);
						localNumTreesDrawn++;
						treesDrawn[ig] = true;		
					}

					numGeneTreesDrawn ++;
					/*long memoryUsedAtTheMoment = MesquiteTrunk.getMemoryUsed();
				if (memoryUsedAtTheMoment > maxMemoryUsed)
					maxMemoryUsed = memoryUsedAtTheMoment;
					 */
					if (System.currentTimeMillis() - startRender>5000 && last-first>100 && ig != 0) {
						if ((numGeneTreesDrawn+1) % 100 == 0)
							module.log(" " + (numGeneTreesDrawn+1));
						else if ((numGeneTreesDrawn+1)  % 10 == 0)
							module.log(".");
					}
				}
			}
			g2d.dispose();
			done = true;
		}
	}

	/* ~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~*/

	/*....##############################################################################....*/
	boolean verboseOnBailout = false;
	int bailoutCondition(char where){
		if (thicketImage != null && treeShown<0)
			return 1;
		if (repaintsRequested>0 && treeShown<0){ //there are other queued repaints, so just get out!
			if (verboseOnBailout) Debugg.errln("bail? repaintsRequested " + repaintsRequested + " forgiveTooManyRepaints " + forgiveTooManyRepaints);
			if (forgiveTooManyRepaints){
				repaintsRequested = 0;
				forgiveTooManyRepaints = false;
				if (verboseOnBailout) Debugg.errln("   ....forgiving ");
			}
			else {
				if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ RRR " + repaintsRequested);
				return -1;
			}
		}
		if (repaintsRequested <0)
			repaintsRequested = 0;
		if (module.suppressed) {
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ suppressed ");
			return -2;
		}
		if (calculationsStale){
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ calculationsStale ");
			return -3;
		}
		if (!module.fileReadFinished){
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~ not yet fileReadFinished ");
			return -4;
		}
		if (treeShown<0 && !(commandedToDraw || module.redrawAutomatically) ){
			if (verboseOnBailout) Debugg.errln("bypass " + where + " drawOnTree ~~~~~  " + countDraws + " treeShown " + treeShown + " commandedToDraw " + commandedToDraw + " module.redrawAutomatically " + module.redrawAutomatically);
			return -5;
		}
		if (paused)
			return -6;
		if (treeShown<0)
			repaintsRequested = 0;
		return 0;
	}
	/*.....#####################################################...*/
	void ooooooooDRAWONTREEoooooooooooooooooooooooooo(){
	}
	/*.....#####################################################...*/
	/*....##############################################################################....*/
	public   void drawUnderTree(Tree tree, int node, Graphics g) {
		if (tree.withinCollapsedClade(node))
			return;

		if (ArcUtils.isDesignatedNode((MesquiteTree)tree, node, ThicketRenderingPackage.altSisterNR)){
			ArcUtils.spotAtNode(treeDisplay, node, Color.yellow, g, 0.7, 0, ColorDistribution.darkGreen, 1.5F);
		}
		if (ArcUtils.isDesignatedNode((MesquiteTree)tree, node, ThicketRenderingPackage.blueAncestryNR)){
			ArcUtils.spotAtNode(treeDisplay, node, Color.cyan, g, 0.7, 0, Color.blue, 1.5F);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) 
			drawUnderTree(tree, d, g);

	}
	public void printUnderTree(Tree tree, int drawnRoot, Graphics g) {
		drawUnderTree(tree, drawnRoot, g);
	}

	int countDraws = 0;
	long startTime = 0;
	int oldDrawnRoot = 0;
	public void drawOnTree(Tree tree, int drawnRoot, Graphics g) {
		repaintsRequested--;
		if (module.renderOffscreen && !thicketImageIsReady() || oldDrawnRoot != drawnRoot) {

			if (calculationsStale)
				return;
			oldDrawnRoot = drawnRoot;
			resetRememberedTree();
			if (!commandInQueue)
				renderCommand.doItMainThread(null, null, this);
			commandInQueue = true;
		}
		startTime = System.currentTimeMillis();



		int result = drawOnTreeInner(tree, drawnRoot, g, false);
		long directDrawTime = System.currentTimeMillis() - startTime;

		/*	if (result <0)
			Debugg.errln("draw result " + result);
		else */ if (result == 1 && thicketImageIsReady()){
			g.setClip(null);
			ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
			setBounds(rpkg, true);
			Composite composite = ColorDistribution.getComposite(g);
			((Graphics2D)g).setComposite(AlphaComposite.SrcOver); 
			((Graphics2D)g).setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			((Graphics2D)g).setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			((Graphics2D)g).setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.drawImage(thicketImage, rpkg.left, rpkg.top, rpkg.right-rpkg.left, rpkg.bottom-rpkg.top, treeDisplay);
			ColorDistribution.setComposite(g, composite);		
		}
	}
	/*.................................................................................................................*/
	public void printOnTree(Tree tree, int node, Graphics g) {

		boolean wasPR = commandedToDraw;
		commandedToDraw = true;
		int result = drawOnTreeInner(tree, node, g, true);
		if (result == 1 && thicketImageIsReady()){
			g.setClip(null);
			ThicketRenderingPackage rpkg = new ThicketRenderingPackage();
			setBounds(rpkg, true);
			Composite composite = ColorDistribution.getComposite(g);
			((Graphics2D)g).setComposite(AlphaComposite.SrcOver); 
			((Graphics2D)g).setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			((Graphics2D)g).setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			((Graphics2D)g).setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.drawImage(thicketImage, rpkg.left, rpkg.top, rpkg.right-rpkg.left, rpkg.bottom-rpkg.top, treeDisplay);
			ColorDistribution.setComposite(g, composite);		
		}
		commandedToDraw = wasPR;
	}
	/*.....#####################################################...*/
	void ooooooooENDDRAWINGooooooooooooooooooo(){
	}
	/*.....#####################################################...*/
	/*....##############################################################################....*/

	/**return a text version of information at node*/
	public String textAtNode(Tree tree, int node){
		return null;
	}
	/**return a text version of any legends or other explanatory information*/
	public String textForLegend(){
		return null;
	}

	public void showAll(){
		treeShown = -1;
		resetMenuItems();
		//renderThicket();
		refresh();
	}
	public void prevTree(){
		if (treeShown <= 0)
			return;
		treeShown--;
		Debugg.errln("prevTree " + treeShown + " numGeneTreesDrawn " + numGeneTreesDrawn);
		resetMenuItems();
		//	repaintsRequested++;
		treeDisplay.repaint();
	}
	public void nextTree(){
		Debugg.errln("nextTree " + treeShown + " numGeneTreesDrawn " + numGeneTreesDrawn);
		if (treeShown >=numGeneTreesDrawn-1)
			return;
		treeShown++;
		resetMenuItems();
		//	repaintsRequested++;
		treeDisplay.repaint();

	}

	int getNumClumps(){
		return 2;
	}

	public void showAllClumps(){
		clumpShown = 0;
		resetMenuItems();
		thicketImage = null;
		refresh();
	}
	public void prevClump(){
		if (clumpShown == 0)
			return;
		clumpShown--;
		Debugg.errln("prevClump " + clumpShown + " getNumClumps() " + getNumClumps());
		resetMenuItems();
		thicketImage = null;
		treeDisplay.repaint();
	}
	public void nextClump(){
		if (clumpShown >= treeClumps.getHighestClumpValue())
			return;
		clumpShown++;
		Debugg.errln("nextClump " + clumpShown + " getNumClumps() " + getNumClumps());
		resetMenuItems();
		thicketImage = null;
		treeDisplay.repaint();

	}
	protected void resetMenuItems(){
		setDefaultScrollText();
		if (module.showClumps.getValue()){
			module.showAllTreesMenuItem.setName("Show All Trees in Clump");
			module.prevClumpMMS.setEnabled(true);
			module.nextClumpMMS.setEnabled(true);
		}
		else {
			module.showAllTreesMenuItem.setName("Show All Trees");
			module.prevClumpMMS.setEnabled(false);
			module.nextClumpMMS.setEnabled(false);
		}
		if (treeShown<0){  //all trees or in clump shown
			module.nextTreeMMS.setName("Show Individual Trees");
			//disable previous tree
			module.prevTreeMMS.setEnabled(false);

			module.showAllTreesMenuItem.setEnabled(false);
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();
		}
		else  {  //ordinal being shown
			module.showAllTreesMenuItem.setEnabled(true);
			module.prevTreeMMS.setEnabled(true);
			module.nextTreeMMS.setName("Next Tree");
			module.resetContainingMenuBar();
			MesquiteTrunk.resetMenuItemEnabling();

		}
	}


	//whether there is a blue and yellow mark
	boolean yellowMarkShowing(){
		return ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.altSisterNR) && ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.blueAncestryNR);
	}

	//boolean imUpdatingSelection = false;
	//boolean pleaseUpdateSelection = false;
	void deselectAll(int choice){
		if (choice<0)
			return;
		TreeVector tv = module.getTreeVector(displayTree().getTaxa());
		if (choice == 0){
			tv.deselectAll();
		}
		else if (choice == 1){
			tv.deselectAll();
		}
		else if (choice == 2){
			tv.deselectAll();
		}
		else if (choice == 3){
			ListableVector datas = module.getProject().getCharacterMatrices();
			datas.deselectAll();
		}
	}


	//0 select trees with yellow in sister; 1 select trees with yellow not in sister; 2 select matrices linked to trees with yellow in sister
	void selectOrGroup(int choice){
		if (choice<0) // && imUpdatingSelection)
			return;
		Debugg.errln("   updateSelection +++ " + choice );
		/*TreeVector tv = module.getTreeVector(displayTree().getTaxa());
	//	imUpdatingSelection = true;
		if (choice == 0){
			tv.deselectAll();
			for (int i = 0; i<tv.size(); i++) {
				tv.setSelected(i, treeClumps[i]);
			}
			tv.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));

		}
		else if (choice == 1){
			tv.deselectAll();
			for (int i = 0; i<tv.size(); i++)
				tv.setSelected(i, !treeClumps[i]);
			tv.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
		}
		else if (choice == 2){
			tv.deselectAll();
			tv.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
		}
		else if (choice == 3){
			boolean anyChanged = false;
			ListableVector datas = module.getProject().getCharacterMatrices();
			for (int i = 0; i<tv.size(); i++){
				MesquiteTree tree = (MesquiteTree)tv.getTree(i);

				mesquite.lib.characters.CharacterData data = tree.findLinkedMatrix(module.getProject());
				if (data != null){
					if (!anyChanged)
						datas.deselectAll();

					datas.setSelected(datas.indexOf(data), !treeClumps[i]);
					anyChanged = true;
				}
			}
			datas.notifyListeners(this, new Notification(MesquiteListener.SELECTION_CHANGED));
		}
		 */

	}

	/*.................................................................................................................*/
	String taxaList(boolean[] taxa){
		String s = "";
		for (int it = 0; it<taxa.length; it++)
			if (taxa[it]) s += " " + it;
		return s;
	}

	public void turnOff() {
		if (atManager != null)
			atManager.deregisterToListen(this);
		if (treeDisplay != null)
			treeDisplay.removeRepaintListener(this);
		if (ownerModule != null && ownerModule.containerOfModule() instanceof MesquiteWindow) {
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(blueAncestryTool);
			((MesquiteWindow)ownerModule.containerOfModule()).removeTool(altSisterTool);
		}
		removePanelPlease(legend);
		super.turnOff();
	}
	int refreshCount = 0;
	void refresh(){
		if (module.suppressed)
			return;
		if (module.userStarting){
			return;
		}
		CommandRecord.tick("Drawing");
		resetLegend();
		treeDisplay.repaint();
	}
	void forgive(boolean b){
		forgiveTooManyRepaints = b;
	}
	public void repainting(Object obj){
		if (obj == treeDisplay){
			repaintsRequested++;
			if (module.renderOffscreen && !calculationsStale){
				if (!thicketImageIsReady() || previousOrientation != treeDisplay.getOrientation()){
					if (module.redrawAutomatically)
						renderThicket();
				}
			}
			module.userStarting = false;
		}
	}
	public int requestMuteTree(){
		if (module.showOnTop)
			return 1;
		return 0;
	}
	/*-----------------------------------------*/
	//For some forgotten reason, TreeDisplay sets the clip to null before asking extras to draw on tree. It true is returend, this suppresses that, to leave the clip intact. 
	public boolean pleaseDontNullClip(){
		return false;
	}

	long previousFormChecksum = 0;

	public void resetRememberedTree(){
		rememberedCleanedSpeciesTree = new MesquiteTree(originalTree.getTaxa());
		rememberedCleanedSpeciesTree.readTree(originalTree.writeTree());
	}


	public void setTree(Tree tree) {
		if (ignoreSetTree)
			return;
		if (originalTree == tree && oldDrawnRoot == treeDisplay.getTreeDrawing().getDrawnRoot()){
			CRC32 crc32 = new CRC32();
			crc32.reset();
			((MesquiteTree)tree).getFormChecksum(tree.getRoot(), crc32);
			long checksum = crc32.getValue();
			if (checksum == previousFormChecksum)
				return;
			previousFormChecksum = checksum;
		}
		originalTree = (MesquiteTree)tree;
		resetRememberedTree();
		if (module.calculateAutomatically.getValue()){
			doCalcs(module.redrawAutomatically);
			if (!module.redrawAutomatically)
				refresh();

		}
		else {
			calculationsStale = true;
			refresh();
		}
	}
	MesquiteTree displayTree(){
		return (MesquiteTree)treeDisplay.getTree();
	}
	MesquiteInteger pos = new MesquiteInteger(0);
	boolean commandInQueue = false;
	public Object doCommand(String commandName, String arguments, CommandChecker checker) {
		if (checker.compare(this.getClass(), "Renders the thicket", "[on or off]", commandName, "render")) {
			renderThicket();
			commandInQueue = false;
			repaintsRequested = 0;
			treeDisplay.repaint();
		}
		else if (checker.compare(this.getClass(), "Blue ancestry in Thicket", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchBlueAncestryTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				int branchFound = displayTree().nodeOfTaxonNumber(taxonFound);
				int already = ArcUtils.findSingleDesignatedNode(displayTree(), ThicketRenderingPackage.blueAncestryNR);
				if (already <=0){
					if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.blueAncestryNR))
						ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.blueAncestryNR);

					ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.blueAncestryNR);
				}
				else {
					ArcUtils.designateNode(displayTree(), already, false, ThicketRenderingPackage.blueAncestryNR);
					if (already != branchFound)
						ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.blueAncestryNR);

				}
				changed(ThicketRenderingPackage.blueAncestryNR, true);
			}
		}
		else if (checker.compare(this.getClass(), "Blue ancestry in Thicket", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchBlueAncestryNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound)){
				if (displayTree().nodeIsTerminal(branchFound)){
					int already = ArcUtils.findSingleDesignatedNode(displayTree(), ThicketRenderingPackage.blueAncestryNR);
					if (already <=0){
						if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.blueAncestryNR))
							ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.blueAncestryNR);

						ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.blueAncestryNR);
					}
					else {
						ArcUtils.designateNode(displayTree(), already, false, ThicketRenderingPackage.blueAncestryNR);
						if (already != branchFound)
							ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.blueAncestryNR);

					}
					changed(ThicketRenderingPackage.blueAncestryNR, true);
				}
				else {
					ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.blueAncestryNR);
					ArcUtils.designateClade(displayTree(), branchFound, true, true, ThicketRenderingPackage.blueAncestryNR);
					changed(ThicketRenderingPackage.blueAncestryNR, true);
				}
			}
		}
		else if (checker.compare(this.getClass(), "Blue ancestry in Thicket, off", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchBlueAncestryField")) {
			if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.blueAncestryNR)){
				ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.blueAncestryNR);
				changed(ThicketRenderingPackage.blueAncestryNR, true);
			}
		}
		else if (checker.compare(this.getClass(), "Alt sister in Thicket", "[taxon number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchAltSisterTaxon")) {
			int taxonFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(taxonFound)){
				int branchFound = displayTree().nodeOfTaxonNumber(taxonFound);
				int already = ArcUtils.findSingleDesignatedNode(displayTree(), ThicketRenderingPackage.altSisterNR);
				if (already <=0){
					if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.altSisterNR))
						ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.altSisterNR);

					ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.altSisterNR);
				}
				else {
					ArcUtils.designateNode(displayTree(), already, false, ThicketRenderingPackage.altSisterNR);
					if (already != branchFound)
						ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.altSisterNR);

				}
				changed(ThicketRenderingPackage.altSisterNR, true);
			}
		}
		else if (checker.compare(this.getClass(), "Alt sister in Thicket", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchAltSisterNode")) {
			int branchFound= MesquiteInteger.fromFirstToken(arguments, pos);
			if (MesquiteInteger.isCombinable(branchFound) && displayTree().nodeIsTerminal(branchFound)){
				int already = ArcUtils.findSingleDesignatedNode(displayTree(), ThicketRenderingPackage.altSisterNR);
				if (already <=0){
					if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.altSisterNR))
						ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.altSisterNR);

					ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.altSisterNR);
				}
				else {
					ArcUtils.designateNode(displayTree(), already, false, ThicketRenderingPackage.altSisterNR);
					if (already != branchFound)
						ArcUtils.designateNode(displayTree(), branchFound, true, ThicketRenderingPackage.altSisterNR);

				}
				changed(ThicketRenderingPackage.altSisterNR, true);
			}
		}
		else if (checker.compare(this.getClass(), "Alt sister in Thicket, off", "[node number][x coordinate touched][y coordinate touch][modifiers]", commandName, "touchAltSisterOff")) {
			if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.altSisterNR)){
				ArcUtils.deDesignateAll(displayTree(), ThicketRenderingPackage.altSisterNR);
				changed(ThicketRenderingPackage.altSisterNR, true);
			}
		}
		return null;
	}

	int cursorInTaxon = 0;
	void cursorEnter(Tree tree, int N){
		if (tree.nodeIsTerminal(N)){
			int taxon = tree.taxonNumberOfNode(N);
			Taxa taxa = tree.getTaxa();
			String s = taxa.getTaxonName(taxon)+ "\n";
			if (!calculationsStale && countOfTreesWithTip != null && taxon < countOfTreesWithTip.length){
				s += "— in " + countOfTreesWithTip[taxon] + " trees\n";
				if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.blueAncestryNR))
					s += "— in " + sisterhood[taxon] + " trees is in sister to blue ancestral lineage\n";
				if (ArcUtils.anyDesignatedNodes(displayTree(), ThicketRenderingPackage.altSisterNR))
					s += "— in " + altSisterhood[taxon] + " trees is in marked sister\n";
			}
			legend.setScrollText(s);
			cursorInTaxon = tree.taxonNumberOfNode(N);
			legend.checkSize();
			legend.repaint();
		}
		else cursorExit(tree);
	}
	void setDefaultScrollText(){
		if (treeClumps == null) {
			legend.setScrollText("");
			return;
		}
		int numGeneTreesToDraw = treeClumps.numWithAtLeast3();
		if (showingClumps()){
			numGeneTreesToDraw = treeClumps.numInClump((short)clumpShown);
			String s = "Thicket shows " + treeClumps.numInClump((short)clumpShown) + " trees in clump #" + (clumpShown+1) + ".\n";
			s += treeClumps.labels[clumpShown] + "\n\n";
			s += "Clump contains just those " + treeClumps.explanation[clumpShown] + ", out of a total of " + treeClumps.numWithAtLeast3() + " trees with at least 3 taxa.";
			legend.setScrollText(s);
		}
		else if (numGeneTreesDrawn > 0)
			legend.setScrollText("Thicket drawn has " + numGeneTreesDrawn + " trees.");
	}
	void cursorExit(Tree tree){
		if (cursorInTaxon == 0)
			return;
		setDefaultScrollText();
		cursorInTaxon = 0;
		legend.checkSize();
		legend.repaint();
	}
	public void cursorEnterBranch(Tree tree, int N, Graphics g) {
		cursorEnter(tree, N);
	}
	public void cursorExitBranch(Tree tree, int N, Graphics g) {
		cursorExit(tree);
	}
	/**to inform TreeDisplayExtra that cursor has just moved OUTSIDE of taxa or branches*/
	public void cursorMove(Tree tree, int x, int y, Graphics g, int modifiers, MesquiteTool tool){
		cursorExit(tree);
	}
	/**to inform TreeDisplayExtra that cursor has just entered name of terminal taxon M*/
	public void cursorEnterTaxon(Tree tree, int M, Graphics g){
		cursorEnter(tree, tree.nodeOfTaxonNumber(M));
	}
	/**to inform TreeDisplayExtra that cursor has just exited name of terminal taxon M*/
	public void cursorExitTaxon(Tree tree, int M, Graphics g){
		cursorExit(tree);
	}

}

class ThSogaLegend extends SogaLegend {
	Image altSisterGif, blueAncestryGif;
	public ThSogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, TreeDisplayExtra extra, int width, int height, int scrollTextHeight) {
		super(treeDisplay, ownerModule, extra, width, height, scrollTextHeight);
		blueAncestryGif = MesquiteImage.getImage(ownerModule.getPath() + "blueAncestry.gif"); 
		altSisterGif = MesquiteImage.getImage(ownerModule.getPath() + "altSister.gif"); 
	}
	public boolean usesExtraDisplayTools(){
		return true;
	}
	public boolean usesExtraCalculationTools(){
		return false;
	}
	public int drawDisplayTools(Graphics g, int left, int y, int incX){
		left = super.drawDisplayTools(g, left, y, incX);
		g.drawImage(blueAncestryGif, left+=incX, y, this);
		g.drawImage(altSisterGif, left+=incX, y, this);
		return left;
	}

}
