package net.lopymine.ip.family;

import com.mojang.serialization.Codec;
import java.util.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.ParticleConfig;
import net.lopymine.ip.resourcepack.manager.ParticlesConfigsManager;
import net.lopymine.ip.resourcepack.manager.AbstractConfigsManager;
import net.lopymine.mossylib.logger.MossyLogger;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

@Getter
public class FamilyParticlesConfigManager extends AbstractConfigsManager<FamilyParticleConfig> {

	public static final String FOLDER_NAME = "families";
	public static final String LEGACY_FOLDER_NAME = "ifamilies";
	public static final Identifier FALLBACK_CONFIG_ID = InventoryParticles.id("%s/%s/fallback/standard".formatted(InventoryParticles.MOD_ID, FOLDER_NAME));

	private final Map<Identifier, FamilyParticleConfig> registeredConfigsMap = new HashMap<>();
	private final List<FamilyParticleConfig> registeredConfigs = new ArrayList<>();
	private final Set<String> legacyPacks = new LinkedHashSet<>();

	private static final FamilyParticlesConfigManager INSTANCE = new FamilyParticlesConfigManager();

	public static FamilyParticlesConfigManager getInstance() {
		return INSTANCE;
	}

	@Override
	protected String getFolderName() {
		return FOLDER_NAME;
	}

	@Override
	protected String getLegacyFolderName() {
		return LEGACY_FOLDER_NAME;
	}

	@Override
	protected Codec<FamilyParticleConfig> getCodec() {
		return FamilyParticleConfig.CODEC;
	}

	@Override
	protected String getConfigName() {
		return "particles family";
	}

	@Override
	protected String getModId() {
		return InventoryParticles.MOD_ID;
	}

	@Override
	protected MossyLogger getLogger() {
		return InventoryParticlesClient.LOGGER;
	}

	@Override
	protected void registerConfig(FamilyParticleConfig config, Identifier id) {
		config.setLocation(id);
		this.registeredConfigsMap.computeIfAbsent(id, (key) -> config);
		this.registeredConfigs.add(config);
	}

	@Override
	protected void register(LoadedConfig<FamilyParticleConfig> config) {
		super.register(config);
		if (config.config().isLegacy()) {
			this.legacyPacks.add(config.sourcePackId());
		}
	}

	@Override
	public void reload() {
		this.registeredConfigsMap.clear();
		this.registeredConfigs.clear();
		this.legacyPacks.clear();
		super.reload();
		this.getFallbackConfig();
		this.registeredConfigs.sort(Comparator.comparingInt(FamilyParticleConfig::getPriority).reversed());
		this.registeredConfigs.forEach(this::resolveParticles);

		if (!this.legacyPacks.isEmpty()) {
			this.getLogger().warn("Found particle families in the old format, they were converted while loading, but the old format will be removed in the next major version. Open them in the in-game editor and save, or rewrite them by hand. Packs: {}", String.join(", ", this.legacyPacks));
		}
	}

	private void resolveParticles(FamilyParticleConfig config) {
		for (FamilyParticle particle : config.getParticles()) {
			Identifier parentId = particle.getCopyVisualFrom();
			ParticleConfig parent = null;
			if (parentId != null) {
				List<ParticleConfig> parents = ParticlesConfigsManager.REGISTERED_CONFIGS.get(ParticlesConfigsManager.getParticleConfigId(parentId));
				if (parents == null || parents.isEmpty()) {
					this.getLogger().error("Particle family \"{}\" copies visuals from \"{}\", but there is no such particle config, so this particle will be skipped!", config.getLocation(), parentId);
					particle.setResolved(null);
					continue;
				}
				parent = parents.get(0);
			}
			particle.setResolved(particle.resolve(parent));
		}
	}

	@NotNull
	public FamilyParticleConfig getFallbackConfig() {
		FamilyParticleConfig fallbacks = this.registeredConfigsMap.get(FALLBACK_CONFIG_ID);
		if (fallbacks == null) {
			throw new IllegalArgumentException("Failed to find fallback family config for Inventory Particles!");
		}
		return fallbacks;
	}

}
