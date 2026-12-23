package dev.mirosys.logai.legacy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.api.ClientModInitializer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;

import org.lwjgl.input.Keyboard;

import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.ShutdownKind;

/**
 * Everything that needs Minecraft, on Legacy Fabric.
 *
 * <p>These versions have no events to hook into and this mod uses no mixins, so the
 * heartbeat comes from Minecraft's own task queue: a task that puts itself back on the
 * queue runs once per tick, on the game's own thread, which is all that is needed to
 * watch for Alt+F4 and to put the setup on screen.
 */
public final class YarnClient implements ClientModInitializer {
	/**
	 * How long a seen Alt+F4 counts as the explanation for a close. Between the key press
	 * and the end of shutdown, a big modpack easily takes a second or two.
	 */
	private static final long ALT_F4_MEMORY_MILLIS = 4000L;

	private static long altF4SeenAt;
	/** Whether a world was loaded when the game was last seen alive. */
	private static boolean inWorld;
	/** Keeps the setup from reappearing right after it was closed. */
	private static boolean setupShown;

	@Override
	public void onInitializeClient() {
		// Normally long done, but if preLaunch was skipped a late start still beats none.
		LogAIRuntime.bootstrap();

		LegacyScreens.use(new YarnScreens());
		registerShutdownMarker();
		beat();
	}

	/** Puts the next heartbeat on Minecraft's own queue, for the next tick. */
	private static void beat() {
		final MinecraftClient client = MinecraftClient.getInstance();

		if (client == null) {
			return;
		}

		client.submit(new Runnable() {
			@Override
			public void run() {
				try {
					tick(client);
				} catch (Throwable broken) {
					// A failing heartbeat must never take the game with it.
					LogAI.LOGGER.warn("LogAI's heartbeat stumbled", broken);
				}

				beat();
			}
		});
	}

	private static void tick(MinecraftClient client) {
		inWorld = client.world != null;

		if (isAltF4Down()) {
			altF4SeenAt = System.currentTimeMillis();
		}

		LogAIConfig config = LogAIRuntime.config();

		if (!setupShown && config.needsSetup(LogAIRuntime.modVersion())
				&& client.currentScreen instanceof TitleScreen) {
			setupShown = true;
			LegacyScreens.open(config.setupCompletedBefore()
					? Menus.setupUpdate()
					: Menus.setupIntro());
		}
	}

	private static boolean isAltF4Down() {
		try {
			return Keyboard.isKeyDown(Keyboard.KEY_F4)
					&& (Keyboard.isKeyDown(Keyboard.KEY_LMENU)
							|| Keyboard.isKeyDown(Keyboard.KEY_RMENU));
		} catch (Throwable ignored) {
			// No keyboard yet, or none at all.
			return false;
		}
	}

	/**
	 * Written on every orderly shutdown, with the kind of shutdown as its content.
	 *
	 * <p>Minecraft has no "stopping" event here, so this hangs on the JVM's own shutdown.
	 * That fires after a crash as well, which would make a crash look like a quit - so
	 * the game's running flag decides: an orderly shutdown clears it, while a crash
	 * leaves it set and throws its way out of the loop. No marker then, which is exactly
	 * what tells the watcher a crash happened.
	 */
	private static void registerShutdownMarker() {
		final Path markerFile = LogAIRuntime.markerFile();

		if (markerFile == null) {
			return;
		}

		Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
			@Override
			public void run() {
				if (!stoppedOnPurpose()) {
					return;
				}

				ShutdownKind kind = detectShutdownKind();

				try {
					Files.createDirectories(markerFile.getParent());
					Files.write(markerFile, kind.name().getBytes(StandardCharsets.UTF_8));
					LogAI.LOGGER.info("Shutting down, LogAI recorded this as {}", kind);
				} catch (IOException e) {
					LogAI.LOGGER.warn("Could not write the shutdown marker", e);
				}
			}
		}, "LogAI shutdown marker"));
	}

	/** Whether the game left its loop of its own accord rather than by an exception. */
	private static boolean stoppedOnPurpose() {
		try {
			MinecraftClient client = MinecraftClient.getInstance();

			if (client == null) {
				return false;
			}

			java.lang.reflect.Field running = findRunningField(client.getClass());
			running.setAccessible(true);
			return !running.getBoolean(client);
		} catch (Throwable ignored) {
			// Cannot tell: say nothing rather than call a crash a quit.
			return false;
		}
	}

	private static java.lang.reflect.Field findRunningField(Class<?> type) throws NoSuchFieldException {
		for (Class<?> c = type; c != null; c = c.getSuperclass()) {
			for (java.lang.reflect.Field field : c.getDeclaredFields()) {
				if (field.getType() == boolean.class && "running".equals(field.getName())) {
					return field;
				}
			}
		}

		throw new NoSuchFieldException("running");
	}

	/**
	 * Which of the orderly ends this was.
	 *
	 * <p>Alt+F4 gives itself away through the key press. Past that, 1.8.9 and 1.12.2
	 * cannot tell the window's X from the game's own Quit button: both ask Minecraft to
	 * stop in exactly the same way, and the window's close flag is already consumed by
	 * the time any mod could read it. What does separate them is where the player was:
	 * the Quit button only exists on the title screen, so a game that was still in a
	 * world was closed from outside.
	 */
	private static ShutdownKind detectShutdownKind() {
		boolean recentAltF4 = altF4SeenAt > 0
				&& System.currentTimeMillis() - altF4SeenAt <= ALT_F4_MEMORY_MILLIS;

		if (recentAltF4) {
			return ShutdownKind.ALT_F4;
		}

		return inWorld ? ShutdownKind.WINDOW_CLOSE : ShutdownKind.QUIT;
	}
}
