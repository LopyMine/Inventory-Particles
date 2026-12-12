package net.lopymine.ip.editor.family;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.family.FamilyCoverage.*;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.family.*;
import net.lopymine.ip.utils.*;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class FamiliesSelectionScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final PackEditSession session;
	private final Consumer<EditorConfigEntry> onPick;

	private FamilyCoverage coverage;
	private Map<Identifier, Stats> stats = Map.of();
	private boolean includeOtherPacks = true;
	private boolean searchByItem;
	private boolean refreshPending;
	private CoverageFilter filter = CoverageFilter.ALL;
	@Nullable
	private EditorConfigEntry selected;

	private EditBox searchWidget;
	private EditBox coverageSearchWidget;
	private FamiliesListWidget listWidget;
	private CoverageGridWidget gridWidget;
	private Button confirmButton;

	public FamiliesSelectionScreen(@Nullable Screen parent, Component title, PackEditSession session, Consumer<EditorConfigEntry> onPick) {
		super(title);
		this.parent = parent;
		this.session = session;
		this.onPick = onPick;
	}

	@Override
	protected void init() {
		this.session.invalidateIndexes();
		this.coverage = FamilyCoverage.create(this.session, null, null);
		this.stats = this.coverage.computeStats();

		Columns columns = this.getColumns(0.5F, 160, 1);
		int leftX = columns.leftX();
		int leftWidth = columns.leftWidth();
		int rightX = columns.rightX();
		int rightWidth = columns.rightWidth();
		int top = columns.top();

		this.searchWidget = this.addSearchWidget(leftX, top, leftWidth, this.searchWidget, (ignored) -> this.updateEntries());
		this.addButtonRow(leftX, nextRow(top), leftWidth,
				Button.builder(this.getSearchModeText(), (button) -> {
					this.searchByItem = !this.searchByItem;
					button.setMessage(this.getSearchModeText());
					this.updateEntries();
				}),
				Button.builder(this.getOtherPacksText(), (button) -> {
					this.includeOtherPacks = !this.includeOtherPacks;
					button.setMessage(this.getOtherPacksText());
					this.updateEntries();
				})
		);

		int listTop = panelTop(nextRow(top));
		this.listWidget = this.addRenderableWidget(new FamiliesListWidget(this.minecraft, leftX, listTop, leftWidth, columns.bottom() - listTop));

		int halfRight = (rightWidth - EditorStyle.BUTTON_GAP) / 2;
		this.coverageSearchWidget = this.addSearchWidget(rightX, top, halfRight, this.coverageSearchWidget, (ignored) -> this.updateCoverage());
		this.addRenderableWidget(Button.builder(FamilyTexts.filter(this.filter), (button) -> {
			this.filter = this.filter.next(InputUtils.hasShiftDown() ? -1 : 1);
			button.setMessage(FamilyTexts.filter(this.filter));
			this.updateCoverage();
		}).bounds(rightX + halfRight + EditorStyle.BUTTON_GAP, top, rightWidth - halfRight - EditorStyle.BUTTON_GAP, EditorStyle.BUTTON_HEIGHT).build());

		int gridTop = panelTop(top);
		this.gridWidget = this.addRenderableWidget(new CoverageGridWidget(rightX, gridTop, rightWidth, columns.bottom() - gridTop, InventoryParticles.text("editor.family.coverage.click"), (stack) -> {
			if (stack != null) {
				this.openExplain(stack.getItem());
			}
		}));

		this.confirmButton = this.addButtonRow(leftX, columns.footerTop(), leftWidth,
				Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm()),
				Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
		).get(0);
		this.addButtonRow(rightX, columns.footerTop(), rightWidth, Button.builder(InventoryParticles.text("editor.family.explain"), (ignored) -> this.openExplain(null)));

		EditorConfigEntry previous = this.selected;
		this.updateEntries();
		if (previous != null) {
			this.listWidget.select(previous.id());
		}
		this.addReturnToGameButton();
		this.addOpenFolderButton(this.session, this.session::getPackFolder);
	}

	private Component getSearchModeText() {
		return InventoryParticles.text(this.searchByItem ? "editor.selection.search_by_item" : "editor.selection.search_by_path");
	}

	private Component getOtherPacksText() {
		return InventoryParticles.text(this.includeOtherPacks ? "editor.selection.other_packs.on" : "editor.selection.other_packs.off");
	}

	private void updateEntries() {
		List<EditorConfigEntry> entries = new ArrayList<>(this.session.getFamilyPackEntries());
		if (this.includeOtherPacks) {
			entries.addAll(this.session.getFamilyOtherEntries());
		}

		String query = this.searchWidget.getValue().trim();
		List<EditorConfigEntry> filtered = new ArrayList<>();
		for (EditorConfigEntry entry : entries) {
			if (query.isEmpty() || (this.searchByItem ? this.catchesItem(entry, query) : entry.matchesPath(query))) {
				filtered.add(entry);
			}
		}

		filtered.sort(Comparator.comparingInt(this::getPriority).reversed());
		this.listWidget.setFamilies(filtered);
		this.onSelected(null);
	}

	private int getPriority(EditorConfigEntry entry) {
		Family family = this.coverage.find(entry.id());
		return family == null ? Integer.MIN_VALUE : family.config().getPriority();
	}

	private boolean catchesItem(EditorConfigEntry entry, String query) {
		Stats familyStats = this.stats.get(entry.id());
		if (familyStats == null) {
			return false;
		}
		String lowered = query.toLowerCase(Locale.ROOT);
		for (Item item : familyStats.getItems()) {
			if (BuiltInRegistries.ITEM.getKey(item).toString().contains(lowered) || item.getName(ItemStackUtils.create(item)).getString().toLowerCase(Locale.ROOT).contains(lowered)) {
				return true;
			}
		}
		return false;
	}

	private void onSelected(@Nullable EditorConfigEntry entry) {
		this.selected = entry;
		this.confirmButton.active = entry != null;
		this.updateCoverage();
	}

	private void updateCoverage() {
		Family family = this.selected == null ? null : this.coverage.find(this.selected.id());
		this.gridWidget.setEmptyText(this.selected == null ? InventoryParticles.text("editor.family.select_hint") : null);
		this.gridWidget.setResults(family == null ? List.of() : this.coverage.evaluateAll(family), this.filter, this.coverageSearchWidget.getValue());
	}

	private void openExplain(@Nullable Item item) {
		ScreenUtils.set(new FamilyExplainScreen(this, this.coverage, this.session.getItemsIndex(), item, this.selected == null ? null : this.selected.id()));
	}

	private void confirm() {
		if (this.selected != null) {
			this.onPick.accept(this.selected);
		}
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		this.listWidget.renderPanel(context);
		BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		if (this.refreshPending) {
			this.refreshPending = false;
			this.rebuildWidgets();
		}
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context);
		this.listWidget.renderEmptyText(context, this.font, InventoryParticles.text(this.includeOtherPacks ? "editor.selection.nothing_found" : "editor.family.empty_pack"));
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private class FamiliesListWidget extends EditorPanelList<FamilyEntry> {

		public FamiliesListWidget(Minecraft minecraft, int x, int y, int width, int height) {
			super(minecraft, x, y, width, height, EditorStyle.ENTRY_HEIGHT);
		}

		public void setFamilies(List<EditorConfigEntry> entries) {
			this.clearEntries();
			for (EditorConfigEntry entry : entries) {
				this.addEntry(new FamilyEntry(entry));
			}
		}

		public void select(Identifier id) {
			for (FamilyEntry entry : this.children()) {
				if (entry.getEntry().id().equals(id)) {
					this.setSelected(entry);
					this.centerScrollOn(entry);
					return;
				}
			}
		}

		@Override
		public void setSelected(@Nullable FamilyEntry entry) {
			super.setSelected(entry);
			FamiliesSelectionScreen.this.onSelected(entry == null ? null : entry.getEntry());
		}
	}

	private class FamilyEntry extends ConfigListEntry<FamilyEntry> {

		@Override
		protected void onDoubleClicked() {
			FamiliesSelectionScreen.this.listWidget.setSelected(this);
			FamiliesSelectionScreen.this.confirm();
		}

		@Nullable
		private final Family family;
		@Nullable
		private final EditorEntries.Icon icon;

		public FamilyEntry(EditorConfigEntry entry) {
			super(entry);
			this.family = FamiliesSelectionScreen.this.coverage.find(entry.id());
			this.icon = FamilyEntries.createIcon(FamiliesSelectionScreen.this.session, this.family == null ? null : this.family.config());
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			Stats familyStats = this.family == null ? null : FamiliesSelectionScreen.this.stats.get(this.family.id());
			int won = familyStats == null ? 0 : familyStats.getWon();
			int lost = familyStats == null ? 0 : familyStats.getLost();
			int priorityColor = this.entry.source() == EditorConfigEntry.Source.PACK ? EditorStyle.PRIORITY_COLOR : EditorStyle.PRIORITY_OTHER_COLOR;
			Component stats = Component.empty()
					.append(InventoryParticles.text("editor.family.entry.catches", won).withStyle(won > 0 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))
					.append(Component.literal(" ; ").withStyle(ChatFormatting.WHITE))
					.append(InventoryParticles.text("editor.family.entry.yields", lost).withStyle(lost > 0 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
			EditorEntries.render(
					context,
					FamiliesSelectionScreen.this.font,
					this.getContentX(),
					this.getContentY(),
					this.getEntryWidth(),
					this.getContentHeight(),
					this.icon,
					Component.literal(this.entry.getShortPath()),
					InventoryParticles.text("editor.family.source.%s".formatted(this.entry.source().getName())),
					InventoryParticles.text("editor.family.entry.priority", this.family == null ? 0 : this.family.config().getPriority()).withStyle((style) -> style.withColor(priorityColor & 0xFFFFFF)),
					stats
			);
			this.renderDeleteIcon(context, mouseX, mouseY);

			if (hovered && !this.isDeleteHovered(mouseX, mouseY)) {
				CursorTooltipPositioner.render(context, this.getTooltip(familyStats), mouseX, mouseY);
			}
		}

		@Override
		protected void requestDelete() {
			EditorDeletion.request(FamiliesSelectionScreen.this, FamiliesSelectionScreen.this.session, this.entry, "editor.delete.auto_particle", () -> FamiliesSelectionScreen.this.refreshPending = true);
		}

		private List<Component> getTooltip(@Nullable Stats familyStats) {
			List<Component> tooltip = this.getPathTooltip();
			if (familyStats != null && !familyStats.getLostTo().isEmpty()) {
				tooltip.add(InventoryParticles.text("editor.family.lost_to").withStyle(ChatFormatting.GOLD));
				familyStats.getLostTo().entrySet().stream()
						.sorted(Map.Entry.<Identifier, Integer>comparingByValue().reversed())
						.forEach((entry) -> tooltip.add(Component.literal("• %s ×%s".formatted(FamilyCoverage.getLabel(entry.getKey()), entry.getValue())).withStyle(ChatFormatting.GRAY)));
			}
			return tooltip;
		}
	}
}
