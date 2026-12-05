package net.lopymine.ip.editor.preview;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import lombok.Getter;
import net.lopymine.ip.editor.EditorStyle;
import net.minecraft.util.Mth;
@Getter
public class PreviewHandle {

	private int areaX;
	private int areaY;
	private int areaWidth;
	private int areaHeight;
	private double x = -1;
	private double y = -1;
	private boolean holding;

	public void setArea(int x, int y, int width, int height) {
		this.areaX = x;
		this.areaY = y;
		this.areaWidth = width;
		this.areaHeight = height;
		if (!this.isAreaHovered((int) this.x, (int) this.y)) {
			this.reset();
		}
	}

	public void reset() {
		this.x = this.areaX + this.areaWidth / 2.0D;
		this.y = this.areaY + this.areaHeight / 2.0D;
		this.holding = false;
	}

	public boolean isAreaHovered(int mouseX, int mouseY) {
		return mouseX >= this.areaX && mouseX <= this.areaX + this.areaWidth && mouseY >= this.areaY && mouseY <= this.areaY + this.areaHeight;
	}

	public boolean isItemHovered(int mouseX, int mouseY) {
		int itemHalf = 8;
		return Math.abs(mouseX - this.x) <= itemHalf && Math.abs(mouseY - this.y) <= itemHalf;
	}

	public void update(int mouseX, int mouseY) {
		if (!this.holding) {
			return;
		}
		int border = EditorStyle.PANEL_BORDER;
		this.x = Mth.clamp(mouseX, this.areaX + border, this.areaX + this.areaWidth - border);
		this.y = Mth.clamp(mouseY, this.areaY + border, this.areaY + this.areaHeight - border);
	}

	public boolean mouseClicked(int mouseX, int mouseY, int button, BooleanConsumer spawn) {
		if (!this.isAreaHovered(mouseX, mouseY) || !this.holding && !this.isItemHovered(mouseX, mouseY)) {
			return false;
		}

		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			if (this.holding) {
				this.x = mouseX;
				this.y = mouseY;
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
