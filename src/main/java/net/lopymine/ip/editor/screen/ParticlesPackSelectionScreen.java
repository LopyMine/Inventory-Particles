package net.lopymine.ip.editor.screen;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import org.jetbrains.annotations.Nullable;

public class ParticlesPackSelectionScreen extends EditorScreen {

	private static final int LEGACY_COLOR = 0xFFFFA000;

	@Nullable
	private final Screen parent;

	private PacksListWidget listWidget;
	private Button editButton;
	private Button openButton;

	public ParticlesPackSelectionScreen(@Nullable Screen parent) {
		super(InventoryParticles.text("editor.selection.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int top = 32;
		int footerTop = this.getFooterTop(1);

		ParticlesPacksManager.reloadPacks();
		List<ParticlesPackInfo> packs = ParticlesPacksManager.getEditablePacks();

		int entryHeight = 36;
		this.listWidget = this.addRenderableWidget(new PacksListWidget(this.minecraft, 0, top, this.width, footerTop - EditorStyle.SCREEN_OFFSET - top, entryHeight));
		this.listWidget.setPacks(packs);

		ParticlesPacksManager.scanAsync(packs, this::onScanned);

		int buttons = 4;
		int footerWidth = this.width - EditorStyle.SCREEN_OFFSET * 2;
		int buttonWidth = Math.min(EditorStyle.FOOTER_BUTTON_WIDTH, (footerWidth - EditorStyle.BUTTON_GAP * (buttons - 1)) / buttons);
		List<Button> footer = this.addCenteredButtonRow(footerTop, buttonWidth,
				Button.builder(InventoryParticles.text("editor.selection.edit"), (button) -> this.edit()),
				Button.builder(InventoryParticles.text("editor.selection.open"), (button) -> this.open()),
				Button.builder(InventoryParticles.text("editor.selection.refresh"), (button) -> this.refresh()),
				Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose())
		);
		this.editButton = footer.get(0);
		this.openButton = footer.get(1);
		this.editButton.active = false;
		this.openButton.active = false;

		this.addReturnToGameButton();
	}

	private void open() {
		PackEntryWidget selected = this.listWidget.getSelected();
		if (selected == null) {
			return;
		}
		ParticlesPacksManager.openInExplorer(selected.info);
	}

	private void refresh() {
		ParticlesPacksManager.clearScannedContents();
		this.rebuildWidgets();
	}

	private void onScanned(ParticlesPackInfo info) {
		if (ScreenUtils.current() != this) {
			return;
		}

		for (PackEntryWidget entry : this.listWidget.children()) {
			if (entry.info.packId().equals(info.packId())) {
				entry.info = info;
				return;
			}
		}
	}

	private void edit() {
		PackEntryWidget selected = this.listWidget.getSelected();
		if (selected == null) {
			return;
		}
		PackParticlesScreen.open(this, ParticlesPacksManager.scan(selected.info));
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context, 14);
		if (this.listWidget.children().isEmpty()) {
			int textOffset = 20;
			EditorStyle.drawCenteredLines(context, this.font, InventoryParticles.text("editor.selection.no_packs"), this.width / 2, this.listWidget.getY() + textOffset, this.width - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
		}
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}

	private class PacksListWidget extends EditorList<PackEntryWidget> {

		public PacksListWidget(Minecraft minecraft, int x, int y, int width, int height, int entryHeight) {
			super(minecraft, x, y, width, height, entryHeight);
		}

		public void setPacks(List<ParticlesPackInfo> packs) {
			this.clearEntries();
			packs.stream().sorted(Comparator.comparing(ParticlesPackInfo::enabled).reversed()).forEach((pack) -> this.addEntry(new PackEntryWidget(pack)));
		}

		@Override
		public int getRowWidth() {
			int maxRowWidth = 400;
			int scrollbarSpace = 30;
			return Math.min(maxRowWidth, this.width - scrollbarSpace);
		}

		@Override
		public void setSelected(@Nullable PackEntryWidget entry) {
			super.setSelected(entry);
			ParticlesPackSelectionScreen.this.editButton.active = entry != null;
			ParticlesPackSelectionScreen.this.openButton.active = entry != null;
		}
	}

	private class PackEntryWidget extends EditorListEntry<PackEntryWidget> {

		@Override
		protected Object getClickKey() {
			return this.info.packId();
		}

		@Override
		protected void onDoubleClicked() {
			ParticlesPackSelectionScreen.this.listWidget.setSelected(this);
			ParticlesPackSelectionScreen.this.edit();
		}

		private ParticlesPackInfo info;

		public PackEntryWidget(ParticlesPackInfo info) {
			this.info = info;
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			int x = this.getContentX();
			int y = this.getContentY();
			int height = this.getContentHeight();
			boolean legacy = this.info.legacyLayout();

			if (legacy) {
				this.extractBorder(context, x - 1, y - 1, this.getContentWidth() + 2, height + 2, LEGACY_COLOR);
			}

			MutableComponent title = this.info.title().copy();
			Component description = this.getDescription();
			if (legacy) {
				title = title.withStyle((style) -> style.withColor(LEGACY_COLOR & 0xFFFFFF));
				description = description.copy().withStyle((style) -> style.withColor(LEGACY_COLOR & 0xFFFFFF));
			} else if (this.info.enabled()) {
				title = title.withStyle(ChatFormatting.GREEN);
			}
			if (this.info.enabled()) {
				title = Component.literal("✔ ").withStyle(ChatFormatting.GREEN).append(title);
			}
			EditorEntries.render(context, ParticlesPackSelectionScreen.this.font, x, y, this.getContentWidth(), height, height, EditorEntries.texture(ParticlesPacksManager.getIcon(this.info)), title, description, Component.empty(), Component.empty());
		}

		private void extractBorder(GuiGraphicsExtractor context, int x, int y, int width, int height, int color) {
			context.fill(x, y, x + width, y + 1, color);
			context.fill(x, y + height - 1, x + width, y + height, color);
			context.fill(x, y, x + 1, y + height, color);
			context.fill(x + width - 1, y, x + width, y + height, color);
		}

		private Component getDescription() {
			if (!this.info.isScanned()) {
				return InventoryParticles.text("editor.selection.entry.scanning");
			}
			if (this.info.legacyLayout()) {
				return InventoryParticles.text("editor.selection.entry.legacy_layout", this.info.particleConfigs(), this.info.familyConfigs());
			}
			if (this.info.hasConfigs()) {
				return InventoryParticles.text("editor.selection.entry.configs", this.info.particleConfigs(), this.info.familyConfigs());
			}
			return InventoryParticles.text("editor.selection.entry.empty");
		}

		@Override
		public Component getNarration() {
			return this.info.title();
		}
	}
}
