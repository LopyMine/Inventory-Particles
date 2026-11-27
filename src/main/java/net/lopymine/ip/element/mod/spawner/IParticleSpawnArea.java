package net.lopymine.ip.element.mod.spawner;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface IParticleSpawnArea {

	@Nullable IResolvedSpawnArea resolve(ItemStack stack);

}
