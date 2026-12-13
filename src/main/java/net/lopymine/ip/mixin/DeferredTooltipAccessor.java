package net.lopymine.ip.mixin;

//? if >=1.21.11 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiGraphicsExtractor.class)
public interface DeferredTooltipAccessor {

	@Accessor("deferredTooltip")
	void inventoryParticles$setDeferredTooltip(@Nullable Runnable deferredTooltip);

}
//?}
