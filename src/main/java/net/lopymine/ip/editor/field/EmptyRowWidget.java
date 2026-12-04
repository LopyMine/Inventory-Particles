package net.lopymine.ip.editor.field;

import net.lopymine.ip.InventoryParticles;
import org.jetbrains.annotations.Nullable;

public class EmptyRowWidget extends FieldRowWidget {

	public EmptyRowWidget(int indent, @Nullable GroupRowWidget group) {
		super(indent, group, InventoryParticles.text("editor.field.empty"));
	}

	@Override
	protected int getTextColor() {
		return INHERITED_COLOR;
	}

	@Override
	protected void layoutWidgets(int x, int y, int width) {

	}
}
