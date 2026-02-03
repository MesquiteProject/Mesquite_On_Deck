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
import java.awt.Composite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Stroke;

import mesquite.lib.Binomial;
import mesquite.lib.MesquiteBigDecimal;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.ui.ColorDistribution;

/*====================================*/
public class ABBABABAUtils {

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

		ABBABABAUtils.drawArc(g, new Point((int)(Cx+Dx)/2, (int)(Cy+Dy)/2), new Point((int)Cx, (int)Cy), new Point((int)Dx, (int)Dy), width, opacity);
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


}
