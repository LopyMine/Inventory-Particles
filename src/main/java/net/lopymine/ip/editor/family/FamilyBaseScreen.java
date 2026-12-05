package net.lopymine.ip.editor.family;

import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.*;
import net.lopymine.ip.editor.PackEditSession;
import net.lopymine.ip.editor.family.FamilyPreview.State;
import net.lopymine.ip.editor.preview.*;
import net.lopymine.ip.editor.preview.EditorParticlesRenderer;
import net.lopymine.ip.editor.widget.EditorScreen;
import net.lopymine.ip.family.*;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class FamilyBaseScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final PackEditSession session;
	private final Item item;
	private final Consumer<List<ParticleConfig>> onBase;
	private final Runnable onScratch;
	private final List<FamilyPreview> previews = new ArrayList<>();
	private final List<EditorParticlesRenderer> renderers = new ArrayList<>();

	private Button baseButton;
	private List<FormattedCharSequence> lines = List.of();
	private int titleY;
	private int previewX;
	private int previewY;
	private int previewSize;
	private int textX;
	private int textY;
	private boolean exporting;
	private final PreviewHandle previewHandle = new PreviewHandle();

	public FamilyBaseScreen(@Nullable Screen parent, PackEditSession session, Item item, Consumer<List<ParticleConfig>> onBase, Runnable onScratch) {
		super(InventoryParticles.text("editor.family_base.title"));
		this.parent = parent;
		this.session = session;
		this.item = item;
		this.onBase = onBase;
		this.onScratch = onScratch;

		FamilyParticleConfig family = FamilyParticlesManager.findFamily(item);
		if (family == null) {
			return;
		}
		for (FamilyParticle particle : family.getParticles()) {
			FamilyPreview preview = new FamilyPreview(session);
			preview.request(item, particle);
			this.previews.add(preview);
			this.renderers.add(new EditorParticlesRenderer());
		}
	}

	@Override
	protected void init() {
		int previewSize = 128;
		int textWidth = EditorStyle.MENU_BUTTON_WIDTH;
		int gap = EditorStyle.SECTION_GAP;

		this.lines = this.font.split(InventoryParticles.text("editor.family_base.message"), textWidth);
		int textHeight = this.lines.size() * (this.font.lineHeight + 1);
		int bodyHeight = Math.max(previewSize, textHeight);
		int groupWidth = previewSize + gap + textWidth;
		int buttonsHeight = EditorStyle.BUTTON_HEIGHT * 2 + EditorStyle.ROW_GAP;
		int left = (this.width - groupWidth) / 2;
		int top = (this.height - bodyHeight - EditorStyle.SECTION_GAP - buttonsHeight) / 2;
		this.titleY = top - EditorStyle.SECTION_GAP - this.font.lineHeight;

		this.previewSize = previewSize;
		this.previewX = left;
		this.previewY = top + (bodyHeight - previewSize) / 2;
		this.textX = left + previewSize + gap;
		this.textY = top + (bodyHeight - textHeight) / 2;
		this.previewHandle.setArea(this.previewX, this.previewY, previewSize, previewSize);

		int buttonY = top + bodyHeight + EditorStyle.SECTION_GAP;
		this.baseButton = this.addButtonRow(left, buttonY, groupWidth,
				Button.builder(InventoryParticles.text("editor.family_base.base"), (button) -> this.useAsBase()),
				Button.builder(InventoryParticles.text("editor.family_base.scratch"), (button) -> this.startFromScratch())
		).get(0);
		this.addButtonRow(left, nextRow(buttonY), groupWidth, Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose()));

		this.addReturnToGameButton();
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
		return this.previewHandle.mouseClicked(mouseX, mouseY, button, (single) -> {
			ItemStack stack = ItemStackUtils.create(this.item);
			for (EditorParticlesRenderer renderer : this.renderers) {
				renderer.spawn(this.previewHandle.getX(), this.previewHandle.getY(), stack, single);
			}
		});
	}

	private boolean isReady() {
		boolean hasParticles = false;
		for (FamilyPreview preview : this.previews) {
			if (preview.getState() == State.LOADING) {
				return false;
			}
			hasParticles |= preview.getParticleConfig() != null;
		}
		return hasParticles;
	}

	private void useAsBase() {
		if (this.exporting || !this.isReady()) {
			return;
		}
		this.exporting = true;

		List<ParticleConfig> configs;
		try {
			configs = FamilyParticlesExporter.export(this.session, this.item, this.previews);
		} catch (IOException e) {
			InventoryParticlesClient.LOGGER.error("Failed to export family particles of \"{}\":", this.item, e);
			this.exporting = false;
			return;
		}

		this.session.markDirty();
		this.session.reloadResources().thenRun(() -> Minecraft.getInstance().execute(() -> {
			this.closePreviews();
			this.onBase.accept(configs);
		}));
	}

	private void startFromScratch() {
		this.closePreviews();
		this.onScratch.run();
	}

	private void closePreviews() {
		this.previews.forEach(FamilyPreview::close);
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.previewY, this.previewSize, this.previewSize, true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.baseButton.active = !this.exporting && this.isReady();
		this.renderScreen(context, mouseX, mouseY, deltaTicks);

		this.renderTitle(context, this.titleY);

		int lineY = this.textY;
		for (FormattedCharSequence line : this.lines) {
			context.text(this.font, line, this.textX, lineY, EditorStyle.TEXT_COLOR);
			lineY += this.font.lineHeight + 1;
		}

		this.renderPreview(context, mouseX, mouseY);
	}

	private void renderPreview(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		int border = EditorStyle.PANEL_BORDER;
		int itemHalf = 8;
		this.previewHandle.update(mouseX, mouseY);
		double centerX = this.previewHandle.getX();
		double centerY = this.previewHandle.getY();
		ItemStack stack = ItemStackUtils.create(this.item);

		context.enableScissor(this.previewX + border, this.previewY + border, this.previewX + this.previewSize - border, this.previewY + this.previewSize - border);
		context.item(stack, (int) centerX - itemHalf, (int) centerY - itemHalf);
		for (int i = 0; i < this.previews.size(); i++) {
			FamilyPreview preview = this.previews.get(i);
			EditorParticlesRenderer renderer = this.renderers.get(i);
			ParticleConfig config = preview.getParticleConfig();
			ParticleHolder holder = preview.getHolder();
			if (preview.getState() != State.READY || config == null || holder == null) {
				continue;
			}
			if (!renderer.hasSource(config)) {
				renderer.setSource(config, List.of(holder));
			}
			renderer.advance(centerX, centerY, stack);
			renderer.render(context);
		}
		context.disableScissor();
	}

	@Override
	public void onClose() {
		this.closePreviews();
		ScreenUtils.set(this.parent);
	}
}
