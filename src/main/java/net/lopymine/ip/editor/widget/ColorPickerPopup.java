package net.lopymine.ip.editor.widget;

import java.awt.Color;
import java.util.Locale;
import java.util.function.Consumer;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.field.FieldRowWidget;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class ColorPickerPopup {

	private static final int PADDING = 5;
	private static final int FIELD_SIZE = 86;
	private static final int BAR_WIDTH = 10;
	private static final int GAP = 5;
	private static final int FOOTER_HEIGHT = 14;

	private final int initialColor;
	private final Consumer<String> onChange;

	private int x;
	private int y;
	private float hue;
	private float saturation;
	private float brightness;
	private int alpha;
	@Nullable
	private Part dragging;

	public ColorPickerPopup(int anchorX, int anchorY, int screenWidth, int screenHeight, int color, Consumer<String> onChange) {
		this.initialColor = color;
		this.onChange = onChange;
		this.alpha = color >>> 24;
		float[] hsb = toHsb(color);
		this.hue = hsb[0];
		this.saturation = hsb[1];
		this.brightness = hsb[2];

		int margin = 4;
		this.x = Math.max(margin, Math.min(screenWidth - getWidth() - margin, anchorX));
		this.y = anchorY + getHeight() + margin > screenHeight ? anchorY - getHeight() - FieldRowWidget.ROW_HEIGHT : anchorY;
		this.y = Math.max(margin, Math.min(screenHeight - getHeight() - margin, this.y));
	}

	public static int getWidth() {
		return PADDING * 2 + FIELD_SIZE + (GAP + BAR_WIDTH) * 2;
	}

	public static int getHeight() {
		return PADDING * 2 + FIELD_SIZE + GAP + FOOTER_HEIGHT;
	}

	public boolean isMouseOver(double mouseX, double mouseY) {
		return mouseX >= this.x && mouseX < this.x + getWidth() && mouseY >= this.y && mouseY < this.y + getHeight();
	}

	public boolean mouseClicked(double mouseX, double mouseY) {
		this.dragging = this.getPart(mouseX, mouseY);
		if (this.dragging == null) {
			return false;
		}
		this.update(mouseX, mouseY);
		return true;
	}

	public boolean mouseDragged(double mouseX, double mouseY) {
		if (this.dragging == null) {
			return false;
		}
		this.update(mouseX, mouseY);
		return true;
	}

	public void mouseReleased() {
		this.dragging = null;
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		Part part = this.getPart(mouseX, mouseY);
		if (part == null) {
			return this.isMouseOver(mouseX, mouseY);
		}
		float step = (float) amount * 0.02F;
		switch (part) {
			case FIELD -> this.brightness = clamp(this.brightness + step);
			case HUE -> this.hue = (this.hue - step + 1.0F) % 1.0F;
			case ALPHA -> this.alpha = Math.round(clamp(this.alpha / 255.0F + step) * 255.0F);
		}
		this.onChange.accept(this.getText());
		return true;
	}

	@Nullable
	private Part getPart(double mouseX, double mouseY) {
		int top = this.y + PADDING;
		if (mouseY < top || mouseY >= top + FIELD_SIZE) {
			return null;
		}
		int fieldX = this.x + PADDING;
		if (mouseX >= fieldX && mouseX < fieldX + FIELD_SIZE) {
			return Part.FIELD;
		}
		int hueX = fieldX + FIELD_SIZE + GAP;
		if (mouseX >= hueX && mouseX < hueX + BAR_WIDTH) {
			return Part.HUE;
		}
		int alphaX = hueX + BAR_WIDTH + GAP;
		if (mouseX >= alphaX && mouseX < alphaX + BAR_WIDTH) {
			return Part.ALPHA;
		}
		return null;
	}

	private void update(double mouseX, double mouseY) {
		if (this.dragging == null) {
			return;
		}
		int top = this.y + PADDING;
		int fieldX = this.x + PADDING;
		float vertical = clamp((float) (mouseY - top) / (FIELD_SIZE - 1));
		switch (this.dragging) {
			case FIELD -> {
				this.saturation = clamp((float) (mouseX - fieldX) / (FIELD_SIZE - 1));
				this.brightness = 1.0F - vertical;
			}
			case HUE -> this.hue = Math.min(vertical, 0.9999F);
			case ALPHA -> this.alpha = Math.round((1.0F - vertical) * 255.0F);
		}
		this.onChange.accept(this.getText());
	}

	public String getText() {
		int rgb = this.getColor() & 0xFFFFFF;
		if (this.alpha >= 255) {
			return "#%06x".formatted(rgb).toLowerCase(Locale.ROOT);
		}
		return "#%02x%06x".formatted(this.alpha, rgb).toLowerCase(Locale.ROOT);
	}

	private int getColor() {
		return (this.alpha << 24) | (fromHsb(this.hue, this.saturation, this.brightness) & 0xFFFFFF);
	}

	public void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		int width = getWidth();
		int height = getHeight();
		int shadowOffset = 3;
		context.fill(this.x + shadowOffset, this.y + shadowOffset, this.x + width + shadowOffset, this.y + height + shadowOffset, 0x70000000);
		BackgroundRenderer.drawTransparencyBackground(context, this.x, this.y, width, height, true);
		context.fill(this.x + 2, this.y + 2, this.x + width - 2, this.y + height - 2, 0xF0101010);

		int top = this.y + PADDING;
		int fieldX = this.x + PADDING;
		int hueX = fieldX + FIELD_SIZE + GAP;
		int alphaX = hueX + BAR_WIDTH + GAP;

		this.renderField(context, fieldX, top);
		this.renderHue(context, hueX, top);
		this.renderAlpha(context, alphaX, top);

		int footerY = top + FIELD_SIZE + GAP;
		int swatchWidth = 20;
		renderChecker(context, fieldX, footerY, swatchWidth * 2, FOOTER_HEIGHT);
		context.fill(fieldX, footerY, fieldX + swatchWidth, footerY + FOOTER_HEIGHT, this.initialColor);
		context.fill(fieldX + swatchWidth, footerY, fieldX + swatchWidth * 2, footerY + FOOTER_HEIGHT, this.getColor());
		outline(context, fieldX - 1, footerY - 1, swatchWidth * 2 + 2, FOOTER_HEIGHT + 2, 0xFF000000);

		Font font = Minecraft.getInstance().font;
		Component text = Component.literal(this.getText().toUpperCase(Locale.ROOT));
		int textX = fieldX + swatchWidth * 2 + GAP;
		context.text(font, text, textX, footerY + (FOOTER_HEIGHT - font.lineHeight) / 2 + 1, EditorStyle.TEXT_COLOR);
	}

	private void renderField(GuiGraphicsExtractor context, int left, int top) {
		for (int i = 0; i < FIELD_SIZE; i++) {
			float saturation = i / (float) (FIELD_SIZE - 1);
			int color = 0xFF000000 | fromHsb(this.hue, saturation, 1.0F);
			context.fillGradient(left + i, top, left + i + 1, top + FIELD_SIZE, color, 0xFF000000);
		}
		outline(context, left - 1, top - 1, FIELD_SIZE + 2, FIELD_SIZE + 2, 0xFF000000);

		int cursorX = left + Math.round(this.saturation * (FIELD_SIZE - 1));
		int cursorY = top + Math.round((1.0F - this.brightness) * (FIELD_SIZE - 1));
		int cursorSize = 2;
		outline(context, cursorX - cursorSize - 1, cursorY - cursorSize - 1, cursorSize * 2 + 3, cursorSize * 2 + 3, 0xFF000000);
		outline(context, cursorX - cursorSize, cursorY - cursorSize, cursorSize * 2 + 1, cursorSize * 2 + 1, 0xFFFFFFFF);
	}

	private void renderHue(GuiGraphicsExtractor context, int left, int top) {
		int segments = 6;
		for (int i = 0; i < segments; i++) {
			int from = top + FIELD_SIZE * i / segments;
			int to = top + FIELD_SIZE * (i + 1) / segments;
			int fromColor = 0xFF000000 | fromHsb(i / (float) segments, 1.0F, 1.0F);
			int toColor = 0xFF000000 | fromHsb((i + 1) / (float) segments, 1.0F, 1.0F);
			context.fillGradient(left, from, left + BAR_WIDTH, to, fromColor, toColor);
		}
		outline(context, left - 1, top - 1, BAR_WIDTH + 2, FIELD_SIZE + 2, 0xFF000000);
		renderBarCursor(context, left, top + Math.round(this.hue * (FIELD_SIZE - 1)));
	}

	private void renderAlpha(GuiGraphicsExtractor context, int left, int top) {
		renderChecker(context, left, top, BAR_WIDTH, FIELD_SIZE);
		int color = this.getColor() & 0xFFFFFF;
		context.fillGradient(left, top, left + BAR_WIDTH, top + FIELD_SIZE, 0xFF000000 | color, color);
		outline(context, left - 1, top - 1, BAR_WIDTH + 2, FIELD_SIZE + 2, 0xFF000000);
		renderBarCursor(context, left, top + Math.round((1.0F - this.alpha / 255.0F) * (FIELD_SIZE - 1)));
	}

	private static void renderBarCursor(GuiGraphicsExtractor context, int left, int y) {
		outline(context, left - 2, y - 2, BAR_WIDTH + 4, 5, 0xFF000000);
		outline(context, left - 1, y - 1, BAR_WIDTH + 2, 3, 0xFFFFFFFF);
	}

	private static void renderChecker(GuiGraphicsExtractor context, int left, int top, int width, int height) {
		int cell = 4;
		for (int cellY = 0; cellY < height; cellY += cell) {
			for (int cellX = 0; cellX < width; cellX += cell) {
				boolean light = (cellX / cell + cellY / cell) % 2 == 0;
				context.fill(left + cellX, top + cellY, left + Math.min(width, cellX + cell), top + Math.min(height, cellY + cell), light ? 0xFFBFBFBF : 0xFF7F7F7F);
			}
		}
	}

	private static void outline(GuiGraphicsExtractor context, int x, int y, int width, int height, int color) {
		context.fill(x, y, x + width, y + 1, color);
		context.fill(x, y + height - 1, x + width, y + height, color);
		context.fill(x, y + 1, x + 1, y + height - 1, color);
		context.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
	}

	private static float clamp(float value) {
		return Math.max(0.0F, Math.min(1.0F, value));
	}

	private static float[] toHsb(int color) {
		return Color.RGBtoHSB((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, null);
	}

	private static int fromHsb(float hue, float saturation, float brightness) {
		return Color.HSBtoRGB(hue, saturation, brightness);
	}

	private enum Part {
		FIELD,
		HUE,
		ALPHA
	}
}
