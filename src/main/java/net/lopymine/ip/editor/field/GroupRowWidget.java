package net.lopymine.ip.editor.field;

import java.util.*;
import java.util.function.BiConsumer;
import lombok.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.config.particle.ParticleHolder;
import net.lopymine.ip.editor.EditorItems;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.nbt.EditorSamples;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.ip.renderer.OptimizedDrawer;
import net.lopymine.ip.utils.WidgetUtils;
import net.lopymine.mossylib.extension.DrawContextExtension;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

@Getter
public class GroupRowWidget extends FieldRowWidget {

	private static final int CHEVRON_WIDTH = 10;
	private final String key;
	@Setter
	private boolean expanded;

	@Nullable
	@Setter
	private RowIcon icon;

	@Nullable
	@Setter
	private ParticleHolder samplesHolder;

	@Setter
	private Runnable expandAction = () -> { };

	@Nullable
	@Setter
	private Reorder reorder;

	@Nullable
	@Setter
	private FieldClipboard.Handler clipboard;

	public GroupRowWidget(int indent, @Nullable GroupRowWidget group, Component label, String key, boolean expanded) {
		super(indent, group, label);
		this.key = key;
		this.expanded = expanded;
	}

	public void addPermanentAction(@Nullable FieldAction action) {
		this.addAction(action, true);
	}

	@Override
	protected int getLabelWidth() {
		return super.getLabelWidth() + CHEVRON_WIDTH;
	}

	@Override
	protected void layoutWidgets(int x, int y, int width) {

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
		this.extractRowHighlight(context, mouseX, mouseY);
		this.extractDepthLines(context);

		int color = getDepthColor(this.indent);
		extractChevron(context, this.getContentX(), this.getY() + 7, this.expanded, color);
		context.text(Minecraft.getInstance().font, this.label, this.getContentX() + CHEVRON_WIDTH, this.getY() + 6, this.getTextColor());

		if (this.icon != null) {
			this.icon.render(context, this.getContentX() + this.getLabelWidth() + 4, this.getY() + 2);
		}
		this.extractSamples(context, mouseX, mouseY);

		this.extractSubWidgets(context, mouseX, mouseY, deltaTicks);
	}

	private List<ItemStack> getSamples() {
		return this.samplesHolder == null ? List.of() : EditorSamples.getAll(this.samplesHolder);
	}

	private int getIconX() {
		return this.getContentX() + this.getLabelWidth() + 4;
	}

	private SamplesLayout getSamplesLayout(Font font, int count) {
		int sampleSize = 18;
		int arrowWidth = 9;
		int start = this.getIconX() + (this.icon == null ? 0 : 20);
		int left = start + font.width("[") + 2;
		int available = this.getContentRight() - left - font.width("]") - 2;
		if (count * sampleSize <= available) {
			return new SamplesLayout(start, left, left, left + count * sampleSize, left + count * sampleSize, 0, count, false);
		}

		int visible = Math.max(1, (available - arrowWidth * 2) / sampleSize);
		int offset = Math.max(0, Math.min(Math.max(0, count - visible), this.samplesHolder == null ? 0 : EditorSamples.getOffset(this.samplesHolder)));
		int right = left + arrowWidth + visible * sampleSize;
		return new SamplesLayout(start, left, left + arrowWidth, right, right + arrowWidth, offset, visible, true);
	}

	private boolean isRowSlotHovered(double mouseY) {
		return mouseY >= this.getY() + 1 && mouseY < this.getY() + 19;
	}

	private static boolean isArrowHovered(int x, double mouseX) {
		int arrowWidth = 9;
		return mouseX >= x && mouseX < x + arrowWidth;
	}

	private void extractSamples(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		List<ItemStack> samples = this.getSamples();
		if (samples.isEmpty() || this.samplesHolder == null) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		SamplesLayout layout = this.getSamplesLayout(font, samples.size());
		int textY = this.getY() + 6;
		context.text(font, Component.literal("["), layout.start(), textY, EditorStyle.DETAIL_COLOR);

		if (layout.arrows()) {
			boolean hovered = this.isRowSlotHovered(mouseY);
			this.extractArrow(context, font, "‹", layout.leftArrowX(), textY, layout.offset() > 0, hovered && isArrowHovered(layout.leftArrowX(), mouseX));
			this.extractArrow(context, font, "›", layout.rightArrowX(), textY, layout.offset() + layout.visible() < samples.size(), hovered && isArrowHovered(layout.rightArrowX(), mouseX));
		}

		ItemStack hovered = this.getSampleAt(mouseX, mouseY);
		for (int i = 0; i < layout.visible() && layout.offset() + i < samples.size(); i++) {
			ItemStack stack = samples.get(layout.offset() + i);
			int x = layout.getSampleX(i);
			int y = this.getY() + 1;
			EditorStyle.drawSlot(context, x, y, 18, EditorSamples.isActive(this.samplesHolder, stack), stack == hovered);
			context.item(stack, x + 1, y + 1);
		}

		context.text(font, Component.literal("]"), layout.endX() + 2, textY, EditorStyle.DETAIL_COLOR);
	}

	private void extractArrow(GuiGraphicsExtractor context, Font font, String arrow, int x, int y, boolean enabled, boolean hovered) {
		int arrowWidth = 9;
		int color = !enabled ? EditorStyle.DISABLED_COLOR : hovered ? EditorStyle.TEXT_COLOR : EditorStyle.INPUT_TEXT_COLOR;
		context.text(font, Component.literal(arrow), x + (arrowWidth - font.width(arrow)) / 2, y, color);
	}

