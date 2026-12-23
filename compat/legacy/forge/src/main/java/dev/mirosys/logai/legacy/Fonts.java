package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;

/**
 * The screen's font renderer.
 *
 * <p>1.8.9 calls the field fontRendererObj and 1.12.2 calls it fontRenderer - the one
 * difference between the two that this mod runs into. Looking the field up by its type
 * rather than its name keeps a single screen class for both.
 */
final class Fonts {
	private static Field field;

	private Fonts() {
	}

	static FontRenderer of(GuiScreen screen) {
		try {
			if (field == null) {
				field = find(screen.getClass());
				field.setAccessible(true);
			}

			return (FontRenderer) field.get(screen);
		} catch (Exception unreachable) {
			throw new IllegalStateException("No font renderer on this screen", unreachable);
		}
	}

	static int height(GuiScreen screen) {
		return of(screen).FONT_HEIGHT;
	}

	private static Field find(Class<?> type) throws NoSuchFieldException {
		for (Class<?> c = type; c != null; c = c.getSuperclass()) {
			for (Field candidate : c.getDeclaredFields()) {
				if (candidate.getType() == FontRenderer.class) {
					return candidate;
				}
			}
		}

		throw new NoSuchFieldException("FontRenderer");
	}
}
