package net.lopymine.ip.editor.widget;

import com.mojang.blaze3d.platform.InputConstants;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.resources.Identifier;

public class ReturnToGameButton extends AbstractWidget {

	private static final Identifier TEXTURE = InventoryParticles.id("textures/gui/editor/return_to_game.png");
	private static final Identifier HOVERED_TEXTURE = InventoryParticles.id("textures/gui/editor/return_to_game_hovered.png");

	private final Runnable action;

	public ReturnToGameButton(int x, int y, int size, Runnable action) {
		super(x, y, size, size, InventoryParticles.text("editor.return_to_game.title"));
		this.action = action;
		this.setTooltip(Tooltip.create(InventoryParticles.text("editor.return_to_game.title").withStyle(ChatFormatting.WHITE)
				.append("\n")
				.append(InventoryParticles.text("editor.return_to_game.description").withStyle(ChatFormatting.GRAY))));
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		int size = this.getWidth();
		DrawUtils.drawTexture(context, this.isHovered() ? HOVERED_TEXTURE : TEXTURE, this.getX(), this.getY(), 0, 0, size, size, size, size);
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
