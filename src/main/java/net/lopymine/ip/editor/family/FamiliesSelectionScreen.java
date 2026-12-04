package net.lopymine.ip.editor.family;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.particle.PaletteTextures;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.family.FamilyCoverage.*;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.generation.TextureGenerationManager;
import net.lopymine.ip.utils.*;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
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
		int buttonHeight = 20;
		int offset = 6;
		int border = 2;
		int entryHeight = 24;
		int contentTop = 22;

		this.coverage = FamilyCoverage.create(this.session, null, null);
		this.stats = this.coverage.computeStats();

		int listWidth = Math.max(160, this.width / 2 - offset * 2);
		int contentBottom = this.height - buttonHeight - offset * 2;

		String query = this.searchWidget == null ? "" : this.searchWidget.getValue();
		this.searchWidget = new EditBox(this.font, offset, contentTop, listWidth, buttonHeight, InventoryParticles.text("editor.search"));
		this.searchWidget.setHint(InventoryParticles.text("editor.search").withStyle(ChatFormatting.WHITE));
		this.searchWidget.setValue(query);
		this.searchWidget.setResponder((ignored) -> this.updateEntries());
		this.addRenderableWidget(this.searchWidget);

		int y = contentTop + buttonHeight + 2;
		this.addRenderableWidget(Button.builder(this.getSearchModeText(), (button) -> {
			this.searchByItem = !this.searchByItem;
			button.setMessage(this.getSearchModeText());
			this.updateEntries();
		}).bounds(offset, y, listWidth / 2 - 2, buttonHeight).build());

		this.addRenderableWidget(Button.builder(this.getOtherPacksText(), (button) -> {
			this.includeOtherPacks = !this.includeOtherPacks;
			button.setMessage(this.getOtherPacksText());
			this.updateEntries();
		}).bounds(offset + listWidth / 2 + 2, y, listWidth / 2 - 2, buttonHeight).build());

		int listTop = y + buttonHeight + 2;
		this.listWidget = new FamiliesListWidget(this.minecraft, offset + border, listTop + border, listWidth - border * 2, contentBottom - listTop - border * 2, entryHeight);
		this.addRenderableWidget(this.listWidget);

		int gridX = listWidth + offset * 2;
		int gridWidth = this.width - gridX - offset;
		int halfGrid = (gridWidth - 4) / 2;

		String coverageQuery = this.coverageSearchWidget == null ? "" : this.coverageSearchWidget.getValue();
		this.coverageSearchWidget = new EditBox(this.font, gridX, contentTop, halfGrid, buttonHeight, InventoryParticles.text("editor.search"));
		this.coverageSearchWidget.setHint(InventoryParticles.text("editor.search").withStyle(ChatFormatting.WHITE));
		this.coverageSearchWidget.setValue(coverageQuery);
		this.coverageSearchWidget.setResponder((ignored) -> this.updateCoverage());
		this.addRenderableWidget(this.coverageSearchWidget);

		this.addRenderableWidget(Button.builder(FamilyTexts.filter(this.filter), (button) -> {
			this.filter = this.filter.next(InputUtils.hasShiftDown() ? -1 : 1);
			button.setMessage(FamilyTexts.filter(this.filter));
			this.updateCoverage();
		}).bounds(gridX + halfGrid + 4, contentTop, gridWidth - halfGrid - 4, buttonHeight).build());

		int gridTop = contentTop + buttonHeight + 2;
		this.gridWidget = new CoverageGridWidget(gridX, gridTop, gridWidth, contentBottom - gridTop, InventoryParticles.text("editor.family.coverage.click"), (stack) -> {
			if (stack != null) {
				this.openExplain(stack.getItem());
			}
		});
		this.addRenderableWidget(this.gridWidget);

		int buttonY = contentBottom + offset;
		int buttonWidth = listWidth / 2 - 2;
		this.confirmButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm())
				.bounds(offset, buttonY, buttonWidth, buttonHeight)
				.build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
				.bounds(offset + buttonWidth + 4, buttonY, buttonWidth, buttonHeight)
				.build());

		this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family.explain"), (ignored) -> this.openExplain(null))
				.bounds(gridX, buttonY, gridWidth, buttonHeight)
				.build());

		EditorConfigEntry previous = this.selected;
		this.updateEntries();
		if (previous != null) {
			this.listWidget.select(previous.id());
		}
		this.addReturnToGameButton();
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
		int border = 2;
		BackgroundRenderer.drawTransparencyBackground(
				context,
				this.listWidget.getX() - border,
				this.listWidget.getY() - border,
				this.listWidget.getWidth() + border * 2,
				this.listWidget.getHeight() + border * 2,
				true
		);
		BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		if (this.refreshPending) {
			this.refreshPending = false;
			this.rebuildWidgets();
		}
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		context.centeredText(this.font, this.title, this.width / 2, 8, -1);

		if (this.listWidget.children().isEmpty()) {
			Component hint = InventoryParticles.text(this.includeOtherPacks ? "editor.selection.nothing_found" : "editor.family.empty_pack");
			context.centeredText(this.font, hint, this.listWidget.getX() + this.listWidget.getWidth() / 2, this.listWidget.getY() + 20, -6250336);
		}
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private class FamiliesListWidget extends EditorList<FamilyEntry> {

		public FamiliesListWidget(Minecraft minecraft, int x, int y, int width, int height, int entryHeight) {
			super(minecraft, x, y, width, height, entryHeight);
			this.disableChrome();
		}

		@Override
		public int getRowWidth() {
			return this.width - 30;
		}

		//? if >=1.21.11 {
		@Override
		protected int scrollBarX() {
			int scrollbarOffset = 1;
			return super.scrollBarX() + scrollbarOffset;
		}
		//?} else {
		/*@Override
		protected int getScrollbarPosition() {
			int scrollbarOffset = -1;
			return super.getScrollbarPosition() + scrollbarOffset;
		}
		*///?}

		//? if >=1.21.1 {
		@Override
		protected void extractListBackground(GuiGraphicsExtractor context) {

		}

		@Override
		protected void extractListSeparators(GuiGraphicsExtractor context) {

		}
		//?}

		public void setFamilies(List<EditorConfigEntry> entries) {
			this.clearEntries();
			for (EditorConfigEntry entry : entries) {
				this.addEntry(new FamilyEntry(entry));
			}
		}

		public void select(Identifier id) {
			for (FamilyEntry entry : this.children()) {
				if (entry.entry.id().equals(id)) {
					this.setSelected(entry);
					this.centerScrollOn(entry);
					return;
				}
			}
		}

		@Override
		public void setSelected(@Nullable FamilyEntry entry) {
			super.setSelected(entry);
			FamiliesSelectionScreen.this.onSelected(entry == null ? null : entry.entry);
		}
	}

	private class FamilyEntry extends EditorListEntry<FamilyEntry> {

		private final EditorConfigEntry entry;
		@Nullable
		private final Family family;
		@Nullable
		private final FamilyEntries.Icon icon;

		public FamilyEntry(EditorConfigEntry entry) {
			this.entry = entry;
			this.family = FamiliesSelectionScreen.this.coverage.find(entry.id());
			this.icon = FamilyEntries.createIcon(FamiliesSelectionScreen.this.session, this.family == null ? null : this.family.config());
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			Stats familyStats = this.family == null ? null : FamiliesSelectionScreen.this.stats.get(this.family.id());
			int won = familyStats == null ? 0 : familyStats.getWon();
			int lost = familyStats == null ? 0 : familyStats.getLost();
			int priorityColor = this.entry.source() == EditorConfigEntry.Source.PACK ? 0x7FD4FF : 0x5FA0C0;
			Component stats = Component.empty()
					.append(InventoryParticles.text("editor.family.entry.catches", won).withStyle(won > 0 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))
					.append(Component.literal(" ; ").withStyle(ChatFormatting.WHITE))
					.append(InventoryParticles.text("editor.family.entry.yields", lost).withStyle(lost > 0 ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
			FamilyEntries.render(
					context,
					FamiliesSelectionScreen.this.font,
					this.getContentX(),
					this.getContentY(),
					this.getContentRight() - this.getContentX(),
					this.getContentHeight(),
					this.icon,
					Component.literal(this.entry.getShortPath()),
					InventoryParticles.text("editor.family.source.%s".formatted(this.entry.source().getName())),
					InventoryParticles.text("editor.family.entry.priority", this.family == null ? 0 : this.family.config().getPriority()).withStyle((style) -> style.withColor(priorityColor)),
					stats
			);

			if (this.isDeletable()) {
				DeleteIcon.render(context, this.getContentX() - 1, this.getContentY() - 1, mouseX, mouseY);
			}

			if (hovered && !this.isDeleteHovered(mouseX, mouseY)) {
				CursorTooltipPositioner.render(context, this.getTooltip(familyStats), mouseX, mouseY);
			}
		}

		private List<Component> getTooltip(@Nullable Stats familyStats) {
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(Component.literal(this.entry.getFullPath()));
			if (familyStats != null && !familyStats.getLostTo().isEmpty()) {
				tooltip.add(InventoryParticles.text("editor.family.lost_to").withStyle(ChatFormatting.GOLD));
				familyStats.getLostTo().entrySet().stream()
						.sorted(Map.Entry.<Identifier, Integer>comparingByValue().reversed())
						.forEach((entry) -> tooltip.add(Component.literal("• %s ×%s".formatted(FamilyCoverage.getLabel(entry.getKey()), entry.getValue())).withStyle(ChatFormatting.GRAY)));
			}
			return tooltip;
		}

		private boolean isDeletable() {
			return this.entry.source() == EditorConfigEntry.Source.PACK && this.entry.file() != null;
		}

		private boolean isDeleteHovered(double mouseX, double mouseY) {
			return this.isDeletable() && DeleteIcon.isHovered(this.getContentX() - 1, this.getContentY() - 1, mouseX, mouseY);
		}

		@Override
		protected boolean onEntryClicked(double mouseX, double mouseY, int button) {
			if (button != InputConstants.MOUSE_BUTTON_LEFT || !this.isDeleteHovered(mouseX, mouseY)) {
				return false;
			}
			EditorDeletion.request(FamiliesSelectionScreen.this, FamiliesSelectionScreen.this.session, this.entry, "editor.delete.auto_particle", () -> FamiliesSelectionScreen.this.refreshPending = true);
			return true;
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.entry.getFullPath());
		}
	}
}
