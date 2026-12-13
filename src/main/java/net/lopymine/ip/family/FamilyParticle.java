package net.lopymine.ip.family;

import com.google.gson.*;
import com.mojang.serialization.*;
import java.util.*;
import lombok.*;
import net.lopymine.ip.config.particle.ParticleConfig;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

@Getter
@Setter
@AllArgsConstructor
public class FamilyParticle {

	public static final String COPY_VISUAL_FROM_KEY = "copy_visual_from";
	public static final String BASIC_HOLDER_KEY = "basic_holder";

	public static final Codec<FamilyParticle> CODEC = Codec.PASSTHROUGH.comapFlatMap(FamilyParticle::decode, (particle) -> new Dynamic<>(JsonOps.INSTANCE, particle.encode()));

	@Nullable
	private Identifier copyVisualFrom;
	private ParticleConfig visual;
	private Set<String> keys;
	private FamilyBasicHolder basicHolder;
	@Nullable
	private transient ParticleConfig resolved;

	public static FamilyParticle create() {
		return new FamilyParticle(null, parseVisual(new JsonObject()).result().orElseThrow(), new LinkedHashSet<>(), FamilyBasicHolder.create(), null);
	}

	private static DataResult<FamilyParticle> decode(Dynamic<?> dynamic) {
		JsonElement json = dynamic.convert(JsonOps.INSTANCE).getValue();
		if (!(json instanceof JsonObject object)) {
			return DataResult.error(() -> "Family particle must be an object, but found: " + json);
		}

		JsonObject visualJson = new JsonObject();
		Set<String> keys = new LinkedHashSet<>();
		for (String key : ParticleConfig.VISUAL_KEYS) {
			if (object.has(key)) {
				visualJson.add(key, object.get(key));
				keys.add(key);
			}
		}

		DataResult<ParticleConfig> visual = parseVisual(visualJson);
		if (visual.result().isEmpty()) {
			return DataResult.error(() -> "Failed to read family particle visual: " + visual.error().map(Object::toString).orElse("unknown error"));
		}

		Identifier copyVisualFrom = null;
		if (object.has(COPY_VISUAL_FROM_KEY)) {
			DataResult<Identifier> parent = ParticleConfig.PARTICLE_ID_CODEC.parse(JsonOps.INSTANCE, object.get(COPY_VISUAL_FROM_KEY));
			if (parent.result().isEmpty()) {
				return DataResult.error(() -> "Failed to read \"copy_visual_from\" of family particle: " + object.get(COPY_VISUAL_FROM_KEY));
			}
			copyVisualFrom = parent.result().get();
		}

		FamilyBasicHolder basicHolder = FamilyBasicHolder.create();
		if (object.has(BASIC_HOLDER_KEY)) {
			DataResult<FamilyBasicHolder> holder = FamilyBasicHolder.CODEC.parse(JsonOps.INSTANCE, object.get(BASIC_HOLDER_KEY));
			if (holder.result().isEmpty()) {
				return DataResult.error(() -> "Failed to read \"basic_holder\" of family particle: " + holder.error().map(Object::toString).orElse("unknown error"));
			}
			basicHolder = holder.result().get();
		}

		return DataResult.success(new FamilyParticle(copyVisualFrom, visual.result().get(), keys, basicHolder, null));
	}

	private static DataResult<ParticleConfig> parseVisual(JsonObject json) {
		return ParticleConfig.CODEC.parse(JsonOps.INSTANCE, json);
	}

	public JsonElement encode() {
		JsonObject object = new JsonObject();
		if (this.copyVisualFrom != null) {
			object.add(COPY_VISUAL_FROM_KEY, new JsonPrimitive(this.copyVisualFrom.toString()));
		}

		JsonElement visualJson = ParticleConfig.CODEC.encodeStart(JsonOps.INSTANCE, this.visual).result().orElse(new JsonObject());
		if (visualJson instanceof JsonObject visualObject) {
			for (String key : ParticleConfig.VISUAL_KEYS) {
				if ((this.copyVisualFrom == null || this.keys.contains(key)) && visualObject.has(key)) {
					object.add(key, visualObject.get(key));
				}
			}
		}

		object.add(BASIC_HOLDER_KEY, FamilyBasicHolder.CODEC.encodeStart(JsonOps.INSTANCE, this.basicHolder).result().orElse(new JsonObject()));
		return object;
	}

	public boolean isInherited(String key) {
		return this.copyVisualFrom != null && !this.keys.contains(key);
	}

	public FamilyParticle copy() {
		return new FamilyParticle(this.copyVisualFrom, this.visual.copy(), new LinkedHashSet<>(this.keys), this.basicHolder.copy(), null);
	}

	public void applyParent(@Nullable ParticleConfig parent) {
		if (parent != null) {
			this.visual.copyVisualFrom(parent, this.keys);
		}
	}

	public ParticleConfig resolve(@Nullable ParticleConfig parent) {
		ParticleConfig resolved = this.visual.copy();
		resolved.setHolders(new HashSet<>());
		resolved.setCopyVisualFrom(null);
		if (parent != null) {
			resolved.copyVisualFrom(parent.copy(), this.keys);
		}
		return resolved;
	}
}
