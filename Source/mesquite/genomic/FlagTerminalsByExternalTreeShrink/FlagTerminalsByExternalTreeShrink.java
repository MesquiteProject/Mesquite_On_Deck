/* Mesquite source code, Treefarm package.  Copyright 1997 and onward, W. Maddison, D. Maddison and P. Midford. 


Disclaimer:  The Mesquite source code is lengthy and we are few.  There are no doubt inefficiencies and goofs in this code. 
The commenting leaves much to be desired. Please approach this source code with the spirit of helping out.
Perhaps with your help we can be more than a few, and make Mesquite better.

Mesquite is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY.
Mesquite's web site is http://mesquiteproject.org

This source code and its compiled class files are free and modifiable under the terms of 
GNU Lesser General Public License.  (http://www.gnu.org/copyleft/lesser.html)
 */
package mesquite.genomic.FlagTerminalsByExternalTreeShrink;
/*~~  */

import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteFile;
import mesquite.lib.MesquiteListener;
import mesquite.lib.NameReference;
import mesquite.lib.Notification;
import mesquite.lib.Parser;
import mesquite.lib.StatsUtil;
import mesquite.lib.StringUtil;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeVector;
import mesquite.lists.lib.TreeListUtility;

/* ======================================================================== */
public class FlagTerminalsByExternalTreeShrink extends TreeListUtility { 
	Bits[] flaggedTerminals=null;
	/*.................................................................................................................*/
	public boolean startJob(String arguments, Object condition, boolean hiredByName){
		return true;
	}
	/** if returns true, then requests to remain on even after operateData is called.  Default is false*/
	public boolean pleaseLeaveMeOn(){
		return false;
	}
	/*.................................................................................................................*/
	/** returns whether this module is requesting to appear as a primary choice */
	public boolean isPrerelease(){
		return true;
	}
	public boolean requestPrimaryChoice(){
		return true;  
	}

	NameReference spotTypeNR = NameReference.getNameReference("spotMultiType");
	NameReference spotSizeNR = NameReference.getNameReference("spotMultiSize");
	NameReference spotColorNR = NameReference.getNameReference("spotMultiColor");

	/*.................................................................................................................*/
	boolean processTreeShrinkOutputFile(String output, Taxa taxa) {
		Parser treeShrinkParser = new Parser(output);
		Parser subParser = new Parser();
		int treeCount = 0;
		boolean foundOne = false;
		while (!treeShrinkParser.atEnd()) {
			String line = treeShrinkParser.getRawNextLine();
			if (StringUtil.notEmpty(line)) {
				foundOne=true;
				subParser.setString(line);
				while (!subParser.atEnd()) {
					String taxonName = subParser.getNextToken();
					int taxonNumber = taxa.getTaxonNumberFromName(taxonName);
					if (treeCount<flaggedTerminals.length && taxonNumber>=0 && taxonNumber<flaggedTerminals[treeCount].getSize()) {
						flaggedTerminals[treeCount].setBit(taxonNumber);
					}
				}
			}
			treeCount++;
		}
		return foundOne;
	}
	/*.................................................................................................................*/
	/** Called to operate on the data in all cells.  Returns true if data altered*/
	public boolean operateOnTrees(TreeVector trees){
		if (trees == null)
			return false;
		if (flaggedTerminals==null) {
			String filePath = MesquiteFile.openFileDialog("Choose TreeShrink output file", null, null);
			if (filePath == null)
				return false;
			else {
				int numTaxa = trees.getTaxa().getNumTaxa();
				String output = MesquiteFile.getFileContentsAsString(filePath);
				if (StringUtil.blank(output))
					return false;
				flaggedTerminals = new Bits[trees.getNumberOfTrees()];
				for (int i = 0; i<flaggedTerminals.length; i++) {
					flaggedTerminals[i]=new Bits(numTaxa);
				}
				processTreeShrinkOutputFile(output, trees.getTaxa());
				if (flaggedTerminals==null)
					return false;
			}
		}
		Taxa taxa = trees.getTaxa();
		int numTaxa = taxa.getNumTaxa();
		int numNodeSpaces = MesquiteTree.standardNumNodeSpaces(taxa);
		int numTrees = trees.size();
		int outlierMarked = 0;


		for (int cTree=0; cTree<numTrees; cTree++){
			for (int iT = 0; iT<numTaxa; iT++){
				if (flaggedTerminals[cTree].isBitOn(iT)){
					MesquiteTree tree = (MesquiteTree)trees.getTree(cTree);
					int branchFound = tree.nodeOfTaxonNumber(iT);
					tree.setAssociatedLong(spotTypeNR, branchFound, 0);
					tree.setAssociatedLong(spotSizeNR, branchFound, 24);
					tree.setAssociatedString(spotColorNR, branchFound, "#ff00ff");
					tree.notifyListeners(this, new Notification(MesquiteListener.ANNOTATION_CHANGED));
					outlierMarked++;
				}

			}
		}
		if (outlierMarked>0) {
			logln(""  + outlierMarked + " outliers found");
			trees.notifyListeners(this, new Notification(MesquiteListener.ELEMENT_CHANGED));
		}
		else
			
			logln("No outliers found");

	
		return true;

	}
	/*.................................................................................................................*/
	/*.................................................................................................................*/
	/** returns the version number at which this module was first released.  If 0, then no version number is claimed.  If a POSITIVE integer
	 * then the number refers to the Mesquite version.  This should be used only by modules part of the core release of Mesquite.
	 * If a NEGATIVE integer, then the number refers to the local version of the package, e.g. a third party package*/
	public int getVersionOfFirstRelease(){
		return NEXTRELEASE;  
	}
	/*.................................................................................................................*/
	public String getName() {
		return "Mark Tips by External TreeShrink Output File";
	}

	/*.................................................................................................................*/
	public String getExplanation() {
		return "Marks terminal taxa in trees if they would be removed according to the results in an output file from an external TreeShrink analysis.";
	}
}





