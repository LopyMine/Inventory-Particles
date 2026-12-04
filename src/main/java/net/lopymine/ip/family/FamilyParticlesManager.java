package net.lopymine.ip.family;

import java.util.*;
import net.lopymine.ip.config.InventoryParticlesConfig;
import net.lopymine.ip.family.FamilyMatcher.ItemData;
import net.lopymine.ip.resourcepack.manager.ParticlesConfigsManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.*;

public class FamilyParticlesManager {

	public static List<FamilyParticleConfig> getFamilyConfigsForItem(Item item) {
		if (!InventoryParticlesConfig.getInstance().getFamilyGenerationConfig().canGenerateFor(item)) {
			return new ArrayList<>();
		}

		List<FamilyParticleConfig> data = getFamiliesByItemData(item);
		data.add(FamilyParticlesConfigManager.getInstance().getFallbackConfig());
		return data;
	}

	@Nullable
	public static FamilyParticleConfig findFamily(Item item) {
		if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft") || ParticlesConfigsManager.hasOwnSpawners(item)) {
			return null;
		}
		for (FamilyParticleConfig config : getFamilyConfigsForItem(item)) {
			for (FamilyParticle particle : config.getParticles()) {
				if (particle.getResolved() != null) {
					return config;
				}
			}
		}
		return null;
	}

	@NotNull
	private static List<FamilyParticleConfig> getFamiliesByItemData(Item item) {
		ItemData itemData = ItemData.of(BuiltInRegistries.ITEM.getKey(item));

		ArrayList<FamilyParticleConfig> configs = new ArrayList<>();
		for (FamilyParticleConfig config : FamilyParticlesConfigManager.getInstance().getRegisteredConfigs()) {
			if (FamilyMatcher.matches(config, itemData)) {
				configs.add(config);
			}
		}

		return configs;
	}
}
