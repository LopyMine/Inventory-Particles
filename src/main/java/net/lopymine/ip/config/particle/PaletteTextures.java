package net.lopymine.ip.config.particle;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import java.util.function.Supplier;
import lombok.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;
import static net.lopymine.mossylib.utils.CodecUtils.*;

@Getter
@Setter
@AllArgsConstructor
public class PaletteTextures {

	public static final String TYPE = "generate_from_palette";

	public static final MapCodec<PaletteTextures> MAP_CODEC = RecordCodecBuilder.mapCodec((instance) -> instance.group(
			option("templates", new ArrayList<>(), Identifier.CODEC, PaletteTextures::getTemplates),
			option("palette_from", PaletteSource.ITEM, PaletteSource.CODEC, PaletteTextures::getPaletteFrom),
			option("palette_matching", PaletteMatching.getNewInstance(), PaletteMatching.CODEC, PaletteTextures::getPaletteMatching)
	).apply(instance, PaletteTextures::new));

	private ArrayList<Identifier> templates;
	private PaletteSource paletteFrom;
	private PaletteMatching paletteMatching;

	public static PaletteTextures create() {
		return new PaletteTextures(new ArrayList<>(), PaletteSource.ITEM, new PaletteMatching(true, false, false));
	}

	public PaletteTextures copy() {
		return new PaletteTextures(new ArrayList<>(this.templates), this.paletteFrom, this.paletteMatching.copy());
	}

	public boolean canGenerate() {
		return !this.paletteMatching.isDisabled() && !this.templates.isEmpty();
	}

	@Getter
	@Setter
	@AllArgsConstructor
	public static class PaletteMatching {

		public static final Codec<PaletteMatching> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
				option("luminance", false, Codec.BOOL, PaletteMatching::isLuminance),
				option("saturation", false, Codec.BOOL, PaletteMatching::isSaturation),
				option("frequency", false, Codec.BOOL, PaletteMatching::isFrequency)
		).apply(instance, PaletteMatching::new));

		private boolean luminance;
		private boolean saturation;
		private boolean frequency;

		public boolean isDisabled() {
			return !this.luminance && !this.saturation && !this.frequency;
		}

		public PaletteMatching copy() {
			return new PaletteMatching(this.luminance, this.saturation, this.frequency);
		}

		public static Supplier<PaletteMatching> getNewInstance() {
			return () -> parseNewInstanceHacky(CODEC);
		}
	}

	public enum PaletteSource implements StringRepresentable {

		ITEM,
		FLUID;

		public static final Codec<PaletteSource> CODEC = StringRepresentable.fromEnum(PaletteSource::values);

		@NotNull
		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}
}
