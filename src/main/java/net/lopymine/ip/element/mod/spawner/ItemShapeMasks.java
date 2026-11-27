package net.lopymine.ip.element.mod.spawner;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.*;
import lombok.experimental.ExtensionMethod;
import net.lopymine.ip.extension.NativeImageExtension;
import net.lopymine.ip.family.generation.ItemRendering;
import net.lopymine.ip.utils.ArgbUtils2;
import net.minecraft.client.Minecraft;
//? if >=1.21.4 {
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
//?}
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

@ExtensionMethod(NativeImageExtension.class)
public class ItemShapeMasks {

	private static final Map<Object, ParticleSpawnArea> MASKS = new LinkedHashMap<>(16, 0.75F, true);
	private static final Map<Object, ItemStack> PENDING = new LinkedHashMap<>();
	private static final Set<Object> RENDERING = new HashSet<>();

	private static int generation;
	private static long renderStartTime;

	@Nullable
	public static ParticleSpawnArea get(ItemStack stack) {
		Object key = getModelKey(stack);
		if (key == null) {
			return null;
		}
		ParticleSpawnArea area = MASKS.get(key);
		if (area == null && !RENDERING.contains(key) && !PENDING.containsKey(key)) {
			PENDING.put(key, stack.copy());
		}
		return area;
	}

	@Nullable
	private static Object getModelKey(ItemStack stack) {
		Minecraft minecraft = Minecraft.getInstance();
		//? if >=1.21.4 {
		TrackingItemStackRenderState state = new TrackingItemStackRenderState();
		minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, minecraft.level, null, 0);
		return state.isEmpty() ? null : state.getModelIdentity();
		//?} else {
		/*return minecraft.getItemRenderer().getModel(stack, minecraft.level, null, 0);
		*///?}
	}

	public static void renderDynamicShapes() {
		if (PENDING.isEmpty()) {
			return;
		}
		if (!RENDERING.isEmpty()) {
			long renderTimeout = 5000L;
			if (Util.getMillis() - renderStartTime < renderTimeout) {
				return;
			}
			generation++;
			RENDERING.clear();
		}

		int cellSize = 16;
		int maxItems = ItemRendering.getMaxItemsPerAtlas(cellSize);

		List<Object> keys = new ArrayList<>();
		List<ItemStack> stacks = new ArrayList<>();
		Iterator<Map.Entry<Object, ItemStack>> iterator = PENDING.entrySet().iterator();
		while (iterator.hasNext() && keys.size() < maxItems) {
			Map.Entry<Object, ItemStack> entry = iterator.next();
			keys.add(entry.getKey());
			stacks.add(entry.getValue());
			iterator.remove();
		}
		RENDERING.addAll(keys);
		renderStartTime = Util.getMillis();

		int columns = Math.min((int) Math.ceil(Math.sqrt(keys.size())), ItemRendering.getMaxAtlasCells(cellSize));
		int rows = (keys.size() + columns - 1) / columns;
		int requestGeneration = generation;

		ItemRendering.renderItemsIntoAtlas(stacks, columns, rows, cellSize, (atlas) -> Minecraft.getInstance().execute(() -> onRendered(atlas, keys, columns, cellSize, requestGeneration)));
	}

	private static void onRendered(@Nullable NativeImage atlas, List<Object> keys, int columns, int cellSize, int requestGeneration) {
		try {
			if (requestGeneration != generation) {
				return;
			}
			keys.forEach(RENDERING::remove);
			for (int i = 0; i < keys.size(); i++) {
				put(keys.get(i), atlas == null ? new ParticleSpawnArea(new IParticleSpawnPos[0]) : readCell(atlas, i, columns, cellSize));
			}
		} finally {
			if (atlas != null) {
				atlas.close();
			}
		}
	}

	private static ParticleSpawnArea readCell(NativeImage atlas, int index, int columns, int cellSize) {
		int cellX = (index % columns) * cellSize;
		int cellY = (index / columns) * cellSize;

		List<IParticleSpawnPos> positions = new ArrayList<>();
		for (int x = 0; x < cellSize; x++) {
			for (int y = 0; y < cellSize; y++) {
				if (ArgbUtils2.getAlpha(atlas.getPixelArgb(cellX + x, cellY + y)) != 0) {
					positions.add(new ParticleSpawnPos(x, y, cellSize, cellSize));
				}
			}
		}
		return new ParticleSpawnArea(positions.toArray(IParticleSpawnPos[]::new));
	}

	private static void put(Object key, ParticleSpawnArea area) {
		int maxMasks = 512;
		MASKS.put(key, area);
		Iterator<Object> iterator = MASKS.keySet().iterator();
		while (MASKS.size() > maxMasks && iterator.hasNext()) {
			iterator.next();
			iterator.remove();
		}
	}

	public static void clear() {
		generation++;
		MASKS.clear();
		PENDING.clear();
		RENDERING.clear();
	}
}
