package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.particle.ParticleConfig;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import org.jetbrains.annotations.Nullable;

public class ConfigSelectionScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final PackEditSession session;
	private final Consumer<EditorConfigEntry> onPick;
	@Nullable
	private final String itemFilter;

	private boolean searchByItem;
	private boolean refreshPending;
	private boolean includeOtherPacks = true;

	private EditBox searchWidget;
	private EditBox itemSearchWidget;
	private ConfigsListWidget listWidget;
	private HoldersPreviewWidget previewWidget;
	private Button confirmButton;

	public ConfigSelectionScreen(@Nullable Screen parent, Component title, PackEditSession session, @Nullable String itemFilter, Consumer<EditorConfigEntry> onPick) {
		super(title);
		this.parent = parent;
		this.session = session;
		this.onPick = onPick;
		this.itemFilter = itemFilter;
	}

	@Override
	protected void init() {
		this.session.invalidateIndexes();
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
		this.listWidget = this.addRenderableWidget(new ConfigsListWidget(this.minecraft, leftX, listTop, leftWidth, columns.bottom() - listTop));

		this.itemSearchWidget = this.addSearchWidget(rightX, top, rightWidth, this.itemSearchWidget, (query) -> this.previewWidget.setQuery(query));
		int previewTop = panelTop(top);
		this.previewWidget = this.addRenderableWidget(new HoldersPreviewWidget(rightX, previewTop, rightWidth, columns.bottom() - previewTop));
		this.previewWidget.setQuery(this.itemSearchWidget.getValue());

		this.confirmButton = this.addButtonRow(leftX, columns.footerTop(), leftWidth,
				Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm()),
				Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
		).get(0);
		this.confirmButton.active = false;

		this.updateEntries();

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
		List<EditorConfigEntry> entries = new ArrayList<>(this.session.getPackEntries());
		if (this.includeOtherPacks) {
			entries.addAll(this.session.getOtherEntries());
		}

		String query = this.searchWidget.getValue().trim();
		List<EditorConfigEntry> filtered = new ArrayList<>();

		for (EditorConfigEntry entry : entries) {
			if (this.itemFilter != null && !entry.itemIds().contains(this.itemFilter)) {
				continue;
			}
			if (!query.isEmpty() && !(this.searchByItem ? entry.matchesItem(query) : entry.matchesPath(query))) {
				continue;
			}
			filtered.add(entry);
		}

		this.listWidget.setEntries(filtered);
		this.confirmButton.active = false;
		this.previewWidget.setConfig(null);
	}

	private void confirm() {
		ConfigEntryWidget selected = this.listWidget.getSelected();
		if (selected == null) {
			return;
		}
		this.onPick.accept(selected.getEntry());
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		this.listWidget.renderPanel(context);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		if (this.refreshPending) {
			this.refreshPending = false;
			this.updateEntries();
		}
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context);
		this.listWidget.renderEmptyText(context, this.font, InventoryParticles.text(this.includeOtherPacks ? "editor.selection.nothing_found" : "editor.selection.empty_pack"));
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private class ConfigsListWidget extends EditorPanelList<ConfigEntryWidget> {

		public ConfigsListWidget(Minecraft minecraft, int x, int y, int width, int height) {
			super(minecraft, x, y, width, height, EditorStyle.ENTRY_HEIGHT);
		}

		public void setEntries(List<EditorConfigEntry> entries) {
			this.clearEntries();
			for (EditorConfigEntry entry : entries) {
				this.addEntry(new ConfigEntryWidget(entry));
			}
		}

		@Override
		public void setSelected(@Nullable ConfigEntryWidget entry) {
			super.setSelected(entry);
			ConfigSelectionScreen.this.confirmButton.active = entry != null;
			ConfigSelectionScreen.this.previewWidget.setConfig(entry == null ? null : getConfig(entry.getEntry()));
		}

		@Nullable
		private ParticleConfig getConfig(EditorConfigEntry entry) {
			EditorConfigsIndex.LoadedConfig loaded = EditorConfigsIndex.load(entry);
			return loaded == null ? null : loaded.config();
		}
	}

	private class ConfigEntryWidget extends ConfigListEntry<ConfigEntryWidget> {

		@Override
		protected void onDoubleClicked() {
			ConfigSelectionScreen.this.listWidget.setSelected(this);
			ConfigSelectionScreen.this.confirm();
		}

		@Nullable
		private EditorEntries.Icon icon;
		private boolean iconLoaded;

		public ConfigEntryWidget(EditorConfigEntry entry) {
			super(entry);
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			if (!this.iconLoaded) {
				this.iconLoaded = true;
				this.icon = EditorEntries.textures(EditorConfigsIndex.loadTextures(this.entry));
			}
			EditorEntries.render(
					context,
					ConfigSelectionScreen.this.font,
					this.getContentX(),
					this.getContentY(),
					this.getEntryWidth(),
					this.getContentHeight(),
					this.icon,
					Component.literal(this.entry.getShortPath()),
					this.getSubtitle()
			);
			this.renderDeleteIcon(context, mouseX, mouseY);

			if (hovered && !this.isDeleteHovered(mouseX, mouseY)) {
				CursorTooltipPositioner.render(context, this.getPathTooltip(), mouseX, mouseY);
			}
		}

		@Override
		protected void requestDelete() {
			EditorDeletion.request(ConfigSelectionScreen.this, ConfigSelectionScreen.this.session, this.entry, "editor.delete.particle", () -> ConfigSelectionScreen.this.refreshPending = true);
		}

		private Component getSubtitle() {
			return InventoryParticles.text("editor.selection.source.%s".formatted(this.entry.source().getName()), this.entry.itemIds().size());
		}
	}
}
