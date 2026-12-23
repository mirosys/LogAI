package dev.mirosys.logai.legacy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import org.lwjgl.input.Keyboard;

import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.ShutdownKind;

/**
 * LogAI on Forge, for 1.8.9 and 1.12.2.
 *
 * <p>Forge has a client tick event, so the heartbeat needs no tricks here - but there is
 * no "client stopping" event either, so a crash is told from a quit the same way as on
 * Legacy Fabric: the JVM's shutdown hook writes the marker, and only when the game's
 * running flag says the loop ended on purpose.
 */
@Mod(modid = LogAI.MOD_ID, name = "LogAI", version = ModVersion.VERSION, clientSideOnly = true)
public final class LogAIForge {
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

	@Mod.EventHandler
	public void preInit(FMLPreInitializationEvent event) {
		LogAIRuntime.bootstrap();
		LegacyScreens.use(new ForgeScreens());
		registerShutdownMarker();
		FMLCommonHandler.instance().bus().register(this);
	}

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}

		try {
			Minecraft client = Minecraft.getMinecraft();
			inWorld = Worlds.loaded(client);

			if (isAltF4Down()) {
				altF4SeenAt = System.currentTimeMillis();
			}

			LogAIConfig config = LogAIRuntime.config();

			if (!setupShown && config.needsSetup(LogAIRuntime.modVersion())
					&& client.currentScreen instanceof GuiMainMenu) {
				setupShown = true;
				LegacyScreens.open(config.setupCompletedBefore()
						? Menus.setupUpdate()
						: Menus.setupIntro());
			}
		} catch (Throwable broken) {
			// A failing heartbeat must never take the game with it.
			LogAI.LOGGER.warn("LogAI's heartbeat stumbled", broken);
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
	 * <p>The JVM's shutdown hook fires after a crash as well, which would make a crash
	 * look like a quit - so the game's running flag decides. An orderly shutdown clears
	 * it; a crash throws its way out of the loop and leaves it set, so no marker is
	 * written, which is exactly how the watcher recognises a crash.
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
			Minecraft client = Minecraft.getMinecraft();

			if (client == null) {
				return false;
			}

			java.lang.reflect.Field running = Minecraft.class.getDeclaredField("running");
			running.setAccessible(true);
			return !running.getBoolean(client);
		} catch (Throwable ignored) {
			// Cannot tell: say nothing rather than call a crash a quit.
			return false;
		}
	}

	/**
	 * Which of the orderly ends this was.
	 *
	 * <p>Alt+F4 gives itself away through the key press. Past that, these versions cannot
	 * tell the window's X from the game's own Quit button: both ask Minecraft to stop in
	 * exactly the same way, and the window's close flag is already consumed by the time
	 * any mod could read it. What does separate them is where the player was: the Quit
	 * button only exists on the main menu, so a game that was still in a world was closed
	 * from outside.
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
