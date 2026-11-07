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

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.TextArea;

import mesquite.lib.Debugg;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayLegend;
import mesquite.lib.ui.MQTextArea;
import mesquite.lib.ui.MesquiteFrame;
import mesquite.lib.ui.StringInABox;

public class ArcLegend extends TreeDisplayLegend {

	StringInABox text;
	StringInABox printText;
	MQTextArea scrollText;
	protected int scrollHeight = 200; //make it enlargeable!
	public ArcLegend(TreeDisplay treeDisplay) {
		super(treeDisplay,200, 64);
		setVisible(false);

		setOffsetX(50);
		setOffsetY(0);
		setLayout(null);
		setSize(legendWidth, legendHeight);
		int fontsize = MesquiteInteger.maximum(MesquiteFrame.resourcesFontSize, 12);
		text = new StringInABox("", new Font("SansSerif", Font.PLAIN, fontsize), getWidth());
		printText = new StringInABox("", new Font("SansSerif", Font.PLAIN, fontsize), getWidth());
		scrollText = new MQTextArea("", 3, 3, TextArea.SCROLLBARS_VERTICAL_ONLY);
		scrollText.setFont(new Font("SansSerif", Font.PLAIN, fontsize));
		scrollText.setLocation(4, 4);
		scrollText.setSize(legendWidth-8, scrollHeight);
		add(scrollText);
	}
	
public void setBackground(Color c){
	super.setBackground(c);
	scrollText.setBackground(c);
}
	public void setScrollHeight(int scrollHeight){
		this.scrollHeight = scrollHeight;
	}
	public void checkSize(){
		int boxRequest = text.getHeight();
		if (boxRequest<16)
			boxRequest = 16;
		scrollText.setLocation(4, boxRequest+16);
		scrollText.setSize(getWidth()-8, scrollHeight);

		setSize(getWidth(), boxRequest +scrollHeight+16+8);
	}
	public void paint(Graphics g){
		if (text != null){
			//g.setColor(Color.gray);
			g.drawRect(0, 0, legendWidth-1, legendHeight-1);
			text.setWidth(legendWidth-12);
			text.draw(g, 6,0);
		}
	}
	public void print(Graphics g){
		if (text != null){
			//g.setColor(Color.gray);
			//g.drawRect(0, 0, legendWidth-1, legendHeight-1);
			text.setWidth(legendWidth-12);
			text.draw(g, 6,0);
			printText.setString(scrollText.getText());
			printText.setWidth(legendWidth-12);
			printText.draw(g, 6,text.getHeight()+16);
		}
	}

	public void setIntroText(String s){
		text.setWidth(legendWidth-12);
		text.setString(s);
		checkSize();
	}
	public void setDetail(String s){
		scrollText.setText(s);
		scrollText.setCaretPosition(0);
		checkSize();
	}
	public void legendResized(int widthChange, int heightChange){
		scrollHeight = scrollText.getHeight() + heightChange;
		scrollText.setSize(scrollText.getWidth()+ widthChange, scrollHeight);
	}

}
