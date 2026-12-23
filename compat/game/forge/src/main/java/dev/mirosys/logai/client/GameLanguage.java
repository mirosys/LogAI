package dev.mirosys.logai.client;

import net.minecraft.client.Minecraft;

/** Which language the game itself is set to, on Forge for 1.8.9 and 1.12.2. */
public final class GameLanguage {
	private GameLanguage() {
	}

	/** The game's language code, such as "de_DE". */
	public static String code() {
		return Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage()
				.getLanguageCode();
	}
}
