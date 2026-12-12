package net.lopymine.ip.editor.widget;

import com.mojang.blaze3d.platform.InputConstants;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.*;
//?}
//? if <1.21.6 {
/*import net.lopymine.ip.utils.WidgetUtils;
*///?}

public class ColorPickerScreen extends Screen {

	private final Screen parent;
	private final ColorPickerPopup popup;

	public ColorPickerScreen(Screen parent, ColorPickerPopup popup) {
		super(InventoryParticles.text("editor.field.action.pick_color"));
		this.parent = parent;
		this.popup = popup;
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	@Override
	public boolean isPauseScreen() {
		return this.parent.isPauseScreen();
	}

	//? if >=26.4 {
	@Override
	public void extractBackground(GuiGraphicsExtractor context) {
		extractBackgroundScreen(context, this.parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context) {
		context.nextStratum();
		this.popup.render(context, context.mouseX(), context.mouseY());
	}
	//?} elif >=26.1 {
	/*@Override
	public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.parent.extractBackground(context, -1, -1, deltaTicks);
		context.nextStratum();
		this.parent.extractRenderState(context, -1, -1, deltaTicks);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		context.nextStratum();
		this.popup.render(context, mouseX, mouseY);
	}
	*///?} elif >=1.21.11 {
	/*@Override
	public void renderBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.parent.renderBackground(context, -1, -1, deltaTicks);
		context.nextStratum();
		this.parent.render(context, -1, -1, deltaTicks);
	}

	@Override
	public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		context.nextStratum();
		this.popup.render(context, mouseX, mouseY);
	}
	*///?} elif >=1.21.1 {
	/*@Override
	public void renderBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {

	}

	@Override
	public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.parent.render(context, -1, -1, deltaTicks);
		WidgetUtils.pushAbove(context);
		this.popup.render(context, mouseX, mouseY);
		WidgetUtils.popAbove(context);
	}
	*///?} else {
	/*@Override
	public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.parent.render(context, -1, -1, deltaTicks);
		WidgetUtils.pushAbove(context);
		this.popup.render(context, mouseX, mouseY);
		WidgetUtils.popAbove(context);
	}
	*///?}

	private boolean click(double mouseX, double mouseY) {
		if (!this.popup.isMouseOver(mouseX, mouseY)) {
			this.onClose();
			return true;
		}
		this.popup.mouseClicked(mouseX, mouseY);
		return true;
	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		return this.click(event.x(), event.y());
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		return this.popup.mouseDragged(event.x(), event.y());
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.popup.mouseReleased();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) {
			this.onClose();
		}
		return true;
	}
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return this.click(mouseX, mouseY);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		return this.popup.mouseDragged(mouseX, mouseY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		this.popup.mouseReleased();
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == InputConstants.KEY_ESCAPE || keyCode == InputConstants.KEY_RETURN) {
			this.onClose();
		}
		return true;
	}
	*///?}

	//? if >=1.21.1 {
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		return this.popup.mouseScrolled(mouseX, mouseY, verticalAmount);
	}
	//?} else {
	/*@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
		return this.popup.mouseScrolled(mouseX, mouseY, verticalAmount);
	}
	*///?}
}
