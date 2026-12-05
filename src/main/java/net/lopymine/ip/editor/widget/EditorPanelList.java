package net.lopymine.ip.editor.widget;

import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.Component;

public abstract class EditorPanelList<E extends ObjectSelectionList.Entry<E>> extends EditorList<E> {

	public EditorPanelList(Minecraft minecraft, int x, int y, int width, int height, int entryHeight) {
		super(minecraft, x + EditorStyle.PANEL_BORDER, y + EditorStyle.PANEL_BORDER, width - EditorStyle.PANEL_BORDER * 2, height - EditorStyle.PANEL_BORDER * 2, entryHeight);
		this.disableChrome();
	}

	@Override
	public int getRowWidth() {
		int scrollbarSpace = 30;
		return this.width - scrollbarSpace;
	}

	//? if >=1.21.11 {
	@Override
	protected int scrollBarX() {
		int scrollbarOffset = 1;
		return super.scrollBarX() + scrollbarOffset;
	}
	//?} else {
	/*@Override
	protected int getScrollbarPosition() {
		int scrollbarOffset = -1;
		return super.getScrollbarPosition() + scrollbarOffset;
	}
	*///?}

	//? if >=1.21.1 {
	@Override
	protected void extractListBackground(GuiGraphicsExtractor context) {

	}

	@Override
	protected void extractListSeparators(GuiGraphicsExtractor context) {

	}
	//?}

	public void renderPanel(GuiGraphicsExtractor context) {
		int border = EditorStyle.PANEL_BORDER;
		BackgroundRenderer.drawTransparencyBackground(context, this.getX() - border, this.getY() - border, this.getWidth() + border * 2, this.getHeight() + border * 2, true);
	}

	public void renderEmptyText(GuiGraphicsExtractor context, Font font, Component text) {
		if (!this.children().isEmpty()) {
			return;
		}
		int textOffset = 20;
		EditorStyle.drawCenteredLines(context, font, text, this.getX() + this.getWidth() / 2, this.getY() + textOffset, this.getWidth() - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
	}
}
