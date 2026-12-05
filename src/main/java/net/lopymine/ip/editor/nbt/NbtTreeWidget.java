package net.lopymine.ip.editor.nbt;

import java.util.*;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.nbt.NbtConditionTree.Segment;
import net.lopymine.ip.element.predicate.nbt.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.*;
import net.minecraft.locale.Language;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.*;
import org.jetbrains.annotations.Nullable;

public class NbtTreeWidget extends LineListWidget<NbtTreeWidget.Row> {

	private static final int INDENT = 10;

	private final Set<String> expanded = new HashSet<>();
	private final Function<Row, RowState> states;
	private final Predicate<Row> highlighted;
	private final Consumer<Row> onClick;

	@Nullable
	private CompoundTag root;
	private boolean initialized;

	public NbtTreeWidget(int x, int y, int width, int height, Function<Row, RowState> states, Predicate<Row> highlighted, Consumer<Row> onClick) {
		super(x, y, width, height);
		this.states = states;
		this.highlighted = highlighted;
		this.onClick = onClick;
	}

	public void resetExpansion() {
		this.expanded.clear();
		this.initialized = false;
	}

	public void setRoot(@Nullable CompoundTag root) {
		this.root = root;
		if (!this.initialized && root != null) {
			this.initialized = true;
			this.expandAll(root, "");
		}
		this.rebuild();
	}

	private void expandAll(Tag tag, String key) {
		if (tag instanceof CompoundTag compound) {
			for (String name : NbtValues.keys(compound)) {
				String childKey = key.isEmpty() ? name : key + "/" + name;
				this.expanded.add(childKey);
				this.expandAll(Objects.requireNonNull(compound.get(name)), childKey);
			}
			return;
		}
		List<Tag> elements = NbtValues.elements(tag);
		for (int i = 0; i < elements.size(); i++) {
			String childKey = key + "/[" + i + "]";
			this.expanded.add(childKey);
			this.expandAll(elements.get(i), childKey);
		}
	}

	public void rebuild() {
		List<Row> rows = new ArrayList<>();
		if (this.root != null) {
			for (String name : NbtValues.keys(this.root)) {
				this.addRows(rows, name, name, Objects.requireNonNull(this.root.get(name)), List.of(), 0, false);
			}
		}
		this.setLines(rows);
	}

	private void addRows(List<Row> rows, String key, String label, Tag tag, List<Segment> parent, int depth, boolean listElement) {
		NbtNodeType type = NbtValues.typeOf(tag);
		if (type == null) {
			return;
		}

		List<Segment> path = new ArrayList<>(parent);
		path.add(new Segment(listElement ? NbtNode.ELEMENT_NAME : label, type));

		boolean expandable = type == NbtNodeType.OBJECT || type == NbtNodeType.LIST;
		Row row = new Row(key, label, tag, List.copyOf(path), depth, type, expandable ? null : NbtValues.valueOf(tag));
		rows.add(row);

		if (!expandable || !this.expanded.contains(key)) {
			return;
		}

		if (tag instanceof CompoundTag compound) {
			for (String name : NbtValues.keys(compound)) {
				this.addRows(rows, key + "/" + name, name, Objects.requireNonNull(compound.get(name)), path, depth + 1, false);
			}
			return;
		}

		List<Tag> elements = NbtValues.elements(tag);
		for (int i = 0; i < elements.size(); i++) {
			this.addRows(rows, key + "/[" + i + "]", "[" + i + "]", elements.get(i), path, depth + 1, true);
		}
	}

	@Override
	protected void renderLine(GuiGraphicsExtractor context, Font font, Row row, int x, int y, int width, boolean hovered) {
		RowState state = this.states.apply(row);
		if (this.highlighted.test(row)) {
			context.fill(x - 2, y - 2, x + width + 2, y + LINE_HEIGHT - 2, EditorStyle.ACCENT_HIGHLIGHT_COLOR);
		} else if (state == RowState.CONDITION) {
			int conditionColor = 0x40FFDD00;
			context.fill(x - 2, y - 2, x + width + 2, y + LINE_HEIGHT - 2, conditionColor);
		}

		int textX = x + row.depth() * INDENT;
		if (row.isExpandable()) {
			context.text(font, Component.literal(this.expanded.contains(row.key()) ? "▾" : "▸"), textX, y, EditorStyle.DETAIL_COLOR);
		}
		textX += INDENT;

		MutableComponent text = Component.literal(row.label()).withStyle(state == RowState.NONE ? ChatFormatting.AQUA : ChatFormatting.YELLOW);
		text.append(Component.literal(": ").withStyle(ChatFormatting.GRAY));
		text.append(getValueText(row));

		int available = x + width - textX;
		context.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(text, available)), textX, y, EditorStyle.TEXT_COLOR);
	}

	private static Component getValueText(Row row) {
		return switch (row.type()) {
			case OBJECT -> Component.literal("{%s}".formatted(NbtValues.keys((CompoundTag) row.tag()).size())).withStyle(ChatFormatting.GRAY);
			case LIST -> Component.literal("[%s]".formatted(NbtValues.elements(row.tag()).size())).withStyle(ChatFormatting.GRAY);
			case STRING -> Component.literal("\"%s\"".formatted(row.value())).withStyle(ChatFormatting.GREEN);
			case INT -> Component.literal(row.tag().toString()).withStyle(ChatFormatting.GOLD);
		};
	}

	@Override
	protected List<Component> getLineTooltip(Row row, double localX) {
		if (this.isChevron(row, localX)) {
			return List.of();
		}

		List<Component> tooltip = new ArrayList<>();
		String path = NbtConditionTree.formatPath(row.path());
		tooltip.add(Component.literal(row.value() == null ? path : path + " = " + row.value()).withStyle(ChatFormatting.WHITE));
		tooltip.add(InventoryParticles.text("editor.nbt.tree.click").withStyle(ChatFormatting.GRAY));
		if (NbtValues.isLossyNumber(row.tag())) {
			tooltip.add(InventoryParticles.text("editor.nbt.tree.lossy", row.value()).withStyle(ChatFormatting.GOLD));
		}
		return tooltip;
	}

	@Override
	protected boolean onLineClicked(Row row, double localX, int button) {
		if (row.isExpandable() && this.isChevron(row, localX)) {
			if (!this.expanded.remove(row.key())) {
				this.expanded.add(row.key());
			}
			this.rebuild();
			return true;
		}
		this.onClick.accept(row);
		return true;
	}

	private boolean isChevron(Row row, double localX) {
		double chevronStart = row.depth() * INDENT;
		return row.isExpandable() && localX >= chevronStart - 2 && localX < chevronStart + INDENT;
	}

	@Override
	protected Component getEmptyText() {
		return InventoryParticles.text("editor.nbt.tree.empty");
	}

	public enum RowState {
		NONE,
		USED,
		CONDITION
	}

	public record Row(String key, String label, Tag tag, List<Segment> path, int depth, NbtNodeType type, @Nullable String value) {

		public boolean isExpandable() {
			return this.type == NbtNodeType.OBJECT || this.type == NbtNodeType.LIST;
		}
	}
}
