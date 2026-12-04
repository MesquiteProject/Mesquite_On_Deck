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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Stroke;
import java.awt.geom.Path2D;

import mesquite.lib.Binomial;
import mesquite.lib.Bits;
import mesquite.lib.Debugg;
import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.NameReference;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.Tree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.ui.ColorDistribution;
import mesquite.lib.ui.GraphicsUtil;

/*====================================*/
public class ArcUtils {

	/*.................................................................................................................*/
	public static NameReference outgroupNR = NameReference.getNameReference("IntrTestOutgr");
	public static NameReference excludeNR = NameReference.getNameReference("IntrTestExcl");
	public static NameReference hiddenNR= NameReference.getNameReference("IntrTestHid");
	public static NameReference focalCladeNR= NameReference.getNameReference("IntrTestFocClade");
	public static NameReference focalNodeNR= NameReference.getNameReference("IntrTestFocNode");
	public static NameReference lockedNR= NameReference.getNameReference("IntrTestLocked");
	/*.................................................................................................................*/

	public static void designateNode(MesquiteTree tree, int node, boolean designate, NameReference nr){
		tree.setAssociatedBit(nr, node, designate);
	}
	public static boolean designateInternals(MesquiteTree tree, int node, NameReference nr){
			if (tree.nodeIsTerminal(node))
				return (ArcUtils.isDesignatedNode(tree, node, nr));
			boolean allDaughterDesignated = true;
			for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
				boolean dd = designateInternals(tree, d, nr);
				allDaughterDesignated = dd && allDaughterDesignated;
				
			}
			
