package net.lopymine.ip.editor;

import java.io.IOException;
import java.nio.file.*;
import net.lopymine.ip.InventoryParticles;
import net.lopymine.ip.client.InventoryParticlesClient;
import net.lopymine.ip.editor.screen.MossyConfirmScreen;
import net.lopymine.ip.utils.InputUtils;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;

public class EditorDeletion {

	public static void request(Screen screen, PackEditSession session, EditorConfigEntry entry, String messageKey, Runnable onDeleted) {
		Path file = entry.file();
		if (file == null) {
			return;
		}

		Runnable delete = () -> {
			try {
				Files.deleteIfExists(file);
			} catch (IOException e) {
				InventoryParticlesClient.LOGGER.error("Failed to delete \"{}\":", file, e);
				return;
			}
			session.markDirty();
			onDeleted.run();
		};

		if (InputUtils.hasControlDown()) {
			delete.run();
			return;
		}

		ScreenUtils.set(new MossyConfirmScreen(
				(confirmed) -> {
					if (confirmed) {
						delete.run();
					}
					ScreenUtils.set(screen);
				},
				InventoryParticles.text("editor.delete.title"),
				InventoryParticles.text(messageKey).append("\n").append(Component.literal(entry.getFullPath()).withStyle(ChatFormatting.GRAY)),
				InventoryParticles.text("editor.delete.confirm"),
				CommonComponents.GUI_CANCEL
		));
	}
}
