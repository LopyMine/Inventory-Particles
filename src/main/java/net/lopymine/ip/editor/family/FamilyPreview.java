package net.lopymine.ip.editor.family;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.datafixers.util.Either;
import java.util.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.misc.CachedItem;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.element.mod.spawner.*;
import net.lopymine.ip.element.predicate.nbt.NbtNodeMatch;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.ip.extension.NativeImageExtension;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.generation.*;
import net.lopymine.ip.utils.*;
import net.lopymine.ip.utils.NativeImageUtils.*;
import net.lopymine.ip.utils.iac.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

@Getter
public class FamilyPreview {

	private final PackEditSession session;
	private final List<Identifier> registered = new ArrayList<>();
	private final List<TemplatePair> templates = new ArrayList<>();

	private int generation;
	@Nullable
	private String signature;

	private State state = State.EMPTY;
	@Nullable
	private Identifier itemTexture;
	@Nullable
	private RenderedItemImage paletteSource;
	private int imageSize;
	private int pixelScale = 1;
	private boolean recolorDisabled;
	private boolean usesAutoArea;
	@Nullable
	private boolean[] mask;
	@Nullable
	private ParticleConfig particleConfig;
	@Nullable
	private ParticleHolder holder;
	@Nullable
	private String problemKey;
	@Nullable
	private FamilyParticle particle;

	public FamilyPreview(PackEditSession session) {
		this.session = session;
	}

	public void request(@Nullable Item item, @Nullable FamilyParticle particle) {
		if (item == null || particle == null) {
			this.reset(State.EMPTY);
			this.signature = null;
			return;
		}

		String signature = "%s|%s".formatted(BuiltInRegistries.ITEM.getKey(item), particle.encode());
		if (signature.equals(this.signature)) {
			return;
		}
		this.signature = signature;
		this.reset(State.LOADING);
		this.particle = particle;

		ParticleConfig config = this.resolveConfig(particle);
		if (config == null) {
			this.state = State.READY;
			this.problemKey = "editor.family.preview.no_particle";
			return;
		}

		int requestGeneration = this.generation;
		PaletteTextures palette = config.getPalette();
		BucketItem bucket = palette == null || !palette.canGenerate() ? null : ItemRenderingManager.resolveBucket(item, palette.getPaletteFrom());
		if (bucket != null) {
			ItemRendering.renderFluidsIntoImages(List.of(bucket), (images) -> Minecraft.getInstance().execute(() -> this.renderItem(requestGeneration, item, particle, config, images == null || images.isEmpty() ? null : images.get(0))));
			return;
		}
		this.renderItem(requestGeneration, item, particle, config, null);
	}

	private void renderItem(int requestGeneration, Item item, FamilyParticle particle, ParticleConfig config, @Nullable RenderedFluidImage fluid) {
		int cellSize = 32;
		ItemRendering.renderItemsIntoAtlas(List.of(ItemStackUtils.create(item)), 1, 1, cellSize, (atlas) -> Minecraft.getInstance().execute(() -> this.onRendered(requestGeneration, item, particle, config, fluid, atlas)));
	}

	@Nullable
	private ParticleConfig resolveConfig(FamilyParticle particle) {
		ParticleConfig parent = EditorFamiliesIndex.findParticleConfig(this.session, particle.getCopyVisualFrom());
		if (particle.getCopyVisualFrom() != null && parent == null) {
			return null;
		}
		return particle.resolve(parent);
	}

	private void onRendered(int requestGeneration, Item item, FamilyParticle particle, ParticleConfig config, @Nullable RenderedFluidImage fluid, @Nullable NativeImage image) {
		try {
			this.applyRendered(requestGeneration, item, particle, config, fluid, image);
		} finally {
			if (fluid != null) {
				fluid.getImage().close();
			}
		}
	}

