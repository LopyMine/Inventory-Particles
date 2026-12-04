package net.lopymine.ip.element.mod.spawner;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.*;
import java.util.Optional;
import lombok.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.mossylib.utils.CodecUtils;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.*;
import static com.mojang.serialization.codecs.RecordCodecBuilder.create;

@Getter
@Setter
public class ParticleSpawnAreaId {

	public static final String FOLDER_NAME = "spawn_areas";
	public static final Identifier STANDARD_SPAWN_AREA = spawnAreaId(InventoryParticles.MOD_ID, "standard.png");
	public static final ParticleSpawnAreaId STANDARD_SPAWN_AREA_ID = new ParticleSpawnAreaId(STANDARD_SPAWN_AREA);
	public static final String DYNAMIC_KEYWORD = "#dynamic";
	public static final Identifier DYNAMIC_SPAWN_AREA = spawnAreaId(InventoryParticles.MOD_ID, "dynamic.png");
	public static final String AUTO_KEYWORD = "#auto";
	public static final Identifier AUTO_SPAWN_AREA = spawnAreaId(InventoryParticles.MOD_ID, "auto.png");

	public static final Codec<ParticleSpawnAreaId> ID_CODEC = Codec.STRING.comapFlatMap((s) -> {
		if (DYNAMIC_KEYWORD.equals(s)) {
			return DataResult.success(new ParticleSpawnAreaId(DYNAMIC_SPAWN_AREA));
		}
		if (AUTO_KEYWORD.equals(s)) {
			return DataResult.success(new ParticleSpawnAreaId(AUTO_SPAWN_AREA));
		}
		String path = s.endsWith(".png") ? s : s + ".png";
		if (s.contains(":")) {
			return Identifier.read(path).map((id) -> new ParticleSpawnAreaId(spawnAreaId(id.getNamespace(), id.getPath()), id));
		}
		return DataResult.success(new ParticleSpawnAreaId(spawnAreaId(InventoryParticles.MOD_ID, path), InventoryParticles.id("%s/%s".formatted(FOLDER_NAME, path))));
	}, ParticleSpawnAreaId::asString);

	public static final Codec<ParticleSpawnAreaId> CODEC = CodecUtils.recursive("ip_spawn_area", (self) -> {
		Codec<ParticleSpawnAreaId> objectCodec = create((instance) -> instance.group(
				ID_CODEC.fieldOf("area").forGetter((area) -> area),
				self.optionalFieldOf("fallback").forGetter((area) -> Optional.ofNullable(area.getFallback()))
		).apply(instance, (area, fallback) -> {
			area.setFallback(fallback.orElse(null));
			return area;
		}));
		return Codec.either(ID_CODEC, objectCodec).xmap(
				(either) -> either.map((area) -> area, (area) -> area),
				(area) -> area.getFallback() == null ? Either.left(area) : Either.right(area)
		);
	});

	private static Identifier spawnAreaId(String namespace, String path) {
		return InventoryParticles.id(namespace, "%s/%s/%s".formatted(InventoryParticles.MOD_ID, FOLDER_NAME, path));
	}

	private Identifier id;
	@Nullable
	private final Identifier legacyId;
	@Nullable
	private ParticleSpawnAreaId fallback;

	public ParticleSpawnAreaId(Identifier id) {
		this(id, null);
	}

	public ParticleSpawnAreaId(Identifier id, @Nullable Identifier legacyId) {
		this.id = id;
		this.legacyId = legacyId;
	}

	public static boolean isVirtual(Identifier id) {
		return STANDARD_SPAWN_AREA.equals(id) || DYNAMIC_SPAWN_AREA.equals(id) || AUTO_SPAWN_AREA.equals(id);
	}

	private boolean initialized;
	@Nullable
	private IParticleSpawnArea area;

	@Nullable
	public IParticleSpawnArea getArea() {
		if (!this.initialized) {
			this.initialized = true;
			this.area = this.build(null);
		}
		return this.area;
	}

	@Nullable
	public IParticleSpawnArea build(@Nullable IParticleSpawnArea autoArea) {
		IParticleSpawnArea primary = this.createPrimary(autoArea);
		if (this.fallback == null) {
			return primary;
		}
		return new FallbackSpawnArea(primary, this.fallback.build(autoArea));
	}

	@Nullable
	private IParticleSpawnArea createPrimary(@Nullable IParticleSpawnArea autoArea) {
		if (DYNAMIC_SPAWN_AREA.equals(this.id)) {
			return ItemShapeSpawnArea.INSTANCE;
		}
		if (AUTO_SPAWN_AREA.equals(this.id)) {
			return autoArea == null ? ParticleSpawnArea.EMPTY : autoArea;
		}

		ParticleSpawnArea area = ParticleSpawnArea.readFromTexture(this.id);
		if ((area == null || area.isEmpty()) && this.legacyId != null) {
			ParticleSpawnArea legacyArea = ParticleSpawnArea.readFromTexture(this.legacyId);
			if (legacyArea != null && !legacyArea.isEmpty()) {
				area = legacyArea;
			}
		}
		return area;
	}

	public boolean containsAuto() {
		return AUTO_SPAWN_AREA.equals(this.id) || this.fallback != null && this.fallback.containsAuto();
	}

	public ParticleSpawnAreaId copy() {
		ParticleSpawnAreaId copy = new ParticleSpawnAreaId(this.id, this.legacyId);
		copy.setFallback(this.fallback == null ? null : this.fallback.copy());
		return copy;
	}

	public String asString() {
		if (DYNAMIC_SPAWN_AREA.equals(this.id)) {
			return DYNAMIC_KEYWORD;
		}
		if (AUTO_SPAWN_AREA.equals(this.id)) {
			return AUTO_KEYWORD;
		}
		String prefix = "%s/%s/".formatted(InventoryParticles.MOD_ID, FOLDER_NAME);
		String path = this.id.getPath().startsWith(prefix) ? this.id.getPath().substring(prefix.length()) : this.id.getPath();
		return this.id.getNamespace().equals(InventoryParticles.MOD_ID) ? path : "%s:%s".formatted(this.id.getNamespace(), path);
	}

}
