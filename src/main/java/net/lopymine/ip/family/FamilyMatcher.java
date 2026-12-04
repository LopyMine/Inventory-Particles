package net.lopymine.ip.family;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import lombok.Getter;
import net.lopymine.ip.client.command.tags.TagsCommand;
import net.lopymine.ip.family.ItemFilters.WhitelistAndBlacklist;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class FamilyMatcher {

	public static final String PARTIAL_PREFIX = "@";

	private static final Pattern KEYS_SEPARATOR = Pattern.compile("[/_]+");

	public static boolean matches(FamilyParticleConfig config, ItemData data) {
		return findRule(config, data, true) == null && findRule(config, data, false) != null;
	}

	@Nullable
	public static Rule findRule(FamilyParticleConfig config, ItemData data, boolean blacklist) {
		for (RuleType type : RuleType.values()) {
			WhitelistAndBlacklist lists = type.getLists().apply(config);
			String entry = type.match(data, blacklist ? lists.getBlacklist() : lists.getWhitelist());
			if (entry != null) {
				return new Rule(type, entry, blacklist);
			}
		}
		return null;
	}

	public static Set<String> getKeys(String path) {
		Set<String> keys = new LinkedHashSet<>();
		for (String key : KEYS_SEPARATOR.split(path)) {
			if (!key.isEmpty()) {
				keys.add(key);
			}
		}
		return keys;
	}

	public static boolean isPartial(String entry) {
		return entry.startsWith(PARTIAL_PREFIX);
	}

	public static String togglePartial(String entry) {
		return isPartial(entry) ? entry.substring(PARTIAL_PREFIX.length()) : PARTIAL_PREFIX + entry;
	}

	@Nullable
	private static String matchKeywords(ItemData data, List<String> list) {
		for (String key : data.keys()) {
			if (list.contains(key)) {
				return key;
			}
		}
		for (String keyword : list) {
			if (isPartial(keyword) && data.path().contains(keyword.substring(PARTIAL_PREFIX.length()))) {
				return keyword;
			}
		}
		return null;
	}

	@Nullable
	private static String matchTags(ItemData data, List<String> list) {
		List<String> tags = data.tags();
		if (tags == null) {
			return null;
		}
		for (String tag : tags) {
			if (list.contains(tag)) {
				return tag;
			}
		}
		for (String entry : list) {
			if (!isPartial(entry)) {
				continue;
			}
			String part = entry.substring(PARTIAL_PREFIX.length());
			for (String tag : tags) {
				if (tag.contains(part)) {
					return entry;
				}
			}
		}
		return null;
	}

	@Nullable
	private static String matchNamespaces(ItemData data, List<String> list) {
		if (list.contains(data.namespace())) {
			return data.namespace();
		}
		for (String entry : list) {
			if (isPartial(entry) && data.namespace().contains(entry.substring(PARTIAL_PREFIX.length()))) {
				return entry;
			}
		}
		return null;
	}

	@Getter
	public enum RuleType {

		KEYWORD("id_keywords", "idKeywords", ItemFilters::getIdKeywords),
		TAG("tags", "tags", ItemFilters::getTags),
		NAMESPACE("mods", "mods", ItemFilters::getMods);

		private final String name;
		private final String fieldName;
		private final Function<FamilyParticleConfig, WhitelistAndBlacklist> lists;

		RuleType(String name, String fieldName, Function<ItemFilters, WhitelistAndBlacklist> lists) {
			this.name = name;
			this.fieldName = fieldName;
			this.lists = (config) -> lists.apply(config.getItemFilters());
		}

		@Nullable
		private String match(ItemData data, List<String> list) {
			if (list.isEmpty()) {
				return null;
			}
			return switch (this) {
				case KEYWORD -> matchKeywords(data, list);
				case TAG -> matchTags(data, list);
				case NAMESPACE -> matchNamespaces(data, list);
			};
		}
	}

	public record Rule(RuleType type, String entry, boolean blacklist) {

	}

	public record ItemData(Identifier id, String path, String namespace, Set<String> keys, @Nullable List<String> tags) {

		public static ItemData of(Identifier itemId) {
			String path = itemId.getPath();
			return new ItemData(itemId, path, itemId.getNamespace(), getKeys(path), TagsCommand.getTags(itemId));
		}
	}
}
