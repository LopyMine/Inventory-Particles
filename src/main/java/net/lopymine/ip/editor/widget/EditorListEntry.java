package net.lopymine.ip.editor.widget;

import com.mojang.blaze3d.platform.InputConstants;
//? if <1.21.11 {
/*import lombok.Setter;
*///?}
import org.jetbrains.annotations.Nullable;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
//? if >=26.4 {
import net.lopymine.ip.utils.WidgetUtils;
//?}

public abstract class EditorListEntry<E extends ObjectSelectionList.Entry<E>> extends ObjectSelectionList.Entry<E> {

	//? if <1.21.11 {
	/*@Setter
	@Nullable
	private EditorList<E> parentList;
	*///?}

	//? if <1.21.11 {
	/*private int contentX;
	private int contentY;
	private int contentWidth;
	private int contentHeight;
	*///?}

	protected abstract void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks);

	private static long lastClickTime;
	@Nullable
	private static Object lastClickKey;

	protected boolean onEntryClicked(double mouseX, double mouseY, int button) {
		return false;
	}

	protected void onDoubleClicked() {

	}

	protected Object getClickKey() {
		return this;
	}

	private boolean isDoubleClick(int button) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}
		long doubleClickTime = 500L;
		long now = System.currentTimeMillis();
		Object key = this.getClickKey();
		boolean doubled = now - lastClickTime <= doubleClickTime && key.equals(lastClickKey);
		lastClickTime = doubled ? 0L : now;
		lastClickKey = doubled ? null : key;
		return doubled;
	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (this.onEntryClicked(event.x(), event.y(), event.button())) {
			return true;
		}
		super.mouseClicked(event, doubled);
		if (this.isDoubleClick(event.button())) {
			this.onDoubleClicked();
		}
		return true;
	}
	//?}

	//? if >=26.4 {
	@Override
	public void extractContent(GuiGraphicsExtractor context, boolean hovered) {
		this.renderEntry(context, context.mouseX(), context.mouseY(), hovered, WidgetUtils.getDeltaTicks());
	}
	//?} elif >=26.1 {
	/*@Override
	public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
		this.renderEntry(context, mouseX, mouseY, hovered, deltaTicks);
	}
	*///?} elif >=1.21.11 {
	/*@Override
	public void renderContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
		this.renderEntry(context, mouseX, mouseY, hovered, deltaTicks);
	}
	*///?} else {
	/*@Override
	public void render(GuiGraphicsExtractor context, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
		int selectionPadding = 4;
		this.contentX      = left;
		this.contentY      = top;
		this.contentWidth  = width - selectionPadding;
		this.contentHeight = height;
		this.renderEntry(context, mouseX, mouseY, hovered, deltaTicks);
	}

	public int getContentX() {
		return this.contentX;
	}

	public int getContentY() {
		return this.contentY;
	}

	public int getContentWidth() {
		return this.contentWidth;
	}

	public int getContentHeight() {
		return this.contentHeight;
	}

	public int getContentRight() {
		return this.contentX + this.contentWidth;
	}
	*///?}

	//? if <1.21.11 {
	/*@Override
	@SuppressWarnings("unchecked")
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (this.onEntryClicked(mouseX, mouseY, button)) {
			return true;
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT || this.parentList == null) {
			return false;
		}

		this.parentList.setSelected((E) this);
		if (this.isDoubleClick(button)) {
			this.onDoubleClicked();
		}
		return true;
	}
	*///?}
}
