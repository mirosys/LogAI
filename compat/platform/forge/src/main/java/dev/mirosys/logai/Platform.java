package dev.mirosys.logai;

import java.nio.file.Path;

import net.minecraftforge.fml.common.Loader;

import dev.mirosys.logai.legacy.ModVersion;

/**
 * What the mod needs from the thing that loaded it, on Forge.
 *
 * <p>Forge knows where the settings go and nothing more that is useful here: the game
 * directory is that folder's parent, and the mod's own jar is found from its class
 * instead, the same fallback a development environment uses.
 */
public final class Platform {
	private Platform() {
	}

	public static Path gameDir() {
		return configDir().getParent();
	}

	public static Path configDir() {
		return Loader.instance().getConfigDir().toPath();
	}

	/** The mod's own version, written into the jar by the build. */
	public static String modVersion() {
		return ModVersion.VERSION;
	}

	/** Which Minecraft this is, for the report's header. */
	public static String gameVersion() {
		return Loader.instance().getMinecraftModContainer().getVersion();
	}

	/** Which loader this is, for the report's header. */
	public static String loaderVersion() {
		return "Forge " + net.minecraftforge.common.ForgeVersion.getVersion();
	}

	/** Nothing to go on here; the caller falls back to this class's own location. */
	public static Path ownJar() {
		return null;
	}
}
