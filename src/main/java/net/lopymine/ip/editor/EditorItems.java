package net.lopymine.ip.editor;

import com.mojang.datafixers.util.Either;
import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.misc.CachedItem;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.editor.nbt.EditorSamples;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet.Named;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Util;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class EditorItems {

	private static final Identifier UNKNOWN_TEXTURE = InventoryParticles.id("textures/gui/misc/unknown_item.png");
	private static final int TEXTURE_SIZE = 16;

	public static boolean isUnknown(CachedItem item) {
		return item.getItem() == Items.AIR && !item.getId().equals(CachedItem.AIR_ID) && !item.isAny();
	}

	public static boolean isNothing(CachedItem item) {
		return item.getId().equals(CachedItem.AIR_ID);
	}

	public static boolean hasNoTarget(Either<CachedItem, Identifier> itemOrTag) {
		return itemOrTag.left().map((item) -> isNothing(item) || item.isAny()).orElse(false);
	}

	public static boolean isAny(ParticleHolder holder) {
		return holder.getItemOrTag().left().map(CachedItem::isAny).orElse(false);
	}

	public static ItemStack getHolderDisplayStack(ParticleHolder holder) {
		if (!isAny(holder)) {
			return getDisplayStack(holder.getItemOrTag());
		}
		ItemStack sample = EditorSamples.get(holder);
		if (sample != null) {
			return sample;
		}
		List<ItemStack> samples = EditorSamples.getAll(holder);
		return samples.isEmpty() ? ItemStack.EMPTY : samples.get(0);
	}

	public static List<Item> getTagItems(Identifier tag) {
		//? if >=1.21.4 {
		Optional<Named<Item>> optional = BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, tag));
		//?} else {
		/*Optional<Named<Item>> optional = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tag));
		*///?}
		return optional.map((named) -> named.stream().map(Holder::value).toList()).orElse(List.of());
	}

	public static Map<Identifier, List<Item>> getAllTags() {
		Map<Identifier, List<Item>> tags = new TreeMap<>(Comparator.comparing((Identifier id) -> !id.getNamespace().equals("minecraft")).thenComparing(Identifier::toString));
		//? if >=1.21.4 {
		BuiltInRegistries.ITEM.getTags().forEach((tag) -> tags.put(tag.key().location(), tag.stream().map(Holder::value).toList()));
		//?} else {
		/*BuiltInRegistries.ITEM.getTags().forEach((pair) -> tags.put(pair.getFirst().identifier(), pair.getSecond().stream().map(Holder::value).toList()));
		*///?}
		tags.values().removeIf(List::isEmpty);
		return tags;
	}

	@Nullable
	public static Identifier findNarrowestTag(Item item) {
		Identifier result = null;
		int size = Integer.MAX_VALUE;
		for (Map.Entry<Identifier, List<Item>> entry : getAllTags().entrySet()) {
			if (entry.getValue().size() < size && entry.getValue().contains(item)) {
				result = entry.getKey();
				size = entry.getValue().size();
			}
		}
		return result;
	}

	public static List<ItemStack> getTagStacks(Identifier tag) {
		return getTagItems(tag).stream().map(ItemStackUtils::create).filter((stack) -> !stack.isEmpty()).toList();
	}

	public static ItemStack getDisplayStack(Either<CachedItem, Identifier> itemOrTag) {
		return itemOrTag.map(
				(cachedItem) -> isUnknown(cachedItem) ? ItemStack.EMPTY : ItemStackUtils.create(cachedItem.getItem()),
				(tag) -> {
					List<Item> items = getTagItems(tag);
					if (items.isEmpty()) {
						return ItemStack.EMPTY;
					}
					long interval = 1000L;
					return ItemStackUtils.create(items.get((int) (Util.getMillis() / interval % items.size())));
				}
		);
	}

	public static Identifier getId(Either<CachedItem, Identifier> itemOrTag) {
		return itemOrTag.map(CachedItem::getId, (tag) -> tag);
	}

	public static void renderUnknown(GuiGraphicsExtractor context, int x, int y) {
		DrawUtils.drawTexture(context, UNKNOWN_TEXTURE, x, y, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
	}

	public static List<Component> getUnknownTooltip(Identifier id) {
		return List.of(
				InventoryParticles.text("editor.items.unknown"),
				Component.literal(id.toString()).withStyle(ChatFormatting.GRAY)
		);
	}

	public static List<Component> getUnknownTooltip(Either<CachedItem, Identifier> itemOrTag) {
		return itemOrTag.map(
				(cachedItem) -> cachedItem.isAny() ? List.of(
						InventoryParticles.text("editor.items.any").withStyle(ChatFormatting.GOLD),
						InventoryParticles.text("editor.items.any.no_samples").withStyle(ChatFormatting.GRAY)
				) : getUnknownTooltip(cachedItem.getId()),
				(tag) -> List.of(
						InventoryParticles.text("editor.items.unknown_tag"),
						Component.literal("#" + tag).withStyle(ChatFormatting.GRAY)
				)
		);
	}
}
