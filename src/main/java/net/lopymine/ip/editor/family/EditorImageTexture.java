package net.lopymine.ip.editor.family;

import java.util.function.Function;
import lombok.experimental.ExtensionMethod;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.mossylib.extension.DrawContextExtension;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

@ExtensionMethod(DrawContextExtension.class)
public class EditorImageTexture implements ITexture {

	private final Identifier id;
	private final int width;
	private final int height;
	private final Function<Integer, Integer> color;

	public EditorImageTexture(Identifier id, int width, int height, Function<Integer, Integer> color) {
		this.id = id;
		this.width = width;
		this.height = height;
		this.color = color;
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, float x, float y, float width, float height, int color) {
		graphics.push();
		graphics.translate(x, y, 0F);
		graphics.scale(width / this.width, height / this.height, 1F);
		EditorStyle.drawTexture(graphics, this.id, 0, 0, this.width, this.height, this.color.apply(color));
		graphics.pop();
	}

	@Override
	public Identifier getId() {
		return this.id;
	}

	@Override
	public void initialize() {
	}

	@Override
	public void clear() {
	}
}
