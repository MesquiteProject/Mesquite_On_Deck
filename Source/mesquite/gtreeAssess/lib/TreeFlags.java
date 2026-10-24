package mesquite.gtreeAssess.lib;

import mesquite.lib.Bits;
import mesquite.lib.StringUtil;
import mesquite.lib.tree.Tree;

public class TreeFlags {
	Bits branchFlags;
	Bits taxonFlags;
	boolean treeFlag;
	int numNodeSpaces, numTaxa, numTaxaInTree;

	public TreeFlags(int numTaxa, int numNodeSpaces) {
		reset(numNodeSpaces, numTaxa);
	}
	public TreeFlags(Tree tree) {
		reset(tree);
	}
	public void reset(Tree tree) {
		if (tree == null){
				reset(0,0);
				numTaxaInTree = 0;
		}
		reset(tree.getNumNodeSpaces(), tree.getTaxa().getNumTaxa());
		numTaxaInTree = tree.numberOfTerminalsInClade(tree.getRoot());
	}
	public int size(){
		return numNodeSpaces;
	}
	public void reset(int nNS, int nT) {
		numNodeSpaces = nNS;
		numTaxa = nT;
		if (branchFlags == null)
			branchFlags = new Bits(numNodeSpaces);
		else {
			if (branchFlags.getSize()< numNodeSpaces) //OK to be too big
				branchFlags.resetSize(numNodeSpaces);
			branchFlags.clearAllBits();
		}
		if (taxonFlags == null)
			taxonFlags = new Bits(numTaxa);
		else {
			if (taxonFlags.getSize() < numTaxa)
				taxonFlags.resetSize(numTaxa);
			taxonFlags.clearAllBits();
		}
	}
	public void clearBranchFlags() {
		if (branchFlags != null)
			branchFlags.clearAllBits();
	}
	public void clearTaxonFlags() {
		if (taxonFlags != null)
			taxonFlags.clearAllBits();
	}
	public void clear() {
		clearBranchFlags();
		clearTaxonFlags();
		setTreeFlag(false);
	}
	

	public void invertBranches() {
		if (branchFlags == null)
			return;
		branchFlags.invertAllBits();

	}
	public void invertTaxa() {
		if (taxonFlags == null)
			return;
		taxonFlags.invertAllBits();

	}
	public void invertTree() {
		treeFlag = !treeFlag;
	}
	public boolean anyBranchFlagsSet(){
		if (branchFlags.anyBitsOn())
			return true;
		return false;
	}
	public boolean anyTaxonFlagsSet(){
		if (taxonFlags.anyBitsOn())
			return true;
		return false;
	}
	public long numBranchFlagsSet(){
		return branchFlags.numBitsOn();
	}
	public long numTaxonFlagsSet(){
		return taxonFlags.numBitsOn();
	}
	
	public boolean anyFlagsSet(){
		if (branchFlags.anyBitsOn())
			return true;
		if (taxonFlags.anyBitsOn())
			return true;
		return treeFlag;
	}
	public void setBranchFlag(int ic, boolean value) {
		branchFlags.setBit(ic, value);
	}
	
	public boolean isBranchFlagOn(int ic) {
		return branchFlags.isBitOn(ic);
	}

	public void setTaxonFlag(int ic, boolean value) {
		taxonFlags.setBit(ic, value);
	}
	public boolean isTaxonFlagOn(int ic) {
		return taxonFlags.isBitOn(ic);
	}

	
	public Bits getBranchFlags() {
		return branchFlags;
	}
	public Bits getTaxonFlags() {
		return taxonFlags;
	}
	public void setTreeFlag(boolean flag) {
		treeFlag = flag;
	}
	public boolean getTreeFlag() {
		return treeFlag;
	}
	public int getNumNodeSpaces() {
		return numNodeSpaces;
	}
	public int getNumTaxa() {
		return numTaxa;
	}
	public String toString() {
		String s = "Tree Flags: of " + numNodeSpaces + " possible nodes, " + branchFlags.numBitsOn() + " on; of " + numTaxa + " taxa, " + taxonFlags.numBitsOn() + " on; tree on: " + treeFlag;
		return s;
	}
	
	public String toShortString(){
		String s = "";
		if (getTreeFlag())
			s = StringUtil.appendToList(s, "tree", ", ");
		if (anyTaxonFlagsSet()){
			long num = numTaxonFlagsSet();
			int numT = numTaxa;
			if (numTaxaInTree>0)
			numT = numTaxaInTree;
			s = StringUtil.appendToList(s, num + " of " + numT + " tips", ", ");
		}
		if (anyBranchFlagsSet()){
			long num = numBranchFlagsSet();
			if (num==1)
				s = StringUtil.appendToList(s, num + " branch", ", ");
			else
				s = StringUtil.appendToList(s, num + " branches", ", ");
		}
		if (!StringUtil.blank(s))
			s += " flagged";
		return s;
	}
	public TreeFlags clone(){
		TreeFlags newF = new TreeFlags(numNodeSpaces, numTaxa);
		newF.copyFlags(this);
		return newF;
	}
	public void copyFlags(TreeFlags flags) {
		if (flags == null)
			return;
		branchFlags.setBits(flags.getBranchFlags());
		taxonFlags.setBits(flags.getTaxonFlags());
		treeFlag = flags.getTreeFlag();

	}
	public void orFlags(TreeFlags flags) {
		if (flags == null)
			return;
		branchFlags.orBits(flags.getBranchFlags());
		taxonFlags.orBits(flags.getTaxonFlags());
		treeFlag |= flags.getTreeFlag();
	}
}
