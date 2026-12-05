package net.lopymine.ip.editor.widget;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import lombok.Getter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.editor.EditorConfigEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.Component;
public abstract class ConfigListEntry<E extends ObjectSelectionList.Entry<E>> extends EditorListEntry<E> {

	@Getter
	protected final EditorConfigEntry entry;

	protected ConfigListEntry(EditorConfigEntry entry) {
		this.entry = entry;
	}

	protected abstract void requestDelete();

	protected boolean isDeletable() {
		return this.entry.source() == EditorConfigEntry.Source.PACK && this.entry.file() != null;
	}

	protected boolean isDeleteHovered(double mouseX, double mouseY) {
		return this.isDeletable() && DeleteIcon.isHovered(this.getDeleteX(), this.getDeleteY(), mouseX, mouseY);
	}

	protected void renderDeleteIcon(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		if (this.isDeletable()) {
			DeleteIcon.render(context, this.getDeleteX(), this.getDeleteY(), mouseX, mouseY);
		}
	}

	private int getDeleteX() {
		return this.getContentX() - 1;
	}

	private int getDeleteY() {
		return this.getContentY() - 1;
	}

	@Override
	protected boolean onEntryClicked(double mouseX, double mouseY, int button) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT || !this.isDeleteHovered(mouseX, mouseY)) {
			return false;
		}
		this.requestDelete();
		return true;
	}

	protected List<Component> getPathTooltip() {
		List<Component> tooltip = new ArrayList<>();
		tooltip.add(this.entry.getSourceTitle());
		tooltip.add(Component.literal(this.entry.namespace() + ":" + this.entry.path()).withStyle(ChatFormatting.GRAY));
		return tooltip;
	}

	@Override
	public Component getNarration() {
		return Component.literal(this.entry.getFullPath());
	}
}
