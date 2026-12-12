package net.lopymine.ip.family.generation;

//? if >=26.2 {

import com.mojang.blaze3d.*;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.*;
import com.mojang.blaze3d.platform.Lighting.Entry;
import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.Math;
import java.util.*;
import net.lopymine.ip.family.utils.FamilySafeRenderExecutor;
//? if >=26.3 {
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.*;
//?} else {
/*import com.mojang.blaze3d.textures.*;
*///?}
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import net.lopymine.ip.utils.iac.*;
import net.lopymine.ip.utils.iac.RenderedFluidImage.ColorGetter;
import net.lopymine.ip.utils.mixin.InventoryParticlesImageConsumer;
import net.minecraft.client.*;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.*;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.*;

public class ItemRendering {

	public static final int MAX_ATLAS_SIZE = 1024;

	@Nullable
	private static Projection GUI_PROJECTION;
	@Nullable
	private static ProjectionMatrixBuffer GUI_PROJECTION_MATRIX_BUFFER;
	@Nullable
	public static volatile TextureTarget TARGET;

	public static int getMaxAtlasCells(int cellSize) {
		return MAX_ATLAS_SIZE / cellSize;
	}

	public static int getMaxItemsPerAtlas(int cellSize) {
		int cells = getMaxAtlasCells(cellSize);
		return cells * cells;
	}