	private void applyRendered(int requestGeneration, Item item, FamilyParticle particle, ParticleConfig config, @Nullable RenderedFluidImage fluid, @Nullable NativeImage image) {
		if (requestGeneration != this.generation) {
			if (image != null) {
				image.close();
			}
			return;
		}
		if (image == null) {
			this.state = State.FAILED;
			return;
		}

		RenderedItemImage rendered = fluid != null ? fluid : new RenderedItemImage(image);
		this.paletteSource = rendered;

		this.imageSize = image.getWidth();
		this.pixelScale = detectPixelScale(image);
		PaletteTextures palette = config.getPalette();
		List<ITexture> generated = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		this.recolorDisabled = palette == null || !palette.canGenerate();

		if (!this.recolorDisabled) {
			SourceColors sourceColors = NativeImageUtils.clusterColors(rendered.getImage(), palette.getPaletteMatching());
			for (int i = 0; i < palette.getTemplates().size(); i++) {
				Identifier template = palette.getTemplates().get(i);
				NativeImage templateImage = TextureGenerationManager.getTemplate(template);
				if (templateImage == null) {
					this.templates.add(new TemplatePair(template, null, 0, 0));
					continue;
				}
				NativeImageAndColor result = NativeImageUtils.generateWithReplace(templateImage, sourceColors, item);
				int width = result.image().getWidth();
				int height = result.image().getHeight();
				Identifier id = this.register("template_%s".formatted(i), result.image());
				this.templates.add(new TemplatePair(template, id, width, height));
				colors.add(result.averageColor());
				generated.add(new EditorImageTexture(id, width, height, rendered::getColor));
			}
		} else {
			if (palette != null) {
				palette.getTemplates().forEach((template) -> this.templates.add(new TemplatePair(template, null, 0, 0)));
			}
			colors.addAll(FamilySpawnAreas.getAverageColors(config.getTextures()));
		}

		ParticleSpawnAreaId spawnAreaId = particle.getBasicHolder().getSpawnArea();
		this.usesAutoArea = spawnAreaId.containsAuto();
		IParticleSpawnArea autoArea = null;
		if (this.usesAutoArea) {
			List<Integer> areaColors = fluid == null ? colors : colors.stream().map(fluid::getColor).toList();
			List<ParticleSpawnPos> positions = FamilySpawnAreas.read(image, InventoryParticles.id("editor_family_preview"), areaColors);
			if (!positions.isEmpty()) {
				this.mask = new boolean[this.imageSize * this.imageSize];
				for (ParticleSpawnPos position : positions) {
					this.mask[position.y() * this.imageSize + position.x()] = true;
				}
			}
			autoArea = new ParticleSpawnArea(positions.toArray(IParticleSpawnPos[]::new));
		}

		this.itemTexture = this.register("item", image);
		this.createParticle(item, particle.getBasicHolder(), config, spawnAreaId.build(autoArea), generated);
		this.state = State.READY;
	}

	private void createParticle(Item item, FamilyBasicHolder basicHolder, ParticleConfig config, @Nullable IParticleSpawnArea area, List<ITexture> generated) {
		if (!this.recolorDisabled) {
			config.setTextures(new ArrayList<>(generated));
		}
		config.setPalette(null);
		if (config.getTextures().isEmpty()) {
			this.problemKey = "editor.family.preview.no_textures";
		}

		ParticleSpawnAreaId spawnArea = new ParticleSpawnAreaId(InventoryParticles.id("editor_family_preview"));
		spawnArea.setArea(area);
		spawnArea.setInitialized(true);

		this.particleConfig = config;
		this.holder = new ParticleHolder(
				"FamilyPreview",
				Either.left(new CachedItem(item)),
				NbtNodeMatch.ANY,
				new HashSet<>(),
				spawnArea,
				basicHolder.getSpawnCount(),
				basicHolder.getSpawnFrequency(),
				basicHolder.getColor(),
				basicHolder.getSpeedCoefficient()
		);
	}

	private Identifier register(String name, NativeImage image) {
		Identifier id = InventoryParticles.id("editor_family_preview/%s/%s".formatted(this.generation, name));
		DynamicTextures.register(id, image);
		this.registered.add(id);
		return id;
	}

	private void reset(State state) {
		this.generation++;
		this.registered.forEach(DynamicTextures::release);
		this.registered.clear();
		this.templates.clear();
		this.itemTexture = null;
		this.paletteSource = null;
		this.mask = null;
		this.pixelScale = 1;
		this.particleConfig = null;
		this.holder = null;
		this.problemKey = null;
		this.recolorDisabled = false;
		this.usesAutoArea = false;
		this.state = state;
	}

	private static int detectPixelScale(NativeImage image) {
		int size = image.getWidth();
		for (int scale = Math.max(1, size / 16); scale > 1; scale--) {
			if (size % scale == 0 && isUniform(image, size, scale)) {
				return scale;
			}
		}
		return 1;
	}

	private static boolean isUniform(NativeImage image, int size, int scale) {
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (NativeImageExtension.getPixelArgb(image, x, y) != NativeImageExtension.getPixelArgb(image, x - x % scale, y - y % scale)) {
					return false;
				}
			}
		}
		return true;
	}

	public int getPaletteTint() {
		return this.paletteSource == null ? -1 : this.paletteSource.getColor(-1);
	}

	public void close() {
		this.reset(State.EMPTY);
		this.signature = null;
	}

	public enum State {
		EMPTY,
		LOADING,
		READY,
		FAILED
	}

	public record TemplatePair(Identifier template, @Nullable Identifier generated, int width, int height) {

	}
}
