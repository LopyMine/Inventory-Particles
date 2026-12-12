package net.lopymine.ip.editor.family;

import java.io.IOException;
import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.family.FamilyCoverage.*;
import net.lopymine.ip.editor.family.FamilyPreview.*;
import net.lopymine.ip.editor.field.*;
import net.lopymine.ip.editor.nbt.EditorSamples;
import net.lopymine.ip.editor.preview.*;
import net.lopymine.ip.editor.preview.EditorParticlesRenderer;
import net.lopymine.ip.editor.screen.*;
import net.lopymine.ip.editor.widget.EditorScreen;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.generation.TextureGenerationManager;
import net.lopymine.ip.utils.*;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.*;
import net.minecraft.util.Util;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class FamilyEditorScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final EditedFamily edited;
	private final FamilyPreview preview;
	private final EditorParticlesRenderer renderer = new EditorParticlesRenderer();

	private Tab tab = Tab.COVERAGE;
	private CoverageFilter filter = CoverageFilter.ALL;

	@Nullable
	private FamilyCoverage coverage;
	private List<Result> results = List.of();
	private boolean coverageDirty = true;
	private long lastChangeTime;
	private boolean previewDirty = true;

	@Nullable
	private Item previewItem;
	private int particleIndex;

	private FieldsPanelWidget panelWidget;
	private Button pathButton;
	private Button tooltipsButton;
	@Nullable
	private EditBox coverageSearchWidget;
	@Nullable
	private CoverageGridWidget gridWidget;
	@Nullable
	private Button particleButton;

	@Nullable
	private TemplatesPreviewWidget templatesWidget;
	@Nullable
	private TickRateBox tickRateWidget;
	private int templatesGeneration = -1;
	@Nullable
	private State templatesState;

	private int previewX;
	private int previewY;
	private int previewWidth;
	private int previewHeight;
	private int liveHeight;
	private int bottomY;
	private int bottomHeight;
	private int areaWidth;
	private int templatesX;
	private int templatesWidth;

	private final PreviewHandle previewHandle = new PreviewHandle();
	private double ticksPerSecond = 20.0D;

	public FamilyEditorScreen(@Nullable Screen parent, EditedFamily edited) {
		super(InventoryParticles.text("editor.family.title"));
		this.parent = parent;
		this.edited = edited;
		this.preview = new FamilyPreview(edited.getSession());
	}

	@Override
	protected void init() {
		this.clearTooltips();

		Columns columns = this.getColumns(0.55F, 200, 2);
		int panelX = columns.leftX();
		int panelWidth = columns.leftWidth();
		int rightX = columns.rightX();
		int rightWidth = columns.rightWidth();
		int topRow = columns.top();
		int contentTop = nextRow(topRow);
		int bodyTop = panelTop(contentTop);
		int contentBottom = columns.bottom();
		int firstRow = columns.footerTop();
		int secondRow = nextRow(firstRow);

		this.pathButton = this.addRenderableWidget(Button.builder(Component.literal(this.edited.getShortPath()), (button) -> this.rename())
				.bounds(panelX, topRow, panelWidth, EditorStyle.BUTTON_HEIGHT)
				.build());
		this.withTooltip(this.pathButton, () -> EditorTooltips.of(
				InventoryParticles.text(this.edited.isOverride() ? "editor.family.name.override.tooltip" : "editor.family.name.tooltip"),
				Component.literal(this.edited.getPackRelativePath()).withStyle(ChatFormatting.GRAY)
		));

		FieldsPanelWidget previousPanel = this.panelWidget;
		int fieldsTop = panelTop(topRow);
		this.panelWidget = new FieldsPanelWidget(panelX, fieldsTop, panelWidth, contentBottom - fieldsTop);
		if (previousPanel != null) {
			this.panelWidget.copyStateFrom(previousPanel);
		}
		this.addRenderableWidget(this.panelWidget);

		List<Button> tabs = this.addButtonRow(rightX, topRow, rightWidth,
				Button.builder(InventoryParticles.text("editor.family.tab.coverage"), (button) -> this.setTab(Tab.COVERAGE)),
				Button.builder(InventoryParticles.text("editor.family.tab.preview"), (button) -> this.setTab(Tab.PREVIEW))
		);
		this.withTooltip(tabs.get(0), () -> EditorTooltips.ofKeys("editor.family.tab.coverage.tooltip")).active = this.tab != Tab.COVERAGE;
		this.withTooltip(tabs.get(1), () -> EditorTooltips.ofKeys("editor.family.tab.preview.tooltip")).active = this.tab != Tab.PREVIEW;

		EditBox previousSearch = this.coverageSearchWidget;
		this.coverageSearchWidget = null;
		this.gridWidget = null;
		this.particleButton = null;
		this.templatesWidget = null;
		this.tickRateWidget = null;

		if (this.tab == Tab.COVERAGE) {
			int halfRight = (rightWidth - EditorStyle.BUTTON_GAP) / 2;
			this.coverageSearchWidget = this.addSearchWidget(rightX, contentTop, halfRight, previousSearch, (ignored) -> this.applyResults());
			Button filterButton = this.addRenderableWidget(Button.builder(FamilyTexts.filter(this.filter), (button) -> {
				this.filter = this.filter.next(InputUtils.hasShiftDown() ? -1 : 1);
				button.setMessage(FamilyTexts.filter(this.filter));
				this.applyResults();
			}).bounds(rightX + halfRight + EditorStyle.BUTTON_GAP, contentTop, rightWidth - halfRight - EditorStyle.BUTTON_GAP, EditorStyle.BUTTON_HEIGHT).build());
			this.withTooltip(filterButton, () -> EditorTooltips.ofKeys("editor.family.filter.tooltip"));

			this.gridWidget = this.addRenderableWidget(new CoverageGridWidget(rightX, bodyTop, rightWidth, contentBottom - bodyTop, InventoryParticles.text("editor.family.coverage.preview"), (stack) -> {
				if (stack != null) {
					this.setPreviewItem(stack.getItem());
					this.setTab(Tab.PREVIEW);
				}
			}));
			this.applyResults();
		} else {
			List<Button> previewRow = this.addButtonRow(rightX, contentTop, rightWidth,
					Button.builder(this.getItemText(), (button) -> this.pickPreviewItem()),
					Button.builder(this.getParticleText(), (button) -> this.cycleParticle(InputUtils.hasShiftDown() ? -1 : 1))
			);
			this.withTooltip(previewRow.get(0), () -> EditorTooltips.ofKeys("editor.family.preview.item.tooltip"));
			this.particleButton = this.withTooltip(previewRow.get(1), () -> EditorTooltips.ofKeys("editor.family.preview.particle.tooltip"));

			this.previewX = rightX;
			this.previewY = bodyTop;
			this.previewWidth = rightWidth;
			this.previewHeight = contentBottom - bodyTop;
			this.previewDirty = true;

			int segmentGap = EditorStyle.BUTTON_GAP;
			this.liveHeight = this.previewHeight / 2;
			this.bottomY = this.previewY + this.liveHeight + segmentGap;
			this.bottomHeight = this.previewHeight - this.liveHeight - segmentGap;
			this.areaWidth = (this.previewWidth - segmentGap) / 2;
			this.templatesX = this.previewX + this.areaWidth + segmentGap;
			this.templatesWidth = this.previewWidth - this.areaWidth - segmentGap;
			this.previewHandle.setArea(this.previewX, this.previewY, this.previewWidth, this.liveHeight);

			int border = EditorStyle.PANEL_BORDER;
			int segmentTop = this.getSegmentContentTop();
			EditorPackResources resources = this.edited.getSession().getResources();
			this.templatesWidget = this.addRenderableWidget(new TemplatesPreviewWidget(this.templatesX + border, segmentTop, this.templatesWidth - border * 2, this.bottomY + this.bottomHeight - border - segmentTop, (template) -> {
				Identifier texture = template.withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX);
				return resources == null ? texture : resources.getWorkingTexture(texture);
			}));
			this.templatesGeneration = -1;
			this.templatesState = null;

			this.tickRateWidget = this.addRenderableWidget(new TickRateBox(this.font, rightX + rightWidth - TickRateBox.WIDTH, firstRow, this.ticksPerSecond, (ticksPerSecond) -> {
				this.ticksPerSecond = ticksPerSecond;
				this.renderer.setTicksPerSecond(ticksPerSecond);
			}));
		}

		this.withTooltip(this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family.explain"), (button) -> this.openExplain())
				.bounds(panelX, firstRow, panelWidth, EditorStyle.BUTTON_HEIGHT)
				.build()), () -> EditorTooltips.ofKeys("editor.family.explain.tooltip"));

		this.tooltipsButton = this.addRenderableWidget(Button.builder(EditorTooltips.getToggleText(), (button) -> {
			EditorTooltips.toggle();
			this.tooltipsButton.setMessage(EditorTooltips.getToggleText());
		}).bounds(panelX, secondRow, panelWidth, EditorStyle.BUTTON_HEIGHT).build());

		this.addButtonRow(rightX, secondRow, rightWidth,
				Button.builder(InventoryParticles.text("editor.config.done"), (button) -> this.done()),
				Button.builder(CommonComponents.GUI_CANCEL, (button) -> this.onClose())
		);

		this.rebuildPanel();
		if (previousPanel != null) {
			this.panelWidget.setClip(previousPanel.getClipX(), previousPanel.getClipY());
		}

		this.addReturnToGameButton();
		this.addOpenFolderButton(this.edited.getSession(), this.edited::getTargetFile);
	}

	private int getSegmentContentTop() {
		int labelHeight = 12;
		return this.bottomY + EditorStyle.SCREEN_OFFSET + labelHeight;
	}

	private void rebuildPanel() {
		ConfigFieldsBuilder builder = new ConfigFieldsBuilder(this.panelWidget, this::onChanged, this::rebuildPanel, this.edited, null);
		this.panelWidget.setRows(builder.build(this.edited.getConfig()));
	}

	private void onChanged() {
		this.edited.markDirty();
		this.coverageDirty = true;
		this.previewDirty = true;
		this.lastChangeTime = Util.getMillis();
	}

	private ItemStack getPreviewStack() {
		return this.previewItem == null ? ItemStack.EMPTY : ItemStackUtils.create(this.previewItem);
	}

	private void setTab(Tab tab) {
		if (this.tab == tab) {
			return;
		}
		this.tab = tab;
		this.rebuildWidgets();
	}

	private void updateCoverage() {
		long debounce = 250L;
		if (!this.coverageDirty || Util.getMillis() - this.lastChangeTime < debounce) {
			return;
		}
		this.coverageDirty = false;
		this.coverage = FamilyCoverage.create(this.edited.getSession(), this.edited.getId(), this.edited.getConfig());
		Family family = this.coverage.find(this.edited.getId());
		this.results = family == null ? List.of() : this.coverage.evaluateAll(family);
		if (this.previewItem == null) {
			this.previewItem = this.findDefaultPreviewItem();
			this.previewDirty = true;
		}
		this.applyResults();
	}

	@Nullable
	private Item findDefaultPreviewItem() {
		for (Status status : List.of(Status.WINNER, Status.OVERRIDDEN)) {
			for (Result result : this.results) {
				if (result.status() == status) {
					return result.item();
				}
			}
		}
		return null;
	}

	private void applyResults() {
		if (this.gridWidget == null || this.coverageSearchWidget == null) {
			return;
		}
		double scroll = this.gridWidget.scrollAmount();
		this.gridWidget.setResults(this.results, this.filter, this.coverageSearchWidget.getValue());
		this.gridWidget.setScrollAmount(scroll);
	}

	private Component getItemText() {
		Component name = this.previewItem == null ? InventoryParticles.text("editor.family.preview.no_item") : this.previewItem.getName(ItemStackUtils.create(this.previewItem));
		return InventoryParticles.text("editor.family.preview.item", name);
	}

	private Component getParticleText() {
		List<FamilyParticle> particles = this.edited.getConfig().getParticles();
		if (particles.isEmpty()) {
			return InventoryParticles.text("editor.family.preview.no_particles");
		}
		return InventoryParticles.text("editor.family.preview.particle", this.getParticleIndex() + 1, particles.size());
	}

	private int getParticleIndex() {
		int size = this.edited.getConfig().getParticles().size();
		return size == 0 ? 0 : Math.floorMod(this.particleIndex, size);
	}

	@Nullable
	private FamilyParticle getParticle() {
		List<FamilyParticle> particles = this.edited.getConfig().getParticles();
		return particles.isEmpty() ? null : particles.get(this.getParticleIndex());
	}

	private void cycleParticle(int direction) {
		this.particleIndex = this.getParticleIndex() + direction;
		this.previewDirty = true;
		if (this.particleButton != null) {
			this.particleButton.setMessage(this.getParticleText());
		}
	}

	private void setPreviewItem(Item item) {
		this.previewItem = item;
		this.previewDirty = true;
		for (FamilyParticle particle : this.edited.getConfig().getParticles()) {
			EditorSamples.prefill(FamilyNbtHolders.get(particle.getBasicHolder()), item, List.of(ItemStackUtils.create(item)));
		}
	}

	private void pickPreviewItem() {
		EditorItemsIndex index = this.edited.getSession().getItemsIndex();
		ItemSelectionScreen screen = new ItemSelectionScreen(this, InventoryParticles.text("editor.family.preview.pick_item"), index, false, false, (item) -> {
			this.setPreviewItem(item);
			ScreenUtils.set(this);
		});
		screen.setInitialItem(this.previewItem);
		ScreenUtils.set(screen);
	}

	private void openExplain() {
		FamilyCoverage coverage = FamilyCoverage.create(this.edited.getSession(), this.edited.getId(), this.edited.getConfig());
		ScreenUtils.set(new FamilyExplainScreen(this, coverage, this.edited.getSession().getItemsIndex(), this.previewItem, this.edited.getId()));
	}

	private void rename() {
		ScreenUtils.set(new NameInputScreen(
				this,
				InventoryParticles.text("editor.family.rename.title"),
				InventoryParticles.text("editor.config.name"),
				InventoryParticles.text("editor.config.rename.confirm"),
				this.edited.getPath(),
				ParticlesPackLayout::isValidConfigPath,
				(path) -> {
					this.edited.setPath(path);
					this.coverageDirty = true;
					ScreenUtils.set(this);
				},
				(path) -> InventoryParticles.text("editor.family.name.subfolder_hint")
		));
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
			InventoryParticlesClient.LOGGER.error("Failed to save particle family \"{}\":", this.edited.getFullPath(), e);
		}
		this.preview.close();
		ScreenUtils.set(this.parent);
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		if (this.gridWidget != null) {
			BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
		}
		if (this.tab == Tab.PREVIEW) {
			BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.previewY, this.previewWidth, this.liveHeight, true);
			BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.bottomY, this.areaWidth, this.bottomHeight, true);
			BackgroundRenderer.drawTransparencyBackground(context, this.templatesX, this.bottomY, this.templatesWidth, this.bottomHeight, true);
		}
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.updateCoverage();
		if (this.tab == Tab.PREVIEW) {
			this.updateTemplates();
		}
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context);
		if (this.tickRateWidget != null) {
			this.tickRateWidget.renderLabel(context, this.font, this.previewX);
		}

		if (this.tab == Tab.PREVIEW) {
			this.renderPreview(context, mouseX, mouseY);
		}

		this.renderWidgetTooltips(context, mouseX, mouseY);
	}

	private void renderPreview(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (this.previewDirty) {
			this.previewDirty = false;
			this.preview.request(this.previewItem, this.getParticle());
			if (this.particleButton != null) {
				this.particleButton.setMessage(this.getParticleText());
			}
		}

		int padding = EditorStyle.SCREEN_OFFSET;
		State state = this.preview.getState();

		this.previewHandle.update(mouseX, mouseY);
		this.renderLive(context, state);

		context.text(this.font, InventoryParticles.text("editor.family.preview.area"), this.previewX + padding, this.bottomY + padding, EditorStyle.TEXT_COLOR);
		context.text(this.font, InventoryParticles.text("editor.family.preview.templates"), this.templatesX + padding, this.bottomY + padding, EditorStyle.TEXT_COLOR);
		if (state == State.READY) {
			int top = this.getSegmentContentTop();
			this.renderArea(context, this.previewX + padding, top, this.areaWidth - padding * 2, this.bottomY + this.bottomHeight - padding - top);
		}
	}

	private void updateTemplates() {
		if (this.templatesWidget == null) {
			return;
		}
		State state = this.preview.getState();
		WidgetUtils.setVisible(this.templatesWidget, state == State.READY);
		if (this.templatesGeneration == this.preview.getGeneration() && this.templatesState == state) {
			return;
		}
		this.templatesGeneration = this.preview.getGeneration();
		this.templatesState = state;
		if (this.preview.isRecolorDisabled()) {
			this.templatesWidget.setEntries(List.of(), InventoryParticles.text("editor.family.preview.recolor_disabled"), this.preview::getPaletteTint);
			return;
		}
		this.templatesWidget.setEntries(this.preview.getTemplates(), InventoryParticles.text("editor.family.preview.no_templates"), this.preview::getPaletteTint);
	}

	private void renderLive(GuiGraphicsExtractor context, State state) {
		int border = EditorStyle.PANEL_BORDER;
		int centerX = this.previewX + this.previewWidth / 2;
		if (state != State.READY) {
			String key = switch (state) {
				case LOADING -> "editor.family.preview.loading";
				case FAILED -> "editor.family.preview.failed";
				default -> "editor.family.preview.empty";
			};
			EditorStyle.drawCenteredLines(context, this.font, InventoryParticles.text(key), centerX, this.previewY + this.liveHeight / 2, this.previewWidth - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
			return;
		}

		ItemStack stack = this.getPreviewStack();
		ParticleHolder holder = this.preview.getHolder();
		if (holder != null && this.preview.getParticleConfig() != null && !this.renderer.hasSource(this.preview.getParticleConfig())) {
			this.renderer.setSource(this.preview.getParticleConfig(), List.of(holder));
		}

		context.enableScissor(this.previewX + border, this.previewY + border, this.previewX + this.previewWidth - border, this.previewY + this.liveHeight - border);
		this.previewHandle.push(context);
		context.item(stack, (int) this.previewHandle.getX() - 8, (int) this.previewHandle.getY() - 8);
		if (holder != null) {
			this.renderer.advance(this.previewHandle.getX(), this.previewHandle.getY(), stack);
			this.renderer.render(context);
		}
		this.previewHandle.pop(context);
		context.disableScissor();
		this.previewHandle.renderZoomLabel(context, this.font);

		String problemKey = this.preview.getProblemKey();
		if (problemKey != null) {
			EditorStyle.drawCenteredLines(context, this.font, InventoryParticles.text(problemKey).withStyle(ChatFormatting.GOLD), centerX, this.previewY + this.liveHeight - this.font.lineHeight * 2, this.previewWidth - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
		}
	}

	private void renderArea(GuiGraphicsExtractor context, int x, int y, int width, int height) {
		int top = y;
		boolean[] mask = this.preview.getMask();
		if (mask == null) {
			Component message = InventoryParticles.text(this.preview.isUsesAutoArea() ? "editor.family.preview.area.fallback" : "editor.family.preview.area.not_auto");
			top += EditorStyle.drawLines(context, this.font, message, x, top, width, EditorStyle.SECONDARY_TEXT_COLOR) + EditorStyle.BUTTON_GAP;
		}

		Identifier texture = this.preview.getItemTexture();
		int imageSize = this.preview.getImageSize();
		int available = Math.min(width, y + height - top);
		if (texture == null || imageSize <= 0 || available <= 0) {
			return;
		}
		int size = available >= imageSize ? available / imageSize * imageSize : available;
		int left = x + (width - size) / 2;
		int upper = top + (y + height - top - size) / 2;
		DrawUtils.drawTexture(context, texture, left, upper, 0, 0, size, size, size, size);

		if (mask == null) {
			return;
		}
		for (int i = 0; i < mask.length; i++) {
			if (!mask[i]) {
				continue;
			}
			int pixelX = i % imageSize;
			int pixelY = i / imageSize;
			int pixelLeft = left + pixelX * size / imageSize;
			int pixelRight = left + (pixelX + 1) * size / imageSize;
			int pixelUpper = upper + pixelY * size / imageSize;
			int pixelLower = upper + (pixelY + 1) * size / imageSize;
			EditorStyle.fillInverted(context, pixelLeft, pixelUpper, Math.max(pixelLeft + 1, pixelRight), Math.max(pixelUpper + 1, pixelLower));
		}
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

	private boolean isPreviewActive() {
		return this.tab == Tab.PREVIEW && this.preview.getState() == State.READY;
	}

	@Override
	protected boolean onScrolled(double mouseX, double mouseY, double amount) {
		return this.isPreviewActive() && this.previewHandle.mouseScrolled(mouseX, mouseY, amount);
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

	private boolean handlePreviewClick(int mouseX, int mouseY, int button) {
		if (!this.isPreviewActive()) {
			return false;
		}
		return this.previewHandle.mouseClicked(mouseX, mouseY, button, (single) -> this.renderer.spawn(this.previewHandle.getX(), this.previewHandle.getY(), this.getPreviewStack(), single));
	}

	@Override
	public void onClose() {
		this.preview.close();
		ScreenUtils.set(this.parent);
	}

	private enum Tab {
		COVERAGE,
		PREVIEW
	}
}
