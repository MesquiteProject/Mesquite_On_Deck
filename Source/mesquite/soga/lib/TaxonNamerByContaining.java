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

import mesquite.assoc.lib.TaxaAssociation;
import mesquite.lib.taxa.BasicTaxonNamer;
import mesquite.lib.taxa.Taxa;
import mesquite.lib.taxa.Taxon;

public class TaxonNamerByContaining extends BasicTaxonNamer {
	TaxaAssociation assoc;
	boolean useT0 = false;
	public void setAssociation (TaxaAssociation assoc){
		this.assoc = assoc;
	}
	public void setUseT0 (boolean useT0){
		this.useT0 = useT0;
	}
	public String getNameToUse(Taxon taxon){
		if (assoc == null || assoc.getContainingTaxa() == taxon.getTaxa() || assoc.getNumAssociates(taxon) != 1){ //if there is no assoc, or this taxon is already containing, then just return.;
			if (useT0)
				return "t" + taxon.getNumber();
			else
				return taxon.getName();  
		}
		Taxon associate = assoc.getAssociates(taxon)[0];
		if (useT0)
			return "t" + associate.getNumber();
		else
			return associate.getName();  
	}
	public String getNameToUse(Taxa taxa, int it){
		return getNameToUse(taxa.getTaxon(it));
	}

}
