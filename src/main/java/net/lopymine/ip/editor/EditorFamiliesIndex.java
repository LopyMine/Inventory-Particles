package net.lopymine.ip.editor;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.ParticleConfig;
import net.lopymine.ip.editor.EditorConfigEntry.Source;
import net.lopymine.ip.family.*;
import net.lopymine.ip.resourcepack.manager.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class EditorFamiliesIndex {

	public static List<EditorConfigEntry> ofPack(PackEditSession session) {
		List<EditorConfigEntry> entries = new ArrayList<>();

		Path assets = session.getWorkFolder().resolve("assets");
		if (!Files.isDirectory(assets)) {
			return entries;
		}

		try (Stream<Path> namespaces = Files.list(assets)) {
			for (Path namespaceFolder : namespaces.filter(Files::isDirectory).toList()) {
				String namespace = namespaceFolder.getFileName().toString();
				Path families = session.getWorkFolder().resolve(ParticlesPackLayout.familiesFolder(namespace));
				if (!Files.isDirectory(families)) {
					continue;
				}

				try (Stream<Path> files = Files.walk(families)) {
					for (Path file : files.filter(EditorFamiliesIndex::isConfigFile).toList()) {
						String path = families.relativize(file).toString().replace('\\', '/');
						path = path.substring(0, path.length() - AbstractConfigsManager.CONFIG_EXTENSION.length());
						String sourcePackId = ParticlesPacksManager.FILE_PACK_PREFIX + session.getPackName();
						entries.add(new EditorConfigEntry(getId(namespace, path), namespace, path, Source.PACK, sourcePackId, new ArrayList<>(), file));
					}
				}
			}
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to index particle families of \"{}\":", session.getPackName(), e);
		}

		entries.sort(Comparator.comparing(EditorConfigEntry::getFullPath, String.CASE_INSENSITIVE_ORDER));
		return entries;
	}

	public static List<EditorConfigEntry> ofOthers(PackEditSession session) {
		FamilyParticlesConfigManager manager = FamilyParticlesConfigManager.getInstance();
		Map<Identifier, String> sourcePacks = manager.getSourcePacks();
		String editedPackId = ParticlesPacksManager.FILE_PACK_PREFIX + session.getPackName();

		List<EditorConfigEntry> entries = new ArrayList<>();
		manager.getRegisteredConfigsMap().forEach((id, config) -> {
			String sourcePackId = sourcePacks.getOrDefault(id, "unknown");
			if (sourcePackId.equals(editedPackId)) {
				return;
			}
			Source source = sourcePackId.startsWith(ParticlesPacksManager.FILE_PACK_PREFIX) ? Source.OTHER_PACK : Source.MOD;
			entries.add(new EditorConfigEntry(id, id.getNamespace(), getShortPath(id), source, sourcePackId, new ArrayList<>(), null));
		});

		entries.sort(Comparator.comparing(EditorConfigEntry::getFullPath, String.CASE_INSENSITIVE_ORDER));
		return entries;
	}

	@Nullable
	public static FamilyParticleConfig load(EditorConfigEntry entry) {
		if (entry.file() == null) {
			FamilyParticleConfig config = FamilyParticlesConfigManager.getInstance().getRegisteredConfigsMap().get(entry.id());
			return config == null ? null : deepCopy(config, entry.id());
		}

		try (BufferedReader reader = Files.newBufferedReader(entry.file(), StandardCharsets.UTF_8)) {
			JsonElement json = JsonParser.parseReader(reader);
			FamilyParticleConfig config = FamilyParticleConfig.CODEC.decode(JsonOps.INSTANCE, json)/*? if >=1.20.5 {*/.getOrThrow()/*?} else {*//*.getOrThrow(false, InventoryParticlesClient.LOGGER::error)*//*?}*/.getFirst();
			config.setLocation(entry.id());
			return config;
		} catch (Exception e) {
			InventoryParticlesClient.LOGGER.error("Failed to read particle family from \"{}\":", entry.file(), e);
			return null;
		}
	}

	public static FamilyParticleConfig deepCopy(FamilyParticleConfig config, @Nullable Identifier location) {
		JsonElement json = encode(config);
		FamilyParticleConfig copy = FamilyParticleConfig.CODEC.decode(JsonOps.INSTANCE, json)/*? if >=1.20.5 {*/.getOrThrow()/*?} else {*//*.getOrThrow(false, InventoryParticlesClient.LOGGER::error)*//*?}*/.getFirst();
		copy.setLocation(location);
		return copy;
	}

	@Nullable
	public static ParticleConfig findParticleConfig(PackEditSession session, @Nullable Identifier particleId) {
		if (particleId == null) {
			return null;
		}
		Identifier id = ParticlesConfigsManager.getParticleConfigId(particleId);
		EditorConfigEntry entry = EditorConfigsIndex.findById(session, id);
		if (entry != null) {
			EditorConfigsIndex.LoadedConfig loaded = EditorConfigsIndex.load(entry);
			if (loaded != null) {
				return loaded.config();
			}
		}
		List<ParticleConfig> configs = ParticlesConfigsManager.REGISTERED_CONFIGS.get(id);
		return configs == null || configs.isEmpty() ? null : configs.get(0).copy();
	}

	public static void applyParent(PackEditSession session, FamilyParticle particle) {
		particle.applyParent(findParticleConfig(session, particle.getCopyVisualFrom()));
	}

	public static void applyParents(PackEditSession session, FamilyParticleConfig config) {
		config.getParticles().forEach((particle) -> applyParent(session, particle));
	}

	public static String write(FamilyParticleConfig config) {
		return ConfigJsonWriter.write(encode(config));
	}

	private static JsonElement encode(FamilyParticleConfig config) {
		return FamilyParticleConfig.CODEC.encodeStart(JsonOps.INSTANCE, config)/*? if >=1.20.5 {*/.getOrThrow()/*?} else {*//*.getOrThrow(false, InventoryParticlesClient.LOGGER::error)*//*?}*/;
	}

	public static Identifier getId(String namespace, String path) {
		return InventoryParticles.id(namespace, "%s/%s".formatted(FamilyParticlesConfigManager.getInstance().getFolderPath(), path));
	}

	public static String getShortPath(Identifier id) {
		String prefix = FamilyParticlesConfigManager.getInstance().getFolderPath() + "/";
		String path = id.getPath();
		return path.startsWith(prefix) ? path.substring(prefix.length()) : path;
	}

	private static boolean isConfigFile(Path path) {
		return Files.isRegularFile(path) && path.getFileName().toString().endsWith(AbstractConfigsManager.CONFIG_EXTENSION);
	}
}
