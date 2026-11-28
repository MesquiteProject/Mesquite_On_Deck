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
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.TextArea;

import mesquite.lib.Debugg;
import mesquite.lib.MesquiteCommand;
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.StringUtil;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegend;
import mesquite.lib.ui.GraphicsUtil;
import mesquite.lib.ui.MQTextArea;
import mesquite.lib.ui.MesquiteFrame;
import mesquite.lib.ui.MesquiteImage;
import mesquite.lib.ui.MesquiteTool;
import mesquite.lib.ui.MousePanel;
import mesquite.lib.ui.StringInABox;
import mesquite.soga.ArcToolManager.ArcToolManager;

public class SogaLegend extends TreeDisplayLegend {

	StringInABox titleText;
	StringInABox showingText;
	StringInABox paramsText;
	StringInABox printScrollText;
	MQTextArea scrollText;
	StringInABox nodesSetText;
	protected int scrollHeight = 200; //make it enlargeable!
	static int rightBuffer = 8;
	static int leftBuffer = 4;
	boolean extraIsArcToolsClient = false;
	Image query, calculate, excludeGIF, focalCladeGIF, focalNodeGIF, hideGIF, highlightGIF, lockGIF, outgroupGIF;
	String queryURL = "";
	MesquiteCommand calculateCommand;
	MesquiteModule ownerModule;
	TreeDisplayExtra extra;
	Font legendFont;
	public SogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, TreeDisplayExtra extra) {
		this(treeDisplay, ownerModule, extra, 400, 64, 200);
	}
	public SogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, TreeDisplayExtra extra, int width, int height, int scrollTextHeight) {
		super(treeDisplay,width, height);
		setVisible(false);
		this.ownerModule = ownerModule;
		this.extra = extra;
		extraIsArcToolsClient = extra instanceof ArcToolsClient;
		setOffsetX(50);
		setOffsetY(0);
		setLayout(null);
		legendWidth = width;
		legendHeight = height;
		setSize(legendWidth, legendHeight);
		int titleFontSize = MesquiteInteger.maximum(MesquiteFrame.resourcesFontSize, 14);
		titleText = new StringInABox("", new Font("SansSerif", Font.BOLD, titleFontSize), legendWidth-leftBuffer-rightBuffer  -16);
		int showingFontSize = MesquiteInteger.maximum(MesquiteFrame.resourcesFontSize, 12);
		legendFont = new Font("SansSerif", Font.PLAIN, showingFontSize);
		showingText = new StringInABox("", new Font("SansSerif", Font.BOLD, showingFontSize), legendWidth-leftBuffer-rightBuffer);
		paramsText = new StringInABox("", legendFont, legendWidth-leftBuffer-rightBuffer);
		nodesSetText = new StringInABox("", legendFont, legendWidth-leftBuffer-rightBuffer);
		nodesSetText.setString("");
		printScrollText = new StringInABox("", legendFont, legendWidth-leftBuffer-rightBuffer);
		if ( scrollTextHeight >0){
			scrollHeight = scrollTextHeight;
			scrollText = new MQTextArea("", 3, 3, TextArea.SCROLLBARS_VERTICAL_ONLY);
			scrollText.setFont(new Font("SansSerif", Font.PLAIN, showingFontSize));
			scrollText.setLocation(leftBuffer, 4);
			scrollText.setSize(legendWidth-leftBuffer-rightBuffer, scrollHeight);
			add(scrollText);
		}
		else
			scrollHeight = 0;
		query = MesquiteImage.getImage(MesquiteModule.getRootImageDirectoryPath() + "query.gif"); 
		calculate = MesquiteImage.getImage(MesquiteModule.getRootImageDirectoryPath() + "calculate.gif"); 
		MesquiteModule arcToolManager = ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		excludeGIF = MesquiteImage.getImage(arcToolManager.getPath() + "exclude.gif"); 
		focalCladeGIF = MesquiteImage.getImage(arcToolManager.getPath() + "focalClade.gif"); 
		focalNodeGIF = MesquiteImage.getImage(arcToolManager.getPath() + "focalNode.gif"); 
		hideGIF = MesquiteImage.getImage(arcToolManager.getPath() + "hide.gif"); 
		lockGIF = MesquiteImage.getImage(arcToolManager.getPath() + "lock.gif"); 
		outgroupGIF = MesquiteImage.getImage(arcToolManager.getPath() + "outgroup.gif"); 
		highlightGIF = MesquiteImage.getImage(arcToolManager.getPath() + "highlight.gif"); 

	}

	public void setLegendBackground(Color c){
		if (scrollText != null) scrollText.setBackground(c);
		else
			setBackground(c);

	}
	public void setScrollHeight(int scrollHeight){
		this.scrollHeight = scrollHeight;
	}
	int topOfTools = 0;
	public void checkSize(){
		int boxRequest = titleText.getHeight();
		boxRequest += showingText.getHeight();
		boxRequest += paramsText.getHeight();
		if (boxRequest<16)
			boxRequest = 16;
		topOfTools = boxRequest + 16;
		if (scrollText != null){
			scrollText.setLocation(4, boxRequest+16);
			scrollText.setSize(getWidth()-8, scrollHeight);
			topOfTools +=  scrollHeight;
		}
		if (usesExtraCalculationsTools() || usesExtraDisplayTools())
			boxRequest += 20;
		boxRequest += nodesSetText.getHeight();

		setSize(getWidth(), boxRequest +scrollHeight+16+8); //extra 20 is for tools at bottom
	}
	public boolean usesExtraCalculationsTools(){
		if (extra instanceof ArcToolsClient){
			ArcToolsClient atc = (ArcToolsClient)extra;
			return (atc.usesOutgroups() || atc.usesExcluded() || atc.usesLock());
		}
		return false;
	}
	public boolean usesExtraDisplayTools(){
		if (extra instanceof ArcToolsClient){
			ArcToolsClient atc = (ArcToolsClient)extra;
			return (atc.permitFocalNode() || atc.permitFocalClade() || atc.usesHighlights()|| atc.permitHidden());
		}
		return false;
	}
	public int drawCalculationsTools(Graphics g, int left, int y, int incX){
		if (extra instanceof ArcToolsClient){
			ArcToolsClient atc = (ArcToolsClient)extra;

			if (atc.usesOutgroups())
				g.drawImage(outgroupGIF, left+=incX, y, this);
			if (atc.usesExcluded())
				g.drawImage(excludeGIF, left+=incX, y, this);
			if (atc.usesLock())
				g.drawImage(lockGIF, left+=incX, y, this);
		}
		return left;
	}
	public int drawDisplayTools(Graphics g, int left, int y, int incX){
		if (extra instanceof ArcToolsClient){
			ArcToolsClient atc = (ArcToolsClient)extra;
			if (atc.permitFocalNode())
				g.drawImage(focalNodeGIF, left+=incX, y, this);
			if (atc.permitFocalClade())
				g.drawImage(focalCladeGIF, left+=incX, y, this);
			if (atc.permitHidden())
				g.drawImage(hideGIF, left+=incX, y, this);
			if (atc.usesHighlights())
				g.drawImage(highlightGIF, left+=incX, y, this);
		}
		return left;
	}
	public void paintOrPrint(Graphics g, boolean paint){
		//g.setColor(Color.gray);
		if (paint) g.drawRect(0, 0, legendWidth-1, legendHeight-1);

		boolean diagnose = false;
		titleText.setWidth(legendWidth-leftBuffer -rightBuffer-18);
		int top = 2;
		titleText.draw(g, leftBuffer,top);
		top += titleText.getHeight();
		if (diagnose) g.setColor(Color.blue);
		showingText.setWidth(legendWidth-leftBuffer -rightBuffer);
		showingText.draw(g,  leftBuffer,top);
		if (diagnose) g.drawRect(2, top, legendWidth,  showingText.getHeight());
		top += showingText.getHeight();
		if (diagnose) g.setColor(Color.red);
		paramsText.setWidth(legendWidth-leftBuffer -rightBuffer);
		paramsText.draw(g,  leftBuffer,top);
		topOfTools = top+ paramsText.getHeight()+16;

		if (diagnose) g.drawRect(2, top, legendWidth,  paramsText.getHeight());
		if (diagnose) g.setColor(Color.black);

	
		
		if (paint){
			if (scrollText != null)
				topOfTools += scrollHeight;
			nodesSetText.setWidth(legendWidth-leftBuffer -rightBuffer);
			nodesSetText.draw(g,  leftBuffer,topOfTools + 22);	
			if (queryURL != null)
				g.drawImage(query, legendWidth-18, 2, this);
			if (calculateCommand != null)
				g.drawImage(calculate, legendWidth - 33, 2, this);
			GraphicsUtil.drawLine(g, 8, titleText.getHeight() + 4, legendWidth -8, titleText.getHeight()+4, 0.25);
			if (usesExtraCalculationsTools() || usesExtraDisplayTools()){
				if (scrollText == null)
					g.drawLine(8, topOfTools - 4, legendWidth -8, topOfTools - 4);
				Font f = g.getFont();
				int yoffset = 2; int incX = 24;
				int left = 4;
				FontMetrics fm = g.getFontMetrics();
				boolean calcTools = false;
				if (usesExtraCalculationsTools()) {
					g.setFont(legendFont);
					fm = g.getFontMetrics();
					g.drawString("Tools to affect calculations: ", left,  topOfTools+16);
					left+= fm.stringWidth("Tools to affect calculations: ")-incX;
					calcTools = true;
				}
				left = drawCalculationsTools(g, left, topOfTools + yoffset, incX);

				if (usesExtraDisplayTools()){
					g.setFont(legendFont);
					if (!calcTools)
						left = 4;
					else
						left += incX+8;
					g.drawString("Tools for display: ", left,  topOfTools+16);
					fm = g.getFontMetrics();
					left+= fm.stringWidth("Tools for display: ")-incX;
				}
				left = drawDisplayTools(g, left, topOfTools + yoffset, incX);

				g.setFont(f);
			}
		}
		else {
			printScrollText.setString(scrollText.getText());
			printScrollText.setWidth(legendWidth-leftBuffer -rightBuffer);
			printScrollText.draw(g,  leftBuffer,topOfTools);
		}
	}
	public void repaint(){
	//	Debugg.printStackTrace("repaint " + count++);
	super.repaint();
	}

	int count = 0;
	public void paint(Graphics g){
		paintOrPrint(g, true);
		/*
		g.drawRect(0, 0, legendWidth-1, legendHeight-1);
		print(g);
		if (queryURL != null)
			g.drawImage(query, legendWidth-18, 2, this);
		if (calculateCommand != null)
			g.drawImage(calculate, legendWidth - 33, 2, this);
		GraphicsUtil.drawLine(g, 8, titleText.getHeight() + 4, legendWidth -8, titleText.getHeight()+4, 0.25);
		if (usesExtraCalculationsTools() || usesExtraDisplayTools()){
			if (scrollText == null)
				g.drawLine(8, topOfTools - 4, legendWidth -8, topOfTools - 4);
			Font f = g.getFont();
			int yoffset = 2; int incX = 24;
			int left = 4;
			FontMetrics fm = g.getFontMetrics();
			boolean calcTools = false;
			if (usesExtraCalculationsTools()) {
				g.setFont(legendFont);
				fm = g.getFontMetrics();
				g.drawString("Tools to affect calculations: ", left,  topOfTools+16);
				left+= fm.stringWidth("Tools to affect calculations: ")-incX;
				calcTools = true;
			}
			left = drawCalculationsTools(g, left, topOfTools + yoffset, incX);

			if (usesExtraDisplayTools()){
				g.setFont(legendFont);
				if (!calcTools)
					left = 4;
				else
					left += incX+8;
				g.drawString("Tools for display: ", left,  topOfTools+16);
				fm = g.getFontMetrics();
				left+= fm.stringWidth("Tools for display: ")-incX;
			}
			left = drawDisplayTools(g, left, topOfTools + yoffset, incX);

			g.setFont(f);
		}*/
	}
	public void print(Graphics g){
		paintOrPrint(g, false);
		/*boolean diagnose = false;
		titleText.setWidth(legendWidth-leftBuffer -rightBuffer-18);
		int top = 2;
		titleText.draw(g, leftBuffer,top);
		top += titleText.getHeight();
		if (diagnose) g.setColor(Color.blue);
		showingText.setWidth(legendWidth-leftBuffer -rightBuffer);
		showingText.draw(g,  leftBuffer,top);
		if (diagnose) g.drawRect(2, top, legendWidth,  showingText.getHeight());
		top += showingText.getHeight();
		if (diagnose) g.setColor(Color.red);
		paramsText.setWidth(legendWidth-leftBuffer -rightBuffer);
		paramsText.draw(g,  leftBuffer,top);
		topOfTools = top+ paramsText.getHeight()+16;
		if (scrollText != null)
			topOfTools += scrollHeight;

		if (diagnose) g.drawRect(2, top, legendWidth,  paramsText.getHeight());
		if (diagnose) g.setColor(Color.black);

		nodesSetText.setWidth(legendWidth-leftBuffer -rightBuffer);
		nodesSetText.draw(g,  leftBuffer,topOfTools + 22);
		*/
	}


	public void mouseClicked(int modifiers, int x, int y, MesquiteTool tool) {
		if (!StringUtil.blank(queryURL) && x >legendWidth-19 && y<18)
			ownerModule.showWebPage(queryURL, false);
		else if (calculateCommand!= null && x >legendWidth-34 && x < legendWidth-19 && y<18)
			calculateCommand.doItMainThread(null, null, this);
	}

	public void setTitleText(String s){
		if (StringUtil.blank(s))
			s = " ";  //for the query button 
		titleText.setString(s);
		titleText.setWidth(legendWidth-leftBuffer -rightBuffer);
		checkSize();
	}
	public void setShowingText(String s){
		showingText.setString(s);
		showingText.setWidth(legendWidth-leftBuffer -rightBuffer);
		checkSize();
	}
	public void setParamsText(String s){

		paramsText.setString(s);
		paramsText.setWidth(legendWidth-leftBuffer -rightBuffer);
		checkSize();
	}
	int countSST = 0;
	public void setScrollText(String s){
		if (scrollText == null)
			ownerModule.logln("Attempt to set scroll text, but there is no scroll!");
		else{
			scrollText.setText(s);
			scrollText.setCaretPosition(0);
		}
		checkSize();
	}

	public void setNodesSetText(MesquiteTree tree){
		String s ="";
		if (extraIsArcToolsClient){
			ArcToolsClient atc = (ArcToolsClient)extra;
			if (atc.usesOutgroups() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.outgroupNR))
				s += "\nViolet spots show taxa designated as outgroups in the calculations.";
			if (atc.usesExcluded() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.excludeNR))
				s += "\nX's show taxa excluded from the calculations.";
			if (atc.usesLock() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.lockedNR))
				s += "\nGray squares show nodes locked in the calculations.";
			if (atc.permitHidden() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.hiddenNR))
				s += "\nGray spots hide taxa from the display, though they are included in the calculations.";
			if (atc.permitFocalClade() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.focalCladeNR))
				s += "\nOrange triangle filters display to results concerning that clade.";
			if (atc.permitFocalNode() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.focalNodeNR))
				s += "\nOrange spot filters diplay to results concerning that node.";
			if (atc.usesHighlights() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.highlightTipsNR))
				s += "\nCyan spots show tips highlighted in the display.";
		}
		nodesSetText.setString(s);
		nodesSetText.setWidth(legendWidth-leftBuffer -rightBuffer);
		checkSize();
	}

	public void setQueryURL(String s){
		queryURL = s;
	}
	public void setCalculateCommand(MesquiteCommand calculateCommand){
		this.calculateCommand = calculateCommand;
	}

	public void legendResized(int widthChange, int heightChange){
		if (scrollText != null){
			scrollHeight = scrollText.getHeight() + heightChange;
			scrollText.setSize(scrollText.getWidth()+ widthChange, scrollHeight);
		}
	}

}
