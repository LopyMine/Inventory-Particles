package net.lopymine.ip.mixin;

//? if >=26.4 {
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

	@Nullable
	@Invoker("getHoveredSlot")
	SlotWidget inventoryParticles$getHoveredSlot();

}
//?}
