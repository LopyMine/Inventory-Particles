package net.lopymine.ip.editor.widget;

import java.util.List;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.ip.renderer.OptimizedDrawer;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.extension.DrawContextExtension;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class EditorEntries {

	public static void render(GuiGraphicsExtractor context, Font font, int x, int y, int width, int height, @Nullable Icon icon, Component title, Component subtitle) {
		render(context, font, x, y, width, height, icon, title, subtitle, Component.empty(), Component.empty());
	}

	public static void render(GuiGraphicsExtractor context, Font font, int x, int y, int width, int height, @Nullable Icon icon, Component title, Component subtitle, Component rightTop, Component rightBottom) {
		render(context, font, x, y, width, height, EditorStyle.ICON_SIZE, icon, title, subtitle, rightTop, rightBottom);
	}

	public static void render(GuiGraphicsExtractor context, Font font, int x, int y, int width, int height, int iconSize, @Nullable Icon icon, Component title, Component subtitle, Component rightTop, Component rightBottom) {
		int iconGap = 2;
		render(context, font, x, y, width, height, iconSize, iconGap, icon, title, subtitle, rightTop, rightBottom);
	}

	public static void render(GuiGraphicsExtractor context, Font font, int x, int y, int width, int height, int iconSize, int iconGap, @Nullable Icon icon, Component title, Component subtitle, Component rightTop, Component rightBottom) {
		int textOffset = 2;
		int columnGap = 8;

		if (icon != null) {
			int iconOffset = (height - iconSize) / 2;
			icon.render(context, x + iconOffset, y + iconOffset, iconSize);
		}

		int textY = y + (height - font.lineHeight * 2 - textOffset) / 2;
		int bottomY = textY + font.lineHeight + textOffset;
		int right = x + width;
		int rightWidth = Math.max(font.width(rightTop), font.width(rightBottom));
		context.text(font, rightTop, right - font.width(rightTop), textY, EditorStyle.TEXT_COLOR);
		context.text(font, rightBottom, right - font.width(rightBottom), bottomY, EditorStyle.SECONDARY_TEXT_COLOR);

		int textX = x + height + iconGap;
		int textWidth = right - (rightWidth == 0 ? 0 : rightWidth + columnGap) - textX;
		context.text(font, EditorStyle.trim(font, title, textWidth), textX, textY, EditorStyle.TEXT_COLOR);
		context.text(font, EditorStyle.trim(font, subtitle, textWidth), textX, bottomY, EditorStyle.SECONDARY_TEXT_COLOR);
	}

	@Nullable
	public static Icon textures(List<ITexture> textures) {
		if (textures.isEmpty()) {
			return null;
		}
		return (context, x, y, size) -> {
			ITexture texture = textures.get(getFrame(textures.size()));
			texture.initialize();
			DrawContextExtension.push(context);
			DrawContextExtension.translate(context, x, y, 0F);
			texture.render(context, 0, 0, size, size, -1);
			DrawContextExtension.pop(context);
			OptimizedDrawer.endDrawing();
		};
	}

	@Nullable
	public static Icon items(List<Item> items) {
		if (items.isEmpty()) {
			return null;
		}
		return (context, x, y, size) -> context.item(ItemStackUtils.create(items.get(getFrame(items.size()))), x, y);
	}

	private static int getFrame(int frames) {
		long framePeriod = 1000L;
		return (int) (Util.getMillis() / framePeriod % frames);
	}

	public static Icon texture(Identifier texture) {
		return (context, x, y, size) -> DrawUtils.drawTexture(context, texture, x, y, 0, 0, size, size, size, size);
	}

	public interface Icon {

		void render(GuiGraphicsExtractor context, int x, int y, int size);
	}
}
