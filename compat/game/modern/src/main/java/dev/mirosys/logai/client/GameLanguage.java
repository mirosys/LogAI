package dev.mirosys.logai.client;

import net.minecraft.client.Minecraft;

/** Which language the game itself is set to, on Minecraft 1.21 and newer. */
public final class GameLanguage {
	private GameLanguage() {
	}

	/** The game's language code, such as "de_de". */
	public static String code() {
		return Minecraft.getInstance().getLanguageManager().getSelected();
	}
}
