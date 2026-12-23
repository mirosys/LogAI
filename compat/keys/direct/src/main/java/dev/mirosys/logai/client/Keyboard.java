package dev.mirosys.logai.client;

import com.mojang.blaze3d.platform.InputConstants;

/** Reading a key straight from the window. From 26.3 on it asks for nothing but the key. */
public final class Keyboard {
	private Keyboard() {
	}

	/** Whether this key is held down right now. */
	public static boolean isDown(int keyCode) {
		return InputConstants.isKeyDown(keyCode);
	}
}
