package dev.mirosys.logai;

import java.nio.file.Path;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.versions.forge.ForgeVersion;

/** What the mod needs from the thing that loaded it, on Forge for 1.21.5 and newer. */
public final class Platform {
	private static IModInfo self;

	private Platform() {
	}

	/**
	 * Forge hands a mod its own details when it creates it. Asking for them later works
	 * too, but not the same way on every version.
	 */
	static void use(IModInfo info) {
		self = info;
	}

	public static Path gameDir() {
		return FMLPaths.GAMEDIR.get();
	}

	public static Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	/** The mod's own version, as Forge read it from the manifest. */
	public static String modVersion() {
		return self == null ? "unknown" : self.getVersion().toString();
	}

	/** Which Minecraft this is, for the report's header. */
	public static String gameVersion() {
		return FMLLoader.versionInfo().mcVersion();
	}

	/** Which loader this is, for the report's header. */
	public static String loaderVersion() {
		return "Forge " + ForgeVersion.getVersion();
	}

	/** The mod's own jar, or null if Forge cannot say. */
	public static Path ownJar() {
		return self == null ? null : self.getOwningFile().getFile().getFilePath().toAbsolutePath();
	}

	/** Ends the game on the spot, skipping every orderly shutdown. For the test crash. */
	public static void halt() {
		Runtime.getRuntime().halt(1);
	}
}
