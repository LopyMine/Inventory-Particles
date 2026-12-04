package net.lopymine.ip.editor;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.atlas.*;
import net.lopymine.ip.element.mod.spawner.ParticleSpawnAreaId;
import net.lopymine.ip.family.generation.TextureGenerationManager;
import net.lopymine.ip.mixin.TextureAtlasAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

public class EditorSpriteSources {

	public static final Identifier SPAWN_AREAS_ID = InventoryParticles.id(ParticleSpawnAreaId.FOLDER_NAME);
	public static final Identifier FAMILY_TEMPLATES_ID = InventoryParticles.id("family_templates");

	public static List<Source> createSpawnAreas(@Nullable EditorPackResources resources, boolean family) {
		Map<Identifier, TextureAtlasSprite> areas = new LinkedHashMap<>();
		if (family) {
			areas.put(ParticleSpawnAreaId.AUTO_SPAWN_AREA, null);
		}
		areas.put(ParticleSpawnAreaId.STANDARD_SPAWN_AREA, null);
		areas.put(ParticleSpawnAreaId.DYNAMIC_SPAWN_AREA, null);
		String folder = "%s/%s".formatted(InventoryParticles.MOD_ID, ParticleSpawnAreaId.FOLDER_NAME);
		ResourceManager manager = resources == null ? Minecraft.getInstance().getResourceManager() : resources.getResourceManager();
		manager.listResources(folder, (id) -> id.getPath().endsWith(".png")).keySet().forEach((id) -> areas.put(id, null));
		Function<Identifier, Identifier> textures = resources == null ? Function.identity() : resources::getWorkingTexture;
		return List.of(new Source(InventoryParticles.text("editor.spawn_areas.source"), SPAWN_AREAS_ID, areas, textures));
	}

	public static boolean isSpawnArea(Identifier atlasId) {
		return SPAWN_AREAS_ID.equals(atlasId);
	}

	public static List<Source> createFamilyTemplates(@Nullable EditorPackResources resources) {
		String prefix = TextureGenerationManager.FAMILY_TEXTURES_PREFIX;
		String folder = prefix.substring(0, prefix.length() - 1);
		ResourceManager manager = resources == null ? Minecraft.getInstance().getResourceManager() : resources.getResourceManager();

		Map<Identifier, TextureAtlasSprite> templates = new LinkedHashMap<>();
		manager.listResources(folder, (id) -> id.getPath().endsWith(".png")).keySet().forEach((id) -> templates.put(id.withPath(id.getPath().substring(prefix.length())), null));

		Function<Identifier, Identifier> textures = (template) -> {
			Identifier texture = template.withPrefix(prefix);
			return resources == null ? texture : resources.getWorkingTexture(texture);
		};
		return List.of(new Source(InventoryParticles.text("editor.family.templates.source"), FAMILY_TEMPLATES_ID, templates, textures));
	}

	public static boolean isFamilyTemplates(Identifier atlasId) {
		return FAMILY_TEMPLATES_ID.equals(atlasId);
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
