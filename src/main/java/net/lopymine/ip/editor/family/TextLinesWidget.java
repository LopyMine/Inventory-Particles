package net.lopymine.ip.editor.family;

import java.util.*;
import net.lopymine.ip.editor.EditorStyle;
import net.lopymine.ip.editor.nbt.LineListWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

public class TextLinesWidget extends LineListWidget<TextLinesWidget.WrappedLine> {

	@Nullable
	private Component emptyText;

	public TextLinesWidget(int x, int y, int width, int height) {
		super(x, y, width, height);
	}

	public void setText(List<TextLine> lines) {
		Font font = Minecraft.getInstance().font;
		int indentWidth = 10;
		List<WrappedLine> wrapped = new ArrayList<>();
		for (TextLine line : lines) {
			int width = Math.max(20, this.getContentWidth() - line.indent() * indentWidth);
			List<FormattedCharSequence> parts = font.split(line.text(), width);
			if (parts.isEmpty()) {
				wrapped.add(new WrappedLine(FormattedCharSequence.EMPTY, line.indent(), line));
				continue;
			}
			for (FormattedCharSequence part : parts) {
				wrapped.add(new WrappedLine(part, line.indent(), line));
			}
		}
		this.setLines(wrapped);
	}

	public void setEmptyText(@Nullable Component emptyText) {
		this.emptyText = emptyText;
	}

	@Override
	protected boolean isHoverHighlighted() {
		return false;
	}

	@Override
	@Nullable
	protected Component getEmptyText() {
		return this.emptyText;
	}

	@Override
	protected void renderLine(GuiGraphicsExtractor context, Font font, WrappedLine line, int x, int y, int width, boolean hovered) {
		int indentWidth = 10;
		context.text(font, line.text(), x + line.indent() * indentWidth, y, EditorStyle.TEXT_COLOR);
	}

	@Override
	protected List<Component> getLineTooltip(WrappedLine line, double localX) {
		return line.source().tooltip();
	}

	@Override
	protected boolean onLineClicked(WrappedLine line, double localX, int button) {
		Runnable onClick = line.source().onClick();
		if (onClick == null) {
			return false;
		}
		onClick.run();
		return true;
	}

	public record TextLine(Component text, int indent, List<Component> tooltip, @Nullable Runnable onClick) {

		public static TextLine of(Component text) {
			return new TextLine(text, 0, List.of(), null);
		}

		public static TextLine of(Component text, int indent) {
			return new TextLine(text, indent, List.of(), null);
		}
	}

	public record WrappedLine(FormattedCharSequence text, int indent, TextLine source) {

	}
}
