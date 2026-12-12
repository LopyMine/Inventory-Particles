package net.lopymine.ip.editor.screen;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.lopymine.mossylib.yacl.custom.MossyScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
//? if >=1.21.11 {
import net.minecraft.client.input.KeyEvent;
//?}
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class MossyConfirmScreen extends ConfirmScreen implements MossyScreen {

	@Nullable
	private Runnable escapeAction;

	public MossyConfirmScreen(BooleanConsumer callback, Component title, Component message, Component yesButton, Component noButton) {
		super(callback, title, message, yesButton, noButton);
	}

	public MossyConfirmScreen onEscape(Runnable escapeAction) {
		this.escapeAction = escapeAction;
		return this;
	}

	//? if >=1.21.11 {
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.escapeAction != null && event.key() == InputConstants.KEY_ESCAPE) {
			this.escapeAction.run();
			return true;
		}
		return super.keyPressed(event);
	}
	//?} else {
	/*@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (this.escapeAction != null && keyCode == InputConstants.KEY_ESCAPE) {
			this.escapeAction.run();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
	*///?}
}
