package dev.mirosys.logai;

import net.minecraft.client.Minecraft;

import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;

import dev.mirosys.logai.client.GameHooks;

/** Listens for what Forge announces about the running game. From 1.21.6 on every event has its own bus. */
final class ForgeEvents {
	private ForgeEvents() {
	}

	static void register() {
		GameShuttingDownEvent.BUS.addListener(
				event -> GameHooks.stopping(Minecraft.getInstance()));
		TickEvent.ClientTickEvent.Post.BUS.addListener(event -> GameHooks.tick());
		ScreenEvent.Init.Post.BUS.addListener(
				event -> GameHooks.screenReady(event.getScreen()));
	}
}
