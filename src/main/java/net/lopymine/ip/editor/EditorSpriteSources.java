package net.lopymine.ip.editor;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.atlas.*;
import net.lopymine.ip.mixin.TextureAtlasAccessor;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class EditorSpriteSources {

	public static List<Source> create(@Nullable EditorPackResources resources) {
		List<Source> sources = new ArrayList<>();

		Map<Identifier, TextureAtlasSprite> particles = new LinkedHashMap<>(getSprites(InventoryParticlesAtlasManager.getInstance().getAtlas()));
		if (resources != null) {
			particles.putAll(getSprites(resources.getAtlas()));
		}
		sources.add(new Source(InventoryParticles.text("editor.sprites.source.particles"), InventoryParticlesAtlasManager.ATLAS_ID, particles));

		List<Source> others = new ArrayList<>();
		OtherAtlasManager.getRegisteredAtlases().forEach((atlasId, atlas) -> {
			if (atlasId.getNamespace().equals(InventoryParticles.MOD_ID)) {
				return;
			}
			Map<Identifier, TextureAtlasSprite> sprites = getSprites(atlas);
			if (!sprites.isEmpty()) {
				others.add(new Source(Component.literal(atlasId.toString()), atlasId, sprites));
			}
		});
		others.sort(Comparator.comparing((Source source) -> !source.atlasId().getNamespace().equals("minecraft")).thenComparing((source) -> source.atlasId().toString()));
		sources.addAll(others);

		return sources;
	}

	private static Map<Identifier, TextureAtlasSprite> getSprites(TextureAtlas atlas) {
		Map<Identifier, TextureAtlasSprite> sprites = new LinkedHashMap<>();
		((TextureAtlasAccessor) atlas).getTexturesByName().forEach((id, sprite) -> {
			if (!MissingSpritesReporter.isMissing(sprite)) {
				sprites.put(id, sprite);
			}
		});
		return sprites;
	}

	public record Source(Component label, Identifier atlasId, Map<Identifier, TextureAtlasSprite> sprites) {

	}
}
