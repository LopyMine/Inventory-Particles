package net.lopymine.ip.family;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import java.util.*;
import java.util.function.Supplier;
import lombok.*;
import static com.mojang.serialization.codecs.RecordCodecBuilder.create;
import static net.lopymine.mossylib.utils.CodecUtils.option;

@Getter
@Setter
@AllArgsConstructor
public class ItemFilters {

	public static final Codec<WhitelistAndBlacklist> LIST_CODEC = Codec.either(Codec.STRING.listOf(), WhitelistAndBlacklist.CODEC).xmap(
			(either) -> either.map((list) -> new WhitelistAndBlacklist(new ArrayList<>(list), new ArrayList<>()), (lists) -> lists),
			(lists) -> lists.getBlacklist().isEmpty() ? Either.left(lists.getWhitelist()) : Either.right(lists)
	);

	public static final Codec<ItemFilters> CODEC = create((instance) -> instance.group(
			option("id_keywords", (Supplier<WhitelistAndBlacklist>) WhitelistAndBlacklist::new, LIST_CODEC, ItemFilters::getIdKeywords),
			option("tags", (Supplier<WhitelistAndBlacklist>) WhitelistAndBlacklist::new, LIST_CODEC, ItemFilters::getTags),
			option("mods", (Supplier<WhitelistAndBlacklist>) WhitelistAndBlacklist::new, LIST_CODEC, ItemFilters::getMods)
	).apply(instance, ItemFilters::new));

	private WhitelistAndBlacklist idKeywords;
	private WhitelistAndBlacklist tags;
	private WhitelistAndBlacklist mods;

	public ItemFilters() {
		this(new WhitelistAndBlacklist(), new WhitelistAndBlacklist(), new WhitelistAndBlacklist());
	}

	@Getter
	@Setter
	@AllArgsConstructor
	public static class WhitelistAndBlacklist {

		public static final Codec<WhitelistAndBlacklist> CODEC = create((instance) -> instance.group(
				option("whitelist", new ArrayList<>(), Codec.STRING, WhitelistAndBlacklist::getWhitelist),
				option("blacklist", new ArrayList<>(), Codec.STRING, WhitelistAndBlacklist::getBlacklist)
		).apply(instance, WhitelistAndBlacklist::new));

		private ArrayList<String> whitelist;
		private ArrayList<String> blacklist;

		public WhitelistAndBlacklist() {
			this(new ArrayList<>(), new ArrayList<>());
		}
	}
}
