package net.lopymine.ip.element.mod.spawner;

import net.lopymine.ip.t2o.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.*;

public record ParticleSpawnArea(SpawnAreaMask mask) implements IParticleSpawnArea, IResolvedSpawnArea {

	public static final ParticleSpawnArea EMPTY = new ParticleSpawnArea(SpawnAreaMask.EMPTY);

	@Nullable
	public static ParticleSpawnArea readFromTexture(Identifier id) {
		if (ParticleSpawnAreaId.isVirtual(id)) {
			return null;
		}

		SpawnAreaMask.Builder builder = new SpawnAreaMask.Builder();
		Texture2ObjectsManager.readFromTexture(
				id,
				"spawn area",
				Texture2ObjectPixelFilter.NOT_TRANSPARENT,
				(x, y, width, height, color) -> {
					builder.add(x, y, width, height);
					return null;
				}
		);
		return new ParticleSpawnArea(builder.build());
	}

	public boolean isEmpty() {
		return this.mask.isEmpty();
	}

	@Override
	public IResolvedSpawnArea resolve(ItemStack stack) {
		return this;
	}

	@Override
	@Nullable
	public IParticleSpawnPos getRandomPos(RandomSource random) {
		if (this.mask.isEmpty()) {
			return null;
		}
		int index = this.mask.getRandomIndex(random);
		return new ParticleSpawnPos(this.mask.getX(index), this.mask.getY(index), this.mask.getWidth(), this.mask.getHeight());
	}
}
