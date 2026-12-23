package dev.mirosys.logai;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

import dev.mirosys.logai.client.LogAISettingsScreen;

/**
 * The way in on Forge, for 1.21.5 and newer.
 *
 * <p>Forge has nothing as early as Fabric's preLaunch: the first a mod hears of the game is
 * this constructor, once every mod has been found and the loading has begun. Whatever goes
 * wrong before that happens without LogAI.
 */
@Mod(LogAI.MOD_ID)
public final class LogAIForge {
	public LogAIForge(FMLJavaModLoadingContext context) {
		if (FMLEnvironment.dist != Dist.CLIENT) {
			// A dedicated server has no screen for a dialog.
			return;
		}

		Platform.use(context.getContainer().getModInfo());
		LogAIRuntime.bootstrap();
		Client.register(context);
	}

	/** Apart from the rest, so that a server never loads a class it does not have. */
	private static final class Client {
		private static void register(FMLJavaModLoadingContext context) {
			ForgeEvents.register();

			// The "Config" button in Forge's own list of mods.
			context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
					() -> new ConfigScreenHandler.ConfigScreenFactory(
							(client, parent) -> new LogAISettingsScreen(parent)));
		}
	}
}
