package net.lopymine.ip.editor.family;

import java.util.List;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.generation.TextureGenerationManager;
import net.lopymine.ip.renderer.OptimizedDrawer;
import net.lopymine.mossylib.extension.DrawContextExtension;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public class FamilyEntries {

	@Nullable
	public static Icon createIcon(PackEditSession session, @Nullable FamilyParticleConfig config) {
		if (config == null) {
			return null;
		}
		for (FamilyParticle particle : config.getParticles()) {
			ParticleConfig resolved = particle.getResolved();
			if (resolved == null) {
				resolved = particle.resolve(EditorFamiliesIndex.findParticleConfig(session, particle.getCopyVisualFrom()));
			}

			PaletteTextures palette = resolved.getPalette();
			if (palette != null && !palette.getTemplates().isEmpty()) {
				Identifier template = palette.getTemplates().get(0).withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX);
				EditorPackResources resources = session.getResources();
				Identifier texture = resources == null ? template : resources.getWorkingTexture(template);
				return (context, x, y, size) -> DrawUtils.drawTexture(context, texture, x, y, 0, 0, size, size, size, size);
			}

			List<ITexture> textures = resolved.getTextures();
			if (!textures.isEmpty()) {
				return (context, x, y, size) -> renderTexture(context, textures, x, y, size);
			}
		}
		return null;
	}

	private static void renderTexture(GuiGraphicsExtractor context, List<ITexture> textures, int x, int y, int size) {
		long iconPeriod = 1000L;
		ITexture texture = textures.get((int) (Util.getMillis() / iconPeriod % textures.size()));
		texture.initialize();

		DrawContextExtension.push(context);
		DrawContextExtension.translate(context, x, y, 0F);
		texture.render(context, 0, 0, size, size, -1);
		DrawContextExtension.pop(context);
		OptimizedDrawer.endDrawing();
	}

	public static void render(GuiGraphicsExtractor context, Font font, int x, int y, int width, int height, @Nullable Icon icon, Component title, Component subtitle, Component rightTop, Component rightBottom) {
		int iconSize = 16;
		int textOffset = 2;
		int columnGap = 8;
		int subtitleColor = -6250336;

		if (icon != null) {
			int iconOffset = (height - iconSize) / 2;
			icon.render(context, x + iconOffset, y + iconOffset, iconSize);
		}

		int textY = y + (height - font.lineHeight * 2 - textOffset) / 2;
		int bottomY = textY + font.lineHeight + textOffset;
		int right = x + width;
		int rightWidth = Math.max(font.width(rightTop), font.width(rightBottom));
		context.text(font, rightTop, right - font.width(rightTop), textY, -1);
		context.text(font, rightBottom, right - font.width(rightBottom), bottomY, subtitleColor);

		int textX = x + height + textOffset;
		int textWidth = right - rightWidth - columnGap - textX;
		context.text(font, trim(font, title, textWidth), textX, textY, -1);
		context.text(font, trim(font, subtitle, textWidth), textX, bottomY, subtitleColor);
	}

	private static Component trim(Font font, Component text, int width) {
		String ellipsis = "...";
		if (font.width(text) <= width) {
			return text;
		}
		return Component.literal(font.plainSubstrByWidth(text.getString(), Math.max(0, width - font.width(ellipsis))) + ellipsis).withStyle(text.getStyle());
	}

	public interface Icon {

		void render(GuiGraphicsExtractor context, int x, int y, int size);
	}
}
