package dev.mirosys.logai.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opening a screen. */
public final class Screens {
	private Screens() {
	}

	/** Shows this screen, or returns to the game when it is null. */
	public static void open(Screen screen) {
		Minecraft.getInstance().setScreenAndShow(screen);
	}
}
