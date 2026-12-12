package net.lopymine.ip.utils;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class DynamicTextures {

	//? if >=26.4 {
	private static final Map<Identifier, Entry> TEXTURES = new HashMap<>();
	//?}

	public static void register(Identifier id, NativeImage image) {
		//? if >=26.4 {
		release(id);
		net.minecraft.client.renderer.texture.TextureResources resources = net.minecraft.client.renderer.texture.TextureResources.from2dImage(id::toString, image);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(resources));
		TEXTURES.put(id, new Entry(image, resources));
		//?} elif >=1.21.11 {
		/*Minecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(id::toString, image));
		*///?} else {
		/*Minecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(image));
		*///?}
	}

	@Nullable
	public static NativeImage getPixels(Identifier id) {
		//? if >=26.4 {
		Entry entry = TEXTURES.get(id);
		return entry == null ? null : entry.image();
		//?} else {
		/*return Minecraft.getInstance().getTextureManager().byPath.get(id) instanceof net.minecraft.client.renderer.texture.DynamicTexture texture ? texture.getPixels() : null;
		*///?}
	}

	public static void release(Identifier id) {
		Minecraft.getInstance().getTextureManager().release(id);
		//? if >=26.4 {
		Entry entry = TEXTURES.remove(id);
		if (entry != null) {
			entry.resources().close();
			entry.image().close();
		}
		//?}
	}

	//? if >=26.4 {
	private record Entry(NativeImage image, net.minecraft.client.renderer.texture.TextureResources resources) {
	}
	//?}
}
