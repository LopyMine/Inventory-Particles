package net.lopymine.ip.editor.family;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.family.FamilyCoverage.Result;
import net.lopymine.ip.editor.screen.ItemGridWidget;
import net.lopymine.ip.utils.ItemStackUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class CoverageGridWidget extends ItemGridWidget {

	private final Map<Item, Result> results = new IdentityHashMap<>();
	private final Component clickHint;
	@Nullable
	private Component emptyText;

	public CoverageGridWidget(int x, int y, int width, int height, Component clickHint, Consumer<ItemStack> onSelect) {
		super(x, y, width, height, (stack) -> false, (stack) -> Screen.getTooltipFromItem(Minecraft.getInstance(), stack), onSelect);
		this.clickHint = clickHint;
	}

	public void setResults(List<Result> results, CoverageFilter filter, String query) {
		this.results.clear();
		List<ItemStack> stacks = new ArrayList<>();
		String lowered = query.trim().toLowerCase(Locale.ROOT);
		for (Result result : results) {
			if (!filter.test(result.status())) {
				continue;
			}
			ItemStack stack = ItemStackUtils.create(result.item());
			if (stack.isEmpty() || !lowered.isEmpty() && !matches(stack, lowered)) {
				continue;
			}
			this.results.put(result.item(), result);
			stacks.add(stack);
		}
		this.setEntries(stacks);
	}

	private static boolean matches(ItemStack stack, String query) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().contains(query) || stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query);
	}

	@Override
	protected int getEntryBackground(ItemStack stack) {
		Result result = this.results.get(stack.getItem());
		return result == null ? 0 : result.status().getColor();
	}

	@Override
	protected List<Component> getEntryTooltip(ItemStack stack) {
		List<Component> tooltip = new ArrayList<>(super.getEntryTooltip(stack));
		Result result = this.results.get(stack.getItem());
		if (result != null) {
			tooltip.add(Component.empty());
			tooltip.addAll(FamilyTexts.describe(result));
		}
		tooltip.add(this.clickHint.copy().withStyle(ChatFormatting.YELLOW));
		Component warning = result == null ? null : FamilyTexts.warning(result.status());
		if (warning != null) {
			tooltip.add(Component.empty());
			tooltip.add(warning);
		}
		return tooltip;
	}

	public void setEmptyText(@Nullable Component emptyText) {
		this.emptyText = emptyText;
	}

	@Override
	protected Component getEmptyText() {
		return this.emptyText == null ? InventoryParticles.text("editor.family.coverage.empty") : this.emptyText;
	}
}
