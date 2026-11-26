package net.lopymine.ip.editor;

import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

public class EditorReturnSession {

	@Nullable
	private static Screen screen;
	@Nullable
	private static Object connection;

	public static boolean canLeave() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.level != null && minecraft.player != null && minecraft.getConnection() != null;
	}

	public static void leave(Screen current) {
		if (!canLeave()) {
			return;
		}
		screen = current;
		connection = Minecraft.getInstance().getConnection();
		ScreenUtils.set(null);
	}

	public static boolean restore() {
		Screen saved = screen;
		Object savedConnection = connection;
		clear();
		if (saved == null || savedConnection != Minecraft.getInstance().getConnection()) {
			return false;
		}
		ScreenUtils.set(saved);
		return true;
	}

	public static void clear() {
		screen = null;
		connection = null;
	}
}
