package net.lopymine.ip.element.mod.spawner;

import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

public interface IResolvedSpawnArea {

	@Nullable IParticleSpawnPos getRandomPos(RandomSource random);

}
