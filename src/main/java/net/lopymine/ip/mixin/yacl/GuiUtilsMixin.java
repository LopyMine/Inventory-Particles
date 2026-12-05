package net.lopymine.ip.mixin.yacl;

import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.isxander.yacl3.gui.utils.GuiUtils", remap = false)
public class GuiUtilsMixin {

	@Inject(method = "shortenString", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
	private static void shortenInOnePass(String string, Font font, int maxWidth, String suffix, CallbackInfoReturnable<String> cir) {
		if (string.isEmpty() || font.width(string) <= maxWidth) {
			cir.setReturnValue(string);
			return;
		}
		String shortened = font.plainSubstrByWidth(string, Math.max(0, maxWidth - font.width(suffix))).trim();
		cir.setReturnValue(shortened + suffix);
	}
}
