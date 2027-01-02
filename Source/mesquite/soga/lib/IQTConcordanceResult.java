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

import mesquite.lib.Debugg;
import mesquite.lib.DoubleArray;
import mesquite.lib.LongArray;
import mesquite.lib.MesquiteDouble;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.NameReference;
import mesquite.lib.StringArray;
import mesquite.lib.tree.MesquiteTree;

/*====================================*/
public class IQTConcordanceResult {
	public int gCF_N;
	public int gDF1_N;
	public int gDF2_N;
	public int gDFP_N;
	public int gN;
	public double gCF;
	public double gDF1;
	public double gDF2;
	public double gDFP;
	public double length;
	public double sCF;
	public double sCF_N;
	public double sDF1;
	public double sDF1_N;
	public double sDF2;
	public double sDF2_N;
	public double sN;

	public IQTConcordanceResult(){
	}
	public IQTConcordanceResult(String[] row, String[] headings){
		for (int column = 0; column<headings.length; column++){
			String heading = headings[column];
			String cell = row[column];
			if (heading.equalsIgnoreCase("gCF_N")) gCF_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gDF1_N")) gDF1_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gDF2_N")) gDF2_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gDFP_N")) gDFP_N= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gN")) gN= MesquiteInteger.fromString(cell, "", false, false, true);
			if (heading.equalsIgnoreCase("gCF")) gCF= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("gDF1")) gDF1= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("gDF2")) gDF2= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("gDFP")) gDFP= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("length")) length= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sCF")) sCF= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sCF_N")) sCF_N= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF1")) sDF1= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF1_N")) sDF1_N= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF2")) sDF2= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sDF2_N")) sDF2_N= MesquiteDouble.fromString(cell, false, true);
			if (heading.equalsIgnoreCase("sN")) sN= MesquiteDouble.fromString(cell, false, true);
		}
	}
