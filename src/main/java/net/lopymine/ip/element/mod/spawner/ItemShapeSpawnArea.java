package net.lopymine.ip.element.mod.spawner;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class ItemShapeSpawnArea implements IParticleSpawnArea {

	public static final ItemShapeSpawnArea INSTANCE = new ItemShapeSpawnArea();

	private ItemShapeSpawnArea() {
	}

	@Override
	@Nullable
	public IResolvedSpawnArea resolve(ItemStack stack) {
		return stack.isEmpty() ? null : ItemShapeMasks.get(stack);
	}
}
