package dev.mirosys.logai.client;

import net.minecraft.client.Minecraft;

import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.Language;
import dev.mirosys.logai.config.Strings;

/**
 * Ties the language setting to the two places it has to reach: the screens inside the
 * game, and the watcher process, which gets the resolved language handed to it when the
 * session starts.
 */
public final class LanguageSupport {
	private LanguageSupport() {
	}

	/** What the user picked, {@link Language#AUTO} included. */
	public static Language chosen() {
		return Language.byName(LogAIRuntime.config().language, Language.AUTO);
	}

	/**
	 * The language actually in use: {@link Language#AUTO} resolved through Minecraft's
	 * own language setting, so a German game speaks German without anyone being asked.
	 */
	public static Language resolved() {
		Language chosen = chosen();
		return chosen == Language.AUTO ? ofMinecraft() : chosen;
	}

	/** Stores the choice and switches every screen to it at once. */
	public static void apply(Language language) {
		LogAIRuntime.config().language = language.name();
		Strings.use(language == Language.AUTO ? ofMinecraft() : language);
	}

	/** Called at startup, and whenever the game's own language may have changed. */
	public static void refresh() {
		Strings.use(resolved());
	}

	/**
	 * Whether Minecraft is already set to a language we speak. If it is, there is nothing
	 * to ask during the setup: Automatic lands on that language anyway.
	 */
	public static boolean minecraftLanguageIsCovered() {
		try {
			return Language.matching(Minecraft.getInstance().getLanguageManager().getSelected()) != null;
		} catch (Exception ignored) {
			return false;
		}
	}

	private static Language ofMinecraft() {
		try {
			return Language.byLocale(Minecraft.getInstance().getLanguageManager().getSelected());
		} catch (Exception ignored) {
			// Too early, or no client at all: the system's language is the next best guess.
			return Language.ofSystem();
		}
	}
}
