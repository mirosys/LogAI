package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

/**
 * Whether a world is loaded.
 *
 * <p>1.8.9 calls the field theWorld and 1.12.2 calls it world, so it is looked up by its
 * type instead of its name - the same trick as {@link Fonts}.
 */
final class Worlds {
	private static Field field;

	private Worlds() {
	}

	static boolean loaded(Minecraft client) {
		try {
			if (field == null) {
				field = find();
				field.setAccessible(true);
			}

			return field.get(client) != null;
		} catch (Exception ignored) {
			return false;
		}
	}

	private static Field find() throws NoSuchFieldException {
		for (Field candidate : Minecraft.class.getDeclaredFields()) {
			if (World.class.isAssignableFrom(candidate.getType())) {
				return candidate;
			}
		}

		throw new NoSuchFieldException("World");
	}
}
