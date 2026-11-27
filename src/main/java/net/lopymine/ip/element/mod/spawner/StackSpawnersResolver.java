package net.lopymine.ip.element.mod.spawner;

import java.util.*;
import net.lopymine.ip.element.predicate.*;
import net.lopymine.ip.resourcepack.manager.ParticlesConfigsManager;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class StackSpawnersResolver {

	private static final Map<StackKey, List<IParticleSpawner>> CACHE = new LinkedHashMap<>(16, 0.75F, true);

	@Nullable
	private static Map<Item, List<IParticleSpawner>> cachedItemSpawners;
	@Nullable
	private static GlobalParticleSpawners cachedGlobalSpawners;

	public static List<IParticleSpawner> resolve(ItemStack stack) {
		if (stack.isEmpty()) {
			return List.of();
		}

		Map<Item, List<IParticleSpawner>> itemSpawners = ParticlesConfigsManager.getItemSpawners();
		GlobalParticleSpawners globalSpawners = ParticlesConfigsManager.getGlobalSpawners();
		if (itemSpawners != cachedItemSpawners || globalSpawners != cachedGlobalSpawners) {
			CACHE.clear();
			cachedItemSpawners = itemSpawners;
			cachedGlobalSpawners = globalSpawners;
		}

		StackKey key = StackKey.of(stack);
		List<IParticleSpawner> spawners = CACHE.get(key);
		if (spawners == null) {
			spawners = compute(stack, itemSpawners, globalSpawners);
			put(key, spawners);
		}
		return spawners;
	}

	private static List<IParticleSpawner> compute(ItemStack stack, Map<Item, List<IParticleSpawner>> itemSpawners, GlobalParticleSpawners globalSpawners) {
		List<IParticleSpawner> candidates = new ArrayList<>();
		List<IParticleSpawner> forItem = itemSpawners.get(stack.getItem());
		if (forItem != null) {
			candidates.addAll(forItem);
		}
		globalSpawners.collect(stack, candidates);
		if (candidates.isEmpty()) {
			return List.of();
		}

		EncodedStack encodedStack = new EncodedStack(stack);
		List<IParticleSpawner> spawners = new ArrayList<>(candidates.size());
		for (IParticleSpawner candidate : candidates) {
			ISpawnPredicate condition = candidate.getSpawnCondition();
			if (condition.isAlwaysTrue() || condition.test(encodedStack)) {
				spawners.add(candidate);
			}
		}
		return List.copyOf(spawners);
	}

	private static void put(StackKey key, List<IParticleSpawner> spawners) {
		int maxEntries = 1024;
		CACHE.put(key, spawners);
		Iterator<StackKey> iterator = CACHE.keySet().iterator();
		while (CACHE.size() > maxEntries && iterator.hasNext()) {
			iterator.next();
			iterator.remove();
		}
	}

	private record StackKey(Item item, int count, Object components) {

		private static StackKey of(ItemStack stack) {
			//? if >=1.20.5 {
			return new StackKey(stack.getItem(), stack.getCount(), stack.getComponentsPatch());
			//?} else {
			/*return new StackKey(stack.getItem(), stack.getCount(), stack.getTag() == null ? "" : stack.getTag().copy());
			*///?}
		}
	}
}
