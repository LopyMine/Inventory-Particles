package net.lopymine.ip.editor.nbt;

import java.util.*;
import lombok.Getter;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.widget.EditorScrollArea;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public abstract class LineListWidget<T> extends EditorScrollArea {

	public static final int LINE_HEIGHT = 12;
	public static final int PADDING = 4;

	private final List<T> lines = new ArrayList<>();

	@Getter
	@Nullable
	private T hoveredLine;

	public LineListWidget(int x, int y, int width, int height) {
		super(x, y, width, height, Component.empty(), LINE_HEIGHT * 2);
	}

	protected abstract void renderLine(GuiGraphicsExtractor context, Font font, T line, int x, int y, int width, boolean hovered);

	protected abstract List<Component> getLineTooltip(T line, double localX);

	protected abstract boolean onLineClicked(T line, double localX, int button);

	protected boolean isHoverHighlighted() {
		return true;
	}

	@Nullable
	protected Component getEmptyText() {
		return null;
	}

	public void setLines(List<T> lines) {
		this.lines.clear();
		this.lines.addAll(lines);
		this.setScrollAmount(this.scrollAmount());
	}

	protected int getContentWidth() {
		return this.getWidth() - PADDING * 2 - this.scrollbarWidth();
	}

	@Override
	protected int contentHeight() {
		return this.lines.size() * LINE_HEIGHT + PADDING * 2;
	}

	@Override
	protected int scrollBarX() {
		return this.getX() + this.getWidth() - PADDING + 2 - this.scrollbarWidth();
	}

	//? if >=26.4 {
	@Override
	protected void extractScrollbar(GuiGraphicsExtractor context) {
	//?} else {
	/*@Override
	protected void extractScrollbar(GuiGraphicsExtractor context, int mouseX, int mouseY) {
	*///?}
		int inset = 2;
		this.setY(this.getY() + inset);
		this.height -= inset * 2;

		//? if >=26.4 {
		super.extractScrollbar(context);
		//?} else {
		/*super.extractScrollbar(context, mouseX, mouseY);
		*///?}

		this.height += inset * 2;
		this.setY(this.getY() - inset);
	}

	//? if >=26.4 {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
	//?} else {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	*///?}
		Font font = Minecraft.getInstance().font;
		int scroll = (int) this.scrollAmount();
		int top = this.getY() + PADDING;
		int left = this.getX() + PADDING;
		int width = this.getContentWidth();

		context.enableScissor(this.getX(), this.getY() + 2, this.getX() + this.getWidth(), this.getY() + this.getHeight() - 2);

		int hoveredIndex = this.getLineIndexAt(mouseX, mouseY);
		this.hoveredLine = hoveredIndex == -1 ? null : this.lines.get(hoveredIndex);
		int first = Math.max(0, scroll / LINE_HEIGHT);
		int visible = this.getHeight() / LINE_HEIGHT + 2;
		for (int i = first; i < Math.min(this.lines.size(), first + visible); i++) {
			int y = top + i * LINE_HEIGHT - scroll;
			boolean hovered = i == hoveredIndex;
			if (hovered && this.isHoverHighlighted()) {
				context.fill(left - 2, y - 1, left + width + 2, y + LINE_HEIGHT - 1, EditorStyle.ROW_HOVER_COLOR);
			}
			this.renderLine(context, font, this.lines.get(i), left, y + 1, width, hovered);
		}

		context.disableScissor();
		//? if >=26.4 {
		this.extractScrollbar(context);
		//?} else {
		/*this.extractScrollbar(context, mouseX, mouseY);
		*///?}

		Component empty = this.getEmptyText();
		if (this.lines.isEmpty() && empty != null) {
			EditorStyle.drawCenteredLines(context, font, empty, this.getX() + this.getWidth() / 2, this.getY() + this.getHeight() / 2, this.getWidth() - PADDING * 4, EditorStyle.SECONDARY_TEXT_COLOR);
			return;
		}

		if (hoveredIndex != -1) {
			List<Component> tooltip = this.getLineTooltip(this.lines.get(hoveredIndex), mouseX - left);
			if (!tooltip.isEmpty()) {
				CursorTooltipPositioner.render(context, tooltip, mouseX, mouseY);
			}
		}
	}

	private int getLineIndexAt(double mouseX, double mouseY) {
		if (!this.isMouseOver(mouseX, mouseY) || mouseX >= this.scrollBarX()) {
			return -1;
		}
		int index = (int) ((mouseY - this.getY() - PADDING + this.scrollAmount()) / LINE_HEIGHT);
		return index >= 0 && index < this.lines.size() ? index : -1;
	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = event.button();
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
	*///?}
		if (!this.isMouseOver(mouseX, mouseY)) {
			return false;
		}
		//? if >=1.21.11 {
		if (this.updateScrolling(event)) {
		//?} else {
		/*if (this.updateScrolling(mouseX, mouseY, button)) {
		*///?}
			return true;
		}

		int index = this.getLineIndexAt(mouseX, mouseY);
		if (index == -1) {
			return false;
		}
		return this.onLineClicked(this.lines.get(index), mouseX - this.getX() - PADDING, button);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput builder) {

	}
}
