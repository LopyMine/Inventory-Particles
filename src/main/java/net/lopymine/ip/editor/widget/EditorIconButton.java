package net.lopymine.ip.editor.widget;

import com.mojang.blaze3d.platform.InputConstants;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class EditorIconButton extends AbstractWidget {

	private final Identifier texture;
	private final Identifier hoveredTexture;
	private final Runnable action;

	public EditorIconButton(int x, int y, int size, Identifier texture, Identifier hoveredTexture, Component title, Component tooltip, Runnable action) {
		super(x, y, size, size, title);
		this.texture = texture;
		this.hoveredTexture = hoveredTexture;
		this.action = action;
		this.setTooltip(Tooltip.create(tooltip));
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
		int size = this.getWidth();
		DrawUtils.drawTexture(context, this.isHovered() ? this.hoveredTexture : this.texture, this.getX(), this.getY(), 0, 0, size, size, size, size);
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
		if (!this.visible || !this.active || button != InputConstants.MOUSE_BUTTON_LEFT || !this.isMouseOver(mouseX, mouseY)) {
			return false;
		}
		this.playDownSound(Minecraft.getInstance().getSoundManager());
		this.action.run();
		return true;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput builder) {
		this.defaultButtonNarrationText(builder);
	}
}
