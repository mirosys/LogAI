package dev.mirosys.logai;

import java.nio.file.Path;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import dev.mirosys.logai.legacy.ModVersion;

/**
 * What the mod needs from the thing that loaded it, on Forge.
 *
 * <p>Forge does not name the game directory outright, but the settings folder is always
 * right inside it.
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

	/** The mod's own jar, or null if Forge does not list the mod yet. */
	public static Path ownJar() {
		ModContainer container = Loader.instance().getIndexedModList().get(LogAI.MOD_ID);

		if (container == null || container.getSource() == null) {
			return null;
		}

		return container.getSource().toPath().toAbsolutePath();
	}

	/**
	 * Ends the game on the spot, skipping every orderly shutdown. For the test crash.
	 *
	 * <p>Forge intercepts a mod that calls halt() itself and throws instead.
	 */
	public static void halt() {
		FMLCommonHandler.instance().exitJava(1, true);
	}
}
