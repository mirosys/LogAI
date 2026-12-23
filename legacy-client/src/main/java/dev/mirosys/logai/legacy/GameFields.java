package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;

/**
 * Finds a field of Minecraft's that no mod is meant to reach.
 *
 * <p>The names the source is written against are gone by the time the game runs: Forge
 * loads it with SRG names and Legacy Fabric with intermediary ones. The compiler's output
 * is translated for that, a name in a string is not - so every name the field can have
 * has to be listed.
 */
final class GameFields {
	private GameFields() {
	}

	static Field find(Class<?> owner, String... names) throws NoSuchFieldException {
		for (String name : names) {
			try {
				Field field = owner.getDeclaredField(name);
				field.setAccessible(true);
				return field;
			} catch (NoSuchFieldException next) {
				// The next name, then.
			}
		}

		throw new NoSuchFieldException(owner.getName() + " has none of "
				+ java.util.Arrays.toString(names));
	}
}
