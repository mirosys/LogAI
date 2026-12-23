package dev.mirosys.logai.legacy;

import net.minecraft.client.Minecraft;

/** Shows LogAI's menus on Forge. */
public final class ForgeScreens implements LegacyScreens.Opener {
	@Override
	public void open(Menu menu) {
		Minecraft.getMinecraft().displayGuiScreen(new MenuScreen(menu));
	}

	@Override
	public void close() {
		Minecraft.getMinecraft().displayGuiScreen(null);
	}
}
