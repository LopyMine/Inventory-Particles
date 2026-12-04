package net.lopymine.ip.editor.widget;

import net.lopymine.ip.InventoryParticles;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class DeleteIcon {

	public static final int SIZE = 9;

	private static final Identifier TEXTURE = InventoryParticles.id("textures/gui/editor/delete.png");
	private static final Identifier HOVERED_TEXTURE = InventoryParticles.id("textures/gui/editor/delete_hovered.png");

	public static boolean isHovered(int x, int y, double mouseX, double mouseY) {
		return mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE;
	}

	public static void render(GuiGraphicsExtractor context, int x, int y, int mouseX, int mouseY) {
		Identifier texture = isHovered(x, y, mouseX, mouseY) ? HOVERED_TEXTURE : TEXTURE;
		DrawUtils.drawTexture(context, texture, x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
	}
}
