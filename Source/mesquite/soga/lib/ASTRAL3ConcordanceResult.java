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

import mesquite.lib.NameReference;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;

/*====================================*/
public class ASTRAL3ConcordanceResult {
	public double q1;
	public double q2;
	public double q3;
	public static NameReference q1NR =  NameReference.getNameReference("q1");
	public static NameReference q2NR = NameReference.getNameReference("q2");
	public static NameReference q3NR = NameReference.getNameReference("q3");

	public ASTRAL3ConcordanceResult(){
	}

	static int idCount = 0;
	int id = -1;
	public int getID(){
		return id;
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static void stampClade(MesquiteTree tree, int node, ASTRAL3ConcordanceResult[] results) {
		if (node<results.length && results[node]!= null){
			tree.setAssociatedDouble(q1NR, node, results[node].q1);
			tree.setAssociatedDouble(q2NR, node, results[node].q2);
			tree.setAssociatedDouble(q3NR, node, results[node].q3);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			stampClade(tree, d, results);
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static void stampTree(MesquiteTree tree, ASTRAL3ConcordanceResult[] results) {
		if (results == null)
			return;
		stampClade(tree, tree.getRoot(), results);
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static void retrieveFromClade(MesquiteTree tree, int node, ASTRAL3ConcordanceResult[] results) {
		results[node] = new ASTRAL3ConcordanceResult();
			results[node].q1 = tree.getAssociatedDouble(q1NR, node);
			results[node].q2 = tree.getAssociatedDouble(q2NR, node);
			results[node].q3 = tree.getAssociatedDouble(q3NR, node);
	
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			retrieveFromClade(tree, d, results);
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static ASTRAL3ConcordanceResult[] retrieveFromTree(MesquiteTree tree) {
		ASTRAL3ConcordanceResult[] results = new ASTRAL3ConcordanceResult[tree.getNumNodeSpaces()];
		retrieveFromClade(tree, tree.getRoot(), results);
		return results;
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/

	public String toString(){
		return "ASTRAL-III q1 " + q1 + " q2 " + q2 + " q3 " + q3;
	}
}
