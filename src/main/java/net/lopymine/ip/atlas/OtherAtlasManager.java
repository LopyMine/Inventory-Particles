package net.lopymine.ip.atlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class OtherAtlasManager {

	private static final String ATLAS_PREFIX = "textures/atlas/";
	private static final String ATLAS_SUFFIX = ".png";

	public static TextureAtlasSprite getSprite(Identifier sprite, Identifier atlas, TextureAtlasSprite missingSprite) {
		try {
			TextureAtlas textureAtlas = getAtlas(atlas);
			return textureAtlas == null ? missingSprite : textureAtlas.getSprite(sprite);
		} catch (Exception e) {
			return missingSprite;
		}
	}

	@Nullable
	public static TextureAtlas getAtlas(Identifier atlas) {
		//? if >=1.21.9 {
		try {
			return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(atlas);
		} catch (Exception ignored) {
		}
		//?}

		Map<Identifier, AbstractTexture> textures = Minecraft.getInstance().getTextureManager().byPath;
		if (textures.get(atlas.withPrefix(ATLAS_PREFIX).withSuffix(ATLAS_SUFFIX)) instanceof TextureAtlas textureAtlas) {
			return textureAtlas;
		}
		return textures.get(atlas) instanceof TextureAtlas textureAtlas ? textureAtlas : null;
	}

	public static Map<Identifier, TextureAtlas> getRegisteredAtlases() {
		Map<Identifier, TextureAtlas> atlases = new TreeMap<>();
		for (Map.Entry<Identifier, AbstractTexture> entry : new ArrayList<>(Minecraft.getInstance().getTextureManager().byPath.entrySet())) {
			if (entry.getValue() instanceof TextureAtlas atlas) {
				atlases.put(toAtlasId(entry.getKey()), atlas);
			}
		}
		return atlases;
	}

	private static Identifier toAtlasId(Identifier location) {
		String path = location.getPath();
		if (!path.startsWith(ATLAS_PREFIX) || !path.endsWith(ATLAS_SUFFIX)) {
			return location;
		}
		return location.withPath(path.substring(ATLAS_PREFIX.length(), path.length() - ATLAS_SUFFIX.length()));
	}

}
