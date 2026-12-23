package dev.mirosys.logai.legacy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.watchdog.ShutdownKind;

/**
 * Works out how the game was ended, on 1.8.9 and 1.12.2.
 *
 * <p>Neither Forge nor Legacy Fabric has an event for that here. What there is, is the
 * flag that keeps Minecraft's main loop going: every orderly way out clears it, while a
 * crash throws its way past it and leaves it set. The JVM's shutdown hook runs in both
 * cases, so it only writes the marker when the flag was cleared - and a missing marker is
 * how the watcher recognises a crash.
 *
 * <p>The rest has to be seen as it happens. Asking the window whether it was told to
 * close would use up the answer and leave Minecraft without it, so this looks at the
 * keyboard and the pointer instead, neither of which minds being read. It does so from a
 * thread of its own: after Alt+F4 the game may never reach another tick.
 */
public final class ExitWatch {
	/** What this needs to know about the game. */
	public interface Game {
		/** Whether the main loop is still meant to go on. */
		boolean running() throws Exception;

		boolean inWorld() throws Exception;
	}

	private static final long POLL_MILLIS = 10L;

	/**
	 * How long a seen Alt+F4 counts as the explanation for a close. A game that is busy
	 * can take a moment to act on it.
	 */
	private static final long ALT_F4_MEMORY_MILLIS = 4000L;

	private static volatile ShutdownKind kind;

	private ExitWatch() {
	}

	public static void start(final Game game) {
		final Path markerFile = LogAIRuntime.markerFile();

		if (markerFile == null) {
			return;
		}

		Thread watch = new Thread(new Runnable() {
			@Override
			public void run() {
				watch(game);
			}
		}, "LogAI exit watch");
		watch.setDaemon(true);
		watch.start();

		Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
			@Override
			public void run() {
				writeMarker(markerFile);
			}
		}, "LogAI shutdown marker"));
	}

	private static void watch(Game game) {
		long altF4SeenAt = 0L;
		boolean inWorld = false;
		boolean pointerInside = false;

		try {
			while (true) {
				boolean running = game.running();

				// Read after the flag: the keys that ended the game are still down then.
				if (altF4Down()) {
					altF4SeenAt = System.currentTimeMillis();
				}

				if (!running) {
					break;
				}

				// Only while the game is alive - shutting down clears both of these.
				inWorld = game.inWorld();
				pointerInside = pointerInside();
				Thread.sleep(POLL_MILLIS);
			}
		} catch (Throwable broken) {
			// Without an answer no marker is written, and every quit would be taken for
			// a crash. Better to stay silent about quits than to cry wolf on each one.
			LogAI.LOGGER.warn("LogAI cannot see how the game ends, so it only reports what "
					+ "takes the whole process down", broken);
			kind = ShutdownKind.QUIT;
			return;
		}

		boolean altF4 = altF4SeenAt > 0
				&& System.currentTimeMillis() - altF4SeenAt <= ALT_F4_MEMORY_MILLIS;
		// The Quit button is on the title screen and inside the window. The X is neither.
		boolean quitButton = !inWorld && pointerInside;

		kind = altF4 ? ShutdownKind.ALT_F4
				: quitButton ? ShutdownKind.QUIT : ShutdownKind.WINDOW_CLOSE;
		LogAI.LOGGER.info("The game is closing, LogAI recorded this as {}", kind);
	}

	private static void writeMarker(Path markerFile) {
		ShutdownKind seen = kind;

		if (seen == null) {
			return;
		}

		try {
			Files.createDirectories(markerFile.getParent());
			Files.write(markerFile, seen.name().getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			LogAI.LOGGER.warn("Could not write the shutdown marker", e);
		}
	}

	private static boolean altF4Down() {
		try {
			return Keyboard.isKeyDown(Keyboard.KEY_F4)
					&& (Keyboard.isKeyDown(Keyboard.KEY_LMENU)
							|| Keyboard.isKeyDown(Keyboard.KEY_RMENU));
		} catch (Throwable noKeyboard) {
			// Not there yet, or not any more.
			return false;
		}
	}

	private static boolean pointerInside() {
		try {
			return Mouse.isInsideWindow();
		} catch (Throwable noMouse) {
			return false;
		}
	}
}
