package net.lopymine.ip.editor.screen;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.mossylib.utils.ScreenUtils;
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
		int maxWidth = 260;
		int entryHeight = 14;
		int width = Math.min(maxWidth, this.width - EditorStyle.SCREEN_OFFSET * 2);
		int x = (this.width - width) / 2;
		int top = EditorStyle.CONTENT_TOP;
		int footerTop = this.getFooterTop(1);

		this.searchWidget = this.addSearchWidget(x, top, width, this.searchWidget, (ignored) -> this.updateEntries());

		int listTop = panelTop(top);
		this.listWidget = this.addRenderableWidget(new OptionsListWidget(this.minecraft, x, listTop, width, footerTop - EditorStyle.SCREEN_OFFSET - listTop, entryHeight));

		this.confirmButton = this.addButtonRow(x, footerTop, width,
				Button.builder(InventoryParticles.text("editor.continue"), (ignored) -> this.confirm()),
				Button.builder(CommonComponents.GUI_BACK, (ignored) -> this.onClose())
		).get(0);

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
		this.listWidget.renderPanel(context);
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

	private class OptionsListWidget extends EditorPanelList<OptionEntry> {

		public OptionsListWidget(Minecraft minecraft, int x, int y, int width, int height, int entryHeight) {
			super(minecraft, x, y, width, height, entryHeight);
		}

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

		@Override
		protected Object getClickKey() {
			return this.option;
		}

		@Override
		protected void onDoubleClicked() {
			ChoiceScreen.this.listWidget.setSelected(this);
			ChoiceScreen.this.confirm();
		}

		private final String option;

		public OptionEntry(String option) {
			this.option = option;
		}

		@Override
		protected void renderEntry(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
			Font font = ChoiceScreen.this.font;
			int y = this.getContentY() + (this.getContentHeight() - font.lineHeight) / 2 + 1;
			context.text(font, font.plainSubstrByWidth(this.option, this.getContentRight() - this.getContentX()), this.getContentX() + 2, y, EditorStyle.TEXT_COLOR);
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.option);
		}
	}
}
