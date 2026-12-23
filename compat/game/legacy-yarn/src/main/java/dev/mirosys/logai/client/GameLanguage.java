package dev.mirosys.logai.client;

import net.minecraft.client.MinecraftClient;

/** Which language the game itself is set to, on 1.8.9 and 1.12.2. */
public final class GameLanguage {
	private GameLanguage() {
	}

	/** The game's language code, such as "de_DE". */
	public static String code() {
		return MinecraftClient.getInstance().getLanguageManager().getLanguage().getCode();
	}
}
