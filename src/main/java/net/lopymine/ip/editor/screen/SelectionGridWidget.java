package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.*;
import lombok.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.widget.EditorScrollArea;
import net.lopymine.ip.utils.InputUtils;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public abstract class SelectionGridWidget<T> extends EditorScrollArea {

	public static final int CELL_SIZE = 20;
	public static final int PADDING = 4;
	public static final int SCROLLBAR_INSET = 2;

	private static final int SELECTED_BORDER_COLOR = 0xFFFFFFFF;

	private final List<T> entries = new ArrayList<>();
	private final Predicate<T> highlighted;
	private final Consumer<T> onSelect;

	@Getter
	@Nullable
	private T selectedEntry;

	@Nullable
	private Set<T> selectedEntries;
	@Nullable
	private T anchorEntry;
	@Nullable
	private Boolean dragSelection;

	@Setter
	@Nullable
	private AbstractWidget overlay;

	public SelectionGridWidget(int x, int y, int width, int height, Predicate<T> highlighted, Consumer<T> onSelect) {
		super(x, y, width, height, Component.empty(), CELL_SIZE);
		this.highlighted = highlighted;
		this.onSelect = onSelect;
	}

	public static int fitColumns(int availableWidth) {
		return Math.max(1, (availableWidth - PADDING * 2 - EditorScrollArea.SCROLLBAR_WIDTH) / CELL_SIZE);
	}

	public static int fitRows(int availableHeight) {
		return Math.max(1, (availableHeight - PADDING * 2) / CELL_SIZE);
	}

	public static int widthFor(int columns) {
		return PADDING * 2 + columns * CELL_SIZE + EditorScrollArea.SCROLLBAR_WIDTH;
	}

	public static int heightFor(int rows) {
		return PADDING * 2 + rows * CELL_SIZE;
	}

	protected abstract void renderEntry(GuiGraphicsExtractor context, T entry, int x, int y);

	protected abstract List<Component> getEntryTooltip(T entry);

	protected int getEntryBackground(T entry) {
		return 0;
	}

	protected void finishEntriesRendering() {
	}

	protected Component getEmptyText() {
		return InventoryParticles.text("editor.items.empty");
	}

	public void setEntries(List<T> entries) {
		this.entries.clear();
		this.entries.addAll(entries);
		this.setScrollAmount(0.0D);
		if (this.selectedEntries == null && this.selectedEntry != null && !entries.contains(this.selectedEntry)) {
			this.select(null);
		}
	}

	public void setMultiSelection(Set<T> selectedEntries) {
		this.selectedEntries = selectedEntries;
	}

	public void setSelectedEntry(@Nullable T entry) {
		this.selectedEntry = entry;
		this.scrollToEntry(entry);
	}

	private void scrollToEntry(@Nullable T entry) {
		int index = entry == null ? -1 : this.entries.indexOf(entry);
		if (index == -1) {
			return;
		}
		int row = index / this.getColumns();
		this.setScrollAmount(Math.max(0, row * CELL_SIZE - (this.getRows() / 2) * CELL_SIZE));
	}

	private void select(@Nullable T entry) {
		if (this.selectedEntries != null && entry != null && !this.selectedEntries.remove(entry)) {
			this.selectedEntries.add(entry);
		}
		this.selectedEntry = entry;
		this.onSelect.accept(entry);
	}

	private void setSelected(T entry, boolean selected) {
		if (this.selectedEntries == null) {
			return;
		}
		boolean changed = selected ? this.selectedEntries.add(entry) : this.selectedEntries.remove(entry);
		if (changed) {
			this.selectedEntry = entry;
			this.onSelect.accept(entry);
		}
	}

	private boolean selectRange(T entry) {
		if (this.selectedEntries == null || this.anchorEntry == null) {
			return false;
		}

		int from = this.entries.indexOf(this.anchorEntry);
		int to = this.entries.indexOf(entry);
		if (from == -1 || to == -1) {
			return false;
		}

		boolean selected = this.selectedEntries.contains(this.anchorEntry);
		for (int i = Math.min(from, to); i <= Math.max(from, to); i++) {
			this.setSelected(this.entries.get(i), selected);
		}
		this.dragSelection = selected;
		return true;
	}

	private void dragSelect(double mouseX, double mouseY, double dragX, double dragY) {
		if (this.dragSelection == null) {
			return;
		}

		int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dragX), Math.abs(dragY)) / (CELL_SIZE / 4.0D)));
		for (int step = 1; step <= steps; step++) {
			double progress = step / (double) steps;
			T entry = this.getEntryAt(mouseX - dragX * (1.0D - progress), mouseY - dragY * (1.0D - progress));
			if (entry != null) {
				this.setSelected(entry, this.dragSelection);
			}
		}
	}

	private boolean isSelected(T entry) {
		return this.selectedEntries != null ? this.selectedEntries.contains(entry) : Objects.equals(entry, this.selectedEntry);
	}

	private int getColumns() {
		return Math.max(1, (this.getWidth() - PADDING * 2 - this.scrollbarWidth()) / CELL_SIZE);
	}

	private int getRows() {
		return Math.max(1, (this.getHeight() - PADDING * 2) / CELL_SIZE);
	}

	private int getTotalRows() {
		return (int) Math.ceil(this.entries.size() / (double) this.getColumns());
	}

	@Override
	protected int contentHeight() {
		return this.getTotalRows() * CELL_SIZE + PADDING * 2;
	}

	@Override
	protected int scrollBarX() {
		return this.getX() + this.getWidth() - PADDING + 2 - this.scrollbarWidth();
	}

	//? if >=26.4 {
	@Override
	protected void extractScrollbar(GuiGraphicsExtractor context) {
	//?} else {
	/*@Override
	protected void extractScrollbar(GuiGraphicsExtractor context, int mouseX, int mouseY) {
	*///?}
		this.setY(this.getY() + SCROLLBAR_INSET);
		this.height -= SCROLLBAR_INSET * 2;

		//? if >=26.4 {
		super.extractScrollbar(context);
		//?} else {
		/*super.extractScrollbar(context, mouseX, mouseY);
		*///?}

		this.height += SCROLLBAR_INSET * 2;
		this.setY(this.getY() - SCROLLBAR_INSET);
	}

	@Nullable
	private T getEntry(int index) {
		return index >= 0 && index < this.entries.size() ? this.entries.get(index) : null;
	}

	//? if >=26.4 {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		float deltaTicks = WidgetUtils.getDeltaTicks();
	//?} else {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	*///?}
		int scroll = (int) this.scrollAmount();
		int columns = this.getColumns();
		int top = this.getY() + PADDING;
		int left = this.getX() + PADDING;

		context.enableScissor(this.getX(), top, this.getX() + this.getWidth(), this.getY() + this.getHeight() - PADDING);

		int firstRow = scroll / CELL_SIZE;
		for (int row = firstRow; row <= firstRow + this.getRows(); row++) {
			for (int column = 0; column < columns; column++) {
				T entry = this.getEntry(row * columns + column);
				if (entry == null) {
					continue;
				}

				int x = left + column * CELL_SIZE;
				int y = top + row * CELL_SIZE - scroll;

				int background = this.getEntryBackground(entry);
				if (background != 0) {
					context.fill(x + 1, y + 1, x + CELL_SIZE - 1, y + CELL_SIZE - 1, background);
				}
				this.renderEntry(context, entry, x + 2, y + 2);
			}
		}
		this.finishEntriesRendering();

		for (int row = firstRow; row <= firstRow + this.getRows(); row++) {
			for (int column = 0; column < columns; column++) {
				T entry = this.getEntry(row * columns + column);
				if (entry == null) {
					continue;
				}

				int x = left + column * CELL_SIZE;
				int y = top + row * CELL_SIZE - scroll;

				if (this.highlighted.test(entry)) {
					drawBorder(context, x + 1, y + 1, EditorStyle.HIGHLIGHT_COLOR);
				}
				if (this.isSelected(entry)) {
					drawBorder(context, x + 1, y + 1, SELECTED_BORDER_COLOR);
				}
			}
		}

		context.disableScissor();

		//? if >=26.4 {
		this.extractScrollbar(context);
		//?} else {
		/*this.extractScrollbar(context, mouseX, mouseY);
		*///?}

		if (this.entries.isEmpty()) {
			EditorStyle.drawCenteredLines(context, Minecraft.getInstance().font, this.getEmptyText(), this.getX() + this.getWidth() / 2, this.getY() + this.getHeight() / 2, this.getWidth() - PADDING * 4, EditorStyle.SECONDARY_TEXT_COLOR);
			return;
		}

		T hovered = this.getEntryAt(mouseX, mouseY);
		if (hovered != null) {
			CursorTooltipPositioner.render(context, this.getEntryTooltip(hovered), mouseX, mouseY);
		}
	}

	@Nullable
	private T getEntryAt(double mouseX, double mouseY) {
		if (!this.isMouseOver(mouseX, mouseY) || mouseX >= this.scrollBarX() || this.isOverlayHovered(mouseX, mouseY)) {
			return null;
		}

		int column = (int) ((mouseX - this.getX() - PADDING) / CELL_SIZE);
		int row = (int) ((mouseY - this.getY() - PADDING + this.scrollAmount()) / CELL_SIZE);
		if (column < 0 || column >= this.getColumns() || row < 0) {
			return null;
		}

		return this.getEntry(row * this.getColumns() + column);
	}

	private boolean isOverlayHovered(double mouseX, double mouseY) {
		return this.overlay != null && WidgetUtils.isVisible(this.overlay) && this.overlay.isMouseOver(mouseX, mouseY);
	}

	private static void drawBorder(GuiGraphicsExtractor context, int x, int y, int color) {
		int size = CELL_SIZE - 2;
		context.fill(x, y, x + size, y + 1, color);
		context.fill(x, y + size - 1, x + size, y + size, color);
		context.fill(x, y, x + 1, y + size, color);
		context.fill(x + size - 1, y, x + size, y + size, color);
	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mouseX = event.x();
		double mouseY = event.y();
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
	*///?}
		this.dragSelection = null;
		if (!this.isMouseOver(mouseX, mouseY)) {
			return false;
		}
		//? if >=1.21.11 {
		if (this.updateScrolling(event)) {
		//?} else {
		/*if (this.updateScrolling(mouseX, mouseY, button)) {
		*///?}
			return true;
		}

		T entry = this.getEntryAt(mouseX, mouseY);
		if (entry == null) {
			return false;
		}

		if (this.selectedEntries == null) {
			this.select(entry);
			return true;
		}

		if (InputUtils.hasShiftDown() && this.selectRange(entry)) {
			return true;
		}

		this.select(entry);
		this.anchorEntry = entry;
		this.dragSelection = this.selectedEntries.contains(entry);
		return true;
	}

	//? if >=1.21.11 {
	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		this.dragSelect(event.x(), event.y(), dragX, dragY);
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		super.onRelease(event);
		this.dragSelection = null;
	}
	//?} else {
	/*@Override
	protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
		this.dragSelect(mouseX, mouseY, dragX, dragY);
	}

	@Override
	public void onRelease(double mouseX, double mouseY) {
		super.onRelease(mouseX, mouseY);
		this.dragSelection = null;
	}
	*///?}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput builder) {

	}
}
