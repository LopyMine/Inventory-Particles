package net.lopymine.ip.editor.nbt;

import java.util.*;
import net.lopymine.ip.element.predicate.nbt.NbtNodeType;
import net.minecraft.nbt.*;
import org.jetbrains.annotations.Nullable;

public class NbtValues {

	public static final String EMPTY_LIST = "EMPTY_LIST";
	public static final String NOT_EMPTY_LIST = "NOT_EMPTY_LIST";

	@Nullable
	public static NbtNodeType typeOf(Tag tag) {
		if (tag instanceof CompoundTag) {
			return NbtNodeType.OBJECT;
		}
		if (tag instanceof CollectionTag /*? if <=1.21.4 {*//*<?>*//*?}*/) {
			return NbtNodeType.LIST;
		}
		if (tag instanceof StringTag) {
			return NbtNodeType.STRING;
		}
		if (tag instanceof NumericTag) {
			return NbtNodeType.INT;
		}
		return null;
	}

	@Nullable
	public static String valueOf(Tag tag) {
		if (tag instanceof StringTag) {
			//? if <=1.21.4 {
			/*return tag.getAsString();
			*///?} else {
			return tag.asString().orElse(null);
			//?}
		}
		if (tag instanceof NumericTag number) {
			//? if <=1.21.4 {
			/*return String.valueOf(number.getAsInt());
			*///?} else {
			return number.asInt().map(Object::toString).orElse(null);
			//?}
		}
		return null;
	}

	public static boolean isLossyNumber(Tag tag) {
		return tag instanceof FloatTag || tag instanceof DoubleTag;
	}

	public static List<String> keys(CompoundTag tag) {
		//? if >=1.21.5 {
		List<String> keys = new ArrayList<>(tag.keySet());
		//?} else {
		/*List<String> keys = new ArrayList<>(tag.getAllKeys());
		*///?}
		keys.sort(Comparator.naturalOrder());
		return keys;
	}

	public static List<Tag> elements(Tag tag) {
		List<Tag> elements = new ArrayList<>();
		if (tag instanceof CollectionTag /*? if <=1.21.4 {*//*<?>*//*?}*/ collection) {
			for (Tag element : collection) {
				elements.add(element);
			}
		}
		return elements;
	}

	@Nullable
	public static Tag child(Tag tag, String name) {
		return tag instanceof CompoundTag compound ? compound.get(name) : null;
	}
}
