package net.lopymine.ip.element.mod.spawner;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public record FallbackSpawnArea(@Nullable IParticleSpawnArea primary, @Nullable IParticleSpawnArea fallback) implements IParticleSpawnArea {

	@Override
	@Nullable
	public IResolvedSpawnArea resolve(ItemStack stack) {
		if (this.primary == null) {
			return null;
		}
		IResolvedSpawnArea resolved = this.primary.resolve(stack);
		if (resolved instanceof ParticleSpawnArea area && area.isEmpty() && this.fallback != null) {
			return this.fallback.resolve(stack);
		}
		return resolved;
	}
}
