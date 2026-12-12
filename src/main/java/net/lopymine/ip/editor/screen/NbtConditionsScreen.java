package net.lopymine.ip.editor.screen;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.nbt.*;
import net.lopymine.ip.editor.nbt.NbtConditionTree.*;
import net.lopymine.ip.editor.nbt.NbtConditionsListWidget.Line;
import net.lopymine.ip.editor.nbt.NbtTreeWidget.*;
import net.lopymine.ip.editor.widget.EditorScreen;
import net.lopymine.ip.element.predicate.nbt.*;
import net.lopymine.ip.utils.*;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.locale.Language;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class NbtConditionsScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final ParticleHolder holder;
	private final boolean editable;
	private final Runnable onChange;

	private final Set<Entry> selection = Collections.newSetFromMap(new IdentityHashMap<>());
	private final List<Condition> conditions = new ArrayList<>();

	@Nullable
	private Group root;
	private NbtTreeWidget treeWidget;
	private NbtConditionsListWidget conditionsWidget;
	private Button groupButton;
	private Button ungroupButton;
	private Button deleteButton;
	private Button doneButton;
	private Button previousSlotsButton;
	private Button nextSlotsButton;

	private int slotsX;
	private int slotsY;
	private int slotsWidth;
	private int slotsCount;
	private int slotsOffset;

	@Nullable
	private DropdownWidget menu;
	@Nullable
	private NbtSpawnPredicate.Evaluation evaluation;

	private double lastMouseX;
	private double lastMouseY;

	public NbtConditionsScreen(@Nullable Screen parent, ParticleHolder holder, boolean editable, Runnable onChange) {
		super(InventoryParticles.text("editor.nbt.title"));
		this.parent = parent;
		this.holder = holder;
		this.editable = editable;
		this.onChange = onChange;
	}

	@Override
	protected void init() {
		int buttonHeight = EditorStyle.BUTTON_HEIGHT;
		int gap = EditorStyle.BUTTON_GAP;
		int labelOffset = 3;
		int top = EditorStyle.CONTENT_TOP + this.font.lineHeight + labelOffset;
		int slotSize = 20;
		int arrowWidth = 12;

		if (this.root == null) {
			this.root = NbtConditionTree.parse(this.holder.getMatch(), this.holder.getNbtCondition());
		}
		this.menu = null;

		Columns columns = this.getColumns(0.5F, 0, 2);
		int offset = columns.leftX();
		int contentBottom = columns.bottom();
		int firstRow = columns.footerTop();
		int secondRow = nextRow(firstRow);
		int treeWidth = columns.leftWidth();

		this.treeWidget = new NbtTreeWidget(offset, top, treeWidth, contentBottom - top, this::getRowState, this::isRowHighlighted, this::openRowMenu);
		this.addRenderableWidget(this.treeWidget);

		this.previousSlotsButton = this.addRenderableWidget(Button.builder(Component.literal("‹"), (button) -> this.scrollSlots(-1))
				.bounds(offset, firstRow, arrowWidth, buttonHeight)
				.build());
		Button addButton = this.addRenderableWidget(Button.builder(Component.literal("+"), (button) -> ItemSelectionScreen.openSamples(this.holder, EditorItemsIndex.create()))
				.bounds(offset + treeWidth - slotSize, firstRow, slotSize, buttonHeight)
				.build());
		addButton.setTooltip(Tooltip.create(InventoryParticles.text("editor.nbt.item.add")));
		this.nextSlotsButton = this.addRenderableWidget(Button.builder(Component.literal("›"), (button) -> this.scrollSlots(1))
				.bounds(addButton.getX() - EditorStyle.ROW_GAP - arrowWidth, firstRow, arrowWidth, buttonHeight)
				.build());

		this.slotsX = offset + arrowWidth + EditorStyle.ROW_GAP;
		this.slotsY = firstRow;
		this.slotsWidth = this.nextSlotsButton.getX() - EditorStyle.ROW_GAP - this.slotsX;
		this.slotsCount = Math.max(0, this.slotsWidth / slotSize);

		int listX = columns.rightX();
		int listWidth = columns.rightWidth();
		this.conditionsWidget = new NbtConditionsListWidget(listX, top, listWidth, contentBottom - top, this.editable, this::isLineHighlighted, new NbtConditionsListWidget.Listener() {
			@Override
			public void onChip(Line line) {
				NbtConditionsScreen.this.switchChip(line);
			}

			@Override
			public void onSelect(Line line) {
				NbtConditionsScreen.this.select(line);
			}
		});
		this.conditionsWidget.setSelection(this.selection);
		this.addRenderableWidget(this.conditionsWidget);

		int thirdWidth = (listWidth - gap * 2) / 3;
		this.groupButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.nbt.group"), (button) -> this.openGroupMenu())
				.bounds(listX, firstRow, thirdWidth, buttonHeight)
				.build());
		this.groupButton.setTooltip(Tooltip.create(InventoryParticles.text("editor.nbt.group.tooltip")));
		this.ungroupButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.nbt.ungroup"), (button) -> this.ungroupSelected())
				.bounds(listX + thirdWidth + gap, firstRow, thirdWidth, buttonHeight)
				.build());
		this.ungroupButton.setTooltip(Tooltip.create(InventoryParticles.text("editor.nbt.ungroup.tooltip")));
		int deleteX = listX + (thirdWidth + gap) * 2;
		this.deleteButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.nbt.delete"), (button) -> this.deleteSelected())
				.bounds(deleteX, firstRow, listX + listWidth - deleteX, buttonHeight)
				.build());
		this.deleteButton.setTooltip(Tooltip.create(InventoryParticles.text("editor.nbt.delete.tooltip")));

		this.doneButton = this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> this.onClose())
				.bounds(listX, secondRow, listWidth, buttonHeight)
				.build());

		this.refresh();

		this.addReturnToGameButton();
	}

	private Group getRoot() {
		return Objects.requireNonNull(this.root);
	}

	private ItemStack getDefaultStack() {
		return this.holder.getItemOrTag().left()
				.filter((cachedItem) -> !EditorItems.isUnknown(cachedItem))
				.map((cachedItem) -> ItemStackUtils.create(cachedItem.getItem()))
				.orElse(ItemStack.EMPTY);
	}

	private ItemStack getSample() {
		ItemStack sample = EditorSamples.get(this.holder);
		if (sample != null) {
			return sample;
		}
		ItemStack defaultStack = this.getDefaultStack();
		List<ItemStack> samples = EditorSamples.getAll(this.holder);
		return defaultStack.isEmpty() && !samples.isEmpty() ? samples.get(0) : defaultStack;
	}

	private List<Slot> getSlots() {
		List<Slot> slots = new ArrayList<>();
		ItemStack defaultStack = this.getDefaultStack();
		if (!defaultStack.isEmpty()) {
			slots.add(new Slot(defaultStack, true));
		}
		for (ItemStack stack : EditorSamples.getAll(this.holder)) {
			slots.add(new Slot(stack, false));
		}
		return slots;
	}

	private boolean isActive(Slot slot) {
		if (slot.isDefault()) {
			return EditorSamples.get(this.holder) == null;
		}
		return this.getSample() == slot.stack();
	}

	private boolean isOverSlots(double mouseX, double mouseY) {
		int slotSize = 20;
		return mouseY >= this.slotsY && mouseY < this.slotsY + slotSize && mouseX >= this.treeWidget.getX() && mouseX < this.treeWidget.getX() + this.treeWidget.getWidth();
	}

	@Nullable
	private Slot getSlotAt(double mouseX, double mouseY) {
		int slotSize = 20;
		if (mouseY < this.slotsY || mouseY >= this.slotsY + slotSize || mouseX < this.slotsX) {
			return null;
		}
		int index = (int) ((mouseX - this.slotsX) / slotSize);
		if (index >= this.slotsCount) {
			return null;
		}
		List<Slot> slots = this.getSlots();
		int slotIndex = this.slotsOffset + index;
		return slotIndex < slots.size() ? slots.get(slotIndex) : null;
	}

	private void scrollSlots(int amount) {
		this.slotsOffset += amount;
		this.updateSlotButtons();
	}

	private void updateSlotButtons() {
		int size = this.getSlots().size();
		this.slotsOffset = Math.max(0, Math.min(this.slotsOffset, size - this.slotsCount));
		this.previousSlotsButton.active = this.slotsOffset > 0;
		this.nextSlotsButton.active = this.slotsOffset + this.slotsCount < size;
	}

	private void refresh() {
		this.treeWidget.setRoot(NbtSpawnPredicate.encode(this.getSample()));
		this.updateSlotButtons();
		this.refreshConditions();
	}

	private void refreshConditions() {
		Group root = this.getRoot();
		this.selection.removeIf((entry) -> NbtConditionTree.findParent(root, entry) == null);

		this.conditions.clear();
		NbtConditionTree.collectConditions(root, this.conditions);

		ItemStack sample = this.getSample();
		this.evaluation = new NbtSpawnPredicate(this.holder.getName(), this.holder.getNbtCondition(), this.holder.getMatch()).evaluate(sample);

		List<Line> lines = new ArrayList<>();
		Map<Entry, Boolean> results = new IdentityHashMap<>();
		lines.add(new Line(root, null, 0, true));
		if (!root.getEntries().isEmpty()) {
			results.put(root, this.evaluation.matched());
		}
		this.addLines(lines, results, root, 1, sample);

		this.conditionsWidget.setLines(lines);
		this.conditionsWidget.setResults(results);
		this.updateButtons();
	}

	private void addLines(List<Line> lines, Map<Entry, Boolean> results, Group group, int depth, ItemStack sample) {
		for (Entry entry : group.getEntries()) {
			lines.add(new Line(entry, group, depth, false));
			results.put(entry, NbtConditionTree.test(entry, group.getAnchor(), sample));
			if (entry instanceof Group child) {
				this.addLines(lines, results, child, depth + 1, sample);
			}
		}
	}

	private void updateButtons() {
		this.groupButton.active = this.editable && NbtConditionTree.canGroup(this.getRoot(), this.getOrderedSelection());
		this.ungroupButton.active = this.editable && this.getSelectedGroup() != null;
		this.deleteButton.active = this.editable && !this.selection.isEmpty();
	}

	private List<Entry> getOrderedSelection() {
		List<Entry> ordered = new ArrayList<>();
		this.collectSelected(this.getRoot(), ordered);
		return ordered;
	}

	private void collectSelected(Group group, List<Entry> ordered) {
		for (Entry entry : group.getEntries()) {
			if (this.selection.contains(entry)) {
				ordered.add(entry);
			}
			if (entry instanceof Group child) {
				this.collectSelected(child, ordered);
			}
		}
	}

	@Nullable
	private Group getSelectedGroup() {
		if (this.selection.size() != 1) {
			return null;
		}
		return this.selection.iterator().next() instanceof Group group ? group : null;
	}

	private void commit() {
		Group root = this.getRoot();
		NbtConditionTree.prune(root);
		this.holder.setMatch(root.getMode());
		this.holder.setNbtCondition(new HashSet<>(NbtConditionTree.serialize(root)));
		this.onChange.run();
		this.refreshConditions();
	}

	private RowState getRowState(Row row) {
		RowState state = RowState.NONE;
		for (Condition condition : this.conditions) {
			if (condition.getPath().equals(row.path())) {
				return RowState.CONDITION;
			}
			if (NbtConditionTree.startsWith(condition.getPath(), row.path())) {
				state = RowState.USED;
			}
		}
		return state;
	}

	private boolean isRowHighlighted(Row row) {
		Line line = this.conditionsWidget == null ? null : this.conditionsWidget.getHoveredLine();
		if (line == null || line.root()) {
			return false;
		}
		Entry entry = line.entry();
		if (entry instanceof Condition condition) {
			return condition.getPath().equals(row.path());
		}
		if (entry instanceof Group group) {
			return group.getAnchor().equals(row.path());
		}
		return false;
	}

	private boolean isLineHighlighted(Line line) {
		Row row = this.treeWidget == null ? null : this.treeWidget.getHoveredLine();
		return row != null && line.entry() instanceof Condition condition && condition.getPath().equals(row.path());
	}

	private void openRowMenu(Row row) {
		if (!this.editable) {
			return;
		}

		List<Component> labels = new ArrayList<>();
		List<Runnable> actions = new ArrayList<>();
		String value = row.value();
		if (value != null) {
			String shown = value.length() > 32 ? value.substring(0, 32) + "…" : value;
			labels.add(InventoryParticles.text("editor.nbt.menu.equals", shown));
			actions.add(() -> this.addCondition(row, Check.EQUALS, value));
			labels.add(InventoryParticles.text("editor.nbt.menu.not_equals", shown));
			actions.add(() -> this.addCondition(row, Check.NOT_EQUALS, value));
		}
		labels.add(InventoryParticles.text("editor.nbt.menu.exists"));
		actions.add(() -> this.addCondition(row, Check.EXISTS, null));
		labels.add(InventoryParticles.text("editor.nbt.menu.not_exists"));
		actions.add(() -> this.addCondition(row, Check.NOT_EXISTS, null));
		if (row.type() == NbtNodeType.LIST) {
			labels.add(InventoryParticles.text("editor.nbt.menu.list_empty"));
			actions.add(() -> this.addCondition(row, Check.EQUALS, NbtValues.EMPTY_LIST));
			labels.add(InventoryParticles.text("editor.nbt.menu.list_not_empty"));
			actions.add(() -> this.addCondition(row, Check.EQUALS, NbtValues.NOT_EMPTY_LIST));
		}

		this.openMenu(this.lastMouseX, this.lastMouseY, labels, actions);
	}

	private void addCondition(Row row, Check check, @Nullable String value) {
		Group root = this.getRoot();
		Entry selected = this.selection.size() == 1 ? this.selection.iterator().next() : null;
		Group selectedGroup = selected instanceof Group group ? group : selected == null ? null : NbtConditionTree.findParent(root, selected);
		NbtConditionTree.addCondition(NbtConditionTree.getTargetGroup(root, selectedGroup, row.path()), row.path(), check, value);
		this.commit();
	}

	private void openGroupMenu() {
		List<Component> labels = new ArrayList<>();
		List<Runnable> actions = new ArrayList<>();
		for (NbtNodeMatch mode : List.of(NbtNodeMatch.ALL, NbtNodeMatch.ANY, NbtNodeMatch.NONE)) {
			labels.add(InventoryParticles.text("editor.nbt.mode.%s".formatted(mode.getSerializedName())));
			actions.add(() -> this.groupSelected(mode));
		}
		this.openMenu(this.groupButton.getX(), this.groupButton.getY() + this.groupButton.getHeight(), labels, actions);
	}

	private void groupSelected(NbtNodeMatch mode) {
		Group group = NbtConditionTree.group(this.getRoot(), this.getOrderedSelection(), mode);
		if (group == null) {
			return;
		}
		this.selection.clear();
		this.selection.add(group);
		this.commit();
	}

	private void ungroupSelected() {
		Group group = this.getSelectedGroup();
		if (group == null) {
			return;
		}
		NbtConditionTree.ungroup(this.getRoot(), group);
		this.selection.clear();
		this.commit();
	}

	private void switchChip(Line line) {
		Entry entry = line.entry();
		if (entry instanceof Group group) {
			NbtNodeMatch[] modes = {NbtNodeMatch.ALL, NbtNodeMatch.ANY, NbtNodeMatch.NONE};
			int index = Arrays.asList(modes).indexOf(group.getMode());
			group.setMode(modes[(index + 1) % modes.length]);
		} else if (entry instanceof Condition condition) {
			condition.setCheck(condition.getCheck().negate());
		}
		this.commit();
	}

	private void deleteSelected() {
		Group root = this.getRoot();
		for (Entry entry : this.getOrderedSelection()) {
			NbtConditionTree.remove(root, entry);
		}
		this.selection.clear();
		this.commit();
	}

	private void select(Line line) {
		if (line.root()) {
			this.selection.clear();
		} else if (InputUtils.hasControlDown() || InputUtils.hasShiftDown()) {
			if (!this.selection.remove(line.entry())) {
				this.selection.add(line.entry());
			}
		} else if (this.selection.size() == 1 && this.selection.contains(line.entry())) {
			this.selection.clear();
		} else {
			this.selection.clear();
			this.selection.add(line.entry());
		}
		this.updateButtons();
	}

	private void openMenu(double x, double y, List<Component> labels, List<Runnable> actions) {
		int width = 0;
		for (Component label : labels) {
			width = Math.max(width, this.font.width(label));
		}
		width += 12;
		int height = labels.size() * DropdownWidget.ROW_HEIGHT + 2;

		int menuX = (int) Math.max(2, Math.min(x, this.width - width - 2));
		int menuY = (int) Math.max(2, Math.min(y, this.height - height - 2));
		this.menu = new DropdownWidget(menuX, menuY, width, 0, (index) -> {
			this.menu = null;
			actions.get(index).run();
		});
		this.menu.setOptions(labels, -1, this.height);
		WidgetUtils.setVisible(this.menu, true);
	}

	private boolean clickSlot(double mouseX, double mouseY) {
		Slot slot = this.getSlotAt(mouseX, mouseY);
		if (slot == null) {
			return false;
		}
		EditorSamples.setActive(this.holder, slot.isDefault() ? null : slot.stack());
		this.treeWidget.resetExpansion();
		this.refresh();
		return true;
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
		this.lastMouseX = mouseX;
		this.lastMouseY = mouseY;
		if (this.menu != null && WidgetUtils.isVisible(this.menu)) {
			//? if >=1.21.11 {
			if (this.menu.mouseClicked(event, doubled)) {
			//?} else {
			/*if (this.menu.mouseClicked(mouseX, mouseY, button)) {
			*///?}
				return true;
			}
			this.menu = null;
			return true;
		}
		if (this.clickSlot(mouseX, mouseY)) {
			return true;
		}
		//? if >=1.21.11 {
		return super.mouseClicked(event, doubled);
		//?} else {
		/*return super.mouseClicked(mouseX, mouseY, button);
		*///?}
	}

	//? if >=1.21.1 {
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (this.menu != null && WidgetUtils.isVisible(this.menu) && this.menu.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) {
			return true;
		}
		double amount = verticalAmount != 0 ? verticalAmount : horizontalAmount;
		if (amount != 0 && this.isOverSlots(mouseX, mouseY)) {
			this.scrollSlots(amount > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}
	//?} else {
	/*@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
		if (this.menu != null && WidgetUtils.isVisible(this.menu) && this.menu.mouseScrolled(mouseX, mouseY, verticalAmount)) {
			return true;
		}
		if (verticalAmount != 0 && this.isOverSlots(mouseX, mouseY)) {
			this.scrollSlots(verticalAmount > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, verticalAmount);
	}
	*///?}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		BackgroundRenderer.drawTransparencyBackground(context, this.treeWidget.getX(), this.treeWidget.getY(), this.treeWidget.getWidth(), this.treeWidget.getHeight(), true);
		BackgroundRenderer.drawTransparencyBackground(context, this.conditionsWidget.getX(), this.conditionsWidget.getY(), this.conditionsWidget.getWidth(), this.conditionsWidget.getHeight(), true);
		int slotSize = 20;
		BackgroundRenderer.drawTransparencyBackground(context, this.slotsX, this.slotsY, this.slotsWidth, slotSize, true);
		BackgroundRenderer.drawTransparencyBackground(context, this.treeWidget.getX(), this.doneButton.getY(), this.treeWidget.getWidth(), this.doneButton.getHeight(), true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		boolean blocked = this.menu != null && WidgetUtils.isVisible(this.menu) && this.menu.isMouseOver(mouseX, mouseY);
		int screenMouseX = blocked ? -1 : mouseX;
		int screenMouseY = blocked ? -1 : mouseY;

		this.renderScreen(context, screenMouseX, screenMouseY, deltaTicks);
		this.renderTitle(context);
		this.renderLabel(context, InventoryParticles.text("editor.nbt.tree.title"), this.treeWidget);
		this.renderLabel(context, InventoryParticles.text("editor.nbt.conditions.title"), this.conditionsWidget);

		Slot hoveredSlot = this.renderSlots(context, screenMouseX, screenMouseY);
		boolean statusHovered = this.renderStatus(context, screenMouseX, screenMouseY);

		if (this.getRoot().getEntries().isEmpty()) {
			int hintY = this.conditionsWidget.getY() + LineListWidget.PADDING + LineListWidget.LINE_HEIGHT * 2;
			int hintWidth = this.conditionsWidget.getWidth() - LineListWidget.PADDING * 4;
			for (FormattedCharSequence line : this.font.split(InventoryParticles.text("editor.nbt.conditions.empty"), hintWidth)) {
				context.centeredText(this.font, line, this.conditionsWidget.getX() + this.conditionsWidget.getWidth() / 2, hintY, EditorStyle.SECONDARY_TEXT_COLOR);
				hintY += this.font.lineHeight + 1;
			}
		}

		if (this.menu != null && WidgetUtils.isVisible(this.menu)) {
			WidgetUtils.pushAbove(context);
			WidgetUtils.render(this.menu, context, mouseX, mouseY, deltaTicks);
			WidgetUtils.popAbove(context);
		}

		if (hoveredSlot != null) {
			List<Component> tooltip = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, hoveredSlot.stack()));
			if (hoveredSlot.isDefault()) {
				tooltip.add(InventoryParticles.text("editor.nbt.item.default").withStyle(ChatFormatting.GRAY));
			}
			tooltip.add(InventoryParticles.text("editor.nbt.item.select").withStyle(ChatFormatting.YELLOW));
			CursorTooltipPositioner.render(context, tooltip, mouseX, mouseY);
		} else if (statusHovered) {
			CursorTooltipPositioner.render(context, List.of(InventoryParticles.text("editor.nbt.status.see_tree")), mouseX, mouseY);
		}
	}

	private void renderLabel(GuiGraphicsExtractor context, Component label, AbstractWidget widget) {
		int labelOffset = 3;
		int labelIndent = 2;
		int y = widget.getY() - this.font.lineHeight - labelOffset;
		context.text(this.font, Language.getInstance().getVisualOrder(this.font.substrByWidth(label, widget.getWidth() - labelIndent)), widget.getX() + labelIndent, y, EditorStyle.TEXT_COLOR);
	}

	@Nullable
	private Slot renderSlots(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		int slotSize = 20;
		int top = this.slotsY;
		Slot hovered = this.getSlotAt(mouseX, mouseY);
		List<Slot> slots = this.getSlots();
		int visible = Math.min(this.slotsCount, slots.size() - this.slotsOffset);
		for (int i = 0; i < visible; i++) {
			Slot slot = slots.get(this.slotsOffset + i);
			int x = this.slotsX + i * slotSize;
			EditorStyle.drawSlot(context, x, top, slotSize, this.isActive(slot), slot == hovered);
			context.item(slot.stack(), x + 2, top + 2);
		}
		return hovered;
	}

	private boolean renderStatus(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		MutableComponent text = Component.empty();
		if (!this.editable) {
			text.append(InventoryParticles.text("editor.nbt.read_only").withStyle(ChatFormatting.GOLD)).append("   ");
		}
		boolean empty = this.getRoot().getEntries().isEmpty() || this.evaluation == null;
		if (empty) {
			text.append(InventoryParticles.text("editor.nbt.status.none").withStyle(ChatFormatting.GRAY));
		} else if (this.evaluation.matched()) {
			text.append(InventoryParticles.text("editor.nbt.status.matched").withStyle(ChatFormatting.GREEN));
		} else {
			text.append(InventoryParticles.text("editor.nbt.status.not_matched").withStyle(ChatFormatting.RED));
		}

		int padding = EditorStyle.SCREEN_OFFSET;
		int areaX = this.treeWidget.getX();
		int areaY = this.doneButton.getY();
		int areaWidth = this.treeWidget.getWidth();
		int areaHeight = this.doneButton.getHeight();
		int y = areaY + (areaHeight - this.font.lineHeight) / 2 + 1;
		context.text(this.font, Language.getInstance().getVisualOrder(this.font.substrByWidth(text, areaWidth - padding * 2)), areaX + padding, y, EditorStyle.TEXT_COLOR);

		return !empty && !this.evaluation.matched() && mouseX >= areaX && mouseX < areaX + areaWidth && mouseY >= areaY && mouseY < areaY + areaHeight;
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private record Slot(ItemStack stack, boolean isDefault) {

	}
}
