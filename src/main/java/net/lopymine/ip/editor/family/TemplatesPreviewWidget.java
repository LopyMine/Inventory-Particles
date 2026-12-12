package net.lopymine.ip.editor.family;

import java.util.*;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.family.FamilyPreview.TemplatePair;
import net.lopymine.ip.editor.widget.EditorScrollArea;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class TemplatesPreviewWidget extends EditorScrollArea {

	private static final int TEMPLATE_SIZE = 16;
	private static final int GENERATED_SIZE = 32;
	private static final int ARROW_WIDTH = 14;
	private static final int CELL_WIDTH = TEMPLATE_SIZE + ARROW_WIDTH + GENERATED_SIZE + 8;
	private static final int CELL_HEIGHT = GENERATED_SIZE + 6;
	private static final int PADDING = 4;

	private final Function<Identifier, Identifier> templateTextures;
	private final List<TemplatePair> entries = new ArrayList<>();
	@Nullable
	private Component emptyText;
	private IntSupplier tint = () -> -1;

	public TemplatesPreviewWidget(int x, int y, int width, int height, Function<Identifier, Identifier> templateTextures) {
		super(x, y, width, height, Component.empty(), CELL_HEIGHT / 2);
		this.templateTextures = templateTextures;
	}

	public void setEntries(List<TemplatePair> entries, @Nullable Component emptyText, IntSupplier tint) {
		this.entries.clear();
		this.entries.addAll(entries);
		this.emptyText = emptyText;
		this.tint = tint;
		this.setScrollAmount(0.0D);
	}

	private int getColumns() {
		return Math.max(1, (this.getWidth() - PADDING * 2 - this.scrollbarWidth()) / CELL_WIDTH);
	}

	private int getLeft() {
		int columns = Math.min(this.getColumns(), Math.max(1, this.entries.size()));
		int available = this.getWidth() - this.scrollbarWidth();
		return this.getX() + Math.max(PADDING, (available - columns * CELL_WIDTH) / 2);
	}

	@Override
	protected int contentHeight() {
		int rows = (this.entries.size() + this.getColumns() - 1) / this.getColumns();
		return rows * CELL_HEIGHT + PADDING * 2;
	}

	//? if >=26.4 {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		float deltaTicks = WidgetUtils.getDeltaTicks();
	//?} else {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	*///?}
		Font font = Minecraft.getInstance().font;
		if (this.entries.isEmpty()) {
			if (this.emptyText != null) {
				EditorStyle.drawLines(context, font, this.emptyText, this.getX() + PADDING, this.getY() + PADDING, this.getWidth() - PADDING * 2, EditorStyle.SECONDARY_TEXT_COLOR);
			}
			return;
		}

		int scroll = (int) this.scrollAmount();
		int columns = this.getColumns();
		int left = this.getLeft();
		int top = this.getY() + PADDING;

		context.enableScissor(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight());
		TemplatePair hovered = null;
		for (int i = 0; i < this.entries.size(); i++) {
			TemplatePair pair = this.entries.get(i);
			int x = left + (i % columns) * CELL_WIDTH;
			int y = top + (i / columns) * CELL_HEIGHT - scroll;
			if (y + CELL_HEIGHT < this.getY() || y > this.getY() + this.getHeight()) {
				continue;
			}

			boolean cellHovered = mouseX >= x && mouseX < x + CELL_WIDTH && mouseY >= y && mouseY < y + CELL_HEIGHT && this.isMouseOver(mouseX, mouseY) && mouseX < this.scrollBarX();
			if (cellHovered) {
				hovered = pair;
				context.fill(x, y, x + CELL_WIDTH - 2, y + CELL_HEIGHT - 2, EditorStyle.SLOT_HOVER_COLOR);
			}

			int centerY = y + (CELL_HEIGHT - 2) / 2;
			int templateX = x + 3;
			DrawUtils.drawTexture(context, this.templateTextures.apply(pair.template()), templateX, centerY - TEMPLATE_SIZE / 2, 0, 0, TEMPLATE_SIZE, TEMPLATE_SIZE, TEMPLATE_SIZE, TEMPLATE_SIZE);
			context.centeredText(font, "→", templateX + TEMPLATE_SIZE + ARROW_WIDTH / 2, centerY - font.lineHeight / 2, EditorStyle.SECONDARY_TEXT_COLOR);

			int generatedX = templateX + TEMPLATE_SIZE + ARROW_WIDTH;
			if (pair.generated() == null) {
				context.centeredText(font, "?", generatedX + GENERATED_SIZE / 2, centerY - font.lineHeight / 2, EditorStyle.INVALID_TEXT_COLOR);
				continue;
			}
			int maxSide = Math.max(1, Math.max(pair.width(), pair.height()));
			int width = Math.max(1, GENERATED_SIZE * pair.width() / maxSide);
			int height = Math.max(1, GENERATED_SIZE * pair.height() / maxSide);
			EditorStyle.drawTexture(context, pair.generated(), generatedX + (GENERATED_SIZE - width) / 2, centerY - height / 2, width, height, this.tint.getAsInt());
		}
		context.disableScissor();

		//? if >=26.4 {
		this.extractScrollbar(context);
		//?} else {
		/*this.extractScrollbar(context, mouseX, mouseY);
		*///?}

		if (hovered != null) {
			CursorTooltipPositioner.render(context, getTooltip(hovered), mouseX, mouseY);
		}
	}

	private static List<Component> getTooltip(TemplatePair pair) {
		List<Component> tooltip = new ArrayList<>();
		tooltip.add(Component.literal(pair.template().toString()));
		if (pair.generated() == null) {
			tooltip.add(InventoryParticles.text("editor.family.preview.template.missing").withStyle(ChatFormatting.RED));
		} else {
			tooltip.add(InventoryParticles.text("editor.sprites.size", pair.width(), pair.height()).withStyle(ChatFormatting.GRAY));
		}
		return tooltip;
	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		return this.isMouseOver(event.x(), event.y()) && this.updateScrolling(event);
	}
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return this.isMouseOver(mouseX, mouseY) && this.updateScrolling(mouseX, mouseY, button);
	}
	*///?}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput builder) {

	}
}
