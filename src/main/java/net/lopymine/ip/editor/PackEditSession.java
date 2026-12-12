package net.lopymine.ip.editor;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import java.util.zip.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.resourcepack.manager.ParticlesConfigsManager;
import net.lopymine.mossylib.loader.MossyLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.*;
import net.minecraft.server.packs.repository.PackRepository;
import org.jetbrains.annotations.Nullable;

@Getter
public class PackEditSession {

	public static final Path BACKUPS_FOLDER = MossyLoader.getConfigDir()
			.resolve(InventoryParticles.MOD_ID.replace("_", "-"))
			.resolve("backups");

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	@Nullable
	private final ParticlesPackInfo source;
	private final String packName;
	private final String namespace;
	private final Path packFolder;
	@Nullable
	private final Path backup;

	@Nullable
	private EditorPackResources resources;
	@Nullable
	private List<EditorConfigEntry> packEntries;
	@Nullable
	private List<EditorConfigEntry> otherEntries;
	@Nullable
	private EditorItemsIndex itemsIndex;
	private int otherEntriesVersion = -1;
	@Nullable
	private List<EditorConfigEntry> familyPackEntries;
	@Nullable
	private List<EditorConfigEntry> familyOtherEntries;
	private int familyOtherEntriesVersion = -1;

	private boolean dirty;
	private final Set<Path> createdFolders = new LinkedHashSet<>();

	private PackEditSession(@Nullable ParticlesPackInfo source, String packName, String namespace, Path packFolder, @Nullable Path backup) {
		this.source = source;
		this.packName = packName;
		this.namespace = namespace;
		this.packFolder = packFolder;
		this.backup = backup;
	}

	public static PackEditSession createNew(String packName) throws IOException {
		String namespace = PackNamespaceUtils.toNamespace(packName);
		Path packFolder = ParticlesPacksManager.getPacksFolder().resolve(packName);

		Files.createDirectories(packFolder);
		Files.writeString(packFolder.resolve("pack.mcmeta"), createPackMeta(packName), StandardCharsets.UTF_8);
		ParticlesPacksManager.clearScannedContents();

		PackEditSession session = new PackEditSession(null, packName, namespace, packFolder, null);
		session.dirty = true;
		return session;
	}

	public static PackEditSession open(ParticlesPackInfo info) throws IOException {
		if (!info.archive()) {
			Path backup = createBackup(info.path(), info.fileName());
			return new PackEditSession(info, info.fileName(), info.getMainNamespace(), info.path(), backup);
		}

		String packName = getUnpackedPackName(info.fileName());
		Path packFolder = ParticlesPacksManager.getPacksFolder().resolve(packName);
		Files.createDirectories(packFolder);
		extractArchive(info.path(), packFolder);
		ParticlesPacksManager.clearScannedContents();

		PackEditSession session = new PackEditSession(info, packName, info.getMainNamespace(), packFolder, null);
		session.dirty = true;
		return session;
	}

	public static String getUnpackedPackName(String fileName) {
		int index = fileName.lastIndexOf('.');
		String name = index == -1 ? fileName : fileName.substring(0, index);

		Set<String> usedPackNames = ParticlesPacksManager.getUsedPackNames();
		if (!usedPackNames.contains(name)) {
			return name;
		}

		int number = 2;
		while (usedPackNames.contains("%s_%s".formatted(name, number))) {
			number++;
		}
		return "%s_%s".formatted(name, number);
	}

	public String getPackId() {
		return ParticlesPacksManager.FILE_PACK_PREFIX + this.packName;
	}

	public boolean isOwnPack(String packId) {
		return packId.equals(this.getPackId()) || this.source != null && packId.equals(this.source.packId());
	}

	public void createResources() {
		if (this.resources == null) {
			this.resources = new EditorPackResources(this);
		}
	}

	public CompletableFuture<Void> reloadResources() {
		if (this.resources != null) {
			return this.resources.reload();
		}
		return CompletableFuture.completedFuture(null);
	}

