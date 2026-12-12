package net.lopymine.ip.editor.screen;

import java.util.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.particle.*;
import net.lopymine.ip.editor.EditorItems;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.preview.EditorParticlesRenderer;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.ip.yacl.screen.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class HoldersPreviewWidget extends ClippedPanelWidget {

	private static final int CELL_SIZE = 32;

	private final EditorParticlesRenderer renderer = new EditorParticlesRenderer();
	private final List<PreviewItem> previewItems = new ArrayList<>();

	@Nullable
	private ParticleConfig config;
	@Nullable
	private PreviewItem hoveredItem;
	private String query = "";

	public HoldersPreviewWidget(int x, int y, int width, int height) {
		super(x, y, width, height);
	}

	public void setQuery(String query) {
		this.query = query.trim().toLowerCase(Locale.ROOT);
		this.setConfig(this.config);
	}

	public void setConfig(@Nullable ParticleConfig config) {
		this.config = config;
		this.previewItems.clear();
		this.resetClip();
		this.hoveredItem = null;
		this.renderer.setSource(null, List.of());

		if (config == null) {
			return;
		}

		List<ParticleHolder> holders = new ArrayList<>();
		for (ParticleHolder holder : config.getHolders()) {
			if (this.matches(holder)) {
				holders.add(holder);
			}
		}
		holders.sort(Comparator.comparing(ParticleHolder::getName));

		int columns = Math.max(1, (this.getWidth() - 8) / CELL_SIZE);
		for (int i = 0; i < holders.size(); i++) {
			ParticleHolder holder = holders.get(i);
			int x = 4 + i % columns * CELL_SIZE;
			int y = 4 + i / columns * CELL_SIZE;
			this.previewItems.add(new PreviewItem(holder, x, y));
		}
	}

	private boolean matches(ParticleHolder holder) {
		if (this.query.isEmpty()) {
			return true;
		}
		String target = holder.getItemOrTag().map((cachedItem) -> cachedItem.getId().toString(), (tag) -> "#" + tag);
		ItemStack stack = EditorItems.getHolderDisplayStack(holder);
		return target.toLowerCase(Locale.ROOT).contains(this.query)
				|| holder.getName().toLowerCase(Locale.ROOT).contains(this.query)
				|| !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(this.query);
	}

	//? if >=26.4 {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		float deltaTicks = WidgetUtils.getDeltaTicks();
	//?} else {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
	*///?}
		//? if >=26.4 {
		super.extractWidgetRenderState(context);
		//?} else {
		/*super.extractWidgetRenderState(context, mouseX, mouseY, deltaTicks);
		*///?}

		context.enableScissor(this.getX() + 2, this.getY() + 2, this.getX() + this.getWidth() - 2, this.getY() + this.getHeight() - 2);

		PreviewItem hovered = null;
		for (PreviewItem previewItem : this.previewItems) {
			int x = (int) previewItem.screenX(this) - 8;
			int y = (int) previewItem.screenY(this) - 8;
			if (y + 16 < this.getY() || y > this.getY() + this.getHeight()) {
				continue;
			}

			if (previewItem.stack().isEmpty()) {
				EditorItems.renderUnknown(context, x, y);
			} else {
				context.item(previewItem.stack(), x, y);
			}

			if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
				hovered = previewItem;
			}
		}

		if (hovered != this.hoveredItem) {
			this.hoveredItem = hovered;
			this.renderer.setSource(this.config, hovered == null ? List.of() : List.of(hovered.holder()));
		}

		if (this.hoveredItem != null) {
			this.renderer.advance(this.hoveredItem.screenX(this), this.hoveredItem.screenY(this), this.hoveredItem.stack());
		}

		this.renderer.render(context);
		context.disableScissor();

		if (this.previewItems.isEmpty()) {
			Component hint = InventoryParticles.text(this.config == null ? "editor.selection.select_hint" : "editor.selection.no_items");
			EditorStyle.drawCenteredLines(context, Minecraft.getInstance().font, hint, this.getX() + this.getWidth() / 2, this.getY() + this.getHeight() / 2, this.getWidth() - SelectionGridWidget.PADDING * 4, EditorStyle.SECONDARY_TEXT_COLOR);
		}

		if (this.hoveredItem != null && this.hoveredItem.stack().isEmpty()) {
			CursorTooltipPositioner.render(context, EditorItems.getUnknownTooltip(this.hoveredItem.holder().getItemOrTag()), mouseX, mouseY);
		}
	}

	@Override
	public int getMaxHeight() {
		int max = 0;
		for (PreviewItem previewItem : this.previewItems) {
			max = Math.max(max, previewItem.y() + CELL_SIZE);
		}
		return max;
	}

	@Override
	public int getMaxWidth() {
		return this.getWidth();
	}

	private record PreviewItem(ParticleHolder holder, int x, int y) {

		private ItemStack stack() {
			return EditorItems.getHolderDisplayStack(this.holder);
		}

		private double screenX(HoldersPreviewWidget panel) {
			return panel.getX() + 2 + panel.getClipX() + this.x + 8;
		}

		private double screenY(HoldersPreviewWidget panel) {
			return panel.getY() + 2 + panel.getClipY() + this.y + 8;
		}
	}
}
