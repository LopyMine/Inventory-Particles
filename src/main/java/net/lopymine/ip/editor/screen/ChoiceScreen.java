package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import org.jetbrains.annotations.Nullable;

public class ChoiceScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final List<String> options;
	private final Consumer<String> onPick;

	private EditBox searchWidget;
	private OptionsListWidget listWidget;
	private Button confirmButton;

	public ChoiceScreen(@Nullable Screen parent, Component title, List<String> options, Consumer<String> onPick) {
		super(title);
		this.parent = parent;
		this.options = options;
		this.onPick = onPick;
	}

	@Override
	protected void init() {
		int buttonHeight = 20;
		int offset = 6;
		int border = 2;
		int entryHeight = 14;
		int maxWidth = 260;
		int contentTop = 22;

		int width = Math.min(maxWidth, this.width - offset * 2);
		int x = (this.width - width) / 2;
		int contentBottom = this.height - buttonHeight - offset * 2;

		String query = this.searchWidget == null ? "" : this.searchWidget.getValue();
		this.searchWidget = new EditBox(this.font, x, contentTop, width, buttonHeight, InventoryParticles.text("editor.search"));
		this.searchWidget.setHint(InventoryParticles.text("editor.search").withStyle(ChatFormatting.WHITE));
		this.searchWidget.setValue(query);
		this.searchWidget.setResponder((ignored) -> this.updateEntries());
		this.addRenderableWidget(this.searchWidget);

		int listTop = contentTop + buttonHeight + 2;
		this.listWidget = new OptionsListWidget(this.minecraft, x + border, listTop + border, width - border * 2, contentBottom - listTop - border * 2, entryHeight);
		this.addRenderableWidget(this.listWidget);

		int buttonY = contentBottom + offset;
		int buttonWidth = width / 2 - 2;
		this.confirmButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm())
				.bounds(x, buttonY, buttonWidth, buttonHeight)
				.build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
				.bounds(x + buttonWidth + 4, buttonY, buttonWidth, buttonHeight)
				.build());

		this.updateEntries();
		this.addReturnToGameButton();
	}

	private void updateEntries() {
		String query = this.searchWidget.getValue().trim().toLowerCase(Locale.ROOT);
		List<String> filtered = new ArrayList<>();
		for (String option : this.options) {
			if (query.isEmpty() || option.toLowerCase(Locale.ROOT).contains(query)) {
				filtered.add(option);
			}
		}
		this.listWidget.setOptions(filtered);
		this.confirmButton.active = false;
	}

	private void confirm() {
		OptionEntry selected = this.listWidget.getSelected();
		if (selected != null) {
			this.onPick.accept(selected.option);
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

	private class OptionsListWidget extends EditorList<OptionEntry> {

		public OptionsListWidget(Minecraft minecraft, int x, int y, int width, int height, int entryHeight) {
			super(minecraft, x, y, width, height, entryHeight);
			this.disableChrome();
		}

		@Override
		public int getRowWidth() {
			return this.width - 30;
		}

		//? if >=1.21.1 {
		@Override
		protected void extractListBackground(GuiGraphicsExtractor context) {

		}

		@Override
		protected void extractListSeparators(GuiGraphicsExtractor context) {

		}
		//?}

		public void setOptions(List<String> options) {
			this.clearEntries();
			for (String option : options) {
				this.addEntry(new OptionEntry(option));
			}
		}

		@Override
		public void setSelected(@Nullable OptionEntry entry) {
			super.setSelected(entry);
			ChoiceScreen.this.confirmButton.active = entry != null;
		}
	}

	private class OptionEntry extends EditorListEntry<OptionEntry> {

		private final String option;

		public OptionEntry(String option) {
			this.option = option;
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			Font font = ChoiceScreen.this.font;
			int y = this.getContentY() + (this.getContentHeight() - font.lineHeight) / 2 + 1;
			context.text(font, font.plainSubstrByWidth(this.option, this.getContentRight() - this.getContentX()), this.getContentX() + 2, y, -1);
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.option);
		}
	}
}
