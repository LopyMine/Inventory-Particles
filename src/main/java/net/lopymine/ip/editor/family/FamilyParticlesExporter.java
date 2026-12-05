package net.lopymine.ip.editor.family;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.atlas.InventoryParticlesAtlasManager;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.family.FamilyPreview.TemplatePair;
import net.lopymine.ip.element.mod.spawner.ParticleSpawnAreaId;
import net.lopymine.ip.element.texture.*;
import net.lopymine.ip.extension.NativeImageExtension;
import net.lopymine.ip.family.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class FamilyParticlesExporter {

	public static List<ParticleConfig> export(PackEditSession session, Item item, List<FamilyPreview> previews) throws IOException {
		String namespace = session.getNamespace();
		String itemPath = BuiltInRegistries.ITEM.getKey(item).getPath();
		Path texturesFolder = session.getWorkFolder().resolve(ParticlesPackLayout.particleTexturesFolder(namespace));
		Path areasFolder = session.getWorkFolder().resolve(ParticlesPackLayout.spawnAreasFolder(namespace));

		List<ParticleConfig> configs = new ArrayList<>();
		for (int i = 0; i < previews.size(); i++) {
			FamilyPreview preview = previews.get(i);
			FamilyParticle particle = preview.getParticle();
			ParticleConfig source = preview.getParticleConfig();
			if (particle == null || source == null) {
				continue;
			}

			boolean single = previews.size() == 1;
			String baseName = single ? itemPath : "%s_%s".formatted(itemPath, i);
			String texturesPath = single ? itemPath : "%s/%s".formatted(itemPath, i);

			ArrayList<ITexture> textures = new ArrayList<>();
			for (ITexture texture : source.getTextures()) {
				if (!(texture instanceof EditorImageTexture generated)) {
					textures.add(texture);
					continue;
				}
				String name = "%s/%s".formatted(texturesPath, getTemplateName(preview, generated.getId()));
				if (writeTexture(generated.getId(), texturesFolder.resolve(name + ".png"))) {
					textures.add(new AtlasTexture(InventoryParticles.id(namespace, name), InventoryParticlesAtlasManager.ATLAS_ID));
				}
			}

			Identifier autoArea = null;
			boolean[] mask = preview.getMask();
			if (mask != null) {
				String name = baseName + ".png";
				writeMask(mask, preview.getImageSize(), areasFolder.resolve(name));
				autoArea = InventoryParticles.id(namespace, "%s/%s/%s".formatted(InventoryParticles.MOD_ID, ParticleSpawnAreaId.FOLDER_NAME, name));
			}

			FamilyBasicHolder basicHolder = particle.getBasicHolder().copy();
			ParticleSpawnAreaId spawnArea = replaceAuto(basicHolder.getSpawnArea(), autoArea);
			ParticleHolder holder = basicHolder.toHolder(baseName, item, spawnArea);

			ParticleConfig config = source.copy();
			config.setTextures(textures);
			config.setPalette(null);
			config.setCopyVisualFrom(null);
			config.setHolders(new HashSet<>(Set.of(holder)));
			configs.add(EditorConfigsIndex.deepCopy(config));
		}
		return configs;
	}

	private static String getTemplateName(FamilyPreview preview, Identifier generated) {
		for (TemplatePair pair : preview.getTemplates()) {
			if (generated.equals(pair.generated())) {
				String path = pair.template().getPath();
				path = path.substring(path.lastIndexOf('/') + 1);
				return path.endsWith(".png") ? path.substring(0, path.length() - ".png".length()) : path;
			}
		}
		return generated.getPath().substring(generated.getPath().lastIndexOf('/') + 1);
	}

	private static boolean writeTexture(Identifier id, Path path) throws IOException {
		if (!(Minecraft.getInstance().getTextureManager().getTexture(id) instanceof DynamicTexture texture) || texture.getPixels() == null) {
			return false;
		}
		Files.createDirectories(path.getParent());
		texture.getPixels().writeToFile(path);
		return true;
	}

	private static void writeMask(boolean[] mask, int size, Path path) throws IOException {
		Files.createDirectories(path.getParent());
		try (NativeImage image = new NativeImage(size, size, true)) {
			for (int i = 0; i < mask.length; i++) {
				NativeImageExtension.setPixelArgb(image, i % size, i / size, mask[i] ? 0xFFFFFFFF : 0);
			}
			image.writeToFile(path);
		}
	}

	private static ParticleSpawnAreaId replaceAuto(ParticleSpawnAreaId area, @Nullable Identifier autoArea) {
		ParticleSpawnAreaId fallback = area.getFallback() == null ? null : replaceAuto(area.getFallback(), autoArea);
		if (!ParticleSpawnAreaId.AUTO_SPAWN_AREA.equals(area.getId())) {
			ParticleSpawnAreaId copy = new ParticleSpawnAreaId(area.getId(), area.getLegacyId());
			copy.setFallback(fallback);
			return copy;
		}
		if (autoArea == null) {
			return fallback == null ? new ParticleSpawnAreaId(ParticleSpawnAreaId.STANDARD_SPAWN_AREA) : fallback;
		}
		ParticleSpawnAreaId replaced = new ParticleSpawnAreaId(autoArea);
		replaced.setFallback(fallback);
		return replaced;
	}
}
