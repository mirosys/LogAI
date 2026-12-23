package dev.mirosys.logai;

import net.minecraft.client.Minecraft;

import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;

import dev.mirosys.logai.client.GameHooks;

/** Listens for what Forge announces about the running game. Up to 1.21.5 it all goes over one bus. */
final class ForgeEvents {
	private ForgeEvents() {
	}

	static void register() {
		MinecraftForge.EVENT_BUS.addListener(
				(GameShuttingDownEvent event) -> GameHooks.stopping(Minecraft.getInstance()));
		MinecraftForge.EVENT_BUS.addListener(
				(TickEvent.ClientTickEvent.Post event) -> GameHooks.tick());
		MinecraftForge.EVENT_BUS.addListener(
				(ScreenEvent.Init.Post event) -> GameHooks.screenReady(event.getScreen()));
	}
}
