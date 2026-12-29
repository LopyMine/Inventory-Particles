package net.lopymine.ip.family.cache;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.element.mod.spawner.SpawnAreaMask;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public class FamilyParticlesSpawnAreasCacheManager {

	private static final int MAGIC = 0x49505058; // "IPPX"
	private static final int VERSION = 4;
	private static final int PIXELS_VERSION = 3;

	private static final Map<String, Map<String, SpawnAreaMask>> NAMESPACE_AREAS = new ConcurrentHashMap<>();
	private static final Map<String, Object> NAMESPACE_WRITE_LOCKS = new ConcurrentHashMap<>();

	private static Object lock(String namespace) {
		return NAMESPACE_WRITE_LOCKS.computeIfAbsent(namespace, ignoredNamespace -> new Object());
	}

	public static void clear() {
		NAMESPACE_AREAS.clear();
	}

	@Nullable
	public static SpawnAreaMask load(Identifier itemId) {
		Map<String, SpawnAreaMask> map = getOrLoadNamespaceAreas(itemId.getNamespace());
		if (map == null) {
			return null;
		}
		return map.get(itemId.getPath());
	}

	@Nullable
	private static Map<String, SpawnAreaMask> getOrLoadNamespaceAreas(String namespace) {
		Map<String, SpawnAreaMask> areas = NAMESPACE_AREAS.get(namespace);
		if (areas == null) {
			synchronized (lock(namespace)) {
				areas = NAMESPACE_AREAS.get(namespace);

				if (areas == null) {
					Path file = FamilyParticlesCacheManager.FOLDER.resolve(namespace).resolve("spawn_areas.cached");

					try {
						areas = readNamespaceAreas(file);
					} catch (IOException exception) {
						InventoryParticlesClient.LOGGER.error(
								"Failed to load cached spawn areas for namespace {}, reason:",
								namespace,
								exception
						);

						return null;
					}

					NAMESPACE_AREAS.put(namespace, areas);
				}
			}
		}
		return areas;
	}

	private static Map<String, SpawnAreaMask> readNamespaceAreas(Path file) throws IOException {
		if (!Files.isRegularFile(file)) {
			return new HashMap<>();
		}

		try (DataInputStream inputStream = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
			if (inputStream.readInt() != MAGIC) {
				return new HashMap<>();
			}
			return switch (inputStream.readInt()) {
				case VERSION -> readAreas(inputStream);
				case PIXELS_VERSION -> readPixels(inputStream);
				default -> new HashMap<>();
			};
		}
	}

	private static List<SpawnAreaMask> readMasks(DataInputStream inputStream) throws IOException {
		int masksCount = inputStream.readInt();
		List<SpawnAreaMask> masks = new ArrayList<>();
		for (int i = 0; i < masksCount; i++) {
			masks.add(SpawnAreaMask.read(inputStream));
		}
		return masks;
	}

	private static SpawnAreaMask getMask(List<SpawnAreaMask> masks, int index) throws IOException {
		if (index < 0 || index >= masks.size()) {
			throw new IOException("Invalid spawn area mask index: %s, masks: %s".formatted(index, masks.size()));
		}
		return masks.get(index);
	}

	private static Map<String, SpawnAreaMask> readAreas(DataInputStream inputStream) throws IOException {
		List<SpawnAreaMask> masks = readMasks(inputStream);

		Map<String, SpawnAreaMask> areas = new HashMap<>();
		int entriesCount = inputStream.readInt();
		for (int i = 0; i < entriesCount; i++) {
			String itemPath = inputStream.readUTF();
			areas.put(itemPath, getMask(masks, inputStream.readInt()));
		}
		return areas;
	}

	private static Map<String, SpawnAreaMask> readPixels(DataInputStream inputStream) throws IOException {
		Map<String, SpawnAreaMask> areas = new HashMap<>();
		int entriesCount = inputStream.readInt();
		for (int entryIndex = 0; entryIndex < entriesCount; entryIndex++) {
			String itemPath = inputStream.readUTF();
			int pixelsCount = inputStream.readInt();
			int width = inputStream.readInt();
			int height = inputStream.readInt();

			SpawnAreaMask.Builder builder = new SpawnAreaMask.Builder();
			for (int pixelIndex = 0; pixelIndex < pixelsCount; pixelIndex++) {
				int x = inputStream.readInt();
				int y = inputStream.readInt();
				builder.add(x, y, width, height);
			}
			areas.put(itemPath, builder.build());
		}
		return areas;
	}

	public static void add(Identifier itemId, SpawnAreaMask area) {
		String namespace = itemId.getNamespace();

		synchronized (lock(namespace)) {
			Map<String, SpawnAreaMask> map = NAMESPACE_AREAS.computeIfAbsent(
					namespace,
					ignoredNamespace -> new HashMap<>()
			);

			map.put(itemId.getPath(), area);
		}
	}

	public static void save(String namespace) {
		Map<String, SpawnAreaMask> map = NAMESPACE_AREAS.get(namespace);
		if (map == null || map.isEmpty()) {
			return;
		}

		Map<String, SpawnAreaMask> snapshot;

		synchronized (lock(namespace)) {
			map = NAMESPACE_AREAS.get(namespace);
			if (map == null || map.isEmpty()) {
				return;
			}

			snapshot = new HashMap<>(map);
		}

		Path file = FamilyParticlesCacheManager.FOLDER.resolve(namespace).resolve("spawn_areas.cached");
		Path temporaryFile = file.resolveSibling(file.getFileName() + ".tmp");

		Util.ioPool().execute(() -> {
			synchronized (lock(namespace)) {
				try {
					Files.createDirectories(file.getParent());

					try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temporaryFile)))) {
						out.writeInt(MAGIC);
						out.writeInt(VERSION);
						writeAreas(out, snapshot);
					}

					Files.move(
							temporaryFile,
							file,
							StandardCopyOption.REPLACE_EXISTING,
							StandardCopyOption.ATOMIC_MOVE
					);
				} catch (IOException exception) {
					InventoryParticlesClient.LOGGER.error(
							"Failed to cache spawn areas for namespace {}, reason:",
							namespace,
							exception
					);

					try {
						Files.deleteIfExists(temporaryFile);
					} catch (IOException ignoredException) {
					}
				}
			}
		});
	}

	private static void writeAreas(DataOutputStream out, Map<String, SpawnAreaMask> areas) throws IOException {
		Map<SpawnAreaMask, Integer> masks = new LinkedHashMap<>();
		for (SpawnAreaMask mask : areas.values()) {
			masks.putIfAbsent(mask, masks.size());
		}
		writeMasks(out, masks);

		out.writeInt(areas.size());
		for (Map.Entry<String, SpawnAreaMask> entry : areas.entrySet()) {
			out.writeUTF(entry.getKey());
			out.writeInt(masks.get(entry.getValue()));
		}
	}

	private static void writeMasks(DataOutputStream out, Map<SpawnAreaMask, Integer> masks) throws IOException {
		out.writeInt(masks.size());
		for (SpawnAreaMask mask : masks.keySet()) {
			mask.write(out);
		}
	}
}
