package mesquite.matrixflagging.NumMarkedSequencesInMatrix;



import mesquite.categ.lib.RequiresAnyMolecularData;
import mesquite.lib.Associable;
import mesquite.lib.CompatibilityTest;
import mesquite.lib.MesquiteNumber;
import mesquite.lib.MesquiteString;
import mesquite.lib.NameReference;
import mesquite.lib.characters.CharacterState;
import mesquite.lib.characters.MCharactersDistribution;
import mesquite.lib.duties.NumberForMatrix;

public class NumMarkedSequencesInMatrix extends NumberForMatrix {

	public boolean startJob(String arguments, Object condition, boolean hiredByName) {
		return true;
	} 

	/** Called to provoke any necessary initialization.  This helps prevent the module's initialization queries to the user from happening at inopportune times (e.p., while a long chart calculation is in mid-progress*/
	public void initialize(MCharactersDistribution data) {
	} 

	NameReference markedNR = NameReference.getNameReference("marked");
	public void calculateNumber(MCharactersDistribution data, MesquiteNumber result, MesquiteString resultString) {
		if (result == null || data == null)
			return;
		clearResultAndLastResult(result);
		mesquite.lib.characters.CharacterData matrix = data.getParentData();
		if (matrix == null)
			return;
		Associable tInfo = matrix.getTaxaInfo(false);
		if (tInfo == null){
			result.setValue(0); 
			if (resultString!=null)
			resultString.setValue("Number of marked sequences: 0");
			return;
		}
		int count = 0;
		for (int it = 0; it<data.getNumTaxa(); it++){
			if (tInfo.getAssociatedBit(markedNR, it))
				count++;
		}

		if (count>0) {
			result.setValue(count); 
		}  else
			result.setValue(0); 

		if (resultString!=null) {
			resultString.setValue("Number of marked sequences: " + result.toString());
		}
		saveLastResult(result);
		saveLastResultString(resultString);
	} 

	/*.................................................................................................................*/
	/** Returns CompatibilityTest so other modules know if this is compatible with some object. */
	public CompatibilityTest getCompatibilityTest(){
		return new RequiresAnyMolecularData();
	}
	public boolean isPrerelease (){
		return false;
	}

	public String getName() {
		return "Number of Marked Sequences In Matrix";
	} 
	public String getVeryShortName() {
		return "Num. Marked Seq.";
	} 

	public String getExplanation(){
		return "Counts the number of sequences in the matrix marked with the flag \"marked\", e.g., as part of a paralogy-filtering process, for later deletion.";
	} 

} 
