package net.lopymine.ip.editor.screen;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.field.*;
import net.lopymine.ip.editor.nbt.*;
import net.lopymine.ip.editor.preview.*;
import net.lopymine.ip.editor.preview.EditorParticlesRenderer;
import net.lopymine.ip.element.predicate.nbt.NbtSpawnPredicate;
import net.lopymine.ip.editor.widget.*;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.*;
import net.minecraft.util.*;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class ConfigEditorScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final EditedConfig edited;
	private final EditorParticlesRenderer renderer = new EditorParticlesRenderer();

	@Nullable
	private final String focusItemId;

	private FieldsPanelWidget panelWidget;
	private Button pathButton;
	@Nullable
	private Button modeButton;
	private Button copyHoldersButton;
	private Button tooltipsButton;
	private TickRateBox tickRateWidget;

	@Nullable
	private NbtSpawnPredicate.Evaluation nbtEvaluation;
	private long nbtEvaluationTime;

	private boolean copyWithHolders;
	@Nullable
	private ParticleHolder activeHolder;
	private boolean ignoreNbt;
	private int nbtStatusX;
	private int nbtStatusY;
	private int nbtStatusWidth;
	private int nbtStatusHeight;
	private int previewX;
	private int previewY;
	private int previewWidth;
	private int previewHeight;

	@Nullable
	private ParticleHolder previewHolder;
	@Nullable
	private ParticleHolder sourceHolder;

	private final PreviewHandle previewHandle = new PreviewHandle();
	private double ticksPerSecond = 20.0D;

	public ConfigEditorScreen(@Nullable Screen parent, EditedConfig edited, @Nullable String focusItemId) {
		super(InventoryParticles.text("editor.config.title"));
		this.parent = parent;
		this.edited = edited;
		this.focusItemId = focusItemId;
	}

	@Override
	protected void init() {
		this.clearTooltips();

		Columns columns = this.getColumns(0.55F, 200, 2);
		int panelX = columns.leftX();
		int panelWidth = columns.leftWidth();
		int topRow = columns.top();
		int contentTop = panelTop(topRow);
		int firstRow = columns.footerTop();
		int secondRow = nextRow(firstRow);
		int halfPanel = (panelWidth - EditorStyle.BUTTON_GAP) / 2;

		this.pathButton = this.addRenderableWidget(Button.builder(Component.literal(this.edited.getShortPath()), (button) -> this.rename())
				.bounds(panelX, topRow, halfPanel, EditorStyle.BUTTON_HEIGHT)
				.build());
		this.withTooltip(this.pathButton, () -> EditorTooltips.of(
				InventoryParticles.text("editor.config.name.tooltip"),
				Component.literal(this.edited.getPackRelativePath()).withStyle(ChatFormatting.GRAY)
		));

		this.modeButton = null;
		if (this.edited.hasParent()) {
			this.modeButton = this.addRenderableWidget(Button.builder(this.edited.getMode().getTitle(), (button) -> this.cycleMode())
					.bounds(panelX + halfPanel + EditorStyle.BUTTON_GAP, topRow, panelWidth - halfPanel - EditorStyle.BUTTON_GAP, EditorStyle.BUTTON_HEIGHT)
					.build());
			this.withTooltip(this.modeButton, () -> EditorTooltips.of(
					this.edited.getMode().getDescription(),
					InventoryParticles.text("editor.binding_mode.hint"),
					InventoryParticles.text("editor.binding_mode.link.hint"),
					InventoryParticles.text("editor.binding_mode.copy.hint"),
					InventoryParticles.text("editor.binding_mode.override.hint")
			));
		}

		FieldsPanelWidget previousPanel = this.panelWidget;
		this.panelWidget = new FieldsPanelWidget(panelX, contentTop, panelWidth, columns.bottom() - contentTop);
		if (previousPanel != null) {
			this.panelWidget.copyStateFrom(previousPanel);
		}
		this.addRenderableWidget(this.panelWidget);

		this.previewX = columns.rightX();
		this.previewY = contentTop;
		this.previewWidth = columns.rightWidth();
		this.previewHeight = columns.bottom() - contentTop;
		this.previewHandle.setArea(this.previewX, this.previewY, this.previewWidth, this.previewHeight);

		int resetWidth = Math.min(this.previewWidth, 140);
		Button resetPositionButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.config.preview.reset_position"), (button) -> this.previewHandle.reset())
				.bounds(this.previewX + this.previewWidth - resetWidth, topRow, resetWidth, EditorStyle.BUTTON_HEIGHT)
				.build());
		this.withTooltip(resetPositionButton, () -> EditorTooltips.ofKeys(
				"editor.config.preview.reset_position.tooltip",
				"editor.config.preview.left_click",
				"editor.config.preview.right_click",
				"editor.config.preview.middle_click",
				"editor.config.preview.scroll",
				"editor.config.preview.pan"
		));

		List<Button> copyRow = this.addButtonRow(panelX, firstRow, panelWidth,
				Button.builder(InventoryParticles.text("editor.config.copy_from"), (button) -> this.copyFromAnother()),
				Button.builder(this.getCopyHoldersText(), (button) -> {
					this.copyWithHolders = !this.copyWithHolders;
					this.copyHoldersButton.setMessage(this.getCopyHoldersText());
				})
		);
		this.withTooltip(copyRow.get(0), () -> EditorTooltips.ofKeys("editor.config.copy_from.tooltip"));
		this.copyHoldersButton = this.withTooltip(copyRow.get(1), () -> EditorTooltips.ofKeys(
				"editor.config.copy_with_holders.tooltip",
				"editor.config.copy_with_holders.off.hint",
				"editor.config.copy_with_holders.on.hint"
		));

		this.tickRateWidget = this.addRenderableWidget(new TickRateBox(this.font, this.previewX + this.previewWidth - TickRateBox.WIDTH, firstRow, this.ticksPerSecond, (ticksPerSecond) -> {
			this.ticksPerSecond = ticksPerSecond;
			this.renderer.setTicksPerSecond(ticksPerSecond);
		}));

		List<Button> panelRow = this.addButtonRow(panelX, secondRow, panelWidth,
				Button.builder(InventoryParticles.text("editor.config.copy_to_new"), (button) -> this.copyToNew()),
				Button.builder(EditorTooltips.getToggleText(), (button) -> this.toggleTooltips())
		);
		this.withTooltip(panelRow.get(0), () -> EditorTooltips.ofKeys("editor.config.copy_to_new.tooltip"));
		this.tooltipsButton = panelRow.get(1);

		this.addButtonRow(this.previewX, secondRow, this.previewWidth,
				Button.builder(InventoryParticles.text("editor.config.done"), (button) -> this.done()),
				Button.builder(CommonComponents.GUI_CANCEL, (button) -> this.onClose())
		);

		this.addReturnToGameButton();
		this.addOpenFolderButton(this.edited.getSession(), this.edited::getTargetFile);

		this.rebuildPanel();
		if (previousPanel != null) {
			this.panelWidget.setClip(previousPanel.getClipX(), previousPanel.getClipY());
			return;
		}
		this.focusHolder();
	}

	@Override
	protected boolean hasHintsToggle() {
		return true;
	}

	private void toggleTooltips() {
		EditorTooltips.toggle();
		this.tooltipsButton.setMessage(EditorTooltips.getToggleText());
	}

	private Component getCopyHoldersText() {
		return InventoryParticles.text(this.copyWithHolders ? "editor.config.copy_with_holders.on" : "editor.config.copy_with_holders.off");
	}

	private void rebuildPanel() {
		ConfigFieldsBuilder builder = new ConfigFieldsBuilder(this.panelWidget, this::onConfigChanged, this::rebuildPanel, this.edited, this.focusItemId);
		this.panelWidget.setRows(builder.build(this.edited.getConfig()));
		this.updateActiveHolder();
		this.updatePreviewSource();
	}

	private void updateActiveHolder() {
		if (this.focusItemId == null) {
			return;
		}

		List<ParticleHolder> holders = this.getHolders();
		for (int i = 0; i < holders.size(); i++) {
			if (matchesItem(holders.get(i), this.focusItemId)) {
				this.activeHolder = holders.get(i);
				return;
			}
		}
	}

	private static boolean matchesItem(ParticleHolder holder, String itemId) {
		return holder.getItemOrTag().left()
				.map((cachedItem) -> cachedItem.getId().toString().equals(itemId))
				.orElse(false);
	}

	private void onConfigChanged() {
		this.edited.markDirty();
		this.updatePreviewSource();
	}

	private void updatePreviewSource() {
		ParticleHolder holder = this.getActiveHolder();
		this.sourceHolder = holder;
		this.previewHolder = holder != null && this.ignoreNbt ? withoutNbt(holder) : holder;
		this.nbtEvaluation = null;
		this.renderer.setSource(this.edited.getConfig(), this.previewHolder == null ? List.of() : List.of(this.previewHolder));
	}

	private static ParticleHolder withoutNbt(ParticleHolder holder) {
		ParticleHolder copy = holder.copy();
		copy.setSpawnArea(holder.getSpawnArea());
		copy.setNbtCondition(new HashSet<>());
		return copy;
	}

	private void toggleIgnoreNbt() {
		this.ignoreNbt = !this.ignoreNbt;
		this.updatePreviewSource();
	}

	private boolean isNbtStatusHovered(int mouseX, int mouseY) {
		return this.nbtStatusWidth > 0 && mouseX >= this.nbtStatusX && mouseX < this.nbtStatusX + this.nbtStatusWidth && mouseY >= this.nbtStatusY && mouseY < this.nbtStatusY + this.nbtStatusHeight;
	}

	private NbtSpawnPredicate.Evaluation getNbtEvaluation(ParticleHolder holder) {
		long now = Util.getMillis();
		long interval = 250L;
		if (this.nbtEvaluation == null || now - this.nbtEvaluationTime > interval) {
			this.nbtEvaluation = new NbtSpawnPredicate(holder.getName(), holder.getNbtCondition(), holder.getMatch()).evaluate(this.getPreviewStack());
			this.nbtEvaluationTime = now;
		}
		return this.nbtEvaluation;
	}

	private void renderNbtStatus(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		this.nbtStatusWidth = 0;
		ParticleHolder holder = this.getActiveHolder();
		if (holder == null || holder.getNbtCondition().isEmpty()) {
			return;
		}

		NbtSpawnPredicate.Evaluation evaluation = this.getNbtEvaluation(holder);
		MutableComponent text = evaluation.matched()
				?
				InventoryParticles.text("editor.nbt.status.matched").withStyle(ChatFormatting.GREEN)
				:
				InventoryParticles.text("editor.nbt.status.not_matched").withStyle(this.ignoreNbt ? ChatFormatting.GOLD : ChatFormatting.RED);

		int border = EditorStyle.PANEL_BORDER;
		int padding = EditorStyle.SCREEN_OFFSET;
		int lineOffset = 2;
		int x = this.previewX + padding;
		int y = this.previewY + padding;
		int maxWidth = this.previewWidth - padding * 2;

		this.nbtStatusX = x;
		this.nbtStatusY = y;
		this.nbtStatusWidth = Math.min(this.font.width(text), maxWidth);
		this.nbtStatusHeight = this.font.lineHeight;

		boolean hovered = this.isNbtStatusHovered(mouseX, mouseY);
		if (hovered) {
			text.withStyle(ChatFormatting.UNDERLINE);
		}

		context.enableScissor(this.previewX + border, this.previewY + border, this.previewX + this.previewWidth - border, this.previewY + this.previewHeight - border);
		context.text(this.font, text, x, y, EditorStyle.TEXT_COLOR);
		if (this.ignoreNbt) {
			context.text(this.font, InventoryParticles.text("editor.nbt.status.ignored").withStyle(ChatFormatting.GRAY), x, y + this.font.lineHeight + lineOffset, EditorStyle.TEXT_COLOR);
		}
		context.disableScissor();

		if (hovered) {
			CursorTooltipPositioner.render(context, this.getNbtStatusTooltip(evaluation), mouseX, mouseY);
		}
	}

	private List<Component> getNbtStatusTooltip(NbtSpawnPredicate.Evaluation evaluation) {
		List<Component> tooltip = new ArrayList<>();
		if (this.ignoreNbt) {
			tooltip.add(InventoryParticles.text("editor.nbt.status.ignored.tooltip").withStyle(ChatFormatting.GOLD));
		}
		tooltip.add(InventoryParticles.text(this.ignoreNbt ? "editor.nbt.status.click.stop" : "editor.nbt.status.click").withStyle(ChatFormatting.YELLOW));
		if (evaluation.matched()) {
			tooltip.add(InventoryParticles.text("editor.nbt.status.matched.tooltip").withStyle(ChatFormatting.WHITE));
			return tooltip;
		}
		tooltip.add(InventoryParticles.text("editor.nbt.status.not_matched.tooltip").withStyle(ChatFormatting.WHITE));
		if (!evaluation.reasons().isEmpty()) {
			int maxReasons = 8;
			tooltip.add(InventoryParticles.text(evaluation.reasons().size() == 1 ? "editor.nbt.status.reason" : "editor.nbt.status.reasons").withStyle(ChatFormatting.WHITE));
			evaluation.reasons().stream().limit(maxReasons).forEach((reason) -> tooltip.add(Component.literal("• " + reason).withStyle(ChatFormatting.GRAY)));
		}
		return tooltip;
	}

	private void refreshPreviewHolder() {
		if (this.getActiveHolder() != this.sourceHolder) {
			this.updatePreviewSource();
		}
	}

	@Nullable
	private ParticleHolder getActiveHolder() {
		List<ParticleHolder> holders = this.getHolders();
		if (holders.isEmpty()) {
			return null;
		}

		ParticleHolder focused = this.getFocusedHolder();
		if (focused != null && holders.contains(focused)) {
			this.activeHolder = focused;
		}
		if (this.activeHolder == null || !holders.contains(this.activeHolder)) {
			this.activeHolder = holders.get(0);
		}
		return this.activeHolder;
	}

	private List<ParticleHolder> getHolders() {
		List<Object> holders = new ArrayList<>(this.edited.getConfig().getHolders());
		FieldPath.sort(holders);
		return holders.stream().map(ParticleHolder.class::cast).toList();
	}

	@Nullable
	private ParticleHolder getFocusedHolder() {
		if (this.focusItemId != null) {
			return null;
		}

		GuiEventListener focused = this.panelWidget.getFocused();
		if (!(focused instanceof FieldRowWidget row)) {
			return null;
		}

		GroupRowWidget group = row instanceof GroupRowWidget groupRow ? groupRow : row.getGroup();
		while (group != null) {
			if (group.getSamplesHolder() != null) {
				return group.getSamplesHolder();
			}
			group = group.getGroup();
		}

		return null;
	}

	private void focusHolder() {
		if (this.focusItemId == null) {
			return;
		}

		List<ParticleHolder> holders = this.getHolders();
		for (int i = 0; i < holders.size(); i++) {
			if (matchesItem(holders.get(i), this.focusItemId)) {
				this.activeHolder = holders.get(i);
				this.panelWidget.scrollToRow("holders[%s]".formatted(i));
				this.updatePreviewSource();
				return;
			}
		}
	}

	private void rename() {
		ScreenUtils.set(new NameInputScreen(
				this,
				InventoryParticles.text("editor.config.rename.title"),
				InventoryParticles.text("editor.config.name"),
				InventoryParticles.text("editor.config.rename.confirm"),
				this.edited.getPath(),
				this::isValidPath,
				(path) -> {
					this.edited.setPath(path);
					ScreenUtils.set(this);
				},
				(path) -> InventoryParticles.text("editor.config.name.subfolder_hint")
		));
	}

	private boolean isValidPath(String path) {
		return ParticlesPackLayout.isValidConfigPath(path);
	}

	private void copyFromAnother() {
		ScreenUtils.set(new ConfigSelectionScreen(
				this,
				InventoryParticles.text("editor.config.copy_from.title"),
				this.edited.getSession(),
				null,
				(entry) -> {
					EditorConfigsIndex.LoadedConfig loaded = EditorConfigsIndex.load(entry);
					if (loaded != null) {
						this.edited.copyFrom(entry, loaded.config(), this.copyWithHolders);
					}
					ScreenUtils.set(this);
				}
		));
	}

	private void copyToNew() {
		String copySuffix = "_copy_\\d+$";
		Set<String> paths = new HashSet<>();
		for (EditorConfigEntry entry : this.edited.getSession().getPackEntries()) {
			paths.add(entry.path());
		}
		paths.add(this.edited.getPath());

		String base = this.edited.getPath().replaceFirst(copySuffix, "");
		int number = 1;
		while (paths.contains("%s_copy_%s".formatted(base, number))) {
			number++;
		}

		this.edited.setPath("%s_copy_%s".formatted(base, number));
		this.pathButton.setMessage(Component.literal(this.edited.getShortPath()));
	}

	private void cycleMode() {
		if (this.modeButton == null) {
			return;
		}

		this.edited.setMode(this.edited.getMode().next());
		this.modeButton.setMessage(this.edited.getMode().getTitle());
		this.pathButton.setMessage(Component.literal(this.edited.getShortPath()));
		this.rebuildPanel();
	}

	private void done() {
		if (!this.edited.isChangedExternally()) {
			this.save();
			return;
		}
		ScreenUtils.set(new MossyConfirmScreen(
				(confirmed) -> {
					if (confirmed) {
						this.save();
						return;
					}
					ScreenUtils.set(this);
				},
				InventoryParticles.text("editor.external_change.title").withStyle(ChatFormatting.GOLD),
				InventoryParticles.text("editor.external_change.message").append("\n").append(Component.literal(this.edited.getPackRelativePath()).withStyle(ChatFormatting.GRAY)),
				InventoryParticles.text("editor.external_change.overwrite"),
				CommonComponents.GUI_CANCEL
		));
	}

	private void save() {
		try {
			this.edited.apply();
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to save particle config \"{}\":", this.edited.getFullPath(), e);
		}
		ScreenUtils.set(this.parent);
	}

	private ItemStack getPreviewStack() {
		ParticleHolder holder = this.getActiveHolder();
		ItemStack sample = EditorSamples.get(holder);
		if (sample != null) {
			return sample;
		}
		return holder == null ? ItemStack.EMPTY : EditorItems.getHolderDisplayStack(holder);
	}

	private void renderUnknownItem(GuiGraphicsExtractor context) {
		ParticleHolder holder = this.getActiveHolder();
		if (holder == null || EditorItems.hasNoTarget(holder.getItemOrTag())) {
			return;
		}
		EditorItems.renderUnknown(context, (int) this.previewHandle.getX() - 8, (int) this.previewHandle.getY() - 8);
	}

	private void renderUnknownItemTooltip(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		ParticleHolder holder = this.getActiveHolder();
		if (holder == null || EditorItems.hasNoTarget(holder.getItemOrTag()) || !this.getPreviewStack().isEmpty()) {
			return;
		}
		if (this.previewHandle.isAreaHovered(mouseX, mouseY) && this.previewHandle.isItemHovered(mouseX, mouseY)) {
			CursorTooltipPositioner.render(context, EditorItems.getUnknownTooltip(holder.getItemOrTag()), mouseX, mouseY);
		}
	}

	@Override
	protected boolean onScrolled(double mouseX, double mouseY, double amount) {
		return this.previewHandle.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	protected boolean onDragged(double mouseX, double mouseY, double deltaX, double deltaY) {
		return this.previewHandle.mouseDragged(mouseX, mouseY, deltaX, deltaY);
	}

	@Override
	protected void onReleased(double mouseX, double mouseY) {
		this.previewHandle.mouseReleased();
	}

	@Override
	protected boolean onCopy(int mouseX, int mouseY) {
		return FieldClipboard.copyHovered(this.panelWidget, mouseX, mouseY);
	}

	@Override
	protected boolean onPaste(int mouseX, int mouseY) {
		return FieldClipboard.pasteHovered(this.panelWidget, mouseX, mouseY);
	}


	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		if (this.handlePreviewClick((int) event.x(), (int) event.y(), event.button())) {
			return true;
		}
		return super.mouseClicked(event, doubled);
	}
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (this.handlePreviewClick((int) mouseX, (int) mouseY, button)) {
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}
	*///?}

	private boolean handlePreviewClick(int mouseX, int mouseY, int button) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT && !this.previewHandle.isHolding() && this.isNbtStatusHovered(mouseX, mouseY)) {
			this.toggleIgnoreNbt();
			return true;
		}
		return this.previewHandle.mouseClicked(mouseX, mouseY, button, (single) -> this.renderer.spawn(this.previewHandle.getX(), this.previewHandle.getY(), this.getPreviewStack(), single));
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.previewY, this.previewWidth, this.previewHeight, true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.refreshPreviewHolder();

		this.previewHandle.update(mouseX, mouseY);

		this.renderScreen(context, mouseX, mouseY, deltaTicks);

		this.renderTitle(context);
		this.tickRateWidget.renderLabel(context, this.font, this.previewX);

		int border = EditorStyle.PANEL_BORDER;
		context.enableScissor(this.previewX + border, this.previewY + border, this.previewX + this.previewWidth - border, this.previewY + this.previewHeight - border);

		ItemStack stack = this.getPreviewStack();
		this.previewHandle.push(context);
		if (stack.isEmpty()) {
			this.renderUnknownItem(context);
		} else {
			context.item(stack, (int) this.previewHandle.getX() - 8, (int) this.previewHandle.getY() - 8);
		}

		this.renderer.advance(this.previewHandle.getX(), this.previewHandle.getY(), stack);
		this.renderer.render(context);
		this.previewHandle.pop(context);
		context.disableScissor();
		this.previewHandle.renderZoomLabel(context, this.font);
		this.renderUnknownItemTooltip(context, mouseX, mouseY);

		this.renderNbtStatus(context, mouseX, mouseY);

		this.renderWidgetTooltips(context, mouseX, mouseY);
	}

	@Override
	public void onClose() {
		ScreenUtils.set(this.parent);
	}
}