	public static void renderFluidsIntoImages(List<BucketItem> bucketItems, Consumer<List<RenderedFluidImage>> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			FluidStateModelSet set = Minecraft.getInstance().getModelManager().getFluidStateModelSet();

			List<RenderedFluidImage> images = new ArrayList<>();
			for (BucketItem bucketItem : bucketItems) {
				images.add(ItemRendering.createFluidImage(set, bucketItem));
			}

			consumer.accept(images);
		});
	}

	@Nullable
	private static RenderedFluidImage createFluidImage(FluidStateModelSet set, BucketItem bucketItem) {
		FluidModel model = set.get(bucketItem.getContent().defaultFluidState());
		TextureAtlasSprite sprite = model.stillMaterial().sprite();

		if (sprite.contents().name().getPath().equals("missingno")) {
			return null;
		}

		NativeImage originalImage = sprite.contents().originalImage;
		int d = Math.min(originalImage.getWidth(), originalImage.getHeight());
		NativeImage nativeImage = new NativeImage(d, d, true);
		originalImage.copyRect(nativeImage, 0, 0, 0, 0, d, d, false, false);

		return new RenderedFluidImage(nativeImage, new ColorGetter() {

			@Nullable
			private final BlockTintSource source = model.tintSource();

			@Override
			public int getFallback(BlockState state) {
				if (this.source == null) {
					return -1;
				}
				return this.source.color(state);
			}

			@Override
			public int getWorld(BlockState state, ClientLevel level, BlockPos pos) {
				if (this.source == null) {
					return -1;
				}
				return this.source.colorInWorld(state, level, pos);
			}
		});
	}

	public static void renderItemsIntoAtlas(List<ItemStack> itemStacks, int columns, int rows, int cellSize, Consumer<NativeImage> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			RenderData data = ItemRendering.getOrCreateTarget(columns * cellSize, rows * cellSize);

			if (!ItemRendering.renderStacksToTarget(data, itemStacks, columns, cellSize)) {
				consumer.accept(null);
				return;
			}

			InventoryParticlesImageConsumer specialConsumer = consumer::accept;
			Screenshot.takeScreenshot(data.target, specialConsumer);
		});
	}

	private static boolean renderStacksToTarget(RenderData data, List<ItemStack> itemStacks, int columns, int cellSize) {
		TextureTarget target = data.target;
		Projection projection = data.projection;
		ProjectionMatrixBuffer buffer = data.buffer;

		GpuTextureView colorView = target.getColorTextureView();
		GpuTextureView depthView = target.getDepthTextureView();
		GpuTexture colorTexture = target.getColorTexture();
		GpuTexture depthTexture = target.getDepthTexture();

		if (colorTexture == null || colorView == null || depthTexture == null || depthView == null) {
			return false;
		}

		//? if <26.3 {
		/*var oldOutputColor = RenderSystem.outputColorTextureOverride;
		var oldOutputDepth = RenderSystem.outputDepthTextureOverride;
		*///?}
		var oldModelViewMatrix = RenderSystem.getModelViewStack();
		RenderSystem.backupProjectionMatrix();

		float clearDepth = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 0.0F : -1.0F;
		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
				colorTexture, new Vector4f(0F, 0F, 0F, 0F),
				depthTexture, clearDepth
		);
		projection.setupOrtho(-5000.0F, 5000.0F, target.width / 2F, target.height / 2F, true);
		RenderSystem.setProjectionMatrix(
				buffer.getBuffer(projection),
				ProjectionType.ORTHOGRAPHIC
		);

		//? if <26.3 {
		/*RenderSystem.outputColorTextureOverride = colorView;
		RenderSystem.outputDepthTextureOverride = depthView;
		*///?}
		RenderSystem.getModelViewStack().identity();

		ItemRendering.renderItemStacks(itemStacks, columns, cellSize, target.height/*? if >=26.3 {*/, colorView, depthView/*?}*/);

		//? if <26.4 {
		/*RenderSystem.disableScissorForRenderTypeDraws();
		*///?}
		RenderSystem.getModelViewStack().set(oldModelViewMatrix);
		//? if <26.3 {
		/*RenderSystem.outputColorTextureOverride = oldOutputColor;
		RenderSystem.outputDepthTextureOverride = oldOutputDepth;
		*///?}
		RenderSystem.restoreProjectionMatrix();
		return true;
	}

	private static void renderItemStacks(List<ItemStack> itemStacks, int columns, int cellSize, int targetHeight/*? if >=26.3 {*/, GpuTextureView colorView, GpuTextureView depthView/*?}*/) {
		Minecraft minecraft = Minecraft.getInstance();
		FeatureRenderDispatcher dispatcher = minecraft.gameRenderer.featureRenderDispatcher();
		minecraft.gameRenderer.lighting().setupFor(Entry.ITEMS_FLAT);

		SubmitNodeStorage storage = new SubmitNodeStorage();
		float cellUnits = cellSize / 2F;
		PoseStack poseStack = new PoseStack();

		for (int i = 0; i < itemStacks.size(); i++) {
			ItemStack itemStack = itemStacks.get(i);
			if (itemStack == null || itemStack.isEmpty()) {
				continue;
			}

			TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();
			minecraft.getItemModelResolver().updateForTopItem(
					renderState,
					itemStack,
					ItemDisplayContext.GUI,
					null,
					null,
					0
			);

			int column = i % columns;
			int row    = i / columns;

			int left   = column * cellSize;
			int bottom = row * cellSize + cellSize;

			poseStack.pushPose();
			poseStack.translate(
					column * cellUnits + cellUnits / 2F,
					row * cellUnits + cellUnits / 2F,
					cellUnits / 2F
			);
			poseStack.scale(cellUnits, -cellUnits, cellUnits);

			//? if <26.4 {
			/*RenderSystem.enableScissorForRenderTypeDraws(left, targetHeight - bottom, cellSize, cellSize);
			*///?}

			renderState.submit(poseStack, storage, 15728880, OverlayTexture.NO_OVERLAY, 0);
			//? if >=26.4 {
			try (
					FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(storage);
					RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Inventory Particles Item Renderer", RenderPassLayouts.COLOR_DEPTH, colorView, Optional.empty(), depthView, OptionalDouble.empty(), new RenderPass.RenderArea(left, targetHeight - bottom, cellSize, cellSize))
			) {
				RenderSystem.bindDefaultUniforms(renderPass);
				FeatureRenderDispatcher.renderAllFeatures(renderPass, frame);
			}
			//?} elif >=26.3 {
			/*try (
					FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(storage);
					RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Inventory Particles Item Renderer", colorView, Optional.empty(), depthView, OptionalDouble.empty())
			) {
				RenderSystem.bindDefaultUniforms(renderPass);
				FeatureRenderDispatcher.renderAllFeatures(renderPass, frame);
			}
			*///?} else {
			/*dispatcher.renderAllFeatures(storage);
			*///?}

			poseStack.popPose();
		}
	}

	@NotNull
	private static RenderData getOrCreateTarget(int width, int height) {
		TextureTarget target = TARGET;
		if (target == null) {
			target = TARGET = new TextureTarget("Inventory Particles Block Renderer Target", width, height, /*? if >=26.3 {*/GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT/*?} else {*//*true, GpuFormat.RGBA8_UNORM*//*?}*/);
		} else if (target.width != width || target.height != height) {
			target.resize(width, height);
		}

		Projection projection = GUI_PROJECTION;
		if (projection == null) {
			projection = GUI_PROJECTION = new Projection();
		}

		ProjectionMatrixBuffer buffer = GUI_PROJECTION_MATRIX_BUFFER;
		if (buffer == null) {
			buffer = GUI_PROJECTION_MATRIX_BUFFER = new ProjectionMatrixBuffer("gui");
		}

		return new RenderData(target, projection, buffer);
	}

	private record RenderData(TextureTarget target, Projection projection, ProjectionMatrixBuffer buffer) {

	}
}
//?} elif >=26.1 {

