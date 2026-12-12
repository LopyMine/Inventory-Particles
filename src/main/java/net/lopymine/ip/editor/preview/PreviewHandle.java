package net.lopymine.ip.editor.preview;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import lombok.Getter;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.utils.TickUtils;
import net.lopymine.mossylib.extension.DrawContextExtension;
import net.minecraft.client.gui.*;

@Getter
public class PreviewHandle {

	private static final double MIN_ZOOM = 1.0D;
	private static final double MAX_ZOOM = 8.0D;

	private int areaX;
	private int areaY;
	private int areaWidth;
	private int areaHeight;
	private double x = -1;
	private double y = -1;
	private boolean holding;

	private double zoom = MIN_ZOOM;
	private double targetZoom = MIN_ZOOM;
	private double focusX;
	private double focusY;
	private double anchorX;
	private double anchorY;
	private boolean panning;

	public void setArea(int x, int y, int width, int height) {
		this.areaX = x;
		this.areaY = y;
		this.areaWidth = width;
		this.areaHeight = height;
		if (!this.isAreaHovered((int) this.x, (int) this.y)) {
			this.reset();
		}
		this.clampFocus();
	}

	public void reset() {
		this.x = this.getCenterX();
		this.y = this.getCenterY();
		this.holding = false;
		this.zoom = MIN_ZOOM;
		this.targetZoom = MIN_ZOOM;
		this.focusX = this.getCenterX();
		this.focusY = this.getCenterY();
	}

	private double getCenterX() {
		return this.areaX + this.areaWidth / 2.0D;
	}

	private double getCenterY() {
		return this.areaY + this.areaHeight / 2.0D;
	}

	public double toWorldX(double screenX) {
		return this.focusX + (screenX - this.getCenterX()) / this.zoom;
	}

	public double toWorldY(double screenY) {
		return this.focusY + (screenY - this.getCenterY()) / this.zoom;
	}

	public boolean isZoomed() {
		return this.zoom > MIN_ZOOM + 0.001D || this.targetZoom > MIN_ZOOM;
	}

	public boolean isAreaHovered(int mouseX, int mouseY) {
		return mouseX >= this.areaX && mouseX <= this.areaX + this.areaWidth && mouseY >= this.areaY && mouseY <= this.areaY + this.areaHeight;
	}

	public boolean isItemHovered(int mouseX, int mouseY) {
		int itemHalf = 8;
		return Math.abs(this.toWorldX(mouseX) - this.x) <= itemHalf && Math.abs(this.toWorldY(mouseY) - this.y) <= itemHalf;
	}

	public void update(int mouseX, int mouseY) {
		this.tickZoom();
		if (!this.holding) {
			return;
		}
		int border = EditorStyle.PANEL_BORDER;
		this.x = Math.max(this.areaX + border, Math.min(this.areaX + this.areaWidth - border, this.toWorldX(mouseX)));
		this.y = Math.max(this.areaY + border, Math.min(this.areaY + this.areaHeight - border, this.toWorldY(mouseY)));
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (amount == 0.0D || !this.isAreaHovered((int) mouseX, (int) mouseY)) {
			return false;
		}
		double zoomStep = 1.25D;
		this.targetZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, this.targetZoom * Math.pow(zoomStep, amount)));
		this.anchorX = mouseX;
		this.anchorY = mouseY;
		return true;
	}

	public boolean mouseDragged(double mouseX, double mouseY, double deltaX, double deltaY) {
		if (!this.panning) {
			return false;
		}
		this.focusX -= deltaX / this.zoom;
		this.focusY -= deltaY / this.zoom;
		this.clampFocus();
		return true;
	}

	public void mouseReleased() {
		this.panning = false;
	}

	private void tickZoom() {
		if (this.zoom == this.targetZoom) {
			return;
		}
		double seconds = Math.min(TickUtils.getRealtimeDeltaTicks() / 20.0D, 0.1D);
		double sharpness = 14.0D;
		double worldX = this.toWorldX(this.anchorX);
		double worldY = this.toWorldY(this.anchorY);

		this.zoom += (this.targetZoom - this.zoom) * (1.0D - Math.exp(-sharpness * seconds));
		if (Math.abs(this.zoom - this.targetZoom) < 0.002D) {
			this.zoom = this.targetZoom;
		}

		this.focusX = worldX - (this.anchorX - this.getCenterX()) / this.zoom;
		this.focusY = worldY - (this.anchorY - this.getCenterY()) / this.zoom;
		this.clampFocus();
	}

	private void clampFocus() {
		double halfWidth = this.areaWidth / 2.0D / this.zoom;
		double halfHeight = this.areaHeight / 2.0D / this.zoom;
		this.focusX = Math.max(this.areaX + halfWidth, Math.min(this.areaX + this.areaWidth - halfWidth, this.focusX));
		this.focusY = Math.max(this.areaY + halfHeight, Math.min(this.areaY + this.areaHeight - halfHeight, this.focusY));
	}

	public void push(GuiGraphicsExtractor context) {
		DrawContextExtension.push(context);
		DrawContextExtension.translate(context, (float) this.getCenterX(), (float) this.getCenterY(), 0.0F);
		DrawContextExtension.scale(context, (float) this.zoom, (float) this.zoom, 1.0F);
		DrawContextExtension.translate(context, (float) -this.focusX, (float) -this.focusY, 0.0F);
	}

	public void pop(GuiGraphicsExtractor context) {
		DrawContextExtension.pop(context);
	}

	public void renderZoomLabel(GuiGraphicsExtractor context, Font font) {
		if (this.zoom <= MIN_ZOOM + 0.01D) {
			return;
		}
		int alpha = (int) (Math.min(1.0D, (this.zoom - MIN_ZOOM) * 4.0D) * 255.0D);
		int padding = 5;
		String text = "x%.1f".formatted(this.zoom);
		context.text(font, text, this.areaX + this.areaWidth - padding - font.width(text), this.areaY + this.areaHeight - padding - font.lineHeight, (alpha << 24) | (EditorStyle.SECONDARY_TEXT_COLOR & 0xFFFFFF));
	}

	public boolean mouseClicked(int mouseX, int mouseY, int button, BooleanConsumer spawn) {
		if (!this.isAreaHovered(mouseX, mouseY)) {
			return false;
		}

		if (button == InputConstants.MOUSE_BUTTON_LEFT && !this.holding && this.isZoomed() && !this.isItemHovered(mouseX, mouseY)) {
			this.panning = true;
			return true;
		}

		if (!this.holding && !this.isItemHovered(mouseX, mouseY)) {
			return false;
		}

		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			if (this.holding) {
				this.x = this.toWorldX(mouseX);
				this.y = this.toWorldY(mouseY);
			}
			this.holding = !this.holding;
			return true;
		}

		if (button == InputConstants.MOUSE_BUTTON_RIGHT || button == InputConstants.MOUSE_BUTTON_MIDDLE) {
			spawn.accept(button == InputConstants.MOUSE_BUTTON_MIDDLE);
			return true;
		}

		return false;
	}
}
