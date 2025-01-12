package mesquite.stgt.BPPRunsFromGuideTree;

import mesquite.lib.Debugg;
import mesquite.lib.duties.TreeWindowAssistantSGA;
import mesquite.lib.tree.Tree;

public class BPPRunsFromGuideTree extends TreeWindowAssistantSGA {
	
	Tree tree;

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		
		Debugg.println("testing");
		return true;
	}

	public void setTree(Tree tree) {
		this.tree = tree;
	}


	public String getName() {
		return "BPP Runs from Guide Tree";
	}

}
