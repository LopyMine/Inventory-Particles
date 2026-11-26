package net.lopymine.ip.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.lopymine.ip.editor.EditorReturnSession;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

	@WrapOperation(at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pauseGame(Z)V"), method = "keyPress")
	private void restoreEditorSession(Minecraft minecraft, boolean pauseOnly, Operation<Void> original) {
		if (pauseOnly || !EditorReturnSession.restore()) {
			original.call(minecraft, pauseOnly);
		}
	}
}
