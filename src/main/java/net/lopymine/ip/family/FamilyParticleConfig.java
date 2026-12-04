package net.lopymine.ip.family;

import com.google.gson.*;
import com.mojang.serialization.*;
import java.util.*;
import java.util.function.Supplier;
import lombok.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import static com.mojang.serialization.codecs.RecordCodecBuilder.create;
import static net.lopymine.mossylib.utils.CodecUtils.option;

@Getter
@Setter
public class FamilyParticleConfig {

	private static final Codec<FamilyParticleConfig> MODERN_CODEC = create((instance) -> instance.group(
			option("priority", 1000, Codec.INT, FamilyParticleConfig::getPriority),
			option("item_filters", (Supplier<ItemFilters>) ItemFilters::new, ItemFilters.CODEC, FamilyParticleConfig::getItemFilters),
			option("particles", new ArrayList<>(), FamilyParticle.CODEC, FamilyParticleConfig::getParticles)
	).apply(instance, FamilyParticleConfig::new));

	public static final Codec<FamilyParticleConfig> CODEC = Codec.PASSTHROUGH.comapFlatMap(FamilyParticleConfig::decode, (config) -> new Dynamic<>(JsonOps.INSTANCE, config.encode()));

	@Nullable
	private transient Identifier location;
	private transient boolean legacy;

	private int priority;
	private ItemFilters itemFilters;
	private ArrayList<FamilyParticle> particles;

	public FamilyParticleConfig(int priority, ItemFilters itemFilters, ArrayList<FamilyParticle> particles) {
		this.priority = priority;
		this.itemFilters = itemFilters;
		this.particles = particles;
	}

	private static DataResult<FamilyParticleConfig> decode(Dynamic<?> dynamic) {
		JsonElement json = dynamic.convert(JsonOps.INSTANCE).getValue();
		boolean legacy = LegacyFamilyConfigs.isLegacy(json);
		if (legacy && json instanceof JsonObject object) {
			json = LegacyFamilyConfigs.convert(object);
		}
		return MODERN_CODEC.parse(JsonOps.INSTANCE, json).map((config) -> {
			config.setLegacy(legacy);
			return config;
		});
	}

	public JsonElement encode() {
		return MODERN_CODEC.encodeStart(JsonOps.INSTANCE, this).result().orElse(new JsonObject());
	}
}