/*import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.*;
import com.mojang.blaze3d.platform.Lighting.Entry;
import com.mojang.blaze3d.systems.RenderSystem;
import net.lopymine.ip.family.utils.FamilySafeRenderExecutor;
import com.mojang.blaze3d.textures.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.utils.iac.*;
import net.lopymine.ip.utils.iac.RenderedFluidImage.ColorGetter;
import net.lopymine.ip.utils.mixin.InventoryParticlesImageConsumer;
import net.minecraft.client.*;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.block.*;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public class ItemRendering {

	public static final int MAX_ATLAS_SIZE = 1024;

	@Nullable
	private static Projection GUI_PROJECTION;
	@Nullable
	private static ProjectionMatrixBuffer GUI_PROJECTION_MATRIX_BUFFER;
	@Nullable
	public static volatile TextureTarget TARGET;

	public static int getMaxAtlasCells(int cellSize) {
		return MAX_ATLAS_SIZE / cellSize;
	}

	public static int getMaxItemsPerAtlas(int cellSize) {
		int cells = getMaxAtlasCells(cellSize);
		return cells * cells;
	}

	public static void renderFluidsIntoImages(List<BucketItem> bucketItems, Consumer<List<RenderedFluidImage>> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			FluidStateModelSet set = Minecraft.getInstance().getModelManager().getFluidStateModelSet();

			List<RenderedFluidImage> images = new ArrayList<>();
			for (BucketItem bucketItem : bucketItems) {
				images.add(ItemRendering.createFluidImage(set, bucketItem));
			}

			consumer.accept(images);
		});
	}

	@Nullable
	private static RenderedFluidImage createFluidImage(FluidStateModelSet set, BucketItem bucketItem) {
		FluidModel model = set.get(bucketItem.getContent().defaultFluidState());
		TextureAtlasSprite sprite = model.stillMaterial().sprite();

		if (sprite.contents().name().getPath().equals("missingno")) {
			return null;
		}

		NativeImage originalImage = sprite.contents().originalImage;
		int d = Math.min(originalImage.getWidth(), originalImage.getHeight());
		NativeImage nativeImage = new NativeImage(d, d, true);
		originalImage.copyRect(nativeImage, 0, 0, 0, 0, d, d, false, false);

		return new RenderedFluidImage(nativeImage, new ColorGetter() {

			@Nullable
			private final BlockTintSource source = model.tintSource();

			@Override
			public int getFallback(BlockState state) {
				if (this.source == null) {
					return -1;
				}
				return this.source.color(state);
			}

			@Override
			public int getWorld(BlockState state, ClientLevel level, BlockPos pos) {
				if (this.source == null) {
					return -1;
				}
				return this.source.colorInWorld(state, level, pos);
			}
		});
	}

	public static void renderItemsIntoAtlas(List<ItemStack> itemStacks, int columns, int rows, int cellSize, Consumer<NativeImage> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			RenderData data = ItemRendering.getOrCreateTarget(columns * cellSize, rows * cellSize);

			if (!ItemRendering.renderStacksToTarget(data, itemStacks, columns, cellSize)) {
				consumer.accept(null);
				return;
			}

			InventoryParticlesImageConsumer specialConsumer = consumer::accept;
			Screenshot.takeScreenshot(data.target, specialConsumer);
		});
	}

	private static boolean renderStacksToTarget(RenderData data, List<ItemStack> itemStacks, int columns, int cellSize) {
		TextureTarget target = data.target;
		Projection projection = data.projection;
		ProjectionMatrixBuffer buffer = data.buffer;

		GpuTextureView colorView = target.getColorTextureView();
		GpuTextureView depthView = target.getDepthTextureView();
		GpuTexture colorTexture = target.getColorTexture();
		GpuTexture depthTexture = target.getDepthTexture();

		if (colorTexture == null || colorView == null || depthTexture == null || depthView == null) {
			return false;
		}


		var oldOutputColor = RenderSystem.outputColorTextureOverride;
		var oldOutputDepth = RenderSystem.outputDepthTextureOverride;
		var oldModelViewMatrix = RenderSystem.getModelViewStack();
		RenderSystem.backupProjectionMatrix();

		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
				colorTexture, 0x00000000,
				depthTexture, 1.0F
		);
		projection.setupOrtho(-5000.0F, 5000.0F, target.width / 2F, target.height / 2F, true);
		RenderSystem.setProjectionMatrix(
				buffer.getBuffer(projection),
				ProjectionType.ORTHOGRAPHIC
		);

		RenderSystem.outputColorTextureOverride = colorView;
		RenderSystem.outputDepthTextureOverride = depthView;
		RenderSystem.getModelViewStack().identity();

		ItemRendering.renderItemStacks(itemStacks, columns, cellSize, target.height);

		RenderSystem.disableScissorForRenderTypeDraws();
		RenderSystem.getModelViewStack().set(oldModelViewMatrix);
		RenderSystem.outputColorTextureOverride = oldOutputColor;
		RenderSystem.outputDepthTextureOverride = oldOutputDepth;
		RenderSystem.restoreProjectionMatrix();
		return true;
	}

	private static void renderItemStacks(List<ItemStack> itemStacks, int columns, int cellSize, int targetHeight) {
		Minecraft minecraft = Minecraft.getInstance();
		FeatureRenderDispatcher dispatcher = minecraft.gameRenderer.getFeatureRenderDispatcher();
		BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
		minecraft.gameRenderer.getLighting().setupFor(Entry.ITEMS_FLAT);

		float cellUnits = cellSize / 2F;
		PoseStack poseStack = new PoseStack();

		for (int i = 0; i < itemStacks.size(); i++) {
			ItemStack itemStack = itemStacks.get(i);
			if (itemStack == null || itemStack.isEmpty()) {
				continue;
			}

			TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();
			minecraft.getItemModelResolver().updateForTopItem(
					renderState,
					itemStack,
					ItemDisplayContext.GUI,
					null,
					null,
					0
			);

			int column = i % columns;
			int row    = i / columns;

			int left   = column * cellSize;
			int bottom = row * cellSize + cellSize;

			poseStack.pushPose();
			poseStack.translate(
					column * cellUnits + cellUnits / 2F,
					row * cellUnits + cellUnits / 2F,
					cellUnits / 2F
			);
			poseStack.scale(cellUnits, -cellUnits, cellUnits);

			RenderSystem.enableScissorForRenderTypeDraws(left, targetHeight - bottom, cellSize, cellSize);

			renderState.submit(poseStack, dispatcher.getSubmitNodeStorage(), 15728880, OverlayTexture.NO_OVERLAY, 0);
			dispatcher.renderAllFeatures();
			bufferSource.endBatch();

			poseStack.popPose();
		}

		dispatcher.endFrame();
	}

	@NotNull
	private static RenderData getOrCreateTarget(int width, int height) {
		TextureTarget target = TARGET;
		if (target == null) {
			target = TARGET = new TextureTarget("Inventory Particles Block Renderer Target", width, height, true);
		} else if (target.width != width || target.height != height) {
			target.resize(width, height);
		}

		Projection projection = GUI_PROJECTION;
		if (projection == null) {
			projection = GUI_PROJECTION = new Projection();
		}

		ProjectionMatrixBuffer buffer = GUI_PROJECTION_MATRIX_BUFFER;
		if (buffer == null) {
			buffer = GUI_PROJECTION_MATRIX_BUFFER = new ProjectionMatrixBuffer("gui");
		}

		return new RenderData(target, projection, buffer);
	}

	private record RenderData(TextureTarget target, Projection projection, ProjectionMatrixBuffer buffer) {

	}
}
*///?} elif >=1.21.10 {

