package dev.mirosys.logai;

import java.nio.file.Path;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/**
 * What the mod needs from the thing that loaded it: where the game lives, where its
 * settings go, which version of the mod this is, and where its own jar sits.
 *
 * <p>Fabric answers all of that through its loader. Forge has its own way, which is why
 * this class exists once per platform.
 */
public final class Platform {
	private Platform() {
	}

	public static Path gameDir() {
		return FabricLoader.getInstance().getGameDir();
	}

	public static Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	/** The mod's own version, as the loader read it from the manifest. */
	public static String modVersion() {
		return versionOf(LogAI.MOD_ID);
	}

	/** Which Minecraft this is, for the report's header. */
	public static String gameVersion() {
		return versionOf("minecraft");
	}

	/** Which loader this is, for the report's header. */
	public static String loaderVersion() {
		return "Fabric Loader " + versionOf("fabricloader");
	}

	private static String versionOf(String modId) {
		return FabricLoader.getInstance().getModContainer(modId)
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("unknown");
	}

	/** The mod's own jar, or null if the loader cannot say. */
	public static Path ownJar() {
		ModContainer container = FabricLoader.getInstance().getModContainer(LogAI.MOD_ID)
				.orElse(null);

		if (container == null) {
			return null;
		}

		List<Path> origins = container.getOrigin().getPaths();
		return origins.isEmpty() ? null : origins.get(0).toAbsolutePath();
	}

	/** Ends the game on the spot, skipping every orderly shutdown. For the test crash. */
	public static void halt() {
		Runtime.getRuntime().halt(1);
	}
}
