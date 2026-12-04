package net.lopymine.ip.element.mod.spawner;

import java.util.*;
import net.lopymine.ip.t2o.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.*;

public record ParticleSpawnArea(IParticleSpawnPos[] positions) implements IParticleSpawnArea, IResolvedSpawnArea {

	public static final ParticleSpawnArea EMPTY = new ParticleSpawnArea(new IParticleSpawnPos[0]);

	@Nullable
	public static ParticleSpawnArea readFromTexture(Identifier id) {
		if (ParticleSpawnAreaId.isVirtual(id)) {
			return null;
		}

		List<ParticleSpawnPos> list = Texture2ObjectsManager.readFromTexture(
				id,
				"spawn area",
				Texture2ObjectPixelFilter.NOT_TRANSPARENT,
				(x, y, width, height, color) -> new ParticleSpawnPos(x, y, width, height)
		);
		return new ParticleSpawnArea(list.toArray(IParticleSpawnPos[]::new));
	}

	public boolean isEmpty() {
		return this.positions().length == 0;
	}

	@Override
	public IResolvedSpawnArea resolve(ItemStack stack) {
		return this;
	}

	@Override
	@Nullable
	public IParticleSpawnPos getRandomPos(RandomSource random) {
		if (this.positions.length == 0) {
			return null;
		}
		return this.positions[random.nextIntBetweenInclusive(0, this.positions.length-1)];
	}
}
