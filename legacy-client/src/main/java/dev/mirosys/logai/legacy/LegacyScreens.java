package dev.mirosys.logai.legacy;

/**
 * The one thing the menus need from the game: a way to be shown.
 *
 * <p>Each platform hands in its own opener at startup, so the menus themselves never
 * mention Minecraft.
 */
public final class LegacyScreens {
	/** What a platform has to be able to do. */
	public interface Opener {
		void open(Menu menu);

		/** Back to whatever was on screen before LogAI. */
		void close();
	}

	private static Opener opener;

	private LegacyScreens() {
	}

	public static void use(Opener platform) {
		opener = platform;
	}

	public static void open(Menu menu) {
		if (opener != null) {
			opener.open(menu);
		}
	}

	public static void close() {
		if (opener != null) {
			opener.close();
		}
	}
}