	@Nullable
	private ItemStack getSampleAt(double mouseX, double mouseY) {
		List<ItemStack> samples = this.getSamples();
		if (samples.isEmpty() || !this.isRowSlotHovered(mouseY)) {
			return null;
		}

		SamplesLayout layout = this.getSamplesLayout(Minecraft.getInstance().font, samples.size());
		for (int i = 0; i < layout.visible() && layout.offset() + i < samples.size(); i++) {
			int x = layout.getSampleX(i);
			if (mouseX >= x && mouseX < x + 18) {
				return samples.get(layout.offset() + i);
			}
		}
		return null;
	}

	public boolean isInteractiveAt(double mouseX, double mouseY) {
		if (this.isSubWidgetHovered(mouseX, mouseY)) {
			return true;
		}
		List<ItemStack> samples = this.getSamples();
		if (samples.isEmpty() || this.samplesHolder == null || !this.isRowSlotHovered(mouseY)) {
			return false;
		}
		SamplesLayout layout = this.getSamplesLayout(Minecraft.getInstance().font, samples.size());
		if (layout.arrows() && (isArrowHovered(layout.leftArrowX(), mouseX) || isArrowHovered(layout.rightArrowX(), mouseX))) {
			return true;
		}
		return this.getSampleAt(mouseX, mouseY) != null;
	}

	private boolean clickSamples(double mouseX, double mouseY) {
		List<ItemStack> samples = this.getSamples();
		if (samples.isEmpty() || this.samplesHolder == null || !this.isRowSlotHovered(mouseY)) {
			return false;
		}

		SamplesLayout layout = this.getSamplesLayout(Minecraft.getInstance().font, samples.size());
		if (layout.arrows() && isArrowHovered(layout.leftArrowX(), mouseX)) {
			EditorSamples.setOffset(this.samplesHolder, Math.max(0, layout.offset() - 1));
			return true;
		}
		if (layout.arrows() && isArrowHovered(layout.rightArrowX(), mouseX)) {
			EditorSamples.setOffset(this.samplesHolder, Math.min(samples.size() - layout.visible(), layout.offset() + 1));
			return true;
		}

		ItemStack sample = this.getSampleAt(mouseX, mouseY);
		if (sample == null) {
			return false;
		}
		EditorSamples.toggle(this.samplesHolder, sample);
		return true;
	}

	@Nullable
	private ItemStack getHolderStackAt(double mouseX, double mouseY) {
		if (this.samplesHolder == null || this.icon == null || !this.isRowSlotHovered(mouseY)) {
			return null;
		}
		int x = this.getIconX();
		if (mouseX < x || mouseX >= x + 16) {
			return null;
		}
		ItemStack stack = EditorItems.getHolderDisplayStack(this.samplesHolder);
		return stack.isEmpty() ? null : stack;
	}

	@Override
	@Nullable
	public List<Component> getClippedTooltip(int mouseX, int mouseY) {
		ItemStack holderStack = this.getHolderStackAt(mouseX, mouseY);
		if (holderStack != null && this.samplesHolder != null) {
			List<Component> tooltip = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), holderStack));
			this.samplesHolder.getItemOrTag().ifRight((tag) -> tooltip.add(InventoryParticles.text("editor.items.tag", "#" + tag).withStyle(ChatFormatting.GOLD)));
			if (EditorItems.isAny(this.samplesHolder)) {
				tooltip.add(InventoryParticles.text("editor.items.any").withStyle(ChatFormatting.GOLD));
			}
			return tooltip;
		}

		ItemStack sample = this.getSampleAt(mouseX, mouseY);
		if (sample == null || this.samplesHolder == null) {
			return super.getClippedTooltip(mouseX, mouseY);
		}

		List<Component> tooltip = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), sample));
		boolean active = EditorSamples.isActive(this.samplesHolder, sample);
		tooltip.add(InventoryParticles.text(active ? "editor.sample.unuse" : "editor.sample.use").withStyle(ChatFormatting.YELLOW));
		return tooltip;
	}

	private record SamplesLayout(int start, int leftArrowX, int iconsX, int rightArrowX, int endX, int offset, int visible, boolean arrows) {

		private int getSampleX(int index) {
			return this.iconsX + index * 18;
		}
	}

	public static RowIcon itemIcon(ParticleHolder holder) {
		return (context, x, y) -> {
			ItemStack stack = EditorItems.getHolderDisplayStack(holder);
			if (!stack.isEmpty()) {
				context.item(stack, x, y);
				return;
			}
			if (!EditorItems.hasNoTarget(holder.getItemOrTag())) {
				EditorItems.renderUnknown(context, x, y);
			}
		};
	}

	public static RowIcon textureIcon(ITexture texture) {
		int iconSize = 16;
		return (context, x, y) -> {
			texture.initialize();
			DrawContextExtension.push(context);
			DrawContextExtension.translate(context, x, y, 0F);
			texture.render(context, 0, 0, iconSize, iconSize, -1);
			DrawContextExtension.pop(context);
			OptimizedDrawer.endDrawing();
		};
	}

	public interface RowIcon {

		void render(GuiGraphicsExtractor context, int x, int y);

	}

	//? if >=1.21.11 {
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
		double mouseX = event.x();
		double mouseY = event.y();
		if (super.mouseClicked(event, doubled)) {
	//?} else {
	/*@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) {
	*///?}
			return true;
		}
		if (!this.isMouseOver(mouseX, mouseY)) {
			return false;
		}

		if (this.clickSamples(mouseX, mouseY)) {
			return true;
		}

		this.toggleExpanded();
		return true;
	}

	public void toggleExpanded() {
		this.expanded = !this.expanded;
		this.expandAction.run();
	}

	public record Reorder(Object owner, int index, BiConsumer<Integer, Integer> move) {

	}
}
