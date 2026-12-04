package net.lopymine.ip.family;

import com.google.gson.*;
import java.util.*;

public class LegacyFamilyConfigs {

	private static final Set<String> LEGACY_ROOT_KEYS = Set.of("keywords", "namespaces", "family_groups", "compatible");
	private static final Set<String> LEGACY_PARTICLE_KEYS = Set.of("id", "texture_generation_mode", "texture_extract_mode", "spawn_area_fallback", "spawn_count", "spawn_frequency", "speed_coefficient", "color", "nbt_conditions", "nbt_conditions_match");
	private static final List<String> HOLDER_KEYS = List.of("spawn_count", "spawn_frequency", "speed_coefficient", "color", "nbt_conditions_match", "nbt_conditions");

	public static boolean isLegacy(JsonElement json) {
		if (!(json instanceof JsonObject object)) {
			return false;
		}
		for (String key : LEGACY_ROOT_KEYS) {
			if (object.has(key)) {
				return true;
			}
		}
		if (object.has("tags") && !object.has("item_filters")) {
			return true;
		}
		if (!(object.get("particles") instanceof JsonArray particles)) {
			return false;
		}
		for (JsonElement particle : particles) {
			if (particle instanceof JsonPrimitive) {
				return true;
			}
			if (particle instanceof JsonObject particleObject) {
				for (String key : LEGACY_PARTICLE_KEYS) {
					if (particleObject.has(key)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public static JsonObject convert(JsonObject old) {
		JsonObject config = new JsonObject();
		config.add("priority", old.has("priority") ? old.get("priority") : new JsonPrimitive(1000));

		JsonObject filters = new JsonObject();
		addFilter(filters, "id_keywords", old.get("keywords"));
		addFilter(filters, "tags", old.get("tags"));
		addFilter(filters, "mods", old.get("namespaces"));
		config.add("item_filters", filters);

		JsonArray particles = new JsonArray();
		if (old.get("particles") instanceof JsonArray oldParticles) {
			for (JsonElement particle : oldParticles) {
				particles.add(convertParticle(particle));
			}
		}
		config.add("particles", particles);
		return config;
	}

	private static void addFilter(JsonObject filters, String key, JsonElement value) {
		if (value instanceof JsonArray array) {
			if (!array.isEmpty()) {
				filters.add(key, array);
			}
			return;
		}
		if (value instanceof JsonObject object) {
			JsonObject lists = new JsonObject();
			lists.add("whitelist", object.has("whitelist") ? object.get("whitelist") : new JsonArray());
			lists.add("blacklist", object.has("blacklist") ? object.get("blacklist") : new JsonArray());
			filters.add(key, lists);
		}
	}

	private static JsonObject convertParticle(JsonElement element) {
		JsonObject old = element instanceof JsonObject object ? object : new JsonObject();
		if (element instanceof JsonPrimitive primitive) {
			old.add("id", primitive);
		}

		JsonObject particle = new JsonObject();
		if (old.has("id")) {
			particle.add(FamilyParticle.COPY_VISUAL_FROM_KEY, old.get("id"));
		}

		JsonArray templates = old.get("textures") instanceof JsonArray array ? array : new JsonArray();
		JsonObject mode = old.get("texture_generation_mode") instanceof JsonObject object ? object : new JsonObject();
		boolean generates = !templates.isEmpty() && (isTrue(mode, "luminance") || isTrue(mode, "saturation") || isTrue(mode, "frequency"));
		if (generates) {
			JsonObject textures = new JsonObject();
			textures.addProperty("type", "generate_from_palette");
			textures.add("templates", templates);
			textures.add("palette_from", old.has("texture_extract_mode") ? old.get("texture_extract_mode") : new JsonPrimitive("item"));
			JsonObject matching = new JsonObject();
			matching.addProperty("luminance", isTrue(mode, "luminance"));
			matching.addProperty("saturation", isTrue(mode, "saturation"));
			matching.addProperty("frequency", isTrue(mode, "frequency"));
			textures.add("palette_matching", matching);
			particle.add("textures", textures);
		}

		JsonObject holder = new JsonObject();
		JsonElement fallback = old.get("spawn_area_fallback");
		boolean standardFallback = fallback == null || isStandard(fallback.getAsString());
		if (generates) {
			if (standardFallback) {
				holder.addProperty("spawn_area", "#auto");
			} else {
				JsonObject area = new JsonObject();
				area.addProperty("area", "#auto");
				area.add("fallback", fallback);
				holder.add("spawn_area", area);
			}
		} else {
			holder.add("spawn_area", standardFallback ? new JsonPrimitive("standard") : fallback);
		}
		for (String key : HOLDER_KEYS) {
			if (old.has(key)) {
				holder.add(key, old.get(key));
			}
		}
		particle.add(FamilyParticle.BASIC_HOLDER_KEY, holder);
		return particle;
	}

	private static boolean isTrue(JsonObject object, String key) {
		return object.get(key) instanceof JsonPrimitive primitive && primitive.isBoolean() && primitive.getAsBoolean();
	}

	private static boolean isStandard(String area) {
		return area.equals("standard") || area.equals("standard.png");
	}
}
