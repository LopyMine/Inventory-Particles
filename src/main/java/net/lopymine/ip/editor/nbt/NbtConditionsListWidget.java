package net.lopymine.ip.editor.nbt;

import com.mojang.serialization.JsonOps;
import java.util.*;
import java.util.function.Predicate;
import lombok.Setter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.nbt.NbtConditionTree.*;
import net.lopymine.ip.element.predicate.nbt.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.*;
import org.jetbrains.annotations.Nullable;

public class NbtConditionsListWidget extends LineListWidget<NbtConditionsListWidget.Line> {

	private final boolean editable;
	private final Predicate<Line> highlighted;
	private final Listener listener;

	@Setter
	private Set<Entry> selection = Collections.newSetFromMap(new IdentityHashMap<>());
	@Setter
	private Map<Entry, Boolean> results = new IdentityHashMap<>();

	public NbtConditionsListWidget(int x, int y, int width, int height, boolean editable, Predicate<Line> highlighted, Listener listener) {
		super(x, y, width, height);
		this.editable = editable;
		this.highlighted = highlighted;
		this.listener = listener;
	}

	@Override
	protected void renderLine(GuiGraphicsExtractor context, Font font, Line line, int x, int y, int width, boolean hovered) {
		if (this.selection.contains(line.entry())) {
			int selectionColor = 0x40FFFFFF;
			context.fill(x - 2, y - 2, x + width + 2, y + LINE_HEIGHT - 2, selectionColor);
			context.fill(x - 2, y - 2, x - 1, y + LINE_HEIGHT - 2, 0xFFFFFFFF);
		} else if (this.highlighted.test(line)) {
			int highlightColor = 0x405080FF;
			context.fill(x - 2, y - 2, x + width + 2, y + LINE_HEIGHT - 2, highlightColor);
		}

		int chipX = x + this.getChipX(line);
		Component chip = this.getChip(line);
		context.text(font, chip, chipX, y, -1);

		int removeArea = 14;
		int statusWidth = 10;
		int textX = chipX + font.width(chip) + 4;
		int textWidth = x + width - removeArea - statusWidth - textX;
		context.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(getText(line), Math.max(0, textWidth))), textX, y, -1);

		Boolean result = this.results.get(line.entry());
		if (result != null) {
			Component status = Component.literal(result ? "✔" : "✘").withStyle(result ? ChatFormatting.GREEN : ChatFormatting.RED);
			context.text(font, status, x + width - removeArea - statusWidth, y, -1);
		}

		if (this.editable && !line.root()) {
			context.text(font, Component.literal("✕").withStyle(hovered ? ChatFormatting.RED : ChatFormatting.GRAY), x + width - removeArea + 4, y, -1);
		}
	}

	private int getChipX(Line line) {
		int indent = 10;
		return line.depth() * indent;
	}

	private Component getChip(Line line) {
		Entry entry = line.entry();
		String key;
		ChatFormatting color;
		if (entry instanceof Group group) {
			key = "editor.nbt.mode.%s%s".formatted(group.getMode().getSerializedName(), line.root() ? ".root" : "");
			color = ChatFormatting.GOLD;
		} else if (entry instanceof Condition condition) {
			key = "editor.nbt.check.%s".formatted(condition.getCheck().name().toLowerCase(Locale.ROOT));
			color = condition.getCheck().isNegated() ? ChatFormatting.RED : ChatFormatting.GREEN;
		} else {
			key = "editor.nbt.check.raw";
			color = ChatFormatting.GRAY;
		}
		return Component.literal("[").append(InventoryParticles.text(key)).append("]").withStyle(color);
	}

	private static Component getText(Line line) {
		Entry entry = line.entry();
		if (entry instanceof Group group) {
			List<Segment> anchor = group.getAnchor();
			if (anchor.size() >= 2 && anchor.get(anchor.size() - 1).name().equals(NbtNode.ELEMENT_NAME)) {
				return InventoryParticles.text("editor.nbt.group.element", anchor.get(anchor.size() - 2).name()).withStyle(ChatFormatting.GRAY);
			}
			return Component.empty();
		}
		if (entry instanceof Condition condition) {
			MutableComponent text = Component.literal(NbtConditionTree.formatPath(condition.getPath()));
			if (condition.getCheck().hasValues() && !condition.getValues().isEmpty()) {
				text.append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
				text.append(Component.literal(String.join(" | ", condition.getValues())).withStyle(ChatFormatting.GOLD));
			}
			return text;
		}
		Raw raw = (Raw) entry;
		List<Segment> prefix = new ArrayList<>(raw.getPrefix());
		prefix.add(new Segment(raw.getNode().getName(), raw.getNode().getType()));
		return Component.literal(NbtConditionTree.formatPath(prefix)).withStyle(ChatFormatting.GRAY);
	}

	@Override
	protected List<Component> getLineTooltip(Line line, double localX) {
		List<Component> tooltip = new ArrayList<>();
		if (this.editable && !line.root() && this.isRemoveButton(localX)) {
			tooltip.add(InventoryParticles.text(line.entry() instanceof Group ? "editor.nbt.remove.group" : "editor.nbt.remove").withStyle(ChatFormatting.RED));
			return tooltip;
		}

		if (this.isChip(line, localX)) {
			tooltip.add(this.getChip(line));
			tooltip.add(InventoryParticles.text(this.getChipDescriptionKey(line)).withStyle(ChatFormatting.GRAY));
			if (this.editable && !(line.entry() instanceof Raw)) {
				tooltip.add(InventoryParticles.text("editor.nbt.chip.click").withStyle(ChatFormatting.YELLOW));
			}
			if (line.entry() instanceof Raw raw) {
				tooltip.addAll(getJsonLines(raw.getNode()));
			}
			return tooltip;
		}

		Component text = getText(line);
		if (!text.getString().isEmpty()) {
			tooltip.add(text);
		}
		Boolean result = this.results.get(line.entry());
		if (result != null) {
			tooltip.add(InventoryParticles.text(result ? "editor.nbt.result.matched" : "editor.nbt.result.not_matched").withStyle(result ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		if (this.editable && !line.root()) {
			tooltip.add(InventoryParticles.text("editor.nbt.select.hint").withStyle(ChatFormatting.GRAY));
		}
		return tooltip;
	}

	private String getChipDescriptionKey(Line line) {
		Entry entry = line.entry();
		if (entry instanceof Group group) {
			return "editor.nbt.mode.%s.description".formatted(group.getMode().getSerializedName());
		}
		if (entry instanceof Condition condition) {
			return "editor.nbt.check.%s.description".formatted(condition.getCheck().name().toLowerCase(Locale.ROOT));
		}
		return "editor.nbt.check.raw.description";
	}

	private static List<Component> getJsonLines(NbtNode node) {
		List<Component> lines = new ArrayList<>();
		String json = NbtNode.CODEC.encodeStart(JsonOps.INSTANCE, node).result().map(Object::toString).orElse("?");
		int maxLines = 6;
		int lineLength = 60;
		for (int i = 0; i < json.length() && lines.size() < maxLines; i += lineLength) {
			lines.add(Component.literal(json.substring(i, Math.min(json.length(), i + lineLength))).withStyle(ChatFormatting.DARK_GRAY));
		}
		return lines;
	}

	@Override
	protected boolean onLineClicked(Line line, double localX, int button) {
		if (this.editable && !line.root() && this.isRemoveButton(localX)) {
			this.listener.onRemove(line);
			return true;
		}
		if (this.editable && this.isChip(line, localX) && !(line.entry() instanceof Raw)) {
			this.listener.onChip(line);
			return true;
		}
		this.listener.onSelect(line);
		return true;
	}

	private boolean isChip(Line line, double localX) {
		int chipX = this.getChipX(line);
		return localX >= chipX && localX < chipX + Minecraft.getInstance().font.width(this.getChip(line));
	}

	private boolean isRemoveButton(double localX) {
		int removeArea = 14;
		return localX >= this.getContentWidth() - removeArea;
	}

	public interface Listener {

		void onChip(Line line);

		void onRemove(Line line);

		void onSelect(Line line);

	}

	public record Line(Entry entry, @Nullable Group parent, int depth, boolean root) {

	}
}
