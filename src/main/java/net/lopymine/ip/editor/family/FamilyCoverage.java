package net.lopymine.ip.editor.family;

import java.util.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.InventoryParticlesConfig;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.FamilyMatcher.*;
import net.lopymine.ip.resourcepack.manager.ParticlesConfigsManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class FamilyCoverage {

	@Getter
	private final List<Family> families;
	@Nullable
	private final Family fallback;
	private final Map<Item, ItemData> itemData = new IdentityHashMap<>();

	private FamilyCoverage(List<Family> families, @Nullable Family fallback) {
		this.families = families;
		this.fallback = fallback;
	}

	public static FamilyCoverage create(PackEditSession session, @Nullable Identifier editedId, @Nullable FamilyParticleConfig edited) {
		Map<Identifier, FamilyParticleConfig> configs = new LinkedHashMap<>();
		for (FamilyParticleConfig config : FamilyParticlesConfigManager.getInstance().getRegisteredConfigs()) {
			if (config.getLocation() != null) {
				configs.put(config.getLocation(), config);
			}
		}
		for (EditorConfigEntry entry : session.getFamilyPackEntries()) {
			FamilyParticleConfig config = EditorFamiliesIndex.load(entry);
			if (config != null) {
				configs.put(entry.id(), config);
			}
		}
		if (editedId != null && edited != null) {
			configs.put(editedId, edited);
		}

		Family fallback = null;
		List<Family> families = new ArrayList<>();
		for (Map.Entry<Identifier, FamilyParticleConfig> entry : configs.entrySet()) {
			Family family = new Family(entry.getKey(), entry.getValue());
			if (entry.getKey().equals(FamilyParticlesConfigManager.FALLBACK_CONFIG_ID)) {
				fallback = family;
				continue;
			}
			families.add(family);
		}
		families.sort(Comparator.comparingInt((Family family) -> family.config().getPriority()).reversed());
		return new FamilyCoverage(families, fallback);
	}

	@Nullable
	public Family find(Identifier id) {
		for (Family family : this.families) {
			if (family.id().equals(id)) {
				return family;
			}
		}
		return this.fallback != null && this.fallback.id().equals(id) ? this.fallback : null;
	}

	public List<Result> evaluateAll(Family target) {
		List<Result> results = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM) {
			Result result = this.evaluate(item, target);
			if (result.status() != Status.NONE) {
				results.add(result);
			}
		}
		results.sort(Comparator.comparingInt((Result result) -> result.status().ordinal()).thenComparing((result) -> BuiltInRegistries.ITEM.getKey(result.item()).toString()));
		return results;
	}

	public Result evaluate(Item item, Family target) {
		ItemData data = this.getItemData(item);
		Rule excluded = FamilyMatcher.findRule(target.config(), data, true);
		if (excluded != null) {
			return new Result(item, Status.EXCLUDED, excluded, null);
		}
		Rule matched = FamilyMatcher.findRule(target.config(), data, false);
		if (matched == null) {
			return new Result(item, Status.NONE, null, null);
		}

		Status blocked = getBlockedStatus(item, data);
		if (blocked != null) {
			return new Result(item, blocked, matched, null);
		}

		Family winner = this.findWinner(data);
		return new Result(item, winner == target ? Status.WINNER : Status.OVERRIDDEN, matched, winner);
	}

	public Explanation explain(Item item) {
		ItemData data = this.getItemData(item);
		List<FamilyCheck> checks = new ArrayList<>();
		for (Family family : this.families) {
			Rule excluded = FamilyMatcher.findRule(family.config(), data, true);
			Rule matched = excluded == null ? FamilyMatcher.findRule(family.config(), data, false) : null;
			if (excluded != null || matched != null) {
				checks.add(new FamilyCheck(family, excluded != null ? excluded : matched));
			}
		}
		Status blocked = getBlockedStatus(item, data);
		return new Explanation(data, blocked, checks, blocked == null ? this.findWinner(data) : null, this.fallback);
	}

	public Map<Identifier, Stats> computeStats() {
		Map<Identifier, Stats> stats = new HashMap<>();
		for (Family family : this.families) {
			stats.put(family.id(), new Stats());
		}
		for (Item item : BuiltInRegistries.ITEM) {
			ItemData data = this.getItemData(item);
			if (getBlockedStatus(item, data) != null) {
				continue;
			}
			Family winner = null;
			for (Family family : this.families) {
				if (!family.hasParticles() || !FamilyMatcher.matches(family.config(), data)) {
					continue;
				}
				Stats familyStats = stats.get(family.id());
				familyStats.items.add(item);
				if (winner != null) {
					familyStats.lost++;
					familyStats.lostTo.merge(winner.id(), 1, Integer::sum);
					continue;
				}
				familyStats.won++;
				winner = family;
			}
		}
		return stats;
	}

	@Nullable
	private Family findWinner(ItemData data) {
		for (Family family : this.families) {
			if (family.hasParticles() && FamilyMatcher.matches(family.config(), data)) {
				return family;
			}
		}
		return this.fallback;
	}

	@Nullable
	private static Status getBlockedStatus(Item item, ItemData data) {
		if (data.namespace().equals("minecraft")) {
			return Status.VANILLA;
		}
		if (!InventoryParticlesConfig.getInstance().getFamilyGenerationConfig().canGenerateFor(item)) {
			return Status.DISABLED;
		}
		if (ParticlesConfigsManager.hasOwnSpawners(item)) {
			return Status.OWN_CONFIG;
		}
		return null;
	}

	private ItemData getItemData(Item item) {
		return this.itemData.computeIfAbsent(item, (key) -> ItemData.of(BuiltInRegistries.ITEM.getKey(key)));
	}

	public static String getLabel(Identifier id) {
		String path = EditorFamiliesIndex.getShortPath(id);
		return id.getNamespace().equals(InventoryParticles.MOD_ID) ? path : "%s:%s".formatted(id.getNamespace(), path);
	}

	@Getter
	public enum Status {

		WINNER(0x6055FF55),
		OVERRIDDEN(0x60FFAA00),
		EXCLUDED(0x60FF5555),
		OWN_CONFIG(0x40AAAAAA),
		DISABLED(0x40AAAAAA),
		VANILLA(0x40AAAAAA),
		NONE(0);

		private final int color;

		Status(int color) {
			this.color = color;
		}

		public String getKey() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public record Family(Identifier id, FamilyParticleConfig config) {

		public boolean hasParticles() {
			return !this.config.getParticles().isEmpty();
		}

		public String getLabel() {
			return FamilyCoverage.getLabel(this.id);
		}
	}

	public record Result(Item item, Status status, @Nullable Rule rule, @Nullable Family winner) {

	}

	public record FamilyCheck(Family family, Rule rule) {

	}

	public record Explanation(ItemData data, @Nullable Status blocked, List<FamilyCheck> checks, @Nullable Family winner, @Nullable Family fallback) {

	}

	@Getter
	public static class Stats {

		private final Map<Identifier, Integer> lostTo = new HashMap<>();
		private final List<Item> items = new ArrayList<>();
		private int won;
		private int lost;
	}
}
