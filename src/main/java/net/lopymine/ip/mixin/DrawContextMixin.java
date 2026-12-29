package net.lopymine.ip.mixin;

import net.lopymine.ip.compat.SmoothSwappingCompat;
import net.lopymine.ip.renderer.InventoryParticlesRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public class DrawContextMixin {

	@Inject(
			at = @At("HEAD"),
			//? if >=26.1 {
			method = "item(Lnet/minecraft/world/item/ItemStack;II)V"
			//?} else {
			/*method = "renderItem(Lnet/minecraft/world/item/ItemStack;II)V"
			*///?}
	)
	private void trackMovingItem(ItemStack stack, int x, int y, CallbackInfo ci) {
		if (SmoothSwappingCompat.isMovingStack(stack)) {
			InventoryParticlesRenderer.getInstance().getMovingItems().onRender((GuiGraphicsExtractor) (Object) this, stack, x, y);
		}
	}

}
