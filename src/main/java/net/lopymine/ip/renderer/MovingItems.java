package net.lopymine.ip.renderer;

import java.util.*;
import java.util.function.Consumer;
import net.lopymine.ip.element.mod.InventoryCursor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.joml.*;

public class MovingItems {

	private static final int MAX_TICKS_WITHOUT_RENDER = 5;

	private final Map<ItemStack, MovingItem> items = new IdentityHashMap<>();

	public void onRender(GuiGraphicsExtractor context, ItemStack stack, int x, int y) {
		//? if >=1.21.6 {
		Vector2f center = context.pose().transformPosition(new Vector2f(x + 8.0F, y + 8.0F));
		//?} else {
		/*Vector3f center = context.pose().last().pose().transformPosition(new Vector3f(x + 8.0F, y + 8.0F, 0.0F));
		*///?}

		MovingItem item = this.items.computeIfAbsent(stack, MovingItem::new);
		item.cursor.setMouseX(center.x());
		item.cursor.setMouseY(center.y());
		item.ticksWithoutRender = 0;
		item.rendered           = true;
	}

	public void tick(Consumer<InventoryCursor> consumer) {
		this.items.values().removeIf((item) -> !item.rendered && ++item.ticksWithoutRender > MAX_TICKS_WITHOUT_RENDER);

		for (MovingItem item : this.items.values()) {
			if (!item.rendered) {
				continue;
			}
			item.rendered = false;

			boolean moving = item.cursor.getTicks() > 0;
			item.cursor.tick();
			if (moving) {
				consumer.accept(item.cursor);
			}
		}
	}

	public void clear() {
		this.items.clear();
	}

	private static class MovingItem {

		private final InventoryCursor cursor = new InventoryCursor();
		private int ticksWithoutRender;
		private boolean rendered;

		private MovingItem(ItemStack stack) {
			this.cursor.setStack(stack);
		}

	}

}
