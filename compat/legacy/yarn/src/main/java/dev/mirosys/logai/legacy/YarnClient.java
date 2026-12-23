package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;

import net.fabricmc.api.ClientModInitializer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;

import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.LogAIRuntime;

/**
 * Everything that needs Minecraft, on Legacy Fabric.
 *
 * <p>There is no client tick event here and this mod uses no mixins, so the heartbeat
 * goes through Minecraft's own task queue. The tasks have to come from another thread:
 * handed in from the game's own, they are not queued but run on the spot.
 */
public final class YarnClient implements ClientModInitializer {
	private static final long BEAT_MILLIS = 50L;

	/** Keeps the setup from reappearing right after it was closed. */
	private static boolean setupShown;
	private static boolean settingsWanted;

	@Override
	public void onInitializeClient() {
		// Normally long done, but if preLaunch was skipped a late start still beats none.
		LogAIRuntime.bootstrap();

		LegacyScreens.use(new YarnScreens());
		ExitWatch.start(new RunningGame());
		startHeartbeat();
	}

	static void openSettingsSoon() {
		settingsWanted = true;
	}

	private static void startHeartbeat() {
		Thread heart = new Thread(new Runnable() {
			@Override
			public void run() {
				beat();
			}
		}, "LogAI heartbeat");
		heart.setDaemon(true);
		heart.start();
	}

	private static void beat() {
		// A busy game must not come back to a pile of these.
		final AtomicBoolean waiting = new AtomicBoolean();
		final AtomicBoolean broken = new AtomicBoolean();

		while (!broken.get()) {
			final MinecraftClient client = MinecraftClient.getInstance();

			if (client != null && waiting.compareAndSet(false, true)) {
				client.submit(new Runnable() {
					@Override
					public void run() {
						try {
							tick(client);
						} catch (Throwable failure) {
							// Never take the game along, and never fill its log either.
							broken.set(true);
							LogAI.LOGGER.warn("LogAI's screens are off for this session",
									failure);
						} finally {
							waiting.set(false);
						}
					}
				});
			}

			try {
				Thread.sleep(BEAT_MILLIS);
			} catch (InterruptedException stop) {
				return;
			}
		}
	}

	private static void tick(MinecraftClient client) throws ReflectiveOperationException {
		if (!(client.currentScreen instanceof TitleScreen)) {
			return;
		}

		LogAIRuntime.followGameLanguage();
		SettingsButton.addTo(client.currentScreen);

		if (settingsWanted) {
			settingsWanted = false;
			LegacyScreens.open(Menus.settings());
		} else if (!setupShown && LogAIRuntime.config().needsSetup(LogAIRuntime.modVersion())) {
			setupShown = true;
			LegacyScreens.open(Menus.firstScreen());
		}
	}

	private static final class RunningGame implements ExitWatch.Game {
		private Field running;

		@Override
		public boolean running() throws Exception {
			MinecraftClient client = MinecraftClient.getInstance();

			if (client == null) {
				// Still on its way up.
				return true;
			}

			if (this.running == null) {
				this.running = GameFields.find(MinecraftClient.class, "field_3768", "running");
			}

			return this.running.getBoolean(client);
		}

		@Override
		public boolean inWorld() {
			MinecraftClient client = MinecraftClient.getInstance();
			return client != null && client.world != null;
		}
	}
}
