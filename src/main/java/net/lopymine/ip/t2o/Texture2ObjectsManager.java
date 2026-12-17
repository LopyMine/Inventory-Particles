package net.lopymine.ip.t2o;

import java.io.InputStream;
import java.util.*;
import lombok.Setter;
import lombok.experimental.ExtensionMethod;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.InventoryParticlesConfig;
import net.lopymine.ip.extension.NativeImageExtension;
import net.lopymine.mossylib.loader.MossyLoader;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.server.packs.resources.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

@ExtensionMethod(NativeImageExtension.class)
public class Texture2ObjectsManager {

	@Setter
	@Nullable
	private static ResourceManager RESOURCE_MANAGER_OVERRIDE;

	public static ResourceManager getResourceManager() {
		ResourceManager override = RESOURCE_MANAGER_OVERRIDE;
		return override == null ? Minecraft.getInstance().getResourceManager() : override;
	}

	public static boolean hasTexture(Identifier id) {
		return getResourceManager().getResource(id).isPresent();
	}

	public static <T> List<T> readFromTexture(NativeImage image, Identifier id, String objectName, Texture2ObjectPixelFilter filter, Texture2Object<T> texture2Object) {
		try {
			List<T> list = new ArrayList<>();
			Texture2Object<Boolean> test = filter.getFilter();

			int width = image.getWidth();
			int height = image.getHeight();
			for (int x = 0; x < width; x++) {
				for (int y = 0; y < height; y++) {
					int color = image.getPixelArgb(x, y);
					if (Boolean.FALSE.equals(test.accept(x, y, width, height, color))) {
						continue;
					}
					T object = texture2Object.accept(x, y, width, height, color);
					if (object != null) {
						list.add(object);
					}
				}
			}

			return list;
		} catch (Exception e) {
			InventoryParticlesClient.LOGGER.error("Failed to create {} from texture \"{}\"! Reason:", objectName, id, e);
		}
		return List.of();
	}

	public static <T> List<T> readFromTexture(Identifier id, String objectName, Texture2ObjectPixelFilter filter, Texture2Object<T> texture2Object) {
		try {
			Optional<Resource> optional = getResourceManager().getResource(id);
			if (optional.isEmpty()) {
				if (InventoryParticlesConfig.getInstance().getMainConfig().isDebugModeEnabled() || MossyLoader.isDevelopmentEnvironment()) {
					InventoryParticlesClient.LOGGER.error("Failed to find texture from \"{}\" to create {} from texture!", id, objectName);
				}
				return List.of();
			}
			try (InputStream inputStream = optional.get().open(); NativeImage image = NativeImage.read(inputStream)) {
				return readFromTexture(image, id, objectName, filter, texture2Object);
			}
		} catch (Exception e) {
			InventoryParticlesClient.LOGGER.error("Failed to load texture \"{}\" to create {}! Reason:", id, objectName, e);
		}
		return List.of();
	}

}