			ArcUtils.designateNode(tree, node, allDaughterDesignated, nr);
			return allDaughterDesignated;
		}
		

	public static boolean isDesignatedNode(MesquiteTree tree, int node, NameReference nr){
		if (node<=0)
			return false;
		if (tree.getAssociatedBits(nr) == null)
			return false;
		return tree.getAssociatedBit(nr, node);
	}

	/*-----------------------------------------*/
	public static void flipDesignationNode(MesquiteTree tree, int node, NameReference nr){

		boolean emphasized = isDesignatedNode(tree, node, nr);
		designateNode(tree, node, !emphasized, nr);
	}

	public static boolean anyDesignatedRecInSpeciesTree(MesquiteTree geneTree, int node, MesquiteTree speciesTree, NameReference nr){
		if (geneTree.nodeIsTerminal(node)){
			int speciesNode = speciesTree.nodeOfTaxonNumber(geneTree.taxonNumberOfNode(node));
			return isDesignatedNode(speciesTree, speciesNode, nr);
		}
		for (int d = geneTree.firstDaughterOfNode(node); geneTree.nodeExists(d); d = geneTree.nextSisterOfNode(d)){
			if (anyDesignatedRecInSpeciesTree(geneTree, d, speciesTree, nr))
				return true;
		}
		return false;
	}
	public static boolean anyDesignatedRec(MesquiteTree tree, int node, NameReference nr){
		if (isDesignatedNode(tree, node, nr))
			return true;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			if (anyDesignatedRec(tree, d, nr))
				return true;
		}
		return false;
	}
	public static boolean anyDesignatedNodes(MesquiteTree tree, NameReference nr){
		if (tree == null)
			return false;
		if (tree.getAssociatedBits(nr) == null)
			return false;
		return anyDesignatedRec(tree, tree.getRoot(), nr);
	}
	/** Returns whether all tips in clade are designated */
	public static boolean allDesignatedTips(MesquiteTree tree, int node, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			return (isDesignatedNode(tree, node, nr));
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (!allDesignatedTips(tree, d, nr))
				return false;
		}
		return true;
	}
	/*-----------------------------------------*/
	/** Designates or dedesignates all nodes in the clade */
	public static void designateClade(MesquiteTree tree, int node, boolean select, boolean tipsOnly, NameReference nr) {
		if (!tipsOnly || tree.nodeIsTerminal(node)){
			ArcUtils.designateNode(tree, node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			designateClade(tree, d, select, tipsOnly, nr);
		}
	}
	/*-----------------------------------------*/
	/** Selects or deselects all nodes outside the clade */
	public static void designateUnClade(MesquiteTree tree, int node, int targetNode, boolean select, boolean tipsOnly, NameReference nr) {
		if (!tipsOnly || tree.nodeIsTerminal(node)){
			ArcUtils.designateNode(tree, node, select, nr);
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (d != targetNode)
				designateUnClade(tree, d, targetNode, select,tipsOnly, nr);
		}
	}
	/*-----------------------------------------*/
	/** Returns whether all tips in unclade selected */
	public static boolean allDesignatedTipsUn(MesquiteTree tree, int node, int targetNode, NameReference nr) {
		if (tree.nodeIsTerminal(node)){
			return (ArcUtils.isDesignatedNode(tree, node, nr));
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			if (d != targetNode){
				if (!allDesignatedTipsUn(tree, d, targetNode, nr))
					return false;
			}
		}
		return true;
	}
	/*-----------------------------------------*/

	static void findDesignatedsRec(MesquiteTree tree, int node, NameReference nr, int[] desigs, MesquiteInteger count){
		if (isDesignatedNode(tree,node, nr)){
			desigs[count.getValue()] = node;
			count.increment();
		}
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d))
			findDesignatedsRec(tree, d, nr, desigs, count);
			
	}
	public static int[] findDesignatedNodes(MesquiteTree tree, NameReference nr){
		int num = numDesignatedNodes(tree, nr);
		if (num == 0)
		return null;
		int[] desigs = new int[num];
		
		findDesignatedsRec(tree, tree.getRoot(), nr, desigs, new MesquiteInteger(0));
		return desigs;
	}
	/*-----------------------------------------*/

	public static int numDesignatedNodeRec(MesquiteTree tree, int node, NameReference nr){
		if (isDesignatedNode(tree, node, nr))
			return 1;
		int des = 0;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			des += numDesignatedNodeRec(tree, d, nr);
		}
		return des;
	}
	public static int numDesignatedNodes(MesquiteTree tree, NameReference nr){
		if (tree == null)
			return 0;
		if (tree.getAssociatedBits(nr) == null)
			return 0;
		return numDesignatedNodeRec(tree, tree.getRoot(), nr);
		
	}	
	static int findFirstDesignatedRec(MesquiteTree tree, int node, NameReference nr){
		if (isDesignatedNode(tree,node, nr))
			return node;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			int des = findFirstDesignatedRec(tree, d, nr);
			if (des>=0)
				return des;
		}
		return -1;
	}
	public static int findSingleDesignatedNode(MesquiteTree tree, NameReference nr){
		int num = numDesignatedNodes(tree, nr);
		if (num ==1)
			return findFirstDesignatedRec(tree, tree.getRoot(), nr);
		return -1;
	}
	
	public static int mrcaDesignated(MesquiteTree tree, int node, NameReference nr){
		if (isDesignatedNode(tree, node, nr))
			return node;
		if (false && node == 4)
			Debugg.errln(">>> node4 " + node);
		if (node == 2)
			Debugg.errln(">>> node2 " + node);
		int numDDesig = 0;
		int dDesig = -1;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)){
			int md = mrcaDesignated(tree, d, nr);
			if (md>=0){ //there is a designation, therefore remember dDesig as candidate and count
				numDDesig++;
				dDesig = md;
				if (false && node == 4)
					Debugg.errln(">>>4 " + dDesig + " " + numDDesig);
				if (node == 2)
					Debugg.errln(">>>2 " + dDesig + " " + numDDesig);
			}
		}
		if (false && node == 4)
			Debugg.errln(">>>4!!! " + dDesig + " " + numDDesig);
		if (node == 2)
			Debugg.errln(">>>2!!! " + dDesig + " " + numDDesig);
		if (numDDesig>1)
			return node;
		return dDesig;
	}

	public static void deDesignateAll(MesquiteTree tree, NameReference nr){
		Bits b = tree.getAssociatedBits(nr);
		if (b != null)
			b.clearAllBits();
	}
	public static void transferTipDesignations(MesquiteTree fromTree, MesquiteTree toTree, NameReference nr){
		Bits b = fromTree.getAssociatedBits(nr);
		
		int fromNode = fromTree.getRoot();
		while (fromNode>0){  //show all highest arcs
			if (fromTree.nodeIsTerminal(fromNode)){
				if (b.isBitOn(fromNode)){
					int taxon = fromTree.taxonNumberOfNode(fromNode);
					int toNode = toTree.nodeOfTaxonNumber(taxon);
					if (toNode>0)
						toTree.setAssociatedBit(nr, toNode, true);
				}
			}
			fromNode = fromTree.nextInPreorder(fromNode);
		}

	}
	/*.................................................................................................................*/
	public static boolean okToShowFocus(MesquiteTree tree, int node){
		if (isDesignatedNode(tree, node, outgroupNR) || isDesignatedNode(tree, node, excludeNR))
			return false;
		else if (allDesignatedTips((MesquiteTree)tree, node, outgroupNR) || allDesignatedTips((MesquiteTree)tree, node, excludeNR))
			return false;
		return true;
	}

	/*.................................................................................................................*/

	public static int findOutgroupNode(MesquiteTree tree, int node) {
		if (tree.nodeIsTerminal(node) && isDesignatedNode(tree, node, outgroupNR))
			return node;
		int onlyOne = -1;
		for (int d = tree.firstDaughterOfNode(node); tree.nodeExists(d); d = tree.nextSisterOfNode(d)) {
			int thisOne = findOutgroupNode(tree, d);
			if (thisOne>0){
				if (onlyOne==-1)
					onlyOne = thisOne;
				else
					return -2;
			}
		}
		return onlyOne;
	}

	/*-----------------------------------------*/
	/*-----------------------------------------*/
	public static MesquiteBigDecimal pValueCoinFlip(int heads, int tails){
		int	 iOne = heads;
		int	 iTwo = tails;
		if (iOne<iTwo){
			int temp = iOne;
			iOne = iTwo;
			iTwo = temp;
		}
		// iOne is the bigger; use it as defining the right tail.
		MesquiteBigDecimal bH = Binomial.rightTailMBD(iOne+iTwo, iOne, 0.5, false);
		return bH;
	}
	public static MesquiteBigDecimal pValueCoinFlip(MesquiteInteger heads, MesquiteInteger tails){
		if (!heads.isCombinable() || !tails.isCombinable())
			return null;
		return pValueCoinFlip(heads.getValue(), tails.getValue());
	}

	/* ................................................................................................................. */
	public static int basicArcOffset = 6;
	public static void drawArcNodeToNode(Graphics g, TreeDisplay treeDisplay, int node1, int node2, double width, float opacity){
		double offsetX = 0, offsetY = 0;
		double edgeWidth = treeDisplay.getTreeDrawing().getEdgeWidth();
		if (treeDisplay.isUp()){
			offsetX = edgeWidth/2;
			offsetY = -basicArcOffset - width/2;
		}
		else if (treeDisplay.isDown()){
			offsetX = edgeWidth/2;
			offsetY = basicArcOffset + width/2;
		}
		else if (treeDisplay.isRight()){
			offsetY = edgeWidth/2;
			offsetX = basicArcOffset + width/2;
		}
		else if (treeDisplay.isLeft()){
			offsetY = edgeWidth/2;
			offsetX = -basicArcOffset - width/2;
		}
		double Cx = treeDisplay.getTreeDrawing().x[node1] + offsetX;
		double Cy = treeDisplay.getTreeDrawing().y[node1] + offsetY;
		double Dx = treeDisplay.getTreeDrawing().x[node2] + offsetX;
		double Dy = treeDisplay.getTreeDrawing().y[node2] + offsetY;
		if (treeDisplay.isUp()){
			//Cy -= edgeWidth/2;
			//Dy -= edgeWidth/2;
			if (Cx<Dx){
				double tX = Cx;
				double tY = Cy;
				Cx = Dx;
				Cy = Dy;
				Dx = tX;
				Dy = tY;
			}
		}
		else if (treeDisplay.isDown()){
			//	Cy += edgeWidth/2;
			//	Dy += edgeWidth/2;
			if (Cx>Dx){
				double tX = Cx;
				double tY = Cy;
				Cx = Dx;
				Cy = Dy;
				Dx = tX;
				Dy = tY;
			}
		}
		else if (treeDisplay.isRight()){
			//	Cx += edgeWidth/2;
			//	Dx += edgeWidth/2;
			if (Cy<Dy){
				double tX = Cx;
				double tY = Cy;
				Cx = Dx;
				Cy = Dy;
				Dx = tX;
				Dy = tY;
			}
		}
		else if (treeDisplay.isLeft()){
			//	Cx -= edgeWidth/2;
			//	Dx -= edgeWidth/2;
			if (Cy>Dy){
				double tX = Cx;
				double tY = Cy;
				Cx = Dx;
				Cy = Dy;
				Dx = tX;
				Dy = tY;
			}
		}

		ArcUtils.drawArc(g, new Point((int)(Cx+Dx)/2, (int)(Cy+Dy)/2), new Point((int)Cx, (int)Cy), new Point((int)Dx, (int)Dy), width, opacity);
	}
	/* ................................................................................................................. */
	public static void drawArc(Graphics g, Point center, Point startPoint, Point endPoint, double lineWidth, float opacity){
		int centerX = center.x;
		int centerY = center.y;
		int startX = startPoint.x;
		int startY = startPoint.y;
		int endX = endPoint.x;
		int endY = endPoint.y;
		int q = (startX-endX)*(startY-endY);
		if (q<0){
			int tempX = startX;
			startX = endX;
			endX = tempX;
			int tempY = startY;
			startY = endY;
			endY = tempY;
		}
		int radius = (int) Math.sqrt(Math.pow(startX - centerX, 2) + Math.pow(startY - centerY, 2));

		int x = centerX - radius;
		int y = centerY - radius;
		int width = 2 * radius;
		int height = 2 * radius;

		double startAngle = -Math.toDegrees(Math.atan2(-(startY - centerY), -(startX - centerX)));
		double endAngle = -Math.toDegrees(Math.atan2(-(endY - centerY), -(endX - centerX)));
		if (q<0){
			double temp = startAngle;
			startAngle = endAngle;
			endAngle = temp;
		}

		double extent = endAngle - startAngle;
		//	if (extent < 0) 
		//		extent += 360;
		double useAngle;
		if (startAngle>endAngle)
			useAngle = startAngle;
		else
			useAngle = endAngle;

		Graphics2D g2 = (Graphics2D)g;
		Stroke stroke = g2.getStroke();
		g2.setStroke(new BasicStroke((int)lineWidth));
		Composite composite = ColorDistribution.getComposite(g);
		/*if (transparency == 2)
			ColorDistribution.setTransparentGraphics2(g);		
		else if (transparency == 3)
			ColorDistribution.setTransparentGraphics3(g);		
		else if (transparency == 5)
			ColorDistribution.setTransparentGraphics5(g);*/
		if (opacity > 1.0F)
			opacity = 1.0F;
		ColorDistribution.setTransparentGraphics(g, AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
		g.drawArc(x, y, width, height, (int) useAngle, (int) extent);
		ColorDistribution.setComposite(g, composite);		
		g2.setStroke(stroke);
	}

	public static void spotAtNode(TreeDisplay treeDisplay,int node, Color color, Graphics g, double sizeAdjustment){
		spotAtNode(treeDisplay, node, color, g, sizeAdjustment, 0);
	}
	public static void spotAtNode(TreeDisplay treeDisplay, int node, Color color, Graphics g, double sizeAdjustment, double sizeOfPaleCenter){
		spotAtNode(treeDisplay, node, color, g, sizeAdjustment, sizeOfPaleCenter, null);

	}
	public static void spotAtNode(TreeDisplay treeDisplay, int node, Color color, Graphics g, double sizeAdjustment, double sizeOfPaleCenter, Color rim){
		spotAtNode(treeDisplay, node, color, g, sizeAdjustment, sizeOfPaleCenter, rim, 0.5F);
	}
	public static void spotAtNode(TreeDisplay treeDisplay, int node, Color color, Graphics g, double sizeAdjustment, double sizeOfPaleCenter, Color rim, float rimThickness){
		if (!treeDisplay.getTree().isAncestor(treeDisplay.getTreeDrawing().getDrawnRoot(), node))
			return;
		double spotSize = treeDisplay.getTaxonSpacing()*sizeAdjustment; 
		if (spotSize>48)
			spotSize = 48;
		
		double offset = treeDisplay.getTreeDrawing().getEdgeWidth()/2;
		double x = treeDisplay.getTreeDrawing().x[node];
		double y = treeDisplay.getTreeDrawing().y[node];
		if (treeDisplay.isUp() || treeDisplay.isDown())
			x += offset;
		else if (treeDisplay.isLeft() || treeDisplay.isRight())
			y += offset;
		GraphicsUtil.fillTransparentOval5(g,  x-spotSize/2, y-spotSize/2, spotSize,spotSize, color);
		if (sizeOfPaleCenter>0){
			spotSize *= sizeOfPaleCenter;
			GraphicsUtil.fillTransparentOval5(g,  x-spotSize/2, y-spotSize/2, spotSize,spotSize, Color.white);
		}
		if (rim != null) {
			Color c = g.getColor();
			g.setColor(rim);
			GraphicsUtil.drawOval( g, x-spotSize/2, y-spotSize/2, spotSize,spotSize, rimThickness);
			g.setColor(c);
		}
		
	}
	public static void lockAtNode(TreeDisplay treeDisplay, int node, Color color, Graphics g){
		if (!treeDisplay.getTree().isAncestor(treeDisplay.getTreeDrawing().getDrawnRoot(), node))
			return;
		int XSize = (int)(treeDisplay.getTaxonSpacing()*0.7);
		if (XSize>48)
			XSize = 48;
		double lineWidth = 12;
		if (lineWidth > treeDisplay.getTreeDrawing().getEdgeWidth())
			lineWidth = (int)treeDisplay.getTreeDrawing().getEdgeWidth()-2;
		if (lineWidth < 6)
			lineWidth = 6;
		double offset = treeDisplay.getTreeDrawing().getEdgeWidth()/2;
		double x = treeDisplay.getTreeDrawing().x[node];
		double y = treeDisplay.getTreeDrawing().y[node];
		if (treeDisplay.isUp() || treeDisplay.isDown())
			x += offset;
		else if (treeDisplay.isLeft() || treeDisplay.isRight())
			y += offset;
		int xLeft = (int)(x-XSize/2);
		int yTop = (int)(y-XSize/2);
		GraphicsUtil.drawTransparentLine (g, xLeft, yTop, xLeft+ XSize, yTop, color, lineWidth);
		GraphicsUtil.drawTransparentLine (g, xLeft, yTop+ XSize, xLeft+ XSize, yTop+ XSize, color, lineWidth);
		GraphicsUtil.drawTransparentLine (g, xLeft, yTop, xLeft, yTop+ XSize, color, lineWidth);
		GraphicsUtil.drawTransparentLine (g, xLeft+ XSize, yTop, xLeft+ XSize, yTop+ XSize, color, lineWidth);
	}
	public static void XAtNode(TreeDisplay treeDisplay, int node, Color color, Graphics g){
		if (!treeDisplay.getTree().isAncestor(treeDisplay.getTreeDrawing().getDrawnRoot(), node))
			return;
		int XSize = (int)(treeDisplay.getTaxonSpacing()*0.7);
		if (XSize>48)
			XSize = 48;
		double lineWidth = 12;
		if (lineWidth > treeDisplay.getTreeDrawing().getEdgeWidth())
			lineWidth = (int)treeDisplay.getTreeDrawing().getEdgeWidth()-2;
		if (lineWidth < 6)
			lineWidth = 6;
		double offset = treeDisplay.getTreeDrawing().getEdgeWidth()/2;
		double x = treeDisplay.getTreeDrawing().x[node];
		double y = treeDisplay.getTreeDrawing().y[node];
		if (treeDisplay.isUp() || treeDisplay.isDown())
			x += offset;
		else if (treeDisplay.isLeft() || treeDisplay.isRight())
			y += offset;
		int xLeft = (int)(x-XSize/2);
		int yTop = (int)(y-XSize/2);
		GraphicsUtil.drawTransparentLine (g, xLeft, yTop, xLeft+ XSize, yTop + XSize, color, lineWidth);
		GraphicsUtil.drawTransparentLine (g, xLeft, yTop+XSize, xLeft + XSize, yTop, color, lineWidth);
	}
	public static void triangleAtNode(TreeDisplay treeDisplay, int node, Color color, double sizeBoost, Graphics g, boolean triangleRootward){
		if (!treeDisplay.getTree().isAncestor(treeDisplay.getTreeDrawing().getDrawnRoot(), node))
			return;
		double x = treeDisplay.getTreeDrawing().x[node];
		double y = treeDisplay.getTreeDrawing().y[node];
		Path2D.Double poly = new Path2D.Double();
		double triangleSize = treeDisplay.getTreeDrawing().getEdgeWidth()*sizeBoost;
		int triangleOffset = (int)(triangleSize/2);
		int pShift = treeDisplay.getTreeDrawing().getEdgeWidth()/2;
		if (treeDisplay.isUp()){
			x +=  pShift;
			if (!triangleRootward ){
				poly.moveTo(x-triangleSize,y-triangleOffset);
				poly.lineTo(x+triangleSize,y-triangleOffset);
				poly.lineTo(x, y-triangleSize-triangleOffset);
				poly.lineTo(x-triangleSize,y-triangleOffset);
			}
			else {
				poly.moveTo(x-triangleSize,y-triangleOffset);
				poly.lineTo(x+triangleSize,y-triangleOffset);
				poly.lineTo(x, y+triangleSize-triangleOffset);
				poly.lineTo(x-triangleSize,y-triangleOffset);
			}
		}
		else if (treeDisplay.isDown()){
			x += pShift;
			if (triangleRootward ){
				poly.moveTo(x-triangleSize,y+triangleOffset);
				poly.lineTo(x+triangleSize,y+triangleOffset);
				poly.lineTo(x, y-triangleSize+triangleOffset);
				poly.lineTo(x-triangleSize,y+triangleOffset);
			}
			else {
				poly.moveTo(x-triangleSize,y+triangleOffset);
				poly.lineTo(x+triangleSize,y+triangleOffset);
				poly.lineTo(x, y+triangleSize+triangleOffset);
				poly.lineTo(x-triangleSize,y+triangleOffset);
			}
		}
		else if (treeDisplay.isRight()){
			y += pShift;
			if (!triangleRootward){
				poly.moveTo(x+triangleOffset,y-triangleSize);
				poly.lineTo(x+triangleOffset,y+triangleSize);
				poly.lineTo(x+triangleSize+triangleOffset, y);
				poly.lineTo(x+triangleOffset,y-triangleSize);
			}
			else {
				poly.moveTo(x+triangleOffset,y-triangleSize);
				poly.lineTo(x+triangleOffset,y+triangleSize);
				poly.lineTo(x-triangleSize+triangleOffset, y);
				poly.lineTo(x+triangleOffset,y-triangleSize);
			}
		}
		else if (treeDisplay.isLeft()){
			y += pShift;
			if (triangleRootward){
				poly.moveTo(x-triangleOffset,y-triangleSize);
				poly.lineTo(x-triangleOffset,y+triangleSize);
				poly.lineTo(x+triangleSize-triangleOffset, y);
				poly.lineTo(x-triangleOffset,y-triangleSize);
			}
			else {
				poly.moveTo(x-triangleOffset,y-triangleSize);
				poly.lineTo(x-triangleOffset,y+triangleSize);
				poly.lineTo(x-triangleSize-triangleOffset, y);
				poly.lineTo(x-triangleOffset,y-triangleSize);
			}
		}
		GraphicsUtil.fillTransparentPolygon ((Graphics2D)g, poly, color, -1);
		Color c = g.getColor();
		g.setColor(Color.darkGray);
		((Graphics2D)g).draw(poly);
		g.setColor(c);
	}

}
