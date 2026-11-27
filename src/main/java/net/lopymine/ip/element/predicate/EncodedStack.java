package net.lopymine.ip.element.predicate;

import lombok.Getter;
import net.lopymine.ip.element.predicate.nbt.NbtSpawnPredicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class EncodedStack {

	@Getter
	private final ItemStack stack;

	private boolean encoded;
	@Nullable
	private CompoundTag root;

	public EncodedStack(ItemStack stack) {
		this.stack = stack;
	}

	@Nullable
	public CompoundTag getRoot() {
		if (!this.encoded) {
			this.encoded = true;
			this.root = NbtSpawnPredicate.encode(this.stack);
		}
		return this.root;
	}
}
