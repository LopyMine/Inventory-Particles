package net.lopymine.ip.editor.family;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.family.FamilyCoverage.*;
import net.lopymine.ip.editor.family.TextLinesWidget.TextLine;
import net.lopymine.ip.family.FamilyMatcher.Rule;
import net.lopymine.ip.utils.ItemStackUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class FamilyTexts {

	public static MutableComponent rule(Rule rule) {
		return InventoryParticles.text("editor.family.rule.%s".formatted(rule.type().getName()), rule.entry());
	}

	public static MutableComponent family(Family family) {
		return InventoryParticles.text("editor.family.name", family.getLabel(), family.config().getPriority());
	}

	public static List<Component> describe(Result result) {
		List<Component> lines = new ArrayList<>();
		Status status = result.status();
		switch (status) {
			case WINNER -> lines.add(InventoryParticles.text("editor.family.status.winner").withStyle(ChatFormatting.GREEN));
			case OVERRIDDEN -> lines.add(result.winner() == null
					? InventoryParticles.text("editor.family.status.overridden.fallback").withStyle(ChatFormatting.GOLD)
					: InventoryParticles.text("editor.family.status.overridden", family(result.winner())).withStyle(ChatFormatting.GOLD));
			case EXCLUDED -> lines.add(InventoryParticles.text("editor.family.status.excluded").withStyle(ChatFormatting.RED));
			default -> {
				if (warning(status) == null) {
					lines.add(InventoryParticles.text("editor.family.status.%s".formatted(status.getKey())).withStyle(ChatFormatting.GRAY));
				}
			}
		}
		if (result.rule() != null) {
			lines.add(InventoryParticles.text(result.rule().blacklist() ? "editor.family.excluded_by" : "editor.family.matched_by", rule(result.rule())).withStyle(ChatFormatting.GRAY));
		}
		return lines;
	}

	@Nullable
	public static Component warning(Status status) {
		if (status != Status.VANILLA && status != Status.DISABLED && status != Status.OWN_CONFIG) {
			return null;
		}
		return Component.literal("[!] ").append(InventoryParticles.text("editor.family.status.%s".formatted(status.getKey()))).withStyle(ChatFormatting.GOLD);
	}

	public static List<TextLine> explain(Item item, Explanation explanation, @Nullable Identifier highlighted) {
		List<TextLine> lines = new ArrayList<>();
		lines.add(TextLine.of(item.getName(ItemStackUtils.create(item)).copy().withStyle(ChatFormatting.WHITE)));
		lines.add(TextLine.of(Component.literal(explanation.data().id().toString()).withStyle(ChatFormatting.DARK_GRAY)));
		lines.add(TextLine.of(Component.empty()));

		Status blocked = explanation.blocked();
		if (blocked != null) {
			lines.add(TextLine.of(InventoryParticles.text("editor.family.status.%s".formatted(blocked.getKey())).withStyle(ChatFormatting.GOLD)));
			lines.add(TextLine.of(InventoryParticles.text("editor.family.explain.not_applied").withStyle(ChatFormatting.GRAY)));
			return lines;
		}

		if (explanation.checks().isEmpty()) {
			lines.add(TextLine.of(InventoryParticles.text("editor.family.explain.no_matches").withStyle(ChatFormatting.GRAY)));
		} else {
			lines.add(TextLine.of(InventoryParticles.text("editor.family.explain.matches")));
			for (FamilyCheck check : explanation.checks()) {
				lines.add(explainCheck(check, explanation.winner(), highlighted));
			}
		}

		lines.add(TextLine.of(Component.empty()));
		Family winner = explanation.winner();
		if (winner == null) {
			lines.add(TextLine.of(InventoryParticles.text("editor.family.explain.result.none").withStyle(ChatFormatting.GRAY)));
		} else if (winner == explanation.fallback()) {
			lines.add(TextLine.of(InventoryParticles.text("editor.family.explain.result.fallback", family(winner)).withStyle(ChatFormatting.YELLOW)));
		} else {
			lines.add(TextLine.of(InventoryParticles.text("editor.family.explain.result", family(winner)).withStyle(ChatFormatting.GREEN)));
		}
		return lines;
	}

	private static TextLine explainCheck(FamilyCheck check, @Nullable Family winner, @Nullable Identifier highlighted) {
		Family family = check.family();
		MutableComponent name = family(family);
		if (family.id().equals(highlighted)) {
			name.withStyle(ChatFormatting.UNDERLINE);
		}

		Component rule = rule(check.rule());
		if (check.rule().blacklist()) {
			return TextLine.of(InventoryParticles.text("editor.family.explain.excluded", name, rule).withStyle(ChatFormatting.RED), 1);
		}
		if (!family.hasParticles()) {
			return TextLine.of(InventoryParticles.text("editor.family.explain.no_particles", name, rule).withStyle(ChatFormatting.GRAY), 1);
		}
		if (family == winner) {
			return TextLine.of(InventoryParticles.text("editor.family.explain.winner", name, rule).withStyle(ChatFormatting.GREEN), 1);
		}
		return TextLine.of(InventoryParticles.text("editor.family.explain.lower", name, rule).withStyle(ChatFormatting.GOLD), 1);
	}

	public static Component filter(CoverageFilter filter) {
		return InventoryParticles.text("editor.family.filter", InventoryParticles.text("editor.family.filter.%s".formatted(filter.getKey())));
	}
}
