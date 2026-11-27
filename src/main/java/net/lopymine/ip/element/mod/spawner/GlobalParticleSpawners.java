package net.lopymine.ip.element.mod.spawner;

import java.util.*;
//? if >=1.20.5 {
import net.minecraft.core.component.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.nbt.CompoundTag;
*///?}
import net.minecraft.world.item.ItemStack;

public class GlobalParticleSpawners {

	private final List<IParticleSpawner> always = new ArrayList<>();
	private final Map<String, List<IParticleSpawner>> byKey = new HashMap<>();

	public void add(IParticleSpawner spawner) {
		Set<String> keys = spawner.getSpawnCondition().getRequiredKeys();
		if (keys == null || keys.isEmpty()) {
			this.always.add(spawner);
			return;
		}
		for (String key : keys) {
			this.byKey.computeIfAbsent(key, (ignored) -> new ArrayList<>()).add(spawner);
		}
	}

	public void collect(ItemStack stack, List<IParticleSpawner> output) {
		output.addAll(this.always);
		if (this.byKey.isEmpty()) {
			return;
		}

		Set<IParticleSpawner> added = Collections.newSetFromMap(new IdentityHashMap<>());
		for (String key : getComponentKeys(stack)) {
			List<IParticleSpawner> spawners = this.byKey.get(key);
			if (spawners == null) {
				continue;
			}
			for (IParticleSpawner spawner : spawners) {
				if (added.add(spawner)) {
					output.add(spawner);
				}
			}
		}
	}

	private static Set<String> getComponentKeys(ItemStack stack) {
		//? if >=1.20.5 {
		DataComponentPatch.SplitResult split = stack.getComponentsPatch().split();
		Set<String> keys = new HashSet<>();
		for (DataComponentType<?> type : split.added().keySet()) {
			Identifier id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
			if (id != null) {
				keys.add(id.toString());
			}
		}
		for (DataComponentType<?> type : split.removed()) {
			Identifier id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
			if (id != null) {
				keys.add("!" + id);
			}
		}
		return keys;
		//?} else {
		/*CompoundTag tag = stack.getTag();
		return tag == null ? Set.of() : tag.getAllKeys();
		*///?}
	}
}