	public void openPackFolder(String relativePath) {
		Path path = this.packFolder.resolve(relativePath);
		try {
			Path created = path;
			while (created.getParent() != null && !Files.exists(created.getParent()) && created.getParent().startsWith(this.packFolder)) {
				created = created.getParent();
			}
			if (!Files.exists(created)) {
				this.createdFolders.add(created);
			}
			Files.createDirectories(path);
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to create folder \"{}\":", path, e);
			return;
		}
		ParticlesPacksManager.openPath(path);
	}

	public void openFolder(Path path) {
		Path folder = Files.isDirectory(path) ? path : path.getParent();
		while (folder != null && !Files.isDirectory(folder) && folder.startsWith(this.packFolder)) {
			folder = folder.getParent();
		}
		ParticlesPacksManager.openPath(folder == null || !folder.startsWith(this.packFolder) ? this.packFolder : folder);
	}

	public void markDirty() {
		this.dirty = true;
		this.invalidateIndexes();
	}

	public void invalidateIndexes() {
		this.packEntries = null;
		this.itemsIndex = null;
		this.familyPackEntries = null;
	}

	public List<EditorConfigEntry> getFamilyPackEntries() {
		if (this.familyPackEntries == null) {
			this.familyPackEntries = EditorFamiliesIndex.ofPack(this);
		}
		return this.familyPackEntries;
	}

	public List<EditorConfigEntry> getFamilyOtherEntries() {
		int version = ParticlesConfigsManager.getVersion();
		if (this.familyOtherEntries == null || this.familyOtherEntriesVersion != version) {
			this.familyOtherEntries = EditorFamiliesIndex.ofOthers(this);
			this.familyOtherEntriesVersion = version;
		}
		return this.familyOtherEntries;
	}

	public List<EditorConfigEntry> getPackEntries() {
		if (this.packEntries == null) {
			this.packEntries = EditorConfigsIndex.ofPack(this);
		}
		return this.packEntries;
	}

	public List<EditorConfigEntry> getOtherEntries() {
		int version = ParticlesConfigsManager.getVersion();
		if (this.otherEntries == null || this.otherEntriesVersion != version) {
			this.otherEntries = EditorConfigsIndex.ofOthers(this);
			this.otherEntriesVersion = version;
		}
		return this.otherEntries;
	}

	public EditorItemsIndex getItemsIndex() {
		if (this.itemsIndex == null) {
			this.itemsIndex = EditorItemsIndex.create(this);
		}
		return this.itemsIndex;
	}

	public Path getParticlesFolder() {
		return this.packFolder.resolve(ParticlesPackLayout.particlesFolder(this.namespace));
	}

	public Path getFamiliesFolder() {
		return this.packFolder.resolve(ParticlesPackLayout.familiesFolder(this.namespace));
	}

	public boolean hasLegacyLayout() {
		for (String namespace : this.getPackNamespaces()) {
			for (ParticlesPackLayout.LegacyFolder folder : ParticlesPackLayout.LEGACY_FOLDERS) {
				if (Files.exists(this.packFolder.resolve(folder.legacyFolder(namespace)))) {
					return true;
				}
			}
		}

		return false;
	}

	public void migrateLayout() throws IOException {
		for (String namespace : this.getPackNamespaces()) {
			for (ParticlesPackLayout.LegacyFolder folder : ParticlesPackLayout.LEGACY_FOLDERS) {
				Path legacyFolder = this.packFolder.resolve(folder.legacyFolder(namespace));
				if (!Files.exists(legacyFolder)) {
					continue;
				}
				moveFolder(legacyFolder, this.packFolder.resolve(folder.newFolder(namespace)));
			}
			this.migrateAtlasFile(namespace);
		}

		this.reloadResources();
		this.markDirty();
	}

	public CompletableFuture<Void> apply() {
		ParticlesPacksManager.clearScannedContents();
		this.invalidateIndexes();

		PackRepository repository = Minecraft.getInstance().getResourcePackRepository();
		repository.reload();

		List<String> selected = new ArrayList<>(repository.getSelectedIds());
		String packId = this.getPackId();
		int index = this.source != null && this.source.archive() ? selected.indexOf(this.source.packId()) : -1;
		if (index != -1) {
			selected.remove(index);
		}
		if (!selected.contains(packId)) {
			if (index != -1) {
				selected.add(index, packId);
			} else {
				selected.add(packId);
			}
		}
		repository.setSelected(selected);

		this.reloadResources();
		this.dirty = false;
		return Minecraft.getInstance().reloadResourcePacks();
	}

	public void close() {
		if (this.resources != null) {
			this.resources.close();
			this.resources = null;
		}
		this.createdFolders.forEach(PackEditSession::deleteIfNoFiles);
		this.createdFolders.clear();
	}

	private static void deleteIfNoFiles(Path folder) {
		if (!Files.isDirectory(folder)) {
			return;
		}
		try (Stream<Path> stream = Files.walk(folder)) {
			if (stream.anyMatch(Files::isRegularFile)) {
				return;
			}
		} catch (IOException e) {
			return;
		}
		deleteFolder(folder);
	}

	private Set<String> getPackNamespaces() {
		Set<String> namespaces = new LinkedHashSet<>();
		namespaces.add(this.namespace);

		Path assets = this.packFolder.resolve("assets");
		if (Files.isDirectory(assets)) {
			try (Stream<Path> stream = Files.list(assets)) {
				stream.filter(Files::isDirectory).forEach((path) -> namespaces.add(path.getFileName().toString()));
			} catch (IOException e) {
				InventoryParticlesClient.LOGGER.error("Failed to list namespaces of \"{}\":", this.packFolder, e);
			}
		}

		return namespaces;
	}

	private void migrateAtlasFile(String namespace) throws IOException {
		Path legacyAtlas = this.packFolder.resolve("%s/atlases/%s.json".formatted(ParticlesPackLayout.assetsFolder(namespace), ParticlesPackLayout.LEGACY_ATLAS_FILE_NAME));
		if (!Files.exists(legacyAtlas)) {
			return;
		}

		Path newAtlas = this.packFolder.resolve("%s/atlases/%s.json".formatted(ParticlesPackLayout.assetsFolder(namespace), ParticlesPackLayout.ATLAS_FILE_NAME));
		String content = Files.readString(legacyAtlas, StandardCharsets.UTF_8)
				.replace("\"%s\"".formatted(ParticlesPackLayout.LEGACY_ATLAS_FILE_NAME), "\"%s/%s\"".formatted(InventoryParticles.MOD_ID, ParticlesPackLayout.ATLAS_FILE_NAME));

		Files.createDirectories(newAtlas.getParent());
		Files.writeString(newAtlas, content, StandardCharsets.UTF_8);
		Files.delete(legacyAtlas);
	}

	@Nullable
	private static Path createBackup(Path packFolder, String packName) {
		int keptBackups = 5;
		String prefix = packName + "_";
		Path backup = BACKUPS_FOLDER.resolve(prefix + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".zip");
		try {
			Files.createDirectories(BACKUPS_FOLDER);
			zipFolder(packFolder, backup);

			List<Path> backups;
			try (Stream<Path> stream = Files.list(BACKUPS_FOLDER)) {
				backups = stream.filter((path) -> {
					String name = path.getFileName().toString();
					return name.startsWith(prefix) && name.endsWith(".zip") && name.length() == prefix.length() + "yyyy-MM-dd_HH-mm-ss.zip".length();
				}).sorted(Comparator.comparing((Path path) -> path.getFileName().toString()).reversed()).toList();
			}
			for (int i = keptBackups; i < backups.size(); i++) {
				Files.deleteIfExists(backups.get(i));
			}
			return backup;
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to back up resource pack \"{}\":", packName, e);
			return null;
		}
	}

	private static void zipFolder(Path folder, Path archive) throws IOException {
		try (ZipOutputStream outputStream = new ZipOutputStream(Files.newOutputStream(archive)); Stream<Path> stream = Files.walk(folder)) {
			for (Path path : stream.filter(Files::isRegularFile).toList()) {
				outputStream.putNextEntry(new ZipEntry(folder.relativize(path).toString().replace('\\', '/')));
				Files.copy(path, outputStream);
				outputStream.closeEntry();
			}
		}
	}

	private static String createPackMeta(String packName) {
		//? if >=1.21.11 {
		MetadataSectionType<PackMetadataSection> type = PackMetadataSection.forPackType(PackType.CLIENT_RESOURCES);
		PackFormat format = PackFormat.of(SharedConstants.RESOURCE_PACK_FORMAT_MAJOR, SharedConstants.RESOURCE_PACK_FORMAT_MINOR);
		PackMetadataSection section = new PackMetadataSection(Component.literal(packName), format.minorRange());

		JsonObject root = new JsonObject();
		root.add(type.name(), type.codec().encodeStart(JsonOps.INSTANCE, section).getOrThrow());
		return GSON.toJson(root);
		//?} else {
		/*JsonObject pack = new JsonObject();
		pack.addProperty("description", packName);
		pack.addProperty("pack_format", SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES));

		JsonObject root = new JsonObject();
		root.add("pack", pack);
		return GSON.toJson(root);
		*///?}
	}

	private static void moveFolder(Path from, Path to) throws IOException {
		try (Stream<Path> stream = Files.walk(from)) {
			for (Path path : stream.filter(Files::isRegularFile).toList()) {
				Path target = to.resolve(from.relativize(path).toString());
				Files.createDirectories(target.getParent());
				Files.move(path, target, StandardCopyOption.REPLACE_EXISTING);
			}
		}
		deleteFolder(from);
	}

	private static void extractArchive(Path archive, Path to) throws IOException {
		try (ZipFile zipFile = new ZipFile(archive.toFile())) {
			Enumeration<? extends ZipEntry> entries = zipFile.entries();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				Path target = to.resolve(entry.getName()).normalize();
				if (!target.startsWith(to)) {
					continue;
				}
				if (entry.isDirectory()) {
					Files.createDirectories(target);
					continue;
				}

				Files.createDirectories(target.getParent());
				try (InputStream inputStream = zipFile.getInputStream(entry)) {
					Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
				}
			}
		}
	}

	private static void deleteFolder(Path folder) {
		if (!Files.exists(folder)) {
			return;
		}
		try (Stream<Path> stream = Files.walk(folder)) {
			for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) {
				Files.deleteIfExists(path);
			}
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to delete folder \"{}\":", folder, e);
		}
	}
}