/*import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.*;
import com.mojang.blaze3d.platform.Lighting.Entry;
import com.mojang.blaze3d.systems.RenderSystem;
import net.lopymine.ip.family.utils.FamilySafeRenderExecutor;
import com.mojang.blaze3d.textures.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.utils.iac.*;
import net.lopymine.ip.utils.iac.RenderedFluidImage.ColorGetter;
import net.lopymine.ip.utils.mixin.InventoryParticlesImageConsumer;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.CachedOrthoProjectionMatrixBuffer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.block.*;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

//? if fabric {
import net.fabricmc.fabric.api.client.render.fluid.v1.*;
//?} else {
/^import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
^///?}

public class ItemRendering {

	public static final int MAX_ATLAS_SIZE = 1024;

	@Nullable
	private static CachedOrthoProjectionMatrixBuffer BUFFER;
	@Nullable
	public static volatile TextureTarget TARGET;

	public static int getMaxAtlasCells(int cellSize) {
		return MAX_ATLAS_SIZE / cellSize;
	}

	public static int getMaxItemsPerAtlas(int cellSize) {
		int cells = getMaxAtlasCells(cellSize);
		return cells * cells;
	}

	public static void renderFluidsIntoImages(List<BucketItem> bucketItems, Consumer<List<RenderedFluidImage>> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			List<RenderedFluidImage> images = new ArrayList<>();
			for (BucketItem bucketItem : bucketItems) {
				images.add(ItemRendering.createFluidImage(bucketItem));
			}

			consumer.accept(images);
		});
	}

	@Nullable
	private static RenderedFluidImage createFluidImage(BucketItem bucketItem) {
		FluidState fluidState = bucketItem.getContent().defaultFluidState();
		//? if fabric {
		FluidRenderHandler handler = FluidRenderHandlerRegistry.INSTANCE.get(bucketItem.getContent());
		if (handler == null) {
			return null;
		}

		TextureAtlasSprite[] fluidSprites = handler.getFluidSprites(null, null, fluidState);
		TextureAtlasSprite sprite = fluidSprites[0];

		if (sprite.contents().name().getPath().equals("missingno")) {
			return null;
		}

		NativeImage originalImage = sprite.contents().originalImage;
		int d = Math.min(originalImage.getWidth(), originalImage.getHeight());
		NativeImage nativeImage = new NativeImage(d, d, true);
		originalImage.copyRect(nativeImage, 0, 0, 0, 0, d, d, false, false);

		return new RenderedFluidImage(nativeImage, new ColorGetter() {
			@Override
			public int getFallback(BlockState state) {
				return handler.getFluidColor(null, null, fluidState);
			}

			@Override
			public int getWorld(BlockState state, ClientLevel level, BlockPos pos) {
				return handler.getFluidColor(level, pos, fluidState);
			}
		});
		//?} else {

		/^IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluidState);
		TextureAtlas atlas;
		try {
			atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		Identifier stillTexture = extensions.getStillTexture();
		if (stillTexture == null) { // can be null!! Ignore warning
			return null;
		}

		TextureAtlasSprite sprite = atlas.getTextures().get(stillTexture);
		if (sprite == null) {
			return null;
		}

		NativeImage originalImage = sprite.contents().getOriginalImage();
		int d = Math.min(originalImage.getWidth(), originalImage.getHeight());
		NativeImage nativeImage = new NativeImage(d, d, true);
		originalImage.copyRect(nativeImage, 0, 0, 0, 0, d, d, false, false);

		return new RenderedFluidImage(nativeImage, new ColorGetter() {
			@Override
			public int getFallback(BlockState state) {
				return extensions.getTintColor();
			}

			@Override
			public int getWorld(BlockState state, ClientLevel level, BlockPos pos) {
				return extensions.getTintColor(fluidState, level, pos);
			}
		});
		^///?}
	}

	public static void renderItemsIntoAtlas(List<ItemStack> itemStacks, int columns, int rows, int cellSize, Consumer<NativeImage> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			RenderData data = ItemRendering.getOrCreateTarget(columns * cellSize, rows * cellSize);

			if (!ItemRendering.renderStacksToTarget(data, itemStacks, columns, cellSize)) {
				consumer.accept(null);
				return;
			}

			InventoryParticlesImageConsumer specialConsumer = consumer::accept;
			Screenshot.takeScreenshot(data.target, specialConsumer);
		});
	}

	private static boolean renderStacksToTarget(RenderData data, List<ItemStack> itemStacks, int columns, int cellSize) {
		TextureTarget target = data.target;
		CachedOrthoProjectionMatrixBuffer buffer = data.buffer;

		GpuTextureView colorView = target.getColorTextureView();
		GpuTextureView depthView = target.getDepthTextureView();
		GpuTexture colorTexture = target.getColorTexture();
		GpuTexture depthTexture = target.getDepthTexture();

		if (colorTexture == null || colorView == null || depthTexture == null || depthView == null) {
			return false;
		}

		var oldOutputColor = RenderSystem.outputColorTextureOverride;
		var oldOutputDepth = RenderSystem.outputDepthTextureOverride;
		var oldModelViewMatrix = RenderSystem.getModelViewStack();
		RenderSystem.backupProjectionMatrix();

		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
				colorTexture, 0x00000000,
				depthTexture, 1.0F
		);
		RenderSystem.setProjectionMatrix(
				buffer.getBuffer(target.width / 2F, target.height / 2F),
				ProjectionType.ORTHOGRAPHIC
		);

		RenderSystem.outputColorTextureOverride = colorView;
		RenderSystem.outputDepthTextureOverride = depthView;
		RenderSystem.getModelViewStack().identity();

		ItemRendering.renderItemStacks(itemStacks, columns, cellSize, target.height);

		RenderSystem.disableScissorForRenderTypeDraws();
		RenderSystem.getModelViewStack().set(oldModelViewMatrix);
		RenderSystem.outputColorTextureOverride = oldOutputColor;
		RenderSystem.outputDepthTextureOverride = oldOutputDepth;
		RenderSystem.restoreProjectionMatrix();
		return true;
	}

	private static void renderItemStacks(List<ItemStack> itemStacks, int columns, int cellSize, int targetHeight) {
		Minecraft minecraft = Minecraft.getInstance();
		FeatureRenderDispatcher dispatcher = minecraft.gameRenderer.getFeatureRenderDispatcher();
		BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
		minecraft.gameRenderer.getLighting().setupFor(Entry.ITEMS_FLAT);

		float cellUnits = cellSize / 2F;
		PoseStack poseStack = new PoseStack();

		for (int i = 0; i < itemStacks.size(); i++) {
			ItemStack itemStack = itemStacks.get(i);
			if (itemStack == null || itemStack.isEmpty()) {
				continue;
			}

			TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();
			minecraft.getItemModelResolver().updateForTopItem(
					renderState,
					itemStack,
					ItemDisplayContext.GUI,
					null,
					null,
					0
			);

			int column = i % columns;
			int row    = i / columns;

			int left   = column * cellSize;
			int bottom = row * cellSize + cellSize;

			poseStack.pushPose();
			poseStack.translate(
					column * cellUnits + cellUnits / 2F,
					row * cellUnits + cellUnits / 2F,
					cellUnits / 2F
			);
			poseStack.scale(cellUnits, -cellUnits, cellUnits);

			RenderSystem.enableScissorForRenderTypeDraws(left, targetHeight - bottom, cellSize, cellSize);

			renderState.submit(poseStack, dispatcher.getSubmitNodeStorage(), 15728880, OverlayTexture.NO_OVERLAY, 0);
			dispatcher.renderAllFeatures();
			bufferSource.endBatch();

			poseStack.popPose();
		}

		dispatcher.endFrame();
	}

	@NotNull
	private static RenderData getOrCreateTarget(int width, int height) {
		TextureTarget target = TARGET;
		if (target == null) {
			target = TARGET = new TextureTarget("Inventory Particles Block Renderer Target", width, height, true);
		} else if (target.width != width || target.height != height) {
			target.resize(width, height);
		}

		CachedOrthoProjectionMatrixBuffer buffer = BUFFER;
		if (buffer == null) {
			buffer = BUFFER = new CachedOrthoProjectionMatrixBuffer(
					"item_rendering_inventory_particles",
					-5000.0F,
					5000.0F,
					true
			);
		}

		return new RenderData(target, buffer);
	}

	private record RenderData(TextureTarget target, CachedOrthoProjectionMatrixBuffer buffer) {}
}
*///?} else {
/*import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.lopymine.ip.family.utils.FamilySafeRenderExecutor;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.utils.iac.*;
import net.lopymine.ip.utils.iac.RenderedFluidImage.ColorGetter;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

//? if fabric {

import net.fabricmc.fabric.api.client.render.fluid.v1.*;

//?} elif neoforge {

/^import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.textures.FluidSpriteCache;

^///?} else {
/^import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

^///?}

public class ItemRendering {

	public static boolean SWAP_TARGET = false;

	public static final int MAX_ATLAS_SIZE = 1024;

	@Nullable
	public static volatile TextureTarget TARGET;

	public static int getMaxAtlasCells(int cellSize) {
		return MAX_ATLAS_SIZE / cellSize;
	}

	public static int getMaxItemsPerAtlas(int cellSize) {
		int cells = getMaxAtlasCells(cellSize);
		return cells * cells;
	}

	public static void renderFluidsIntoImages(List<BucketItem> bucketItems, Consumer<List<RenderedFluidImage>> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			List<RenderedFluidImage> images = new ArrayList<>();
			for (BucketItem bucketItem : bucketItems) {
				images.add(ItemRendering.createFluidImage(bucketItem));
			}

			consumer.accept(images);
		});
	}

	@SuppressWarnings("deprecation")
	@Nullable
	private static RenderedFluidImage createFluidImage(BucketItem bucketItem) {
		//? if fabric || neoforge {
		Fluid content = bucketItem.content;
		//?} elif forge {
		/^Fluid content = bucketItem.getFluid();
		 ^///?}

		FluidState fluidState = content.defaultFluidState();
		//? if fabric {
		FluidRenderHandler handler = FluidRenderHandlerRegistry.INSTANCE.get(content);
		if (handler == null) {
			return null;
		}

		TextureAtlasSprite[] fluidSprites = handler.getFluidSprites(null, null, fluidState);

		TextureAtlasSprite sprite = fluidSprites[0];

		if (sprite.contents().name().getPath().equals("missingno")) {
			return null;
		}

		NativeImage originalImage = sprite.contents().originalImage;
		int d = Math.min(originalImage.getWidth(), originalImage.getHeight());
		NativeImage nativeImage = new NativeImage(d, d, true);
		originalImage.copyRect(nativeImage, 0, 0, 0, 0, d, d, false, false);

		return new RenderedFluidImage(nativeImage, new ColorGetter() {
			@Override
			public int getFallback(BlockState state) {
				return handler.getFluidColor(null, null, fluidState);
			}

			@Override
			public int getWorld(BlockState state, ClientLevel level, BlockPos pos) {
				return handler.getFluidColor(level, pos, fluidState);
			}
		});
		//?} else {
		/^IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluidState);
		TextureAtlas atlas;
		try {
			atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}

		Identifier stillTexture = extensions.getStillTexture();
		if (stillTexture == null) { // can be null!! Ignore warning
			return null;
		}

		//? if neoforge {
		/^¹TextureAtlasSprite sprite = atlas.getTextures().get(stillTexture);
		¹^///?} else {
		TextureAtlasSprite sprite = atlas.getSprite(stillTexture);
		//?}
		if (sprite == null) { // can be null!! Ignore warning
			return null;
		}

		NativeImage originalImage = sprite.contents().getOriginalImage();
		int d = Math.min(originalImage.getWidth(), originalImage.getHeight());
		NativeImage nativeImage = new NativeImage(d, d, true);
		originalImage.copyRect(nativeImage, 0, 0, 0, 0, d, d, false, false);

		return new RenderedFluidImage(nativeImage, new ColorGetter() {
			@Override
			public int getFallback(BlockState state) {
				return extensions.getTintColor();
			}

			@Override
			public int getWorld(BlockState state, ClientLevel level, BlockPos pos) {
				return extensions.getTintColor(fluidState, level, pos);
			}
		});
		^///?}
	}

	public static void renderItemsIntoAtlas(List<ItemStack> itemStacks, int columns, int rows, int cellSize, Consumer<NativeImage> consumer) {
		FamilySafeRenderExecutor.submit(() -> {
			RenderData data = ItemRendering.getOrCreateTarget(columns * cellSize, rows * cellSize);
			ItemRendering.renderStacksToTarget(data, itemStacks, columns, cellSize);

			TextureTarget target = data.target;
			NativeImage nativeImage = new NativeImage(target.width, target.height, false);
			RenderSystem.bindTexture(target.getColorTextureId());
			nativeImage.downloadTexture(0, false);
			nativeImage.flipY();

			consumer.accept(nativeImage);
		});
	}

	private static void renderStacksToTarget(RenderData data, List<ItemStack> itemStacks, int columns, int cellSize) {
		TextureTarget target = data.target;

		//? if >=1.21.1 {
		var oldModelViewMatrix = RenderSystem.getModelViewStack();
		//?} else {
		/^PoseStack oldMatrix = new PoseStack();
		copyFrom(oldMatrix, RenderSystem.getModelViewStack());
		^///?}
		RenderSystem.backupProjectionMatrix();

		target.bindWrite(true);
		GlStateManager._clearColor(0.0F, 0.0F, 0.0F, 0.0F);
		int a = 16384;
		GlStateManager._clearDepth(1.0);
		a |= 256;
		GlStateManager._clear(a, Minecraft.ON_OSX);

		Matrix4f matrix4f = (new Matrix4f()).setOrtho(0.0F, target.width / 2F, target.height / 2F, 0.0F, -5000F, 5000F);
		RenderSystem.setProjectionMatrix(matrix4f, VertexSorting.ORTHOGRAPHIC_Z);
		//? if >=1.21.1 {
		RenderSystem.getModelViewStack().identity();
		//?} else {
		/^RenderSystem.getModelViewStack().setIdentity();
		 ^///?}

		ItemRendering.renderItemStacks(itemStacks, columns, cellSize, target);

		//? if >=1.21.1 {
		RenderSystem.getModelViewStack().set(oldModelViewMatrix);
		 //?} else {
		/^copyFrom(RenderSystem.getModelViewStack(), oldMatrix);
		^///?}
		RenderSystem.restoreProjectionMatrix();
	}

	//? if <=1.20.1 {
	/^public static void copyFrom(PoseStack entry, PoseStack anotherEntry) {
		entry.last().pose().set(anotherEntry.last().pose());
		entry.last().normal().set(anotherEntry.last().normal());
	}
	^///?}

	private static void renderItemStacks(List<ItemStack> itemStacks, int columns, int cellSize, TextureTarget target) {
		Minecraft minecraft = Minecraft.getInstance();
		BufferSource bufferSource = minecraft.renderBuffers().bufferSource();

		minecraft.getMainRenderTarget().bindWrite(true);
		bufferSource.endBatch();
		Lighting.setupForFlatItems();
		SWAP_TARGET = true;
		target.bindWrite(true);

		float cellUnits = cellSize / 2F;
		PoseStack poseStack = new PoseStack();

		for (int i = 0; i < itemStacks.size(); i++) {
			ItemStack itemStack = itemStacks.get(i);
			if (itemStack == null || itemStack.isEmpty()) {
				continue;
			}

			BakedModel model = minecraft.getItemRenderer().getModel(itemStack, null, null, 0);

			int column = i % columns;
			int row    = i / columns;

			int left   = column * cellSize;
			int bottom = row * cellSize + cellSize;

			poseStack.pushPose();
			poseStack.translate(
					column * cellUnits + cellUnits / 2F,
					row * cellUnits + cellUnits / 2F,
					cellUnits / 2F
			);
			poseStack.scale(cellUnits, -cellUnits, cellUnits);

			RenderSystem.enableScissor(left, target.height - bottom, cellSize, cellSize);

			minecraft.getItemRenderer().render(
					itemStack,
					ItemDisplayContext.GUI,
					false,
					poseStack,
					bufferSource,
					15728880,
					OverlayTexture.NO_OVERLAY,
					model
			);

			bufferSource.endBatch();
			poseStack.popPose();
		}

		RenderSystem.disableScissor();
		Lighting.setupFor3DItems();
		SWAP_TARGET = false;

		minecraft.getMainRenderTarget().bindWrite(true);
	}

	@NotNull
	private static RenderData getOrCreateTarget(int width, int height) {
		TextureTarget target = TARGET;
		if (target == null) {
			target = TARGET = new TextureTarget(width, height, true, Minecraft.ON_OSX);
		} else if (target.width != width || target.height != height) {
			target.resize(width, height, Minecraft.ON_OSX);
		}

		return new RenderData(target);
	}

	private record RenderData(TextureTarget target) {}
}
*///?}
