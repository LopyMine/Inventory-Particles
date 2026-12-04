package net.lopymine.ip.editor.family;

import lombok.experimental.ExtensionMethod;
import net.lopymine.ip.element.texture.ITexture;
import net.lopymine.mossylib.extension.DrawContextExtension;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

@ExtensionMethod(DrawContextExtension.class)
public class EditorImageTexture implements ITexture {

	private final Identifier id;
	private final int width;
	private final int height;

	public EditorImageTexture(Identifier id, int width, int height) {
		this.id = id;
		this.width = width;
		this.height = height;
	}

	@Override
	public void render(GuiGraphicsExtractor graphics, float x, float y, float width, float height, int color) {
		graphics.push();
		graphics.translate(x, y, 0F);
		graphics.scale(width / this.width, height / this.height, 1F);
		DrawUtils.drawTexture(graphics, this.id, 0, 0, 0, 0, this.width, this.height, this.width, this.height);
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
