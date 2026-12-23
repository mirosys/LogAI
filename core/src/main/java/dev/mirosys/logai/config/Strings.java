package dev.mirosys.logai.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Every word the user sees, looked up by key.
 *
 * <p>Minecraft has a translation system of its own, but the dialog after a crash lives in
 * the watcher process, where there is no Minecraft to ask. One table for both sides keeps
 * the two from drifting apart, and it is plain {@code .properties} plus the JDK - no Gson,
 * no Minecraft, nothing the watcher does not already have.
 *
 * <p>A missing key falls back to English, and an English key that is missing too falls
 * back to the key itself. Nothing here ever throws: a broken translation must not be the
 * reason a crash report fails to appear.
 */
public final class Strings {
	private static final String PATH = "/assets/logai/lang/";

	private static Properties english = load(Language.ENGLISH);
	private static Properties current = english;
	private static Language language = Language.ENGLISH;

	private Strings() {
	}

	/** Switches every following lookup to this language. */
	public static void use(Language chosen) {
		Language resolved = chosen == null || chosen == Language.AUTO
				? Language.ofSystem()
				: chosen;

		if (resolved == language) {
			return;
		}

		language = resolved;
		current = resolved == Language.ENGLISH ? english : load(resolved);
	}

	/** The language in use, with {@link Language#AUTO} already resolved. */
	public static Language language() {
		return language;
	}

	/** The text for a key, with {@code {0}}, {@code {1}} … replaced by the arguments. */
	public static String tr(String key, Object... arguments) {
		String text = current.getProperty(key);

		if (text == null) {
			text = english.getProperty(key, key);
		}

		for (int i = 0; i < arguments.length; i++) {
			text = text.replace("{" + i + "}", String.valueOf(arguments[i]));
		}

		return text;
	}

	private static Properties load(Language target) {
		Properties loaded = new Properties();

		try (InputStream in = Strings.class.getResourceAsStream(PATH + target.code() + ".properties")) {
			if (in != null) {
				try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
					loaded.load(reader);
				}
			}
		} catch (IOException | RuntimeException ignored) {
			// An unreadable translation is not worth failing over: English stands in.
		}

		return loaded;
	}
}
