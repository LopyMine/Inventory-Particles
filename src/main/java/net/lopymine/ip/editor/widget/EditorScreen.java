package net.lopymine.ip.editor.widget;

import java.util.*;
import lombok.Getter;
import net.lopymine.ip.editor.EditorReturnSession;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.yacl.custom.MossyScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if <1.21.11 {
/*import net.minecraft.client.gui.components.events.GuiEventListener;
*///?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public abstract class EditorScreen extends Screen implements MossyScreen {

	@Getter
	@Nullable
	private ReturnToGameButton returnButton;

	private final List<Panel> panels = new ArrayList<>();

	protected EditorScreen(Component title) {
		super(title);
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
		int padding = 6;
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
}
