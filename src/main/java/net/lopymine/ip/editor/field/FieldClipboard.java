package net.lopymine.ip.editor.field;

import com.google.gson.*;
import com.mojang.serialization.*;
import java.lang.reflect.Field;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.particle.ParticleConfig;
import net.lopymine.ip.element.size.DynamicSizesWithInterpolation;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.mossylib.toast.MossyToasts;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class FieldClipboard {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String MARKER = InventoryParticles.MOD_ID + "_clipboard";

	public static boolean copyHovered(@Nullable FieldsPanelWidget panel, int mouseX, int mouseY) {
		GroupRowWidget group = panel == null ? null : panel.findHoveredGroup(mouseX, mouseY);
		Handler handler = group == null ? null : group.getClipboard();
		if (handler == null) {
			return false;
		}

		String text = handler.copy();
		if (text == null) {
			MossyToasts.show(InventoryParticles.text("editor.clipboard.cannot_copy"), getName(group));
			return true;
		}
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
		MossyToasts.show(InventoryParticles.text("editor.clipboard.copied"), getName(group));
		return true;
	}

	public static boolean pasteHovered(@Nullable FieldsPanelWidget panel, int mouseX, int mouseY) {
		GroupRowWidget group = panel == null ? null : panel.findHoveredGroup(mouseX, mouseY);
		Handler handler = group == null ? null : group.getClipboard();
		if (handler == null) {
			return false;
		}

		Component name = getName(group);
		Payload payload = read(Minecraft.getInstance().keyboardHandler.getClipboard());
		if (payload == null || !handler.paste(payload)) {
			MossyToasts.show(InventoryParticles.text("editor.clipboard.cannot_paste"), InventoryParticles.text("editor.clipboard.cannot_paste.message"));
			return true;
		}
		MossyToasts.show(InventoryParticles.text("editor.clipboard.pasted"), name);
		return true;
	}

	private static Component getName(GroupRowWidget group) {
		Component label = group.getMessage();
		GroupRowWidget parent = group.getGroup();
		if (parent != null && label.getString().startsWith("[")) {
			return Component.empty().append(parent.getMessage()).append(" ").append(label);
		}
		return label;
	}

	public static boolean isSupported(@Nullable Class<?> type) {
		return type != null && getCodec(type) != null;
	}

	@Nullable
	public static JsonElement encode(Class<?> type, @Nullable Object value) {
		Codec<Object> codec = getCodec(type);
		if (codec == null || value == null) {
			return null;
		}
		try {
			return codec.encodeStart(JsonOps.INSTANCE, value).result().orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	@Nullable
	public static Object decode(Class<?> type, JsonElement json) {
		Codec<Object> codec = getCodec(type);
		if (codec == null) {
			return null;
		}
		try {
			Object value = codec.parse(JsonOps.INSTANCE, json).result().orElse(null);
			return type.isInstance(value) ? value : null;
		} catch (Exception e) {
			return null;
		}
	}

	public static String write(Class<?> type, boolean list, JsonElement value) {
		JsonObject info = new JsonObject();
		info.addProperty("type", type.getName());
		info.addProperty("list", list);

		JsonObject root = new JsonObject();
		root.add(MARKER, info);
		root.add("value", value);
		return GSON.toJson(root);
	}

	@Nullable
	public static Payload read(@Nullable String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		try {
			JsonElement element = JsonParser.parseString(text);
			if (!(element instanceof JsonObject root) || !(root.get(MARKER) instanceof JsonObject info) || !root.has("value")) {
				return null;
			}
			return new Payload(info.get("type").getAsString(), info.get("list").getAsBoolean(), root.get("value"));
		} catch (Exception e) {
			return null;
		}
	}

	@Nullable
	@SuppressWarnings("unchecked")
	private static Codec<Object> getCodec(Class<?> type) {
		if (ITexture.class.isAssignableFrom(type)) {
			return (Codec<Object>) (Codec<?>) ParticleConfig.ADVANCED_TEXTURES_CODEC;
		}
		if (DynamicSizesWithInterpolation.class.isAssignableFrom(type)) {
			return (Codec<Object>) (Codec<?>) ParticleConfig.DYNAMIC_PARTICLE_SIZE_CODEC;
		}
		if (type == String.class) {
			return (Codec<Object>) (Codec<?>) Codec.STRING;
		}
		for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
			try {
				Field field = current.getDeclaredField("CODEC");
				field.setAccessible(true);
				return field.get(null) instanceof Codec<?> codec ? (Codec<Object>) codec : null;
			} catch (ReflectiveOperationException ignored) {
			}
		}
		return null;
	}

	public record Payload(String type, boolean list, JsonElement value) {

		public boolean is(Class<?> type) {
			return this.type.equals(type.getName());
		}
	}

	public interface Handler {

		@Nullable
		String copy();

		boolean paste(Payload payload);

	}
}
