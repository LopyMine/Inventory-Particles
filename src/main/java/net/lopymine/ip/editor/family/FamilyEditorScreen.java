package net.lopymine.ip.editor.family;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.family.FamilyCoverage.*;
import net.lopymine.ip.editor.family.FamilyPreview.*;
import net.lopymine.ip.editor.field.*;
import net.lopymine.ip.editor.nbt.EditorSamples;
import net.lopymine.ip.editor.preview.EditorParticlesRenderer;
import net.lopymine.ip.editor.screen.*;
import net.lopymine.ip.editor.widget.EditorScreen;
import net.lopymine.ip.family.*;
import net.lopymine.ip.family.generation.TextureGenerationManager;
import net.lopymine.ip.utils.*;
import net.lopymine.ip.yacl.screen.CursorTooltipPositioner;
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
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class FamilyEditorScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final EditedFamily edited;
	private final FamilyPreview preview;
	private final EditorParticlesRenderer renderer = new EditorParticlesRenderer();
	private final Map<AbstractWidget, Supplier<List<Component>>> tooltips = new LinkedHashMap<>();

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
	private EditBox tickRateWidget;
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

	private double itemX = -1;
	private double itemY = -1;
	private boolean holdingItem;
	private double ticksPerSecond = 20.0D;

	public FamilyEditorScreen(@Nullable Screen parent, EditedFamily edited) {
		super(InventoryParticles.text("editor.family.title"));
		this.parent = parent;
		this.edited = edited;
		this.preview = new FamilyPreview(edited.getSession());
	}

	@Override
	protected void init() {
		this.tooltips.clear();

		int buttonHeight = 20;
		int offset = 6;
		int gap = 4;
		int topRow = 22;

		int panelWidth = Math.max(200, (int) (this.width * 0.55F) - offset * 2);
		int contentTop = topRow + buttonHeight + 2;
		int contentBottom = this.height - (buttonHeight + offset) * 2;
		int firstRow = contentBottom + offset / 2;
		int secondRow = firstRow + buttonHeight + 2;

		this.pathButton = this.addRenderableWidget(Button.builder(Component.literal(this.edited.getShortPath()), (button) -> this.rename())
				.bounds(offset, topRow, panelWidth, buttonHeight)
				.build());
		this.withTooltip(this.pathButton, () -> EditorTooltips.of(
				InventoryParticles.text(this.edited.isOverride() ? "editor.family.name.override.tooltip" : "editor.family.name.tooltip"),
				Component.literal(this.edited.getPackRelativePath())
		));

		FieldsPanelWidget previousPanel = this.panelWidget;
		this.panelWidget = new FieldsPanelWidget(offset, contentTop, panelWidth, contentBottom - contentTop);
		if (previousPanel != null) {
			this.panelWidget.copyStateFrom(previousPanel);
		}
		this.addRenderableWidget(this.panelWidget);

		int rightX = panelWidth + offset * 2;
		int rightWidth = this.width - rightX - offset;
		int halfRight = (rightWidth - gap) / 2;

		Button coverageTab = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family.tab.coverage"), (button) -> this.setTab(Tab.COVERAGE))
				.bounds(rightX, topRow, halfRight, buttonHeight)
				.build());
		coverageTab.active = this.tab != Tab.COVERAGE;
		this.withTooltip(coverageTab, () -> EditorTooltips.ofKeys("editor.family.tab.coverage.tooltip"));

		Button previewTab = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family.tab.preview"), (button) -> this.setTab(Tab.PREVIEW))
				.bounds(rightX + halfRight + gap, topRow, rightWidth - halfRight - gap, buttonHeight)
				.build());
		previewTab.active = this.tab != Tab.PREVIEW;
		this.withTooltip(previewTab, () -> EditorTooltips.ofKeys("editor.family.tab.preview.tooltip"));

		int bodyTop = contentTop + buttonHeight + 2;
		String query = this.coverageSearchWidget == null ? "" : this.coverageSearchWidget.getValue();
		this.coverageSearchWidget = null;
		this.gridWidget = null;
		this.particleButton = null;
		this.templatesWidget = null;
		this.tickRateWidget = null;

		if (this.tab == Tab.COVERAGE) {
			EditBox search = new EditBox(this.font, rightX, contentTop, halfRight, buttonHeight, InventoryParticles.text("editor.search"));
			search.setHint(InventoryParticles.text("editor.search").withStyle(ChatFormatting.WHITE));
			search.setValue(query);
			search.setResponder((ignored) -> this.applyResults());
			this.coverageSearchWidget = this.addRenderableWidget(search);

			Button filterButton = this.addRenderableWidget(Button.builder(FamilyTexts.filter(this.filter), (button) -> {
				this.filter = this.filter.next(InputUtils.hasShiftDown() ? -1 : 1);
				button.setMessage(FamilyTexts.filter(this.filter));
				this.applyResults();
			}).bounds(rightX + halfRight + gap, contentTop, rightWidth - halfRight - gap, buttonHeight).build());
			this.withTooltip(filterButton, () -> EditorTooltips.ofKeys("editor.family.filter.tooltip"));

			this.gridWidget = this.addRenderableWidget(new CoverageGridWidget(rightX, bodyTop, rightWidth, contentBottom - bodyTop, InventoryParticles.text("editor.family.coverage.preview"), (stack) -> {
				if (stack != null) {
					this.setPreviewItem(stack.getItem());
					this.setTab(Tab.PREVIEW);
				}
			}));
			this.applyResults();
		} else {
			Button itemButton = this.addRenderableWidget(Button.builder(this.getItemText(), (button) -> this.pickPreviewItem())
					.bounds(rightX, contentTop, halfRight, buttonHeight)
					.build());
			this.withTooltip(itemButton, () -> EditorTooltips.ofKeys("editor.family.preview.item.tooltip"));

			this.particleButton = this.addRenderableWidget(Button.builder(this.getParticleText(), (button) -> this.cycleParticle(InputUtils.hasShiftDown() ? -1 : 1))
					.bounds(rightX + halfRight + gap, contentTop, rightWidth - halfRight - gap, buttonHeight)
					.build());
			this.withTooltip(this.particleButton, () -> EditorTooltips.ofKeys("editor.family.preview.particle.tooltip"));

			this.previewX = rightX;
			this.previewY = bodyTop;
			this.previewWidth = rightWidth;
			this.previewHeight = contentBottom - bodyTop;
			this.previewDirty = true;

			int segmentGap = 4;
			int labelHeight = 18;
			this.liveHeight = this.previewHeight / 2;
			this.bottomY = this.previewY + this.liveHeight + segmentGap;
			this.bottomHeight = this.previewHeight - this.liveHeight - segmentGap;
			this.areaWidth = (this.previewWidth - segmentGap) / 2;
			this.templatesX = this.previewX + this.areaWidth + segmentGap;
			this.templatesWidth = this.previewWidth - this.areaWidth - segmentGap;

			EditorPackResources resources = this.edited.getSession().getResources();
			this.templatesWidget = this.addRenderableWidget(new TemplatesPreviewWidget(this.templatesX + 2, this.bottomY + labelHeight, this.templatesWidth - 4, this.bottomHeight - labelHeight - 2, (template) -> {
				Identifier texture = template.withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX);
				return resources == null ? texture : resources.getWorkingTexture(texture);
			}));
			this.templatesGeneration = -1;
			this.templatesState = null;

			int tickRateWidth = 46;
			this.tickRateWidget = new EditBox(this.font, rightX + rightWidth - tickRateWidth, firstRow, tickRateWidth, buttonHeight, InventoryParticles.text("editor.config.preview.tick_rate"));
			this.tickRateWidget.setMaxLength(5);
			this.tickRateWidget.setValue(String.valueOf((int) this.ticksPerSecond));
			this.tickRateWidget.setResponder(this::onTickRateChanged);
			this.addRenderableWidget(this.tickRateWidget);
			this.renderer.setTicksPerSecond(this.ticksPerSecond);

			if (!this.isLiveHovered((int) this.itemX, (int) this.itemY)) {
				this.resetItemPosition();
			}
		}

		Button explainButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family.explain"), (button) -> this.openExplain())
				.bounds(offset, firstRow, panelWidth, buttonHeight)
				.build());
		this.withTooltip(explainButton, () -> EditorTooltips.ofKeys("editor.family.explain.tooltip"));

		this.tooltipsButton = this.addRenderableWidget(Button.builder(EditorTooltips.getToggleText(), (button) -> {
			EditorTooltips.toggle();
			this.tooltipsButton.setMessage(EditorTooltips.getToggleText());
		}).bounds(offset, secondRow, panelWidth, buttonHeight).build());

		this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.config.done"), (button) -> this.done())
				.bounds(rightX, secondRow, halfRight, buttonHeight)
				.build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, (button) -> this.onClose())
				.bounds(rightX + halfRight + gap, secondRow, rightWidth - halfRight - gap, buttonHeight)
				.build());

		this.rebuildPanel();
		if (previousPanel != null) {
			this.panelWidget.setClip(previousPanel.getClipX(), previousPanel.getClipY());
		}

		this.addReturnToGameButton();
	}

	private void withTooltip(AbstractWidget widget, Supplier<List<Component>> tooltip) {
		this.tooltips.put(widget, tooltip);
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

	private void onTickRateChanged(String value) {
		double minTickRate = 0.5D;
		double maxTickRate = 200.0D;
		if (this.tickRateWidget == null) {
			return;
		}
		try {
			double ticksPerSecond = Double.parseDouble(value.trim());
			if (ticksPerSecond < minTickRate || ticksPerSecond > maxTickRate) {
				throw new NumberFormatException(value);
			}
			this.ticksPerSecond = ticksPerSecond;
			this.renderer.setTicksPerSecond(ticksPerSecond);
			this.tickRateWidget.setTextColor(FieldRowWidget.TEXT_COLOR);
		} catch (NumberFormatException e) {
			this.tickRateWidget.setTextColor(FieldRowWidget.INVALID_TEXT_COLOR);
		}
	}

	private void resetItemPosition() {
		this.itemX = this.previewX + this.previewWidth / 2.0D;
		this.itemY = this.previewY + this.liveHeight / 2.0D;
		this.holdingItem = false;
	}

	private boolean isLiveHovered(int mouseX, int mouseY) {
		return mouseX >= this.previewX && mouseX <= this.previewX + this.previewWidth && mouseY >= this.previewY && mouseY <= this.previewY + this.liveHeight;
	}

	private boolean isItemHovered(int mouseX, int mouseY) {
		return Math.abs(mouseX - this.itemX) <= 8 && Math.abs(mouseY - this.itemY) <= 8;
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
		context.centeredText(this.font, this.title, this.width / 2, 8, -1);
		if (this.tickRateWidget != null) {
			context.text(this.font, InventoryParticles.text("editor.config.preview.tick_rate"), this.previewX, this.tickRateWidget.getY() + 6, -1);
		}

		if (this.tab == Tab.PREVIEW) {
			this.renderPreview(context, mouseX, mouseY);
		}

		this.extractTooltip(context, mouseX, mouseY);
	}

	private void renderPreview(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (this.previewDirty) {
			this.previewDirty = false;
			this.preview.request(this.previewItem, this.getParticle());
			if (this.particleButton != null) {
				this.particleButton.setMessage(this.getParticleText());
			}
		}

		int padding = 6;
		int labelHeight = 12;
		State state = this.preview.getState();

		if (this.holdingItem) {
			this.itemX = Mth.clamp(mouseX, this.previewX + 2, this.previewX + this.previewWidth - 2);
			this.itemY = Mth.clamp(mouseY, this.previewY + 2, this.previewY + this.liveHeight - 2);
		}
		this.renderLive(context, mouseX, mouseY, state);

		context.text(this.font, InventoryParticles.text("editor.family.preview.area"), this.previewX + padding, this.bottomY + padding, -1);
		context.text(this.font, InventoryParticles.text("editor.family.preview.templates"), this.templatesX + padding, this.bottomY + padding, -1);
		if (state == State.READY) {
			int top = this.bottomY + padding + labelHeight;
			this.renderArea(context, this.previewX + padding, top, this.areaWidth - padding * 2, this.bottomY + this.bottomHeight - padding - top);
		}
	}

	private void updateTemplates() {
		if (this.templatesWidget == null) {
			return;
		}
		State state = this.preview.getState();
		this.templatesWidget.visible = state == State.READY;
		if (this.templatesGeneration == this.preview.getGeneration() && this.templatesState == state) {
			return;
		}
		this.templatesGeneration = this.preview.getGeneration();
		this.templatesState = state;
		if (this.preview.isRecolorDisabled()) {
			this.templatesWidget.setEntries(List.of(), InventoryParticles.text("editor.family.preview.recolor_disabled"));
			return;
		}
		this.templatesWidget.setEntries(this.preview.getTemplates(), InventoryParticles.text("editor.family.preview.no_templates"));
	}

	private void renderLive(GuiGraphicsExtractor context, int mouseX, int mouseY, State state) {
		int border = 2;
		int centerX = this.previewX + this.previewWidth / 2;
		if (state != State.READY) {
			String key = switch (state) {
				case LOADING -> "editor.family.preview.loading";
				case FAILED -> "editor.family.preview.failed";
				default -> "editor.family.preview.empty";
			};
			this.renderCenteredLines(context, InventoryParticles.text(key), centerX, this.previewY + this.liveHeight / 2 - this.font.lineHeight / 2);
			return;
		}

		ItemStack stack = this.getPreviewStack();
		ParticleHolder holder = this.preview.getHolder();
		if (holder != null && this.preview.getParticleConfig() != null && !this.renderer.hasSource(this.preview.getParticleConfig())) {
			this.renderer.setSource(this.preview.getParticleConfig(), List.of(holder));
		}

		context.enableScissor(this.previewX + border, this.previewY + border, this.previewX + this.previewWidth - border, this.previewY + this.liveHeight - border);
		context.item(stack, (int) this.itemX - 8, (int) this.itemY - 8);
		if (holder != null) {
			this.renderer.advance(this.itemX, this.itemY, stack);
			this.renderer.render(context);
		}
		context.disableScissor();

		String problemKey = this.preview.getProblemKey();
		if (problemKey != null) {
			this.renderCenteredLines(context, InventoryParticles.text(problemKey).withStyle(ChatFormatting.GOLD), centerX, this.previewY + this.liveHeight - this.font.lineHeight * 2 - border);
		}
	}

	private void renderArea(GuiGraphicsExtractor context, int x, int y, int width, int height) {
		int messageGap = 4;
		int top = y;
		boolean[] mask = this.preview.getMask();
		if (mask == null) {
			Component message = InventoryParticles.text(this.preview.isUsesAutoArea() ? "editor.family.preview.area.fallback" : "editor.family.preview.area.not_auto");
			for (var line : this.font.split(message, Math.max(20, width))) {
				context.text(this.font, line, x, top, -6250336);
				top += this.font.lineHeight + 1;
			}
			top += messageGap;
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
		int maskColor = 0x90BA62CE;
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
			context.fill(pixelLeft, pixelUpper, Math.max(pixelLeft + 1, pixelRight), Math.max(pixelUpper + 1, pixelLower), maskColor);
		}
	}

	private void renderCenteredLines(GuiGraphicsExtractor context, Component text, int centerX, int y) {
		int lineY = y;
		for (var line : this.font.split(text, Math.max(20, this.previewWidth - 12))) {
			context.centeredText(this.font, line, centerX, lineY, -6250336);
			lineY += this.font.lineHeight + 1;
		}
	}

	private void extractTooltip(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (!EditorTooltips.isEnabled()) {
			return;
		}
		for (Map.Entry<AbstractWidget, Supplier<List<Component>>> entry : this.tooltips.entrySet()) {
			AbstractWidget widget = entry.getKey();
			if (widget.visible && widget.isMouseOver(mouseX, mouseY)) {
				CursorTooltipPositioner.render(context, entry.getValue().get(), mouseX, mouseY);
				return;
			}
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

	private boolean handlePreviewClick(int mouseX, int mouseY, int button) {
		if (this.tab != Tab.PREVIEW || this.preview.getState() != State.READY || !this.isLiveHovered(mouseX, mouseY) || !this.holdingItem && !this.isItemHovered(mouseX, mouseY)) {
			return false;
		}

		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			if (this.holdingItem) {
				this.itemX = mouseX;
				this.itemY = mouseY;
			}
			this.holdingItem = !this.holdingItem;
			return true;
		}

		if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.renderer.spawn(this.itemX, this.itemY, this.getPreviewStack(), false);
			return true;
		}

		if (button == InputConstants.MOUSE_BUTTON_MIDDLE) {
			this.renderer.spawn(this.itemX, this.itemY, this.getPreviewStack(), true);
			return true;
		}

		return false;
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
