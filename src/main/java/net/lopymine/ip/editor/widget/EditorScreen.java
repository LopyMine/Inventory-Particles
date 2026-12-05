package net.lopymine.ip.editor.widget;

import java.util.*;
import java.util.function.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.EditorReturnSession;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.yacl.custom.MossyScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if <1.21.11 {
/*import net.minecraft.client.gui.components.events.GuiEventListener;
*///?}
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public abstract class EditorScreen extends Screen implements MossyScreen {

	@Getter
	@Nullable
	private ReturnToGameButton returnButton;

	private final List<Panel> panels = new ArrayList<>();
	private final Map<AbstractWidget, Supplier<List<Component>>> tooltips = new LinkedHashMap<>();

	protected EditorScreen(Component title) {
		super(title);
	}

	public static int nextRow(int y) {
		return y + EditorStyle.BUTTON_HEIGHT + EditorStyle.ROW_GAP;
	}

	public static int panelTop(int rowY) {
		return rowY + EditorStyle.BUTTON_HEIGHT + EditorStyle.SCREEN_OFFSET;
	}

	protected int getFooterTop(int rows) {
		return this.height - EditorStyle.SCREEN_OFFSET - rows * EditorStyle.BUTTON_HEIGHT - (rows - 1) * EditorStyle.ROW_GAP;
	}

	protected Columns getColumns(float leftRatio, int minLeftWidth, int footerRows) {
		int offset = EditorStyle.SCREEN_OFFSET;
		int leftWidth = Math.max(minLeftWidth, (int) (this.width * leftRatio) - offset * 2);
		int rightX = offset + leftWidth + offset;
		int footerTop = this.getFooterTop(footerRows);
		return new Columns(offset, leftWidth, rightX, this.width - rightX - offset, EditorStyle.CONTENT_TOP, footerTop - offset, footerTop);
	}

	protected EditBox addSearchWidget(int x, int y, int width, @Nullable EditBox previous, Consumer<String> responder) {
		EditBox search = new EditBox(this.font, x, y, width, EditorStyle.BUTTON_HEIGHT, InventoryParticles.text("editor.search"));
		search.setHint(InventoryParticles.text("editor.search").withStyle(ChatFormatting.WHITE));
		search.setValue(previous == null ? "" : previous.getValue());
		search.setResponder(responder);
		return this.addRenderableWidget(search);
	}

	protected List<Button> addButtonRow(int x, int y, int width, Button.Builder... builders) {
		int gap = EditorStyle.BUTTON_GAP;
		List<Button> buttons = new ArrayList<>();
		int left = x;
		for (int i = 0; i < builders.length; i++) {
			int right = x + (width + gap) * (i + 1) / builders.length - gap;
			buttons.add(this.addRenderableWidget(builders[i].bounds(left, y, right - left, EditorStyle.BUTTON_HEIGHT).build()));
			left = right + gap;
		}
		return buttons;
	}

	protected List<Button> addCenteredButtonRow(int y, int buttonWidth, Button.Builder... builders) {
		int width = buttonWidth * builders.length + EditorStyle.BUTTON_GAP * (builders.length - 1);
		return this.addButtonRow((this.width - width) / 2, y, width, builders);
	}

	protected <T extends AbstractWidget> T withTooltip(T widget, Supplier<List<Component>> tooltip) {
		this.tooltips.put(widget, tooltip);
		return widget;
	}

	protected void clearTooltips() {
		this.tooltips.clear();
	}

	protected void renderWidgetTooltips(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (!EditorTooltips.isEnabled()) {
			return;
		}
		for (Map.Entry<AbstractWidget, Supplier<List<Component>>> entry : this.tooltips.entrySet()) {
			AbstractWidget widget = entry.getKey();
			if (widget.visible && widget.isMouseOver(mouseX, mouseY)) {
				CursorTooltipPositioner.render(context, entry.getValue().get(), mouseX, mouseY);
				return;
			}
		}
	}

	protected void renderTitle(GuiGraphicsExtractor context) {
		this.renderTitle(context, EditorStyle.TITLE_Y);
	}

	protected void renderTitle(GuiGraphicsExtractor context, int titleY) {
		context.centeredText(this.font, this.title, this.width / 2, titleY, EditorStyle.TEXT_COLOR);
	}

	protected void addReturnToGameButton() {
		this.returnButton = null;
		if (!EditorReturnSession.canLeave()) {
			return;
		}
		int offset = 4;
		int size = 8;
		this.returnButton = this.addRenderableWidget(new ReturnToGameButton(this.width - offset - size, offset, size, () -> EditorReturnSession.leave(this)));
	}

	@Override
	public void added() {
		super.added();
		EditorReturnSession.clear();
	}

	protected abstract void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks);

	//? if >=26.1 {
	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	//?} else {
	/*@Override
	public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	*///?}
		this.renderEditor(context, mouseX, mouseY, deltaTicks);
		CursorTooltipPositioner.renderPending(context);
	}

	protected void renderPanels(GuiGraphicsExtractor context) {
		for (Panel panel : this.panels) {
			BackgroundRenderer.drawTransparencyBackground(context, panel.x(), panel.y(), panel.width(), panel.height(), true);
		}
	}

	protected void clearPanels() {
		this.panels.clear();
	}

	protected void addPanel(int x, int y, int width, int height) {
		int padding = EditorStyle.SCREEN_OFFSET;
		this.panels.add(new Panel(x - padding, y - padding, width + padding * 2, height + padding * 2));
	}

	//? if >=26.1 {
	@Override
	public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		super.extractBackground(context, mouseX, mouseY, deltaTicks);
		this.renderPanels(context);
	}
	//?} elif >=1.21.1 {
	/*@Override
	public void renderBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		super.renderBackground(context, mouseX, mouseY, deltaTicks);
		this.renderPanels(context);
	}
	*///?} else {
	/*@Override
	public void renderBackground(GuiGraphicsExtractor context) {
		super.renderBackground(context);
		this.renderPanels(context);
	}
	*///?}

	//? if <1.21.11 {
	/*@Override
	public void setFocused(@Nullable GuiEventListener focused) {
		if (this.getFocused() != focused) {
			super.setFocused(focused);
		}
	}
	*///?}

	protected void renderScreen(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		//? if >=26.1 {
		super.extractRenderState(context, mouseX, mouseY, deltaTicks);
		//?} elif >=1.21.1 {
		/*super.render(context, mouseX, mouseY, deltaTicks);
		*///?} else {
		/*this.renderBackground(context);
		super.render(context, mouseX, mouseY, deltaTicks);
		*///?}
	}

	private record Panel(int x, int y, int width, int height) {

	}

	public record Columns(int leftX, int leftWidth, int rightX, int rightWidth, int top, int bottom, int footerTop) {

	}
}
