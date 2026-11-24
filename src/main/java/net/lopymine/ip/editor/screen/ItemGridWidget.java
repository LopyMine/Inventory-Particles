package net.lopymine.ip.editor.screen;

//? if <1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
*///?}
import java.util.*;
import java.util.function.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.utils.ItemStackUtils;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

public class ItemGridWidget extends SelectionGridWidget<Item> {

	private final Map<Item, ItemStack> stacks = new IdentityHashMap<>();
	private final Set<Item> failedItems = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Function<Item, List<Component>> tooltips;

	public ItemGridWidget(int x, int y, int width, int height, Predicate<Item> highlighted, Function<Item, List<Component>> tooltips, Consumer<Item> onSelect) {
		super(x, y, width, height, highlighted, onSelect);
		this.tooltips = tooltips;
	}

	@Override
	protected void renderEntry(GuiGraphicsExtractor context, Item item, int x, int y) {
		if (this.failedItems.contains(item)) {
			DrawUtils.drawTexture(context, MissingTextureAtlasSprite.getLocation(), x, y, 0, 0, 16, 16, 16, 16);
			return;
		}

		//? if <1.21.11 {
		/*context.pose().pushPose();
		PoseStack.Pose pose = context.pose().last();
		*///?}
		try {
			context.item(this.stacks.computeIfAbsent(item, ItemStackUtils::create), x, y);
		} catch (Throwable throwable) {
			this.failedItems.add(item);
			InventoryParticlesClient.LOGGER.error("Failed to render item \"{}\" in the items grid", BuiltInRegistries.ITEM.getKey(item), throwable);
		}
		//? if <1.21.11 {
		/*while (context.pose().last() != pose) {
			context.pose().popPose();
		}
		context.pose().popPose();
		*///?}
	}

	@Override
	protected List<Component> getEntryTooltip(Item item) {
		List<Component> tooltip;
		try {
			tooltip = new ArrayList<>(this.tooltips.apply(item));
		} catch (Throwable throwable) {
			tooltip = new ArrayList<>();
			tooltip.add(Component.literal(BuiltInRegistries.ITEM.getKey(item).toString()));
		}
		if (this.failedItems.contains(item)) {
			tooltip.add(InventoryParticles.text("editor.items.render_failed").withStyle(ChatFormatting.RED));
		}
		return tooltip;
	}
}
