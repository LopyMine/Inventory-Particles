package net.lopymine.ip.editor.screen;

import java.util.function.*;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import org.jetbrains.annotations.Nullable;

public class NameInputScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final Component hint;
	private final Component confirmText;
	private final String initialValue;
	private final Predicate<String> validator;
	private final Consumer<String> onConfirm;
	@Nullable
	private final Function<String, Component> subtitle;

	private EditBox nameWidget;
	private int titleY;
	private int groupTop;
	private Button confirmButton;

	public NameInputScreen(
			@Nullable Screen parent,
			Component title,
			Component hint,
			Component confirmText,
			String initialValue,
			Predicate<String> validator,
			Consumer<String> onConfirm,
			@Nullable Function<String, Component> subtitle
	) {
		super(title);
		this.parent = parent;
		this.hint = hint;
		this.confirmText = confirmText;
		this.initialValue = initialValue;
		this.validator = validator;
		this.onConfirm = onConfirm;
		this.subtitle = subtitle;
	}

	@Override
	protected void init() {
		int width = EditorStyle.MENU_BUTTON_WIDTH;
		int x = (this.width - width) / 2;
		int subtitleHeight = this.subtitle == null ? 0 : this.font.lineHeight + EditorStyle.BUTTON_GAP;
		int titleHeight = this.font.lineHeight + EditorStyle.SECTION_GAP + 20;
		int groupHeight = subtitleHeight + EditorStyle.BUTTON_HEIGHT + EditorStyle.SECTION_GAP + nextRow(EditorStyle.BUTTON_HEIGHT);
		this.titleY = (this.height - titleHeight - groupHeight) / 2;
		this.groupTop = this.titleY + titleHeight;

		int y = this.groupTop + subtitleHeight;
		this.nameWidget = new EditBox(this.font, x, y, width, EditorStyle.BUTTON_HEIGHT, this.hint);
		this.nameWidget.setMaxLength(128);
		this.nameWidget.setHint(this.hint.copy().withStyle(ChatFormatting.WHITE));
		this.nameWidget.setValue(this.initialValue);
		this.nameWidget.setResponder((value) -> this.confirmButton.active = this.validator.test(value.trim()));
		this.addRenderableWidget(this.nameWidget);

		y += EditorStyle.BUTTON_HEIGHT + EditorStyle.SECTION_GAP;
		this.confirmButton = this.addButtonRow(x, y, width, Button.builder(this.confirmText, (button) -> this.confirm())).get(0);
		this.confirmButton.active = this.validator.test(this.initialValue.trim());
		this.addButtonRow(x, nextRow(y), width, Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose()));

		this.setInitialFocus(this.nameWidget);
		this.addReturnToGameButton();
	}

	private void confirm() {
		String value = this.nameWidget.getValue().trim();
		if (!this.validator.test(value)) {
			return;
		}
		this.onConfirm.accept(value);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.renderScreen(context, mouseX, mouseY, deltaTicks);

		this.renderTitle(context, this.titleY);

		if (this.subtitle != null) {
			Component component = this.subtitle.apply(this.nameWidget.getValue().trim());
			context.centeredText(this.font, component, this.width / 2, this.groupTop, EditorStyle.SECONDARY_TEXT_COLOR);
		}
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}
}
