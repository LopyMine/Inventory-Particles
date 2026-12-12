package net.lopymine.ip.editor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.field.*;
import net.lopymine.ip.family.FamilyParticleConfig;
import net.lopymine.ip.resourcepack.manager.AbstractConfigsManager;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

@Getter
public class EditedFamily implements EditedSource {

	private final PackEditSession session;
	private final FamilyParticleConfig config;
	private final String namespace;
	@Nullable
	private final FamilyParticleConfig originalConfig;
	@Nullable
	private final EditorConfigEntry overridden;

	private String path;
	private boolean dirty;
	private FileStamp stamp;

	private EditedFamily(PackEditSession session, FamilyParticleConfig config, String namespace, String path, @Nullable FamilyParticleConfig originalConfig, @Nullable EditorConfigEntry overridden) {
		this.session = session;
		this.config = config;
		this.namespace = namespace;
		this.path = path;
		this.originalConfig = originalConfig;
		this.overridden = overridden;
		this.config.setLocation(this.getId());
		this.stamp = FileStamp.of(this.getTargetFile());
		EditorFamiliesIndex.applyParents(session, this.config);
		if (this.originalConfig != null) {
			EditorFamiliesIndex.applyParents(session, this.originalConfig);
		}
	}

	public static EditedFamily createNew(PackEditSession session, String path, FamilyParticleConfig config) {
		EditedFamily edited = new EditedFamily(session, config, session.getNamespace(), path, null, null);
		edited.dirty = true;
		return edited;
	}

	public static EditedFamily open(PackEditSession session, EditorConfigEntry entry, FamilyParticleConfig config) {
		boolean own = entry.source() == EditorConfigEntry.Source.PACK;
		FamilyParticleConfig original = EditorFamiliesIndex.deepCopy(config, entry.id());
		EditedFamily edited = new EditedFamily(session, config, entry.namespace(), entry.path(), original, own ? null : entry);
		edited.dirty = !own;
		return edited;
	}

	public Identifier getId() {
		return EditorFamiliesIndex.getId(this.namespace, this.path);
	}

	public String getFullPath() {
		return this.namespace.equals(InventoryParticles.MOD_ID) ? this.path : "%s:%s".formatted(this.namespace, this.path);
	}

	public String getShortPath() {
		int index = this.path.lastIndexOf('/');
		return index == -1 ? this.path : this.path.substring(index + 1);
	}

	public String getPackRelativePath() {
		return "%s/%s%s".formatted(ParticlesPackLayout.familiesFolder(this.namespace), this.path, AbstractConfigsManager.CONFIG_EXTENSION);
	}

	public boolean isOverride() {
		return this.overridden != null;
	}

	public void setPath(String path) {
		this.path = path;
		this.config.setLocation(this.getId());
		this.markDirty();
	}

	public void markDirty() {
		this.dirty = true;
		this.session.markDirty();
	}

	@Override
	@Nullable
	public Object getOriginalValue(String path) {
		return this.originalConfig == null ? null : FieldValues.copy(FieldPath.resolve(this.originalConfig, path));
	}

	public Path getTargetFile() {
		return this.session.getPackFolder().resolve(this.getPackRelativePath());
	}

	public boolean isChangedExternally() {
		return this.stamp.isChangedExternally(this.getTargetFile());
	}

	public void apply() throws IOException {
		Path file = this.getTargetFile();
		Files.createDirectories(file.getParent());
		Files.writeString(file, EditorFamiliesIndex.write(this.config), StandardCharsets.UTF_8);
		this.stamp = FileStamp.of(file);
		this.dirty = false;
		this.session.markDirty();
	}
}
