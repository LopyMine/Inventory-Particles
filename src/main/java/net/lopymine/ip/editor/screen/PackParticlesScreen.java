package net.lopymine.ip.editor.screen;

import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.ParticleConfig;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.family.*;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.family.*;
import net.lopymine.ip.resourcepack.manager.ParticlesConfigsManager;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class PackParticlesScreen extends EditorScreen {

	private static final int BUTTON_WIDTH = 220;
	private static final int BUTTON_HEIGHT = 20;
	private static final int BUTTON_OFFSET = 4;

	@Nullable
	private final Screen parent;
	private final PackEditSession session;

	private Button saveButton;

	private Component packTitle = Component.empty();
	private Component packSubtitle = Component.empty();
	private int headerX;
	private int headerY;
	private int familiesHintX;
	private int familiesHintY;
	private int familiesHintHeight;

	public PackParticlesScreen(@Nullable Screen parent, PackEditSession session) {
		super(InventoryParticles.text("editor.pack.title", session.getPackName()));
		this.parent = parent;
		this.session = session;
		this.session.createResources();
	}

	public static void open(@Nullable Screen parent, ParticlesPackInfo info) {
		if (!info.legacyLayout()) {
			openSession(parent, info, false);
			return;
		}

		ScreenUtils.set(new MossyConfirmScreen(
				(confirmed) -> {
					if (!confirmed) {
						ScreenUtils.set(parent);
						return;
					}
					openSession(parent, info, true);
				},
				InventoryParticles.text("editor.pack.migrate.title").withStyle(ChatFormatting.GOLD),
				InventoryParticles.text("editor.pack.migrate.message").withStyle(ChatFormatting.GOLD),
				InventoryParticles.text("editor.pack.migrate.confirm"),
				CommonComponents.GUI_CANCEL
		));
	}

	private static void openSession(@Nullable Screen parent, ParticlesPackInfo info, boolean migrate) {
		try {
			PackEditSession session = PackEditSession.open(info);
			if (migrate) {
				session.migrateLayout();
			}
			ScreenUtils.set(new PackParticlesScreen(parent, session));
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to open resource pack \"{}\":", info.fileName(), e);
			ScreenUtils.set(parent);
		}
	}

	@Override
	protected void init() {
		this.clearPanels();
		int columnGap = BUTTON_OFFSET * 2;
		int sectionGap = BUTTON_OFFSET * 3;
		int rowStep = BUTTON_HEIGHT + BUTTON_OFFSET;
		int iconSize = 32;
		int iconGap = 6;
		int headerGap = 18;
		int leftX = (this.width - BUTTON_WIDTH * 2 - columnGap) / 2;
		int rightX = leftX + BUTTON_WIDTH + columnGap;
		int buttonsHeight = rowStep * 4 + sectionGap + rowStep + sectionGap + BUTTON_HEIGHT;
		int top = (this.height - iconSize - headerGap - buttonsHeight) / 2;

		this.packTitle = InventoryParticles.text("editor.pack.title", this.session.getPackName());
		this.packSubtitle = InventoryParticles.text("editor.selection.entry.configs", this.session.getPackEntries().size(), this.session.getFamilyPackEntries().size());
		int headerWidth = iconSize + iconGap + Math.max(this.font.width(this.packTitle), this.font.width(this.packSubtitle));
		this.headerX = (this.width - headerWidth) / 2;
		this.headerY = top;
		this.addPanel(this.headerX, this.headerY, headerWidth, iconSize);

		int y = top + iconSize + headerGap;
		int buttonsTop = y;
		y = this.addAction(leftX, y, "editor.pack.create_config", this::createConfig);
		y = this.addAction(leftX, y, "editor.pack.edit_config", this::editConfig);
		y = this.addAction(leftX, y, "editor.pack.create_item_particles", this::createItemParticles);
		y = this.addAction(leftX, y, "editor.pack.edit_item_particles", this::editItemParticles);

		int familyY = buttonsTop;
		familyY = this.addAction(rightX, familyY, "editor.pack.create_family", this::createFamily);
		familyY = this.addAction(rightX, familyY, "editor.pack.edit_families", this::editFamilies);
		this.familiesHintX = rightX;
		this.familiesHintY = familyY;
		this.familiesHintHeight = rowStep * 2 - BUTTON_OFFSET;

		y += sectionGap - BUTTON_OFFSET;
		this.saveButton = Button.builder(InventoryParticles.text("editor.pack.save"), (button) -> this.save(false))
				.bounds(leftX, y, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build();
		this.addRenderableWidget(this.saveButton);
		this.addAction(rightX, y, "editor.pack.save_and_apply", () -> this.save(true));

		y += BUTTON_HEIGHT + sectionGap;
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose())
				.bounds((this.width - BUTTON_WIDTH) / 2, y, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());

		this.addReturnToGameButton();
	}

	private int addAction(int x, int y, String key, Runnable action) {
		this.addRenderableWidget(Button.builder(InventoryParticles.text(key), (button) -> action.run())
				.bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		return y + BUTTON_HEIGHT + BUTTON_OFFSET;
	}

	private void createConfig() {
		this.askConfigName("new_particle", (path) -> {
			ParticleConfig config = EditorTemplates.createTemplateConfig();
			this.openEditor(EditedConfig.createNew(this.session, path, config), null);
		});
	}

	private void editConfig() {
		ScreenUtils.set(new ConfigSelectionScreen(
				this,
				InventoryParticles.text("editor.pack.edit_config"),
				this.session,
				null,
				(entry) -> this.openConfig(entry, null)
		));
	}

	private void createItemParticles() {
		EditorItemsIndex index = this.session.getItemsIndex();
		ScreenUtils.set(new ItemSelectionScreen(
				this,
				InventoryParticles.text("editor.pack.create_item_particles"),
				index,
				false,
				true,
				(item) -> this.createItemParticlesFor(index, item)
		));
	}

	private void createItemParticlesFor(EditorItemsIndex index, Item item) {
		Runnable scratch = () -> this.askConfigName(index.getId(item).getPath(), (path) -> {
			ParticleConfig config = EditorTemplates.createTemplateConfig(item);
			this.openEditor(EditedConfig.createNew(this.session, path, config), null);
		});
		if (FamilyParticlesManager.findFamily(item) == null) {
			scratch.run();
			return;
		}
		ScreenUtils.set(new FamilyBaseScreen(ScreenUtils.current(), this.session, item, (configs) -> this.openFamilyBase(index, item, configs), scratch));
	}

	private void openFamilyBase(EditorItemsIndex index, Item item, List<ParticleConfig> configs) {
		if (configs.isEmpty()) {
			ScreenUtils.set(this);
			return;
		}

		Set<String> paths = new HashSet<>();
		for (EditorConfigEntry entry : this.session.getPackEntries()) {
			paths.add(entry.path());
		}
		String basePath = index.getId(item).getPath();
		String itemId = index.getId(item).toString();
		if (configs.size() == 1) {
			this.openEditor(EditedConfig.createNew(this.session, getUniquePath(basePath, paths), configs.get(0)), itemId);
			return;
		}

		for (ParticleConfig config : configs) {
			String path = getUniquePath(basePath, paths);
			paths.add(path);
			try {
				EditedConfig.createNew(this.session, path, config).apply();
			} catch (IOException e) {
				InventoryParticlesClient.LOGGER.error("Failed to save particle config \"{}\":", path, e);
			}
		}
		ScreenUtils.set(new ConfigSelectionScreen(
				this,
				InventoryParticles.text("editor.pack.edit_item_particles"),
				this.session,
				itemId,
				(entry) -> this.openConfig(entry, itemId)
		));
	}

	private void editItemParticles() {
		EditorItemsIndex index = this.session.getItemsIndex();
		ScreenUtils.set(new ItemSelectionScreen(
				this,
				InventoryParticles.text("editor.pack.edit_item_particles"),
				index,
				true,
				false,
				(item) -> {
					if (!index.hasParticles(item)) {
						this.createItemParticlesFor(index, item);
						return;
					}
					String itemId = index.getId(item).toString();
					ScreenUtils.set(new ConfigSelectionScreen(
							this,
							InventoryParticles.text("editor.pack.edit_item_particles"),
							this.session,
							itemId,
							(entry) -> this.openConfig(entry, itemId)
					));
				}
		));
	}

	private void createFamily() {
		Set<String> paths = new HashSet<>();
		for (EditorConfigEntry entry : this.session.getFamilyPackEntries()) {
			paths.add(entry.path());
		}

		ScreenUtils.set(new NameInputScreen(
				this,
				InventoryParticles.text("editor.family.create.title"),
				InventoryParticles.text("editor.config.name"),
				InventoryParticles.text("editor.config.create.confirm"),
				getUniquePath("new_auto_particle", paths),
				(path) -> ParticlesPackLayout.isValidConfigPath(path) && !paths.contains(path),
				(path) -> ScreenUtils.set(new FamilyEditorScreen(this, EditedFamily.createNew(this.session, path, EditorTemplates.createTemplateFamily()))),
				(path) -> InventoryParticles.text("editor.family.name.subfolder_hint")
		));
	}

	private void editFamilies() {
		ScreenUtils.set(new FamiliesSelectionScreen(this, InventoryParticles.text("editor.pack.edit_families"), this.session, this::openFamily));
	}

	private void openFamily(EditorConfigEntry entry) {
		FamilyParticleConfig config = EditorFamiliesIndex.load(entry);
		if (config != null) {
			ScreenUtils.set(new FamilyEditorScreen(ScreenUtils.current(), EditedFamily.open(this.session, entry, config)));
		}
	}

	private void askConfigName(String initialPath, Consumer<String> onConfirm) {
		Set<String> paths = new HashSet<>();
		for (EditorConfigEntry entry : this.session.getPackEntries()) {
			paths.add(entry.path());
		}

		ScreenUtils.set(new NameInputScreen(
				this,
				InventoryParticles.text("editor.config.create.title"),
				InventoryParticles.text("editor.config.name"),
				InventoryParticles.text("editor.config.create.confirm"),
				getUniquePath(initialPath, paths),
				(path) -> !path.isBlank() && !paths.contains(path),
				onConfirm,
				(path) -> InventoryParticles.text("editor.config.name.subfolder_hint")
		));
	}

	private static String getUniquePath(String path, Set<String> paths) {
		if (!paths.contains(path)) {
			return path;
		}
		int number = 1;
		while (paths.contains("%s_%s".formatted(path, number))) {
			number++;
		}
		return "%s_%s".formatted(path, number);
	}

	private void openConfig(EditorConfigEntry entry, @Nullable String focusItemId) {
		EditorConfigsIndex.LoadedConfig loaded = EditorConfigsIndex.load(entry);
		if (loaded == null) {
			return;
		}

		if (entry.source() == EditorConfigEntry.Source.PACK) {
			EditorConfigEntry parent = null;
			ParticleConfig parentConfig = null;

			if (loaded.config().getCopyVisualFrom() != null) {
				parent = EditorConfigsIndex.findById(this.session, ParticlesConfigsManager.getParticleConfigId(loaded.config().getCopyVisualFrom()));
				EditorConfigsIndex.LoadedConfig loadedParent = parent == null ? null : EditorConfigsIndex.load(parent);
				parentConfig = loadedParent == null ? null : loadedParent.config();
			}

			this.openEditor(EditedConfig.openOwn(this.session, entry, loaded.config(), loaded.keys(), parent, parentConfig), focusItemId);
			return;
		}

		this.openEditor(EditedConfig.override(this.session, entry, loaded.config()), focusItemId);
	}

	private void openEditor(EditedConfig edited, @Nullable String focusItemId) {
		ScreenUtils.set(new ConfigEditorScreen(this, edited, focusItemId));
	}

	private void save(boolean apply) {
		try {
			if (apply) {
				this.session.saveAndApply();
			} else {
				this.session.save();
			}
			this.saveButton.setMessage(InventoryParticles.text("editor.pack.saved"));
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to save resource pack \"{}\":", this.session.getPackName(), e);
		}
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.renderScreen(context, mouseX, mouseY, deltaTicks);

		int iconSize = 32;
		int iconGap = 6;
		int textOffset = 2;
		Identifier icon = this.session.getSource() == null ? ParticlesPacksManager.DEFAULT_ICON : ParticlesPacksManager.getIcon(this.session.getSource());
		DrawUtils.drawTexture(context, icon, this.headerX, this.headerY, 0, 0, iconSize, iconSize, iconSize, iconSize);

		int textX = this.headerX + iconSize + iconGap;
		int textY = this.headerY + (iconSize - this.font.lineHeight * 2 - textOffset) / 2;
		context.text(this.font, this.packTitle, textX, textY, -1);
		context.text(this.font, this.packSubtitle, textX, textY + this.font.lineHeight + textOffset, -6250336);

		this.renderFamiliesHint(context, mouseX, mouseY);
	}

	private void renderFamiliesHint(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		Component hint = InventoryParticles.text("editor.pack.families_hint").withStyle(ChatFormatting.UNDERLINE);
		List<FormattedCharSequence> lines = this.font.split(hint, BUTTON_WIDTH);
		int lineHeight = this.font.lineHeight + 1;
		int textHeight = lines.size() * lineHeight;
		int centerX = this.familiesHintX + BUTTON_WIDTH / 2;
		int top = this.familiesHintY + (this.familiesHintHeight - textHeight) / 2;

		int maxWidth = 0;
		for (FormattedCharSequence line : lines) {
			maxWidth = Math.max(maxWidth, this.font.width(line));
		}
		boolean hovered = mouseX >= centerX - maxWidth / 2 && mouseX <= centerX + maxWidth / 2 && mouseY >= top && mouseY < top + textHeight;

		int lineY = top;
		for (FormattedCharSequence line : lines) {
			context.centeredText(this.font, line, centerX, lineY, hovered ? -1 : -6250336);
			lineY += lineHeight;
		}

		if (hovered) {
			CursorTooltipPositioner.render(context, List.of(
					InventoryParticles.text("editor.pack.families_hint.description"),
					Component.empty(),
					InventoryParticles.text("editor.pack.families_hint.vanilla").withStyle(ChatFormatting.YELLOW)
			), mouseX, mouseY);
		}
	}

	@Override
	public void onClose() {
		if (!this.session.isDirty()) {
			this.close();
			return;
		}

		ScreenUtils.set(new MossyConfirmScreen(
				(confirmed) -> {
					if (confirmed) {
						this.close();
						return;
					}
					ScreenUtils.set(this);
				},
				InventoryParticles.text("editor.pack.discard.title"),
				InventoryParticles.text("editor.pack.discard.message"),
				InventoryParticles.text("editor.pack.discard.confirm"),
				CommonComponents.GUI_CANCEL
		));
	}

	private void close() {
		this.session.discard();
		ScreenUtils.set(this.parent);
	}
}
