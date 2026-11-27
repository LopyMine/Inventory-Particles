package net.lopymine.ip.editor;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.atlas.*;
import net.lopymine.ip.element.mod.spawner.ParticleSpawnAreaId;
import net.lopymine.ip.mixin.TextureAtlasAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

public class EditorSpriteSources {

	public static final Identifier SPAWN_AREAS_ID = InventoryParticles.id(ParticleSpawnAreaId.FOLDER_NAME);

	public static List<Source> createSpawnAreas(@Nullable EditorPackResources resources) {
		Map<Identifier, TextureAtlasSprite> areas = new LinkedHashMap<>();
		areas.put(ParticleSpawnAreaId.STANDARD_SPAWN_AREA, null);
		areas.put(ParticleSpawnAreaId.DYNAMIC_SPAWN_AREA, null);
		String folder = "%s/%s".formatted(InventoryParticles.MOD_ID, ParticleSpawnAreaId.FOLDER_NAME);
		ResourceManager manager = resources == null ? Minecraft.getInstance().getResourceManager() : resources.getResourceManager();
		manager.listResources(folder, (id) -> id.getPath().endsWith(".png")).keySet().forEach((id) -> areas.put(id, null));
		Function<Identifier, Identifier> textures = resources == null ? Function.identity() : resources::getSpawnAreaTexture;
		return List.of(new Source(InventoryParticles.text("editor.spawn_areas.source"), SPAWN_AREAS_ID, areas, textures));
	}

	public static boolean isSpawnArea(Identifier atlasId) {
		return SPAWN_AREAS_ID.equals(atlasId);
	}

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

	public record Source(Component label, Identifier atlasId, Map<Identifier, TextureAtlasSprite> sprites, Function<Identifier, Identifier> textures) {

		public Source(Component label, Identifier atlasId, Map<Identifier, TextureAtlasSprite> sprites) {
			this(label, atlasId, sprites, Function.identity());
		}
	}

	public record Workspace(Component description, Runnable openFolder, Supplier<CompletableFuture<List<Source>>> reload) {

	}
}
