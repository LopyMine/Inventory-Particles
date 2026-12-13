package net.lopymine.ip.editor.family;

import com.mojang.blaze3d.platform.InputConstants;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.utils.TickUtils;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.client.gui.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class AreaTextureView {

	private static final double MIN_ZOOM = 1.0D;
	private static final double MAX_ZOOM = 8.0D;

	private int viewX;
	private int viewY;
	private int viewWidth;
	private int viewHeight;

	private double zoom = MIN_ZOOM;
	private double targetZoom = MIN_ZOOM;
	private double focusX;
	private double focusY;
	private double anchorX;
	private double anchorY;
	private boolean panning;
	private boolean focusInitialized;

	public void reset() {
		this.zoom = MIN_ZOOM;
		this.targetZoom = MIN_ZOOM;
		this.panning = false;
		this.focusInitialized = false;
	}

	public void hide() {
		this.viewWidth = 0;
		this.viewHeight = 0;
		this.panning = false;
	}

	private void setViewport(int x, int y, int width, int height) {
		boolean changed = this.viewX != x || this.viewY != y || this.viewWidth != width || this.viewHeight != height;
		this.viewX = x;
		this.viewY = y;
		this.viewWidth = width;
		this.viewHeight = height;
		if (!this.focusInitialized || changed && this.zoom <= MIN_ZOOM) {
			this.focusX = x + width / 2.0D;
			this.focusY = y + height / 2.0D;
			this.focusInitialized = true;
		}
		this.clampFocus();
	}

	public boolean isHovered(double mouseX, double mouseY) {
		return mouseX >= this.viewX && mouseX < this.viewX + this.viewWidth && mouseY >= this.viewY && mouseY < this.viewY + this.viewHeight;
	}

	private boolean isZoomed() {
		return this.zoom > MIN_ZOOM + 0.001D || this.targetZoom > MIN_ZOOM;
	}

	private double getCenterX() {
		return this.viewX + this.viewWidth / 2.0D;
	}

	private double getCenterY() {
		return this.viewY + this.viewHeight / 2.0D;
	}

	private double toScreenX(double x) {
		return this.getCenterX() + (x - this.focusX) * this.zoom;
	}

	private double toScreenY(double y) {
		return this.getCenterY() + (y - this.focusY) * this.zoom;
	}

	private double toBaseX(double screenX) {
		return this.focusX + (screenX - this.getCenterX()) / this.zoom;
	}

	private double toBaseY(double screenY) {
		return this.focusY + (screenY - this.getCenterY()) / this.zoom;
	}

	private void clampFocus() {
		double halfWidth = this.viewWidth / 2.0D / this.zoom;
		double halfHeight = this.viewHeight / 2.0D / this.zoom;
		this.focusX = Math.max(this.viewX + halfWidth, Math.min(this.viewX + this.viewWidth - halfWidth, this.focusX));
		this.focusY = Math.max(this.viewY + halfHeight, Math.min(this.viewY + this.viewHeight - halfHeight, this.focusY));
	}

	private void tickZoom() {
		if (this.zoom == this.targetZoom) {
			return;
		}
		double seconds = Math.min(TickUtils.getRealtimeDeltaTicks() / 20.0D, 0.1D);
		double sharpness = 14.0D;
		double baseX = this.toBaseX(this.anchorX);
		double baseY = this.toBaseY(this.anchorY);

		this.zoom += (this.targetZoom - this.zoom) * (1.0D - Math.exp(-sharpness * seconds));
		if (Math.abs(this.zoom - this.targetZoom) < 0.002D) {
			this.zoom = this.targetZoom;
		}

		this.focusX = baseX - (this.anchorX - this.getCenterX()) / this.zoom;
		this.focusY = baseY - (this.anchorY - this.getCenterY()) / this.zoom;
		this.clampFocus();
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (amount == 0.0D || !this.isHovered(mouseX, mouseY)) {
			return false;
		}
		double zoomStep = 1.25D;
		this.targetZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, this.targetZoom * Math.pow(zoomStep, amount)));
		this.anchorX = mouseX;
		this.anchorY = mouseY;
		return true;
	}

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT || !this.isZoomed() || !this.isHovered(mouseX, mouseY)) {
			return false;
		}
		this.panning = true;
		return true;
	}

	public boolean mouseDragged(double deltaX, double deltaY) {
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

	public void render(GuiGraphicsExtractor context, Font font, Identifier texture, int imageSize, int pixelScale, @Nullable boolean[] mask, int x, int y, int width, int height) {
		int available = Math.min(width, height);
		if (imageSize <= 0 || available <= 0) {
			this.hide();
			return;
		}
		this.setViewport(x, y, width, height);
		this.tickZoom();

		int size = available >= imageSize ? available / imageSize * imageSize : available;
		double left = x + (width - size) / 2;
		double upper = y + (height - size) / 2;
		double pixelSize = (double) size / imageSize;

		context.enableScissor(x, y, x + width, y + height);
		int textureLeft = (int) Math.round(this.toScreenX(left));
		int textureUpper = (int) Math.round(this.toScreenY(upper));
		int textureRight = (int) Math.round(this.toScreenX(left + size));
		int textureLower = (int) Math.round(this.toScreenY(upper + size));
		int drawWidth = textureRight - textureLeft;
		int drawHeight = textureLower - textureUpper;
		DrawUtils.drawTexture(context, texture, textureLeft, textureUpper, 0, 0, drawWidth, drawHeight, drawWidth, drawHeight);

		if (mask != null) {
			double cellSize = pixelSize * pixelScale;
			int markerSize = Math.max(1, (int) Math.round(cellSize * this.zoom / 4.0D));
			for (int cellY = 0; cellY < imageSize; cellY += pixelScale) {
				for (int cellX = 0; cellX < imageSize; cellX += pixelScale) {
					if (!isCellUsed(mask, imageSize, pixelScale, cellX, cellY)) {
						continue;
					}
					double centerX = this.toScreenX(left + cellX * pixelSize + cellSize / 2.0D);
					double centerY = this.toScreenY(upper + cellY * pixelSize + cellSize / 2.0D);
					int markerLeft = (int) Math.round(centerX - markerSize / 2.0D);
					int markerUpper = (int) Math.round(centerY - markerSize / 2.0D);
					EditorStyle.fillInverted(context, markerLeft, markerUpper, markerLeft + markerSize, markerUpper + markerSize);
				}
			}
		}
		context.disableScissor();

		this.renderZoomLabel(context, font);
	}

	private static boolean isCellUsed(boolean[] mask, int imageSize, int pixelScale, int cellX, int cellY) {
		for (int y = cellY; y < Math.min(imageSize, cellY + pixelScale); y++) {
			for (int x = cellX; x < Math.min(imageSize, cellX + pixelScale); x++) {
				if (mask[y * imageSize + x]) {
					return true;
				}
			}
		}
		return false;
	}

	private void renderZoomLabel(GuiGraphicsExtractor context, Font font) {
		if (this.zoom <= MIN_ZOOM + 0.01D) {
			return;
		}
		int alpha = (int) (Math.min(1.0D, (this.zoom - MIN_ZOOM) * 4.0D) * 255.0D);
		int padding = 2;
		String text = "x%.1f".formatted(this.zoom);
		context.text(font, text, this.viewX + this.viewWidth - padding - font.width(text), this.viewY + this.viewHeight - padding - font.lineHeight, (alpha << 24) | (EditorStyle.SECONDARY_TEXT_COLOR & 0xFFFFFF));
	}
}
