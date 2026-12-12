package net.lopymine.ip.editor.nbt;

import java.util.*;
import lombok.RequiredArgsConstructor;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class EditorSamples {

	private static final Map<ParticleHolder, Samples> SAMPLES = new WeakHashMap<>();
	private static final Map<ParticleHolder, Object> PREFILLED = new WeakHashMap<>();
	private static final Map<ParticleHolder, Set<ItemStack>> PREFILLED_STACKS = new WeakHashMap<>();

	public static void prefill(ParticleHolder holder, Object key, Collection<ItemStack> stacks) {
		if (key.equals(PREFILLED.get(holder))) {
			return;
		}
		clearPrefilled(holder);
		PREFILLED.put(holder, key);
		if (stacks.isEmpty()) {
			return;
		}

		List<ItemStack> all = new ArrayList<>(getAll(holder));
		Set<ItemStack> prefilled = Collections.newSetFromMap(new IdentityHashMap<>());
		for (ItemStack stack : stacks) {
			if (all.stream().noneMatch((existing) -> ItemStack.isSameItem(existing, stack))) {
				all.add(stack);
				prefilled.add(stack);
			}
		}
		setAll(holder, all);
		PREFILLED_STACKS.put(holder, prefilled);
	}

	public static void clearPrefilled(ParticleHolder holder) {
		PREFILLED.remove(holder);
		Set<ItemStack> prefilled = PREFILLED_STACKS.remove(holder);
		if (prefilled == null || prefilled.isEmpty()) {
			return;
		}
		List<ItemStack> all = new ArrayList<>(getAll(holder));
		all.removeIf(prefilled::contains);
		setAll(holder, all);
	}

	@Nullable
	public static ItemStack get(@Nullable ParticleHolder holder) {
		Samples samples = holder == null ? null : SAMPLES.get(holder);
		return samples == null ? null : samples.active;
	}

	public static List<ItemStack> getAll(@Nullable ParticleHolder holder) {
		Samples samples = holder == null ? null : SAMPLES.get(holder);
		return samples == null ? List.of() : Collections.unmodifiableList(samples.stacks);
	}

	public static void setAll(ParticleHolder holder, Collection<ItemStack> stacks) {
		if (stacks.isEmpty()) {
			SAMPLES.remove(holder);
			return;
		}

		Samples previous = SAMPLES.get(holder);
		Samples samples = new Samples(new ArrayList<>(stacks));
		if (previous != null && previous.active != null && samples.stacks.contains(previous.active)) {
			samples.active = previous.active;
		}
		SAMPLES.put(holder, samples);
	}

	public static boolean isActive(ParticleHolder holder, ItemStack stack) {
		return get(holder) == stack;
	}

	public static void toggle(ParticleHolder holder, ItemStack stack) {
		Samples samples = SAMPLES.get(holder);
		if (samples == null || !samples.stacks.contains(stack)) {
			return;
		}
		samples.active = samples.active == stack ? null : stack;
	}

	public static void setActive(ParticleHolder holder, @Nullable ItemStack stack) {
		Samples samples = SAMPLES.get(holder);
		if (samples != null && (stack == null || samples.stacks.contains(stack))) {
			samples.active = stack;
		}
	}

	public static void cycle(ParticleHolder holder) {
		Samples samples = SAMPLES.get(holder);
		if (samples == null) {
			return;
		}
		int index = samples.active == null ? -1 : samples.stacks.indexOf(samples.active);
		samples.active = index + 1 >= samples.stacks.size() ? null : samples.stacks.get(index + 1);
	}

	public static int getOffset(ParticleHolder holder) {
		Samples samples = SAMPLES.get(holder);
		return samples == null ? 0 : samples.offset;
	}

	public static void setOffset(ParticleHolder holder, int offset) {
		Samples samples = SAMPLES.get(holder);
		if (samples != null) {
			samples.offset = offset;
		}
	}

	@RequiredArgsConstructor
	private static class Samples {

		private final List<ItemStack> stacks;
		@Nullable
		private ItemStack active;
		private int offset;

	}
}