public boolean isEmpty(){
	return (!MesquiteDouble.isCombinable(gCF) || !MesquiteDouble.isCombinable(sCF));
}
	static int idCount = 0;
	int id = -1;
	public int getID(){
		return id;
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static NameReference gCF_NNR= NameReference.getNameReference("gCF_N");
	public static NameReference gDF1_NNR= NameReference.getNameReference("gDF1_N");
	public static NameReference gDF2_NNR= NameReference.getNameReference("gDF2_N");
	public static NameReference gDFP_NNR= NameReference.getNameReference("gDFP_N");
	public static NameReference gNNR= NameReference.getNameReference("gN");
	public static NameReference DOUBLESNR= NameReference.getNameReference("DOUBLES");
	public static NameReference gCFNR= NameReference.getNameReference("gCF");
	public static NameReference gDF1NR= NameReference.getNameReference("gDF1");
	public static NameReference gDF2NR= NameReference.getNameReference("gDF2");
	public static NameReference gDFPNR= NameReference.getNameReference("gDFP");
	public static NameReference lengthNR= NameReference.getNameReference("lengthIQT");
	public static NameReference sCFNR= NameReference.getNameReference("sCF");
	public static NameReference sCF_NNR= NameReference.getNameReference("sCF_N");
	public static NameReference sDF1NR= NameReference.getNameReference("sDF1");
	public static NameReference sDF1_NNR= NameReference.getNameReference("sDF1_N");
	public static NameReference sDF2NR= NameReference.getNameReference("sDF2");
	public static NameReference sDF2_NNR= NameReference.getNameReference("sDF2_N");
	public static NameReference sNNR= NameReference.getNameReference("sN");

	public static void stampClade(MesquiteTree tree, int node, IQTConcordanceResult[] results) {
		if (node<results.length && results[node]!= null){
			tree.setAssociatedLong(gCF_NNR, node, results[node].gCF_N);
			tree.setAssociatedLong(gDF1_NNR, node, results[node].gDF1_N);
			tree.setAssociatedLong(gDF2_NNR, node, results[node].gDF2_N);
			tree.setAssociatedLong(gDFP_NNR, node, results[node].gDFP_N);
			tree.setAssociatedLong(gNNR, node, results[node].gN);
			tree.setAssociatedDouble(gCFNR, node, results[node].gCF);
			tree.setAssociatedDouble(gDF1NR, node, results[node].gDF1);
			tree.setAssociatedDouble(gDF2NR, node, results[node].gDF2);
			tree.setAssociatedDouble(gDFPNR, node, results[node].gDFP);
			tree.setAssociatedDouble(lengthNR, node, results[node].length);
			tree.setAssociatedDouble(sCFNR, node, results[node].sCF);
			tree.setAssociatedDouble(sCF_NNR, node, results[node].sCF_N);
			tree.setAssociatedDouble(sDF1NR, node, results[node].sDF1);
			tree.setAssociatedDouble(sDF1_NNR, node, results[node].sDF1_N);
			tree.setAssociatedDouble(sDF2NR, node, results[node].sDF2);
			tree.setAssociatedDouble(sDF2_NNR, node, results[node].sDF2_N);
			tree.setAssociatedDouble(sNNR, node, results[node].sN);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			stampClade(tree, d, results);
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static void stampTree(MesquiteTree tree, IQTConcordanceResult[] results) {
		if (results == null)
			return;
		stampClade(tree, tree.getRoot(), results);
		adjustIQTREEAssociated(tree);
	}
	static void setDoublesNotBetween(MesquiteTree tree, NameReference nr){
		DoubleArray d = tree.getAssociatedDoubles(nr);
		if (d != null){ 
			d.setBetweenness(false);
		}
	}
	static void setLongsNotBetween(MesquiteTree tree, NameReference nr){
		LongArray d = tree.getAssociatedLongs(nr);
		if (d != null){ 
			d.setBetweenness(false);
		}
	}
	public static void adjustIQTREEAssociated(MesquiteTree tree) {
		setLongsNotBetween(tree, gCF_NNR);
		setLongsNotBetween(tree, gDF1_NNR);
		setLongsNotBetween(tree, gDF2_NNR);
		setLongsNotBetween(tree, gDFP_NNR);
		setLongsNotBetween(tree, gNNR);
		setDoublesNotBetween(tree, gCFNR);
		setDoublesNotBetween(tree, gDF1NR);
		setDoublesNotBetween(tree, gDF2NR);
		setDoublesNotBetween(tree, gDFPNR);
		setDoublesNotBetween(tree, sCFNR);
		setDoublesNotBetween(tree, sCF_NNR);
		setDoublesNotBetween(tree, sDF1NR);
		setDoublesNotBetween(tree, sDF1_NNR);
		setDoublesNotBetween(tree, sDF2NR);
		setDoublesNotBetween(tree, sDF2_NNR);
		setDoublesNotBetween(tree, sNNR);
		tree.stampRootIfNodeOrientedProperties();
	}

	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static void retrieveFromClade(MesquiteTree tree, int node, IQTConcordanceResult[] results) {
		results[node] = new IQTConcordanceResult();
			results[node].gCF_N = (int)tree.getAssociatedLong(gCF_NNR, node);
			results[node].gDF1_N = (int)tree.getAssociatedLong(gDF1_NNR, node);
			results[node].gDF2_N = (int)tree.getAssociatedLong(gDF2_NNR, node);
			results[node].gDFP_N = (int)tree.getAssociatedLong(gDFP_NNR, node);
			results[node].gN = (int)tree.getAssociatedLong(gNNR, node);
			results[node].gCF = tree.getAssociatedDouble(gCFNR, node);
			results[node].gDF1 = tree.getAssociatedDouble(gDF1NR, node);
			results[node].gDF2 = tree.getAssociatedDouble(gDF2NR, node);
			results[node].gDFP = tree.getAssociatedDouble(gDFPNR, node);
			results[node].length = tree.getAssociatedDouble(lengthNR, node);
			results[node].sCF = tree.getAssociatedDouble(sCFNR, node);
			results[node].sCF_N = tree.getAssociatedDouble(sCF_NNR, node);
			results[node].sDF1 = tree.getAssociatedDouble(sDF1NR, node);
			results[node].sDF1_N = tree.getAssociatedDouble(sDF1_NNR, node);
			results[node].sDF2 = tree.getAssociatedDouble(sDF2NR, node);
			results[node].sDF2_N = tree.getAssociatedDouble(sDF2_NNR, node);
			results[node].sN = tree.getAssociatedDouble(sNNR, node);
			
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			retrieveFromClade(tree, d, results);
	}
	/* . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . .*/
	public static IQTConcordanceResult[] retrieveFromTree(MesquiteTree tree) {
		IQTConcordanceResult[] results = new IQTConcordanceResult[tree.getNumNodeSpaces()];
		retrieveFromClade(tree, tree.getRoot(), results);
		return results;
	}
	public static boolean anyUpsideDown(MesquiteTree tree) {
		if (tree == null)
			return false;
		if (tree.hasTreeBeenRerootedSinceStamped())
			return true;

		if (tree.isPropertyUpsideDown(sNNR))
			return true;
		if (tree.isPropertyUpsideDown(sDF2_NNR))
			return true;
		if (tree.isPropertyUpsideDown(sDF2NR))
			return true;
		if (tree.isPropertyUpsideDown(sDF1_NNR))
			return true;
		if (tree.isPropertyUpsideDown(sDF1NR))
			return true;
		if (tree.isPropertyUpsideDown(sCF_NNR))
			return true;
		if (tree.isPropertyUpsideDown(sCFNR))
			return true;
		if (tree.isPropertyUpsideDown(gDFPNR))
			return true;
		if (tree.isPropertyUpsideDown(gDF2NR))
			return true;
		if (tree.isPropertyUpsideDown(gDF1NR))
			return true;
		if (tree.isPropertyUpsideDown(gCFNR))
			return true;
		
		if (tree.isPropertyUpsideDown(gNNR))
			return true;
		if (tree.isPropertyUpsideDown(gDFP_NNR))
			return true;
		if (tree.isPropertyUpsideDown(gDF2_NNR))
			return true;
		if (tree.isPropertyUpsideDown(gDF1_NNR))
			return true;
		if (tree.isPropertyUpsideDown(gCF_NNR))
			return true;
		return false;
	}
	public static boolean anyConcordanceInfo(MesquiteTree tree) {
		if (tree == null)
			return false;
		if (tree.getAssociatedDoubles(sNNR) != null)
			return true;
		if (tree.getAssociatedDoubles(sDF2_NNR) != null)
			return true;
		if (tree.getAssociatedDoubles(sDF2NR) != null)
			return true;
		if (tree.getAssociatedDoubles(sDF1_NNR) != null)
			return true;
		if (tree.getAssociatedDoubles(sDF1NR) != null)
			return true;
		if (tree.getAssociatedDoubles(sCF_NNR) != null)
			return true;
		if (tree.getAssociatedDoubles(sCFNR) != null)
			return true;
		if (tree.getAssociatedDoubles(gDFPNR) != null)
			return true;
		if (tree.getAssociatedDoubles(gDF2NR) != null)
			return true;
		if (tree.getAssociatedDoubles(gDF1NR) != null)
			return true;
		if (tree.getAssociatedDoubles(gCFNR) != null)
			return true;
		
		if (tree.getAssociatedLongs(gNNR) != null)
			return true;
		if (tree.getAssociatedLongs(gDFP_NNR) != null)
			return true;
		if (tree.getAssociatedLongs(gDF2_NNR) != null)
			return true;
		if (tree.getAssociatedLongs(gDF1_NNR) != null)
			return true;
		if (tree.getAssociatedLongs(gCF_NNR) != null)
			return true;
		return false;
	}
	boolean breakLines = false;

	public String toString(){
		String s = "IQ-TREE Concordance Analysis result ";
		s += " gCF_N = " + gCF_N;
		s += " gDF1_N = " + gDF1_N;
		s += " gDF2_N = " + gDF2_N;
		s += " gDFP_N = " + gDFP_N;
		s += " gN = " + gN;
		if (breakLines) s += "\n";
		s += " gCF = " + MesquiteDouble.toString4(gCF);
		s += " gDF1 = " + MesquiteDouble.toString4(gDF1);
		s += " gDF2 = " + MesquiteDouble.toString4(gDF2);
		s += " gDFP = " + MesquiteDouble.toString4(gDFP);
		s += " length = " + MesquiteDouble.toString4(length);
		if (breakLines) s += "\n";
		s += " sCF = " + MesquiteDouble.toString4(sCF);
		s += " sCF_N = " + MesquiteDouble.toString4(sCF_N);
		s += " sDF1 = " + MesquiteDouble.toString4(sDF1);
		s += " sDF1_N = " + MesquiteDouble.toString4(sDF1_N);
		s += " sDF2 = " + MesquiteDouble.toString4(sDF2);
		s += " sDF2_N = " + MesquiteDouble.toString4(sDF2_N);
		s += " sN = " + MesquiteDouble.toString4(sN);
		return s;
	}
}
