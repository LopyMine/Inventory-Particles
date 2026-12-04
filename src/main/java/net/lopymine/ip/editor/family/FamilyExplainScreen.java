package net.lopymine.ip.editor.family;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorItemsIndex;
import net.lopymine.ip.editor.screen.ItemGridWidget;
import net.lopymine.ip.editor.widget.EditorScreen;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class FamilyExplainScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final FamilyCoverage coverage;
	private final EditorItemsIndex index;
	@Nullable
	private final Identifier highlighted;
	private final Map<Item, ItemStack> stacks = new IdentityHashMap<>();

	@Nullable
	private Item selected;

	private EditBox searchWidget;
	private ItemGridWidget gridWidget;
	private TextLinesWidget linesWidget;

	public FamilyExplainScreen(@Nullable Screen parent, FamilyCoverage coverage, EditorItemsIndex index, @Nullable Item selected, @Nullable Identifier highlighted) {
		super(InventoryParticles.text("editor.family.explain.title"));
		this.parent = parent;
		this.coverage = coverage;
		this.index = index;
		this.selected = selected;
		this.highlighted = highlighted;
	}

	@Override
	protected void init() {
		int buttonHeight = 20;
		int offset = 6;
		int contentTop = 22;
		int contentBottom = this.height - buttonHeight - offset * 2;
		int leftWidth = Math.max(160, (int) (this.width * 0.45F) - offset * 2);

		String query = this.searchWidget == null ? "" : this.searchWidget.getValue();
		this.searchWidget = new EditBox(this.font, offset, contentTop, leftWidth, buttonHeight, InventoryParticles.text("editor.search"));
		this.searchWidget.setHint(InventoryParticles.text("editor.search").withStyle(ChatFormatting.WHITE));
		this.searchWidget.setValue(query);
		this.searchWidget.setResponder((ignored) -> this.updateItems());
		this.addRenderableWidget(this.searchWidget);

		int gridTop = contentTop + buttonHeight + 2;
		this.gridWidget = new ItemGridWidget(offset, gridTop, leftWidth, contentBottom - gridTop, (stack) -> false, (stack) -> Screen.getTooltipFromItem(this.minecraft, stack), this::select);
		this.addRenderableWidget(this.gridWidget);

		int linesX = leftWidth + offset * 2;
		this.linesWidget = new TextLinesWidget(linesX, contentTop, this.width - linesX - offset, contentBottom - contentTop);
		this.linesWidget.setEmptyText(InventoryParticles.text("editor.family.explain.select_hint"));
		this.addRenderableWidget(this.linesWidget);

		int buttonWidth = Math.min(150, leftWidth);
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
				.bounds((this.width - buttonWidth) / 2, contentBottom + offset, buttonWidth, buttonHeight)
				.build());

		this.updateItems();
		this.updateExplanation();
		this.addReturnToGameButton();
	}

	private ItemStack getStack(Item item) {
		return this.stacks.computeIfAbsent(item, ItemStackUtils::create);
	}

	private void updateItems() {
		List<ItemStack> entries = new ArrayList<>();
		for (Item item : this.index.search(this.searchWidget.getValue(), false)) {
			ItemStack stack = this.getStack(item);
			if (!stack.isEmpty()) {
				entries.add(stack);
			}
		}
		this.gridWidget.setEntries(entries);
		if (this.selected != null) {
			this.gridWidget.setSelectedEntry(this.getStack(this.selected));
		}
	}

	private void select(@Nullable ItemStack stack) {
		if (stack == null) {
			return;
		}
		this.selected = stack.getItem();
		this.updateExplanation();
	}

	private void updateExplanation() {
		if (this.selected == null) {
			this.linesWidget.setText(List.of());
			return;
		}
		this.linesWidget.setText(FamilyTexts.explain(this.selected, this.coverage.explain(this.selected), this.highlighted));
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
		BackgroundRenderer.drawTransparencyBackground(context, this.linesWidget.getX(), this.linesWidget.getY(), this.linesWidget.getWidth(), this.linesWidget.getHeight(), true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		context.centeredText(this.font, this.title, this.width / 2, 8, -1);
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}
}
