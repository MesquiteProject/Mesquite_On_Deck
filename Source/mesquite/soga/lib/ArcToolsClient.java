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
import mesquite.lib.tree.TreeDisplayExtra;

/* ======================================================================== */
/** An interface so that modules using arc tools know when there was a touch or other change **/
public interface ArcToolsClient {
	
	/** passes which kind of associate information changed*/
	public void changed(NameReference nr, boolean live); 
	public void aboutToChange(NameReference nr, boolean live); 
	
	
	public boolean usesOutgroups();
	public boolean usesExcluded();
	public boolean usesLock();
	public boolean usesHighlights();
	public boolean focalRespondsLive();
	public boolean permitFocalNode();
	public boolean permitFocalClade();
	public boolean permitFocalCladeAsTip();
	public boolean permitFocalNodeAsInternal();
	public boolean permitHidden();
	
	public TreeDisplayExtra getOperator();

}


