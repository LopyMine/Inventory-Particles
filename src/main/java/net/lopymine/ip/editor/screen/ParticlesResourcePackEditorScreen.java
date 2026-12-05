package net.lopymine.ip.editor.screen;

import java.io.IOException;
import java.util.Set;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import org.jetbrains.annotations.Nullable;

public class ParticlesResourcePackEditorScreen extends EditorScreen {

	@Nullable
	private final Screen parent;

	private int titleY;

	public ParticlesResourcePackEditorScreen(@Nullable Screen parent) {
		super(InventoryParticles.text("editor.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int x = (this.width - EditorStyle.MENU_BUTTON_WIDTH) / 2;
		int titleHeight = this.font.lineHeight + EditorStyle.SECTION_GAP + 20;
		int groupHeight = nextRow(EditorStyle.BUTTON_HEIGHT) + EditorStyle.SECTION_GAP + EditorStyle.BUTTON_HEIGHT;
		this.titleY = (this.height - titleHeight - groupHeight) / 2;

		int y = this.titleY + titleHeight;
		this.addButtonRow(x, y, EditorStyle.MENU_BUTTON_WIDTH, Button.builder(InventoryParticles.text("editor.create_new"), (button) -> ScreenUtils.set(this.createPackNameScreen())));
		y = nextRow(y);
		this.addButtonRow(x, y, EditorStyle.MENU_BUTTON_WIDTH, Button.builder(InventoryParticles.text("editor.edit_another"), (button) -> ScreenUtils.set(new ParticlesPackSelectionScreen(this))));
		y += EditorStyle.BUTTON_HEIGHT + EditorStyle.SECTION_GAP;
		this.addButtonRow(x, y, EditorStyle.MENU_BUTTON_WIDTH, Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose()));

		this.addReturnToGameButton();
	}

	private NameInputScreen createPackNameScreen() {
		Set<String> usedPackNames = ParticlesPacksManager.getUsedPackNames();
		return new NameInputScreen(
				this,
				InventoryParticles.text("editor.creation.title"),
				InventoryParticles.text("editor.creation.name"),
				InventoryParticles.text("editor.creation.create"),
				"",
				(name) -> PackNamespaceUtils.isValidFileName(name) && !usedPackNames.contains(name),
				this::createPack,
				(name) -> name.isEmpty()
						?
						InventoryParticles.text("editor.creation.namespace_hint")
						:
						InventoryParticles.text("editor.creation.namespace", PackNamespaceUtils.toNamespace(name))
		);
	}

	private void createPack(String name) {
		try {
			PackEditSession session = PackEditSession.createNew(name);
			ScreenUtils.set(new PackParticlesScreen(this, session));
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to create resource pack \"{}\":", name, e);
		}
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context, this.titleY);
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}
}
