package net.lopymine.ip.family;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.*;
import lombok.experimental.ExtensionMethod;
import net.lopymine.ip.atlas.InventoryParticlesAtlasManager;
import net.lopymine.ip.element.mod.spawner.SpawnAreaMask;
import net.lopymine.ip.element.texture.*;
import net.lopymine.ip.extension.NativeImageExtension;
import net.lopymine.ip.mixin.SpriteContentsAccessor;
import net.lopymine.ip.t2o.Texture2ObjectsManager;
import net.lopymine.ip.utils.ArgbUtils2;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

@ExtensionMethod(NativeImageExtension.class)
public class FamilySpawnAreas {

	public static SpawnAreaMask read(NativeImage image, Identifier id, List<Integer> colors) {
		int maxDistance = 70;
		SpawnAreaMask.Builder builder = new SpawnAreaMask.Builder();
		Texture2ObjectsManager.readFromTexture(
				image,
				id,
				"family config spawn area",
				() -> (x, y, imageWidth, imageHeight, color) -> {
					if (ArgbUtils2.getAlpha(color) == 0) {
						return false;
					}
					if (colors.isEmpty()) {
						return true;
					}
					for (Integer c : colors) {
						if (ArgbUtils2.colorDistanceSquared(c, color) <= maxDistance * maxDistance) {
							return true;
						}
					}
					return false;
				},
				(x, y, width, height, color) -> {
					builder.add(x, y, width, height);
					return null;
				}
		);
		return builder.build();
	}

	public static List<Integer> getAverageColors(List<ITexture> textures) {
		List<Integer> colors = new ArrayList<>();
		for (ITexture texture : textures) {
			NativeImage image = getImage(texture);
			if (image == null) {
				continue;
			}
			Integer color = getAverageColor(image);
			if (color != null) {
				colors.add(color);
			}
		}
		return colors;
	}

	@Nullable
	private static NativeImage getImage(ITexture texture) {
		if (!(texture instanceof AtlasTexture atlasTexture)) {
			return null;
		}
		TextureAtlasSprite sprite = InventoryParticlesAtlasManager.getInstance().getSprite(atlasTexture.getSprite(), atlasTexture.getAtlas());
		return sprite == null ? null : ((SpriteContentsAccessor) sprite.contents()).getOriginalImage();
	}

	@Nullable
	private static Integer getAverageColor(NativeImage image) {
		long red = 0;
		long green = 0;
		long blue = 0;
		int count = 0;
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				int color = image.getPixelArgb(x, y);
				if (ArgbUtils2.getAlpha(color) == 0) {
					continue;
				}
				red += ArgbUtils2.getRed(color);
				green += ArgbUtils2.getGreen(color);
				blue += ArgbUtils2.getBlue(color);
				count++;
			}
		}
		if (count == 0) {
			return null;
		}
		return ArgbUtils2.getArgb(255, (int) (red / count), (int) (green / count), (int) (blue / count));
	}
}
