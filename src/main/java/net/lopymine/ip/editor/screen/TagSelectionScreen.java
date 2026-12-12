package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorItems;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class TagSelectionScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	@Nullable
	private final Identifier initialTag;
	@Nullable
	private final Item filterItem;
	private final Consumer<Identifier> onPick;

	private final Map<Identifier, List<Item>> tags = EditorItems.getAllTags();
	private final Map<Item, String> searchKeys = new IdentityHashMap<>();

	private boolean searchByItem;
	private boolean onlyWithItem;
	private boolean initialized;

	private EditBox searchWidget;
	private TagsListWidget listWidget;
	private ItemGridWidget gridWidget;
	private Button confirmButton;

	public TagSelectionScreen(@Nullable Screen parent, @Nullable Identifier initialTag, @Nullable Item filterItem, Consumer<Identifier> onPick) {
		super(InventoryParticles.text("editor.tags.title"));
		this.parent = parent;
		this.initialTag = initialTag;
		this.filterItem = filterItem;
		this.onPick = onPick;
	}

	@Override
	protected void init() {
		Columns columns = this.getColumns(0.5F, 160, 1);
		int leftX = columns.leftX();
		int leftWidth = columns.leftWidth();
		int top = columns.top();

		this.searchWidget = this.addSearchWidget(leftX, top, leftWidth, this.searchWidget, (ignored) -> this.updateEntries());
		List<Button> modeRow = this.addButtonRow(leftX, nextRow(top), leftWidth,
				Button.builder(this.getSearchModeText(), (button) -> {
					this.searchByItem = !this.searchByItem;
					button.setMessage(this.getSearchModeText());
					this.updateEntries();
				}),
				Button.builder(this.getFilterText(), (button) -> {
					this.onlyWithItem = !this.onlyWithItem;
					button.setMessage(this.getFilterText());
					this.updateEntries();
				})
		);
		Button filterButton = modeRow.get(1);
		filterButton.active = this.filterItem != null;
		filterButton.setTooltip(Tooltip.create(this.filterItem == null
				? InventoryParticles.text("editor.tags.filter.unavailable")
				: InventoryParticles.text("editor.tags.filter.tooltip", this.filterItem.getName(ItemStackUtils.create(this.filterItem)))));

		int listTop = panelTop(nextRow(top));
		TagEntry previous = this.listWidget == null ? null : this.listWidget.getSelected();
		this.listWidget = this.addRenderableWidget(new TagsListWidget(this.minecraft, leftX, listTop, leftWidth, columns.bottom() - listTop));

		this.gridWidget = this.addRenderableWidget(new ItemGridWidget(columns.rightX(), top, columns.rightWidth(), columns.bottom() - top, this::isItemHighlighted, (stack) -> Screen.getTooltipFromItem(this.minecraft, stack), (stack) -> { }) {
			@Override
			protected Component getEmptyText() {
				return InventoryParticles.text("editor.tags.select_hint");
			}
		});

		this.confirmButton = this.addButtonRow(leftX, columns.footerTop(), leftWidth,
				Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm()),
				Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
		).get(0);

		Identifier selected = previous != null ? previous.tag : this.initialized ? null : this.initialTag;
		this.initialized = true;
		this.updateEntries();
		this.listWidget.select(selected);

		this.addReturnToGameButton();
	}

	private Component getSearchModeText() {
		return InventoryParticles.text(this.searchByItem ? "editor.tags.search_by_item" : "editor.tags.search_by_tag");
	}

	private Component getFilterText() {
		return InventoryParticles.text(this.onlyWithItem && this.filterItem != null ? "editor.tags.filter.item" : "editor.tags.filter.all");
	}

	private String getQuery() {
		return this.searchWidget.getValue().trim().toLowerCase(Locale.ROOT);
	}

	private String getSearchKey(Item item) {
		return this.searchKeys.computeIfAbsent(item, (key) -> "%s\n%s".formatted(
				BuiltInRegistries.ITEM.getKey(key),
				key.getName(ItemStackUtils.create(key)).getString()
		).toLowerCase(Locale.ROOT));
	}

	private boolean matchesItem(Item item, String query) {
		return this.getSearchKey(item).contains(query);
	}

	private boolean isItemHighlighted(ItemStack stack) {
		String query = this.getQuery();
		if (this.searchByItem && !query.isEmpty()) {
			return this.matchesItem(stack.getItem(), query);
		}
		return this.filterItem != null && stack.is(this.filterItem);
	}

	private void updateEntries() {
		String query = this.getQuery();
		TagEntry previous = this.listWidget.getSelected();

		List<Identifier> filtered = new ArrayList<>();
		this.tags.forEach((tag, items) -> {
			if (this.onlyWithItem && this.filterItem != null && !items.contains(this.filterItem)) {
				return;
			}
			if (!query.isEmpty() && !(this.searchByItem ? items.stream().anyMatch((item) -> this.matchesItem(item, query)) : tag.toString().contains(query))) {
				return;
			}
			filtered.add(tag);
		});

		this.listWidget.setTags(filtered);
		this.listWidget.select(previous == null ? null : previous.tag);
	}

	private void onSelected(@Nullable Identifier tag) {
		this.confirmButton.active = tag != null;
		List<ItemStack> stacks = new ArrayList<>();
		if (tag != null) {
			for (Item item : this.tags.getOrDefault(tag, List.of())) {
				ItemStack stack = ItemStackUtils.create(item);
				if (!stack.isEmpty()) {
					stacks.add(stack);
				}
			}
		}
		this.gridWidget.setEntries(stacks);
	}

	private void confirm() {
		TagEntry selected = this.listWidget.getSelected();
		if (selected != null) {
			this.onPick.accept(selected.tag);
		}
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		this.listWidget.renderPanel(context);
		BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context);
		this.listWidget.renderEmptyText(context, this.font, InventoryParticles.text("editor.tags.empty"));
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private class TagsListWidget extends EditorPanelList<TagEntry> {

		public TagsListWidget(Minecraft minecraft, int x, int y, int width, int height) {
			super(minecraft, x, y, width, height, EditorStyle.ENTRY_HEIGHT);
		}

		public void setTags(List<Identifier> tags) {
			this.clearEntries();
			for (Identifier tag : tags) {
				this.addEntry(new TagEntry(tag));
			}
		}

		public void select(@Nullable Identifier tag) {
			for (TagEntry entry : this.children()) {
				if (entry.tag.equals(tag)) {
					this.setSelected(entry);
					this.centerScrollOn(entry);
					return;
				}
			}
			this.setSelected(null);
		}

		@Override
		public void setSelected(@Nullable TagEntry entry) {
			super.setSelected(entry);
			TagSelectionScreen.this.onSelected(entry == null ? null : entry.tag);
		}
	}

	private class TagEntry extends EditorListEntry<TagEntry> {

		@Override
		protected Object getClickKey() {
			return this.tag;
		}

		@Override
		protected void onDoubleClicked() {
			TagSelectionScreen.this.listWidget.setSelected(this);
			TagSelectionScreen.this.confirm();
		}

		private final Identifier tag;

		public TagEntry(Identifier tag) {
			this.tag = tag;
		}

		private List<Item> getItems() {
			return TagSelectionScreen.this.tags.getOrDefault(this.tag, List.of());
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			List<Item> items = this.getItems();
			EditorEntries.render(
					context,
					TagSelectionScreen.this.font,
					this.getContentX(),
					this.getContentY(),
					this.getContentRight() - this.getContentX(),
					this.getContentHeight(),
					EditorEntries.items(items),
					Component.literal("#" + this.tag),
					InventoryParticles.text("editor.tags.count", items.size())
			);

			if (hovered) {
				CursorTooltipPositioner.render(context, List.of(Component.literal("#" + this.tag)), mouseX, mouseY);
			}
		}

		@Override
		public Component getNarration() {
			return Component.literal("#" + this.tag);
		}
	}
}
