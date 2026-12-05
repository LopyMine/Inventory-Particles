package net.lopymine.ip.editor.family;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorItemsIndex;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.screen.ItemGridWidget;
import net.lopymine.ip.editor.widget.EditorScreen;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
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
		Columns columns = this.getColumns(0.45F, 160, 1);
		int top = columns.top();

		this.searchWidget = this.addSearchWidget(columns.leftX(), top, columns.leftWidth(), this.searchWidget, (ignored) -> this.updateItems());

		int gridTop = panelTop(top);
		this.gridWidget = this.addRenderableWidget(new ItemGridWidget(columns.leftX(), gridTop, columns.leftWidth(), columns.bottom() - gridTop, (stack) -> false, (stack) -> Screen.getTooltipFromItem(this.minecraft, stack), this::select));

		this.linesWidget = this.addRenderableWidget(new TextLinesWidget(columns.rightX(), top, columns.rightWidth(), columns.bottom() - top));
		this.linesWidget.setEmptyText(InventoryParticles.text("editor.family.explain.select_hint"));

		this.addCenteredButtonRow(columns.footerTop(), Math.min(EditorStyle.FOOTER_BUTTON_WIDTH, columns.leftWidth()), Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose()));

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
		this.renderTitle(context);
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}
}
