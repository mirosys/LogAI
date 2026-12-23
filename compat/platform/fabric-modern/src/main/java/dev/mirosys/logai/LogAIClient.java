package dev.mirosys.logai;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import dev.mirosys.logai.client.GameHooks;

/**
 * Listens for what Fabric announces about the running game. The crash reporter itself is
 * already running by the time this is reached, see {@link LogAIPreLaunch}.
 */
public final class LogAIClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Normally long done, but if preLaunch was skipped a late start still beats none.
		LogAIRuntime.bootstrap();

		ClientLifecycleEvents.CLIENT_STOPPING.register(GameHooks::stopping);
		ClientTickEvents.END_CLIENT_TICK.register(client -> GameHooks.tick());
		ScreenEvents.AFTER_INIT.register(
				(client, screen, width, height) -> GameHooks.screenReady(screen));
	}
}
