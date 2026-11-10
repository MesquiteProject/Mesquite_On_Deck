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
import mesquite.lib.MesquiteInteger;
import mesquite.lib.MesquiteModule;
import mesquite.lib.StringUtil;
import mesquite.lib.tree.MesquiteTree;
import mesquite.lib.tree.TreeDisplay;
import mesquite.lib.tree.TreeDisplayExtra;
import mesquite.lib.tree.TreeDisplayLegend;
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
	MQTextArea scrollText;
	StringInABox nodesSetText;
	//StringInABox printText;
	protected int scrollHeight = 200; //make it enlargeable!
	static int rightBuffer = 8;
	static int leftBuffer = 4;
	boolean extraUsesArcTools = false;
	Image query, excludeGIF, focalCladeGIF, focalNodeGIF, hideGIF, highlightGIF, lockGIF, outgroupGIF;
	String queryURL = "";
	MesquiteModule ownerModule;
	TreeDisplayExtra extra;

	public SogaLegend(TreeDisplay treeDisplay, MesquiteModule ownerModule, TreeDisplayExtra extra) {
		super(treeDisplay,200, 64);
		setVisible(false);
		this.ownerModule = ownerModule;
		this.extra = extra;
		extraUsesArcTools = extra instanceof ArcToolsClient;
		setOffsetX(50);
		setOffsetY(0);
		setLayout(null);
		setSize(legendWidth, legendHeight);
		int titleFontSize = MesquiteInteger.maximum(MesquiteFrame.resourcesFontSize, 14);
		titleText = new StringInABox("", new Font("SansSerif", Font.BOLD, titleFontSize), legendWidth-leftBuffer-rightBuffer  -16);
		int showingFontSize = MesquiteInteger.maximum(MesquiteFrame.resourcesFontSize, 12);
		showingText = new StringInABox("", new Font("SansSerif", Font.PLAIN, showingFontSize), legendWidth-leftBuffer-rightBuffer);
		paramsText = new StringInABox("", new Font("SansSerif", Font.PLAIN, showingFontSize), legendWidth-leftBuffer-rightBuffer);
		nodesSetText = new StringInABox("", new Font("SansSerif", Font.PLAIN, showingFontSize), legendWidth-leftBuffer-rightBuffer);
		nodesSetText.setString("Sorry, not connected to tree");
		scrollText = new MQTextArea("", 3, 3, TextArea.SCROLLBARS_VERTICAL_ONLY);
		scrollText.setFont(new Font("SansSerif", Font.PLAIN, showingFontSize));
		scrollText.setLocation(leftBuffer, 4);
		scrollText.setSize(legendWidth-leftBuffer-rightBuffer, scrollHeight);
		add(scrollText);
		query = MesquiteImage.getImage(MesquiteModule.getRootImageDirectoryPath() + "query.gif"); 
		MesquiteModule arcToolManager = ownerModule.findNearestColleagueWithDuty(ArcToolManager.class);
		excludeGIF = MesquiteImage.getImage(arcToolManager.getPath() + "exclude.gif"); 
		focalCladeGIF = MesquiteImage.getImage(arcToolManager.getPath() + "focalClade.gif"); 
		focalNodeGIF = MesquiteImage.getImage(arcToolManager.getPath() + "focalNode.gif"); 
		hideGIF = MesquiteImage.getImage(arcToolManager.getPath() + "hide.gif"); 
		lockGIF = MesquiteImage.getImage(arcToolManager.getPath() + "lock.gif"); 
		outgroupGIF = MesquiteImage.getImage(arcToolManager.getPath() + "outgroup.gif"); 
		highlightGIF = MesquiteImage.getImage(arcToolManager.getPath() + "highlight.gif"); 

	}

	public void setBackground(Color c){
		super.setBackground(c);
		scrollText.setBackground(c);
	}
	public void setScrollHeight(int scrollHeight){
		this.scrollHeight = scrollHeight;
	}
	public void checkSize(){
		int boxRequest = titleText.getHeight();
		boxRequest += showingText.getHeight();
		boxRequest += paramsText.getHeight();
		if (extraUsesArcTools)
			boxRequest += 20;
		if (boxRequest<16)
			boxRequest = 16;
		scrollText.setLocation(4, boxRequest+16);
		scrollText.setSize(getWidth()-8, scrollHeight);
		boxRequest += nodesSetText.getHeight();

		setSize(getWidth(), boxRequest +scrollHeight+16+8+20); //extra 20 is for tools at bottom
	}
	
	public void paint(Graphics g){
		//g.setColor(Color.gray);
		g.drawRect(0, 0, legendWidth-1, legendHeight-1);
		print(g);
		g.drawImage(query, legendWidth-18, 2, this);
		if (extraUsesArcTools){
			ArcToolsClient atc = (ArcToolsClient)extra;
			int yoffset = 2; int incX = 24;
			int bottomOfScroll = scrollText.getBounds().y + scrollText.getHeight();
			g.drawString("Use these tools: ", 4,  bottomOfScroll+16);
			FontMetrics fm = g.getFontMetrics();
			int left = fm.stringWidth("Use these tools: ") + 8 - incX;
			if (atc.usesOutgroups())
				g.drawImage(outgroupGIF, left+=incX, bottomOfScroll +yoffset, this);
			if (atc.usesExcluded())
				g.drawImage(excludeGIF, left+=incX, bottomOfScroll +yoffset, this);
			if (atc.usesLock())
				g.drawImage(lockGIF, left+=incX, bottomOfScroll +yoffset, this);
			if (atc.usesFocalNode())
				g.drawImage(focalNodeGIF, left+=incX, bottomOfScroll +yoffset, this);
			if (atc.usesFocalClade())
				g.drawImage(focalCladeGIF, left+=incX, bottomOfScroll +yoffset, this);
			if (atc.usesHighlights())
				g.drawImage(highlightGIF, left+=incX, bottomOfScroll +yoffset, this);
			if (atc.usesHidden())
				g.drawImage(hideGIF, left+=incX, bottomOfScroll +yoffset, this);
			
		}
	}
	public void print(Graphics g){
		titleText.setWidth(legendWidth-leftBuffer -rightBuffer);
		int top = 2;
		titleText.draw(g, leftBuffer,top);
		top += titleText.getHeight();
		g.setColor(Color.blue);
		showingText.setWidth(legendWidth-leftBuffer -rightBuffer);
		showingText.draw(g,  leftBuffer,top);
		top += showingText.getHeight();
		g.setColor(Color.red);
		paramsText.setWidth(legendWidth-leftBuffer -rightBuffer);
		paramsText.draw(g,  leftBuffer,top);
		g.setColor(Color.black);
		int bottomOfScroll = scrollText.getBounds().y + scrollText.getHeight();

		nodesSetText.setWidth(legendWidth-leftBuffer -rightBuffer);
		nodesSetText.draw(g,  leftBuffer,bottomOfScroll + 22);
	}
	public void mouseClicked(int modifiers, int x, int y, MesquiteTool tool) {
			if (!StringUtil.blank(queryURL) && x >legendWidth-19 && y<18)
				ownerModule.showWebPage(queryURL, false);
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
		if (countSST++ < 20)
		 Debugg.errStackTrace();
			scrollText.setText(s);
		scrollText.setCaretPosition(0);
		checkSize();
	}
	
	public void setNodesSetText(MesquiteTree tree){
		String s ="";
		if (extraUsesArcTools){
			ArcToolsClient atc = (ArcToolsClient)extra;
		if (atc.usesOutgroups() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.outgroupNR))
			s += "\nViolet spots show taxa designated as outgroups.";
		if (atc.usesExcluded() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.excludeNR))
			s += "\nX's show taxa excluded from the calculations.";
		if (atc.usesHidden() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.hiddenNR))
			s += "\nSmall grey spots show taxa hidden from the display, though they are included in the calculations.";
		if (atc.usesLock() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.lockedNR))
			s += "\nGrey squares show locked nodes.";
		if (atc.usesFocalClade() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.focalCladeNR))
			s += "\nOrange spot shows focal clade.";
		if (atc.usesFocalNode() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.focalNodeNR))
			s += "\nOrange spot shows focal node.";
		if (atc.usesHighlights() && ArcUtils.anyDesignatedNodes(tree, ArcUtils.highlightTipsNR))
			s += "\nCyan spots show highlighted tips.";
		}
		nodesSetText.setString(s);
		nodesSetText.setWidth(legendWidth-leftBuffer -rightBuffer);
		checkSize();
	}

	public void setQueryURL(String s){
		queryURL = s;
	}

	public void legendResized(int widthChange, int heightChange){
		scrollHeight = scrollText.getHeight() + heightChange;
		scrollText.setSize(scrollText.getWidth()+ widthChange, scrollHeight);
	}

}
