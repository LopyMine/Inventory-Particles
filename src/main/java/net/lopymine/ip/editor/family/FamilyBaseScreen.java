package net.lopymine.ip.editor.family;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.PackEditSession;
import net.lopymine.ip.editor.family.FamilyPreview.State;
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
import net.minecraft.util.Mth;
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
	private int previewX;
	private int previewY;
	private int previewSize;
	private int textX;
	private int textY;
	private boolean exporting;
	private double itemX = -1;
	private double itemY = -1;
	private boolean holdingItem;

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
		int buttonHeight = 20;
		int buttonGap = 4;
		int previewSize = 128;
		int gap = 12;
		int sectionGap = 16;
		int textWidth = 220;

		this.lines = this.font.split(InventoryParticles.text("editor.family_base.message"), textWidth);
		int lineHeight = this.font.lineHeight + 1;
		int textHeight = this.lines.size() * lineHeight;
		int bodyHeight = Math.max(previewSize, textHeight);
		int groupWidth = previewSize + gap + textWidth;
		int left = (this.width - groupWidth) / 2;
		int top = (this.height - bodyHeight - sectionGap - buttonHeight * 2 - buttonGap) / 2;

		this.previewSize = previewSize;
		this.previewX = left;
		this.previewY = top + (bodyHeight - previewSize) / 2;
		this.textX = left + previewSize + gap;
		this.textY = top + (bodyHeight - textHeight) / 2;

		int buttonY = top + bodyHeight + sectionGap;
		int buttonWidth = (groupWidth - buttonGap) / 2;
		this.baseButton = this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family_base.base"), (button) -> this.useAsBase())
				.bounds(left, buttonY, buttonWidth, buttonHeight)
				.build());
		this.addRenderableWidget(Button.builder(InventoryParticles.text("editor.family_base.scratch"), (button) -> this.startFromScratch())
				.bounds(left + buttonWidth + buttonGap, buttonY, groupWidth - buttonWidth - buttonGap, buttonHeight)
				.build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose())
				.bounds(left, buttonY + buttonHeight + buttonGap, groupWidth, buttonHeight)
				.build());

		if (!this.isPreviewHovered((int) this.itemX, (int) this.itemY)) {
			this.resetItemPosition();
		}

		this.addReturnToGameButton();
	}

	private void resetItemPosition() {
		this.itemX = this.previewX + this.previewSize / 2.0D;
		this.itemY = this.previewY + this.previewSize / 2.0D;
		this.holdingItem = false;
	}

	private boolean isPreviewHovered(int mouseX, int mouseY) {
		return mouseX >= this.previewX && mouseX <= this.previewX + this.previewSize && mouseY >= this.previewY && mouseY <= this.previewY + this.previewSize;
	}

	private boolean isItemHovered(int mouseX, int mouseY) {
		return Math.abs(mouseX - this.itemX) <= 8 && Math.abs(mouseY - this.itemY) <= 8;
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
		if (!this.isPreviewHovered(mouseX, mouseY) || !this.holdingItem && !this.isItemHovered(mouseX, mouseY)) {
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

		boolean single = button == InputConstants.MOUSE_BUTTON_MIDDLE;
		if (button == InputConstants.MOUSE_BUTTON_RIGHT || single) {
			ItemStack stack = ItemStackUtils.create(this.item);
			for (EditorParticlesRenderer renderer : this.renderers) {
				renderer.spawn(this.itemX, this.itemY, stack, single);
			}
			return true;
		}

		return false;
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

		int titleOffset = 20;
		context.centeredText(this.font, this.title, this.width / 2, this.previewY - titleOffset, -1);

		int lineY = this.textY;
		for (FormattedCharSequence line : this.lines) {
			context.text(this.font, line, this.textX, lineY, -1);
			lineY += this.font.lineHeight + 1;
		}

		this.renderPreview(context, mouseX, mouseY);
	}

	private void renderPreview(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		int border = 2;
		int itemHalf = 8;
		if (this.holdingItem) {
			this.itemX = Mth.clamp(mouseX, this.previewX + border, this.previewX + this.previewSize - border);
			this.itemY = Mth.clamp(mouseY, this.previewY + border, this.previewY + this.previewSize - border);
		}
		double centerX = this.itemX;
		double centerY = this.itemY;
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
