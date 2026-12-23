package dev.mirosys.logai.config;

import java.util.Locale;

/**
 * The languages the mod speaks.
 *
 * <p>Two things hang off this: the words on every screen, and the one sentence in the
 * report that asks the AI to reply in the same language. The report itself stays English -
 * the log is English, the mod names are English, and every AI reads that best. Only the
 * answer comes back translated.
 *
 * <p>The watcher process loads this class too, so it must not reference Minecraft or any
 * other library.
 */
public enum Language {
	/** Follow Minecraft's own language, or the system's when the game is not asking. */
	AUTO("auto", "Automatic", ""),

	ENGLISH("en", "English", "English"),
	GERMAN("de", "Deutsch", "German"),
	FRENCH("fr", "Français", "French"),
	SPANISH("es", "Español", "Spanish"),
	PORTUGUESE("pt", "Português (Brasil)", "Brazilian Portuguese"),
	RUSSIAN("ru", "Русский", "Russian"),
	TURKISH("tr", "Türkçe", "Turkish"),
	ARABIC("ar", "العربية", "Arabic"),
	CHINESE("zh", "简体中文", "Simplified Chinese"),
	JAPANESE("ja", "日本語", "Japanese"),
	INDONESIAN("id", "Bahasa Indonesia", "Indonesian"),
	MALAY("ms", "Bahasa Melayu", "Malay"),
	VIETNAMESE("vi", "Tiếng Việt", "Vietnamese"),
	THAI("th", "ไทย", "Thai"),
	HINDI("hi", "हिन्दी", "Hindi"),
	FILIPINO("fil", "Filipino", "Filipino");

	private final String code;
	private final String nativeName;
	private final String englishName;

	Language(String code, String nativeName, String englishName) {
		this.code = code;
		this.nativeName = nativeName;
		this.englishName = englishName;
	}

	/** Language code, also the name of the translation file. */
	public String code() {
		return code;
	}

	/** The language's name in itself - what a speaker of it expects to see in a list. */
	public String nativeName() {
		return nativeName;
	}

	/** The name used in the report, where everything else is English too. */
	public String englishName() {
		return englishName;
	}

	/** Written right to left. */
	public boolean rightToLeft() {
		return this == ARABIC;
	}

	public static Language byName(String name, Language fallback) {
		if (name == null) {
			return fallback;
		}

		for (Language language : values()) {
			if (language.name().equalsIgnoreCase(name)) {
				return language;
			}
		}

		return fallback;
	}

	public static Language byCode(String code, Language fallback) {
		if (code == null) {
			return fallback;
		}

		for (Language language : values()) {
			if (language.code.equalsIgnoreCase(code)) {
				return language;
			}
		}

		return fallback;
	}

	/**
	 * The language for a locale tag, or {@code null} when none of ours fits. The
	 * difference to {@link #byLocale} matters once: during the setup, the language step
	 * is skipped when the game is already in a language we speak, and shown when it is
	 * not. A silent fallback to English would hide exactly the case it is there for.
	 */
	public static Language matching(String tag) {
		if (tag == null || tag.length() < 2) {
			return null;
		}

		String normalised = tag.toLowerCase(Locale.ROOT).replace('-', '_');
		Language best = null;

		for (Language language : values()) {
			if (language == AUTO || !normalised.startsWith(language.code)) {
				continue;
			}

			boolean wholePart = normalised.length() == language.code.length()
					|| normalised.charAt(language.code.length()) == '_';

			if (wholePart && (best == null || language.code.length() > best.code.length())) {
				best = language;
			}
		}

		return best;
	}

	/**
	 * Picks the language for a locale tag. Minecraft hands out {@code de_de} or
	 * {@code pt_br}, Java {@code de-DE}, and Filipino is {@code fil_ph} in both. The
	 * longest matching code wins, so {@code fil} is not mistaken for anything shorter.
	 *
	 * @return the matching language, or {@link #ENGLISH} when none is
	 */
	public static Language byLocale(String tag) {
		if (tag == null || tag.length() < 2) {
			return ENGLISH;
		}

		Language match = matching(tag);
		return match == null ? ENGLISH : match;
	}

	/** What the system is set to, for when Minecraft is not the one asking. */
	public static Language ofSystem() {
		return byLocale(Locale.getDefault().toString());
	}
}
