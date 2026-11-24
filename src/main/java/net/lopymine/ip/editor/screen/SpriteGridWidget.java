package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.renderer.OptimizedDrawer;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class SpriteGridWidget extends SelectionGridWidget<SpriteGridWidget.SpriteChoice> {

	private final Function<SpriteChoice, TextureAtlasSprite> sprites;

	public SpriteGridWidget(int x, int y, int width, int height, Function<SpriteChoice, TextureAtlasSprite> sprites, Consumer<SpriteChoice> onSelect) {
		super(x, y, width, height, (choice) -> false, onSelect);
		this.sprites = sprites;
	}

	@Override
	protected void renderEntry(GuiGraphicsExtractor context, SpriteChoice choice, int x, int y) {
		int size = 16;
		TextureAtlasSprite sprite = this.sprites.apply(choice);
		if (sprite == null) {
			DrawUtils.drawTexture(context, MissingTextureAtlasSprite.getLocation(), x, y, 0, 0, size, size, size, size);
			return;
		}
		OptimizedDrawer.drawParticleSprite(context, sprite, x, y, size, size, -1);
	}

	@Override
	protected void finishEntriesRendering() {
		OptimizedDrawer.endDrawing();
	}

	@Override
	protected List<Component> getEntryTooltip(SpriteChoice choice) {
		List<Component> tooltip = new ArrayList<>();
		tooltip.add(Component.literal(choice.sprite().toString()));
		tooltip.add(InventoryParticles.text("editor.sprites.atlas", choice.atlas().toString()).withStyle(ChatFormatting.GRAY));

		TextureAtlasSprite sprite = this.sprites.apply(choice);
		if (sprite != null) {
			tooltip.add(InventoryParticles.text("editor.sprites.size", sprite.contents().width(), sprite.contents().height()).withStyle(ChatFormatting.GRAY));
		}
		return tooltip;
	}

	@Override
	protected Component getEmptyText() {
		return InventoryParticles.text("editor.sprites.empty");
	}

	public record SpriteChoice(Identifier sprite, Identifier atlas) {

		public static int compare(SpriteChoice first, SpriteChoice second) {
			int result = compareNatural(first.sprite().toString(), second.sprite().toString());
			return result != 0 ? result : first.atlas().compareTo(second.atlas());
		}

		@Nullable
		public static SpriteChoice of(@Nullable Identifier sprite, @Nullable Identifier atlas) {
			return sprite == null || atlas == null ? null : new SpriteChoice(sprite, atlas);
		}

		private static int compareNatural(String first, String second) {
			int i = 0;
			int j = 0;
			while (i < first.length() && j < second.length()) {
				char a = first.charAt(i);
				char b = second.charAt(j);
				if (Character.isDigit(a) && Character.isDigit(b)) {
					int startA = i;
					int startB = j;
					while (i < first.length() && Character.isDigit(first.charAt(i))) {
						i++;
					}
					while (j < second.length() && Character.isDigit(second.charAt(j))) {
						j++;
					}
					String numberA = first.substring(startA, i).replaceFirst("^0+(?=\\d)", "");
					String numberB = second.substring(startB, j).replaceFirst("^0+(?=\\d)", "");
					int result = numberA.length() != numberB.length() ? Integer.compare(numberA.length(), numberB.length()) : numberA.compareTo(numberB);
					if (result != 0) {
						return result;
					}
					continue;
				}
				if (a != b) {
					return Character.compare(a, b);
				}
				i++;
				j++;
			}
			return Integer.compare(first.length() - i, second.length() - j);
		}
	}
}
