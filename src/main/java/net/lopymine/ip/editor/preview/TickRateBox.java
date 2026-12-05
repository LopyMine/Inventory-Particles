package net.lopymine.ip.editor.preview;

import java.util.function.DoubleConsumer;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorStyle;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;

public class TickRateBox extends EditBox {

	public static final int WIDTH = 46;

	public TickRateBox(Font font, int x, int y, double ticksPerSecond, DoubleConsumer onChange) {
		super(font, x, y, WIDTH, EditorStyle.BUTTON_HEIGHT, InventoryParticles.text("editor.config.preview.tick_rate"));
		this.setMaxLength(5);
		this.setValue(String.valueOf((int) ticksPerSecond));
		this.setResponder((value) -> {
			double minTickRate = 0.5D;
			double maxTickRate = 200.0D;
			try {
				double parsed = Double.parseDouble(value.trim());
				if (parsed < minTickRate || parsed > maxTickRate) {
					throw new NumberFormatException(value);
				}
				this.setTextColor(EditorStyle.INPUT_TEXT_COLOR);
				onChange.accept(parsed);
			} catch (NumberFormatException e) {
				this.setTextColor(EditorStyle.INVALID_TEXT_COLOR);
			}
		});
	}

	public void renderLabel(GuiGraphicsExtractor context, Font font, int x) {
		int textOffset = 6;
		context.text(font, InventoryParticles.text("editor.config.preview.tick_rate"), x, this.getY() + textOffset, EditorStyle.TEXT_COLOR);
	}
}
