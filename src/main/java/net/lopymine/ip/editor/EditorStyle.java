package net.lopymine.ip.editor;

import java.util.List;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

public class EditorStyle {

	public static final int BUTTON_HEIGHT = 20;
	public static final int MENU_BUTTON_WIDTH = 220;
	public static final int FOOTER_BUTTON_WIDTH = 150;
	public static final int SCREEN_OFFSET = 6;
	public static final int BUTTON_GAP = 4;
	public static final int ROW_GAP = 2;
	public static final int SECTION_GAP = 12;
	public static final int TITLE_Y = 8;
	public static final int CONTENT_TOP = 22;
	public static final int PANEL_BORDER = 2;
	public static final int ENTRY_HEIGHT = 24;
	public static final int ICON_SIZE = 16;

	public static final int TEXT_COLOR = -1;
	public static final int SECONDARY_TEXT_COLOR = 0xFFA0A0A0;
	public static final int DETAIL_COLOR = 0xFFAAAAAA;
	public static final int DISABLED_COLOR = 0xFF555555;
	public static final int INPUT_TEXT_COLOR = 0xFFE0E0E0;
	public static final int INVALID_TEXT_COLOR = 0xFFFF5555;
	public static final int HIGHLIGHT_COLOR = 0xFFFFDD00;
	public static final int ACCENT_COLOR = 0xFFBA62CE;
	public static final int ACCENT_HIGHLIGHT_COLOR = 0x50BA62CE;
	public static final int ACCENT_MASK_COLOR = 0x90BA62CE;
	public static final int AUTO_PARTICLES_COLOR = 0xFFC0A040;
	public static final int PRIORITY_COLOR = 0xFF7FD4FF;
	public static final int PRIORITY_OTHER_COLOR = 0xFF5FA0C0;
	public static final int ROW_HOVER_COLOR = 0x20FFFFFF;
	public static final int SLOT_HOVER_COLOR = 0x30FFFFFF;
	public static final int SLOT_ACTIVE_COLOR = 0x60FFDD00;
	public static final int SELECTION_COLOR = 0x40FFFFFF;

	public static int drawLines(GuiGraphicsExtractor context, Font font, Component text, int x, int y, int width, int color) {
		int lineY = y;
		for (FormattedCharSequence line : font.split(text, Math.max(20, width))) {
			context.text(font, line, x, lineY, color);
			lineY += font.lineHeight + 1;
		}
		return lineY - y;
	}

	public static void drawCenteredLines(GuiGraphicsExtractor context, Font font, Component text, int centerX, int centerY, int width, int color) {
		List<FormattedCharSequence> lines = font.split(text, Math.max(20, width));
		int lineHeight = font.lineHeight + 1;
		int lineY = centerY - lines.size() * lineHeight / 2;
		for (FormattedCharSequence line : lines) {
			context.centeredText(font, line, centerX, lineY, color);
			lineY += lineHeight;
		}
	}

	public static Component trim(Font font, Component text, int width) {
		String ellipsis = "...";
		if (font.width(text) <= width) {
			return text;
		}
		return Component.literal(font.plainSubstrByWidth(text.getString(), Math.max(0, width - font.width(ellipsis))) + ellipsis).withStyle(text.getStyle());
	}

	public static void drawSlot(GuiGraphicsExtractor context, int x, int y, int size, boolean active, boolean hovered) {
		if (active) {
			context.fill(x, y, x + size, y + size, SLOT_ACTIVE_COLOR);
		} else if (hovered) {
			context.fill(x, y, x + size, y + size, SLOT_HOVER_COLOR);
		}
	}

	public static void drawTexture(GuiGraphicsExtractor context, Identifier texture, int x, int y, int width, int height, int color) {
		//? if >=1.21.11 {
		context.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, width, height, width, height, color);
		//?} else {
		/*com.mojang.blaze3d.systems.RenderSystem.setShaderColor(((color >> 16) & 0xFF) / 255F, ((color >> 8) & 0xFF) / 255F, (color & 0xFF) / 255F, ((color >> 24) & 0xFF) / 255F);
		net.lopymine.mossylib.utils.DrawUtils.drawTexture(context, texture, x, y, 0, 0, width, height, width, height);
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
		*///?}
	}
}
