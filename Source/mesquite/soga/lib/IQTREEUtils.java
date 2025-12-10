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

import java.awt.Point;
import java.util.Vector;

import mesquite.lib.IntegerArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.NameReference;
import mesquite.lib.StringUtil;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;

/*====================================*/
public class IQTREEUtils {
	private static int findRow(String nodeLabel, String[][] table){
		if (nodeLabel != null)
		for (int r = 1; r< table.length; r++){
			if (table[r] != null && table[r].length>0){
				String rowLabel = table[r][0];
				if (nodeLabel.equals(rowLabel))
					return r;
			}
		}
		return -1;
	}
	/*-----------------------------------------*/
	public static void applyStats(MesquiteTree tree, int node, String[][] table) {
		String nodeLabel = tree.getNodeLabel(node);
		int row = findRow(nodeLabel, table);
		if (row>=0){
			for (int column = 1; column < table[0].length && column < table[row].length; column++){
				String columnName = table[0][column];
				String cell = table[row][column];
				if (!StringUtil.blank(cell)){
					NameReference nr = NameReference.getNameReference(columnName);
					int intValue = MesquiteInteger.fromString(cell);
					if (MesquiteInteger.isCombinable(intValue)){
						if (tree.getAssociatedDoubles(nr)!= null)
							tree.setAssociatedDouble(nr, node, intValue);
						else
							tree.setAssociatedLong(nr, node, intValue);
					}
					else {
						double doubleValue = MesquiteDouble.fromString(cell);
						if (MesquiteDouble.isCombinable(doubleValue))
							tree.setAssociatedDoubleUpgradeIfNeeded(nr, node, doubleValue);
					}
				}
			}
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			applyStats(tree, d, table);

	}


}
