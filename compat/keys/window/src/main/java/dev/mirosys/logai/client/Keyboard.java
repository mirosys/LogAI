package dev.mirosys.logai.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/** Reading a key straight from the window. Here the call wants the window itself. */
public final class Keyboard {
	private Keyboard() {
	}

	/** Whether this key is held down right now. */
	public static boolean isDown(int keyCode) {
		return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), keyCode);
	}
}
