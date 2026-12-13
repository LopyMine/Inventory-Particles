package net.lopymine.ip.config.particle;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import java.util.function.Supplier;
import lombok.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.atlas.InventoryParticlesAtlasManager;
import net.lopymine.ip.config.misc.CachedItem;
import net.lopymine.ip.element.mod.InventoryParticle;
import net.lopymine.ip.element.size.*;
import net.lopymine.ip.element.texture.*;
import net.lopymine.ip.element.mod.spawner.context.ParticleSpawnContext;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import static net.lopymine.mossylib.utils.CodecUtils.option;

@Getter
@Setter
@AllArgsConstructor
public class ParticleConfig {

	public static final Codec<Identifier> PARTICLE_ID_CODEC = Identifier.CODEC.xmap(ParticleConfig::withModNamespace, (id) -> id);

	public static final Codec<DynamicSizesWithInterpolation> DYNAMIC_PARTICLE_SIZE_CODEC = Codec.either(StaticSize.CODEC, DynamicSizesWithInterpolation.CODEC)
			.xmap((either) -> {
				return either.right().orElseGet(() -> either.left().map(DynamicSizesWithInterpolation::fromStatic).orElse(null));
			}, (size) -> {
				StaticSize staticSize = size.toStatic();
				return staticSize == null ? Either.right(size) : Either.left(staticSize);
			});

	public static final Codec<ITexture> TEXTURE_OR_ITEM_CODEC = Identifier.CODEC.xmap((id) -> {
		if (id.getPath().endsWith(".png")) {
			String path = id.getPath();
			String s = path.substring(0, path.length() - 4);
			return new AtlasTexture(id.withPath(s), null);
		}
		return new ItemTexture(new CachedItem(id));
	}, (texture) -> {
		Identifier id = texture.getId();
		return texture instanceof AtlasTexture ? id.withPath(id.getPath() + ".png") : id;
	});

	public static final Codec<ITexture> ADVANCED_TEXTURES_CODEC = Codec.either(TEXTURE_OR_ITEM_CODEC, AtlasTexture.CODEC).xmap((either) -> {
		if (either.right().isPresent()) {
			return either.right().get();
		}
		if (either.left().isPresent()) {
			return either.left().get();
		}
		return null;
	}, (texture) -> {
		if (texture instanceof AtlasTexture elementTexture && elementTexture.getAtlas() != InventoryParticlesAtlasManager.ATLAS_ID) {
			return Either.right(elementTexture);
		}
		return Either.left(texture);
	});

	public static final Codec<Textures> TEXTURES_CODEC = Codec.either(ADVANCED_TEXTURES_CODEC.listOf(), RecordCodecBuilder.<Textures>create((instance) -> instance.group(
			Codec.STRING.optionalFieldOf("type", "static").forGetter((textures) -> textures.palette() == null ? "static" : PaletteTextures.TYPE),
			ADVANCED_TEXTURES_CODEC.listOf().optionalFieldOf("list", List.of()).forGetter(Textures::list),
			PaletteTextures.MAP_CODEC.forGetter((textures) -> textures.palette() == null ? PaletteTextures.create() : textures.palette())
	).apply(instance, (type, list, palette) -> new Textures(new ArrayList<>(list), type.equals(PaletteTextures.TYPE) ? palette : null)))).xmap(
			(either) -> either.map((list) -> new Textures(new ArrayList<>(list), null), (textures) -> textures),
			(textures) -> textures.palette() == null ? Either.left(textures.list()) : Either.right(textures)
	);

	public static final Codec<HashSet<ParticleHolder>> HOLDERS_CODEC = ParticleHolder.CODEC.listOf().<HashSet<ParticleHolder>>xmap(LinkedHashSet::new, ArrayList::new);

	public static final Codec<ParticleConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			option("life_time", 0, Codec.INT, ParticleConfig::getLifeTimeTicks),
			option("animation_type", TextureAnimationType.RANDOM, TextureAnimationType.CODEC, ParticleConfig::getAnimationType),
			option("animation_speed", 1.0D, Codec.DOUBLE, ParticleConfig::getAnimationSpeed),
			option("size", DynamicSizesWithInterpolation.STANDARD, DYNAMIC_PARTICLE_SIZE_CODEC, ParticleConfig::getSize),
			option("textures", new Textures(new ArrayList<>(), null), TEXTURES_CODEC, (config) -> new Textures(config.getTextures(), config.getPalette())),
			option("holders", (Supplier<HashSet<ParticleHolder>>) LinkedHashSet::new, HOLDERS_CODEC, ParticleConfig::getHolders),
			option("physics", ParticlePhysics.getNewInstance(), ParticlePhysics.CODEC, ParticleConfig::getPhysics),
			option("copy_visual_from", PARTICLE_ID_CODEC, (config) -> Optional.ofNullable(config.getCopyVisualFrom()))
	).apply(instance, (lifeTime, animationType, animationSpeed, size, textures, holders, physics, copyVisualFrom) -> new ParticleConfig(
			lifeTime,
			animationType,
			animationSpeed,
			size,
			textures.list(),
			textures.palette(),
			holders,
			physics,
			copyVisualFrom.orElse(null)
	)));

	public static final List<String> VISUAL_KEYS = List.of("life_time", "animation_type", "animation_speed", "size", "textures", "physics");

	public record Textures(ArrayList<ITexture> list, @Nullable PaletteTextures palette) {

	}

	private int lifeTimeTicks;
	private TextureAnimationType animationType;
	private double animationSpeed;
	private DynamicSizesWithInterpolation size;
	private ArrayList<ITexture> textures;
	@Nullable
	private PaletteTextures palette;
	private HashSet<ParticleHolder> holders;
	private ParticlePhysics physics;
	@Nullable
	private Identifier copyVisualFrom;

	public InventoryParticle createParticle(ParticleSpawnContext context) {
		return InventoryParticle.create(this, context);
	}

	public ParticleConfig copy() {
		return new ParticleConfig(
				this.lifeTimeTicks,
				this.animationType,
				this.animationSpeed,
				this.size,
				new ArrayList<>(this.textures),
				this.palette == null ? null : this.palette.copy(),
				new LinkedHashSet<>(this.holders),
				this.physics,
				this.copyVisualFrom
		);
	}

	public static Identifier withModNamespace(Identifier id) {
		return id.getNamespace().equals("minecraft") ? InventoryParticles.id(id.getPath()) : id;
	}

	public void copyVisualFrom(ParticleConfig parent, Collection<String> fields) {
		if (!fields.contains("life_time")) {
			this.lifeTimeTicks = parent.lifeTimeTicks;
		}
		if (!fields.contains("animation_type")) {
			this.animationType = parent.animationType;
		}
		if (!fields.contains("animation_speed")) {
			this.animationSpeed = parent.animationSpeed;
		}
		if (!fields.contains("size")) {
			this.size = parent.size;
		}
		if (!fields.contains("textures")) {
			this.textures = new ArrayList<>(parent.textures);
			this.palette = parent.palette == null ? null : parent.palette.copy();
		}
		if (!fields.contains("physics")) {
			this.physics = parent.physics;
		}
	}

}
