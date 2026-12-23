package dev.mirosys.logai.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.ShutdownKind;

/**
 * What LogAI does while the game runs. The crash reporter itself is already running by the
 * time any of this is reached.
 *
 * <p>Fabric and Forge announce the same three moments under different names. Each has a
 * small class of its own that listens for them and calls the methods here.
 */
public final class GameHooks {
	/**
	 * How long a seen Alt+F4 counts as the explanation for a close. Between the key press
	 * and the end of shutdown, a big modpack easily takes a second or two.
	 */
	private static final long ALT_F4_MEMORY_MILLIS = 4000L;

	/** What InputConstants returns for a key name it does not know. */
	private static final int UNKNOWN_KEY = InputConstants.UNKNOWN.getValue();

	private static int f4 = UNKNOWN_KEY;
	private static int leftAlt = UNKNOWN_KEY;
	private static int rightAlt = UNKNOWN_KEY;

	private static boolean keysResolved;
	private static long altF4SeenAt;
	/** Keeps the setup from reappearing right after it was closed. */
	private static boolean setupShown;

	private GameHooks() {
	}

	/**
	 * The game is shutting down in an orderly way: writes down which way that was. Alt+F4
	 * counts as orderly too, because Minecraft handles it like a normal quit.
	 */
	public static void stopping(Minecraft client) {
		Path markerFile = LogAIRuntime.markerFile();

		if (markerFile == null) {
			return;
		}

		ShutdownKind kind = detectShutdownKind(client);

		try {
			Files.createDirectories(markerFile.getParent());
			Files.writeString(markerFile, kind.name());
			LogAI.LOGGER.info("Shutting down, LogAI recorded this as {}", kind);
		} catch (IOException e) {
			LogAI.LOGGER.warn("Could not write the shutdown marker", e);
		}
	}

	/**
	 * Tells the in-game quit button apart from Alt+F4 and friends.
	 *
	 * <p>{@code Minecraft.stop()} only sets a field of its own, while the window's close
	 * flag is set exclusively by the window system - Alt+F4, the X button, or a close
	 * request from the task manager. Read-only; Minecraft's own window callback is left
	 * alone.
	 */
	private static ShutdownKind detectShutdownKind(Minecraft client) {
		try {
			if (client == null || client.getWindow() == null || !client.getWindow().shouldClose()) {
				return ShutdownKind.QUIT;
			}
		} catch (Throwable ignored) {
			// When in doubt, report rather than stay silent.
			return ShutdownKind.WINDOW_CLOSE;
		}

		// This is as far as it goes: the X button and "End task" send the same message.
		// Only Alt+F4 gives itself away, by the keys. Minecraft can stop before the next
		// tick has a chance to see them, so they are looked at once more right here.
		boolean recentAltF4 = altF4Down() || altF4SeenAt > 0
				&& System.currentTimeMillis() - altF4SeenAt <= ALT_F4_MEMORY_MILLIS;

		return recentAltF4 ? ShutdownKind.ALT_F4 : ShutdownKind.WINDOW_CLOSE;
	}

	/**
	 * The end of a client tick: remembers when Alt+F4 was last held down. The key press is
	 * the only thing that separates Alt+F4 from the X button or the task manager. A frozen
	 * game no longer ticks, so there it stays at the general "closed from outside" - which
	 * is also more honest.
	 */
	public static void tick() {
		if (altF4Down()) {
			altF4SeenAt = System.currentTimeMillis();
		}
	}

	private static void resolveKeys() {
		if (keysResolved) {
			return;
		}

		keysResolved = true;
		f4 = keyCode("key.keyboard.f4");
		leftAlt = keyCode("key.keyboard.left.alt");
		rightAlt = keyCode("key.keyboard.right.alt");

		if (f4 == UNKNOWN_KEY || (leftAlt == UNKNOWN_KEY && rightAlt == UNKNOWN_KEY)) {
			// Without the keys there is nothing to watch. A force-close then simply stays
			// in the general case, which is honest rather than wrong.
			LogAI.LOGGER.warn("Could not resolve the Alt+F4 keys, so it will be reported as a "
					+ "plain window close");
		}
	}

	private static boolean altF4Down() {
		resolveKeys();

		try {
			return isDown(f4) && (isDown(leftAlt) || isDown(rightAlt));
		} catch (RuntimeException windowGone) {
			return false;
		}
	}

	private static boolean isDown(int keyCode) {
		return keyCode != UNKNOWN_KEY && Keyboard.isDown(keyCode);
	}

	/** Minecraft no longer exposes GLFW's constants, but it still knows the key names. */
	private static int keyCode(String name) {
		try {
			return InputConstants.getKey(name).getValue();
		} catch (RuntimeException e) {
			return UNKNOWN_KEY;
		}
	}

	/**
	 * Where the setup starts.
	 *
	 * <p>The language question is only worth asking when Minecraft is set to a language
	 * LogAI does not speak. Everyone else is already answered: Automatic follows the
	 * game, and the setting is still there in the settings for anyone who wants the mod
	 * in a different language than the game.
	 */
	private static Screen firstScreen(LogAIConfig config, Screen parent) {
		if (config.setupCompletedBefore()) {
			return new SetupUpdateScreen(parent);
		}

		return LanguageSupport.minecraftLanguageIsCovered()
				? SetupIntroScreen.create(parent)
				: LanguageChooserScreen.forSetup(parent);
	}

	/**
	 * A screen was just set up. On the title screen this shows the setup - on the first
	 * start and after every version change, then only as a short question whether to keep
	 * the existing settings.
	 */
	public static void screenReady(Screen screen) {
		if (!(screen instanceof TitleScreen)) {
			return;
		}

		LogAIRuntime.followGameLanguage();
		LogAIConfig config = LogAIRuntime.config();

		if (setupShown || !config.needsSetup(LogAIRuntime.modVersion())) {
			return;
		}

		setupShown = true;
		Screens.open(firstScreen(config, screen));
	}
}
