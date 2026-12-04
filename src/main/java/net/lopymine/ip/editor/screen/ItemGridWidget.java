package net.lopymine.ip.editor.screen;

//? if <1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
*///?}
import java.util.*;
import java.util.function.*;
import lombok.Setter;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class ItemGridWidget extends SelectionGridWidget<ItemStack> {

	private final Set<Item> failedItems = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Function<ItemStack, List<Component>> tooltips;
	@Setter
	@Nullable
	private ToIntFunction<ItemStack> backgrounds;

	public ItemGridWidget(int x, int y, int width, int height, Predicate<ItemStack> highlighted, Function<ItemStack, List<Component>> tooltips, Consumer<ItemStack> onSelect) {
		super(x, y, width, height, highlighted, onSelect);
		this.tooltips = tooltips;
	}

	@Override
	protected void renderEntry(GuiGraphicsExtractor context, ItemStack stack, int x, int y) {
		Item item = stack.getItem();
		if (this.failedItems.contains(item)) {
			DrawUtils.drawTexture(context, MissingTextureAtlasSprite.getLocation(), x, y, 0, 0, 16, 16, 16, 16);
			return;
		}

		//? if <1.21.11 {
		/*context.pose().pushPose();
		PoseStack.Pose pose = context.pose().last();
		*///?}
		try {
			context.item(stack, x, y);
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
	protected int getEntryBackground(ItemStack stack) {
		return this.backgrounds == null ? 0 : this.backgrounds.applyAsInt(stack);
	}

	@Override
	protected List<Component> getEntryTooltip(ItemStack stack) {
		List<Component> tooltip;
		try {
			tooltip = new ArrayList<>(this.tooltips.apply(stack));
		} catch (Throwable throwable) {
			tooltip = new ArrayList<>();
			tooltip.add(Component.literal(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
		}
		if (this.failedItems.contains(stack.getItem())) {
			tooltip.add(InventoryParticles.text("editor.items.render_failed").withStyle(ChatFormatting.RED));
		}
		return tooltip;
	}
}
