package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorItems;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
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
		int buttonHeight = 20;
		int offset = 6;
		int border = 2;
		int entryHeight = 24;

		int listWidth = Math.max(160, this.width / 2 - offset * 2);
		int contentTop = 22;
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

		Button filterButton = this.addRenderableWidget(Button.builder(this.getFilterText(), (button) -> {
			this.onlyWithItem = !this.onlyWithItem;
			button.setMessage(this.getFilterText());
			this.updateEntries();
		}).bounds(offset + listWidth / 2 + 2, y, listWidth / 2 - 2, buttonHeight).build());
		filterButton.active = this.filterItem != null;
		filterButton.setTooltip(Tooltip.create(this.filterItem == null
				? InventoryParticles.text("editor.tags.filter.unavailable")
				: InventoryParticles.text("editor.tags.filter.tooltip", this.filterItem.getName(ItemStackUtils.create(this.filterItem)))));

		int listTop = y + buttonHeight + 2;
		TagEntry previous = this.listWidget == null ? null : this.listWidget.getSelected();
		this.listWidget = new TagsListWidget(this.minecraft, offset + border, listTop + border, listWidth - border * 2, contentBottom - listTop - border * 2, entryHeight);
		this.addRenderableWidget(this.listWidget);

		int gridX = listWidth + offset * 2;
		this.gridWidget = new ItemGridWidget(gridX, contentTop, this.width - gridX - offset, contentBottom - contentTop, this::isItemHighlighted, (stack) -> Screen.getTooltipFromItem(this.minecraft, stack), (stack) -> { }) {
			@Override
			protected Component getEmptyText() {
				return InventoryParticles.text("editor.tags.select_hint");
			}
		};
		this.addRenderableWidget(this.gridWidget);

		int buttonY = contentBottom + offset;
		int buttonWidth = listWidth / 2 - 2;
		this.confirmButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm())
				.bounds(offset, buttonY, buttonWidth, buttonHeight)
				.build());

		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
				.bounds(offset + buttonWidth + 4, buttonY, buttonWidth, buttonHeight)
				.build());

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
		this.renderScreen(context, mouseX, mouseY, deltaTicks);

		context.centeredText(this.font, this.title, this.width / 2, 8, -1);

		if (this.listWidget.children().isEmpty()) {
			context.centeredText(this.font, InventoryParticles.text("editor.tags.empty"), this.listWidget.getX() + this.listWidget.getWidth() / 2, this.listWidget.getY() + 20, -6250336);
		}
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private class TagsListWidget extends EditorList<TagEntry> {

		public TagsListWidget(Minecraft minecraft, int x, int y, int width, int height, int entryHeight) {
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

		private final Identifier tag;

		public TagEntry(Identifier tag) {
			this.tag = tag;
		}

		private List<Item> getItems() {
			return TagSelectionScreen.this.tags.getOrDefault(this.tag, List.of());
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			int x = this.getContentX();
			int y = this.getContentY();
			int height = this.getContentHeight();
			Font font = TagSelectionScreen.this.font;

			List<Item> items = this.getItems();
			if (!items.isEmpty()) {
				long iconPeriod = 1000L;
				int itemSize = 16;
				Item item = items.get((int) (Util.getMillis() / iconPeriod % items.size()));
				context.item(ItemStackUtils.create(item), x + (height - itemSize) / 2, y + (height - itemSize) / 2);
			}

			int textOffset = 2;
			int textX = x + height + textOffset;
			int textY = y + (height - font.lineHeight * 2 - textOffset) / 2;
			int textWidth = this.getContentRight() - textX;

			context.text(font, trim(font, Component.literal("#" + this.tag), textWidth), textX, textY, -1);
			context.text(font, trim(font, InventoryParticles.text("editor.tags.count", items.size()), textWidth), textX, textY + font.lineHeight + textOffset, -6250336);

			if (hovered) {
				CursorTooltipPositioner.render(context, List.of(Component.literal("#" + this.tag)), mouseX, mouseY);
			}
		}

		private static Component trim(Font font, Component text, int width) {
			String ellipsis = "...";
			if (font.width(text) <= width) {
				return text;
			}
			return Component.literal(font.plainSubstrByWidth(text.getString(), width - font.width(ellipsis)) + ellipsis);
		}

		@Override
		public Component getNarration() {
			return Component.literal("#" + this.tag);
		}
	}
}
