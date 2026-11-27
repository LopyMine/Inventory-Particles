package net.lopymine.ip.element.predicate;

import java.util.Set;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface ISpawnPredicate {

	boolean test(ItemStack stack);

	default boolean test(EncodedStack stack) {
		return this.test(stack.getStack());
	}

	default boolean isAlwaysTrue() {
		return false;
	}

	@Nullable
	default Set<String> getRequiredKeys() {
		return null;
	}

}
