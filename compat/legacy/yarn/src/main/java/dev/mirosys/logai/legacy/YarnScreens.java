package dev.mirosys.logai.legacy;

import net.minecraft.client.MinecraftClient;

/** Shows LogAI's menus on Legacy Fabric. */
public final class YarnScreens implements LegacyScreens.Opener {
	@Override
	public void open(Menu menu) {
		MinecraftClient.getInstance().setScreen(new MenuScreen(menu));
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(null);
	}
}
