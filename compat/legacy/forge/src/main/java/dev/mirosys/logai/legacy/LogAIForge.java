package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.LogAIRuntime;

/** Everything that needs Minecraft, on Forge for 1.8.9 and 1.12.2. */
@Mod(modid = LogAI.MOD_ID, name = "LogAI", version = ModVersion.VERSION, clientSideOnly = true,
		acceptedMinecraftVersions = ModVersion.MINECRAFT)
public final class LogAIForge {
	/** Keeps the setup from reappearing right after it was closed. */
	private static boolean setupShown;
	private static boolean settingsWanted;

	private boolean broken;

	@Mod.EventHandler
	public void preInit(FMLPreInitializationEvent event) {
		LogAIRuntime.bootstrap();
		LegacyScreens.use(new ForgeScreens());
		ExitWatch.start(new RunningGame());
		FMLCommonHandler.instance().bus().register(this);
	}

	static void openSettingsSoon() {
		settingsWanted = true;
	}

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event) {
		if (this.broken || event.phase != TickEvent.Phase.END) {
			return;
		}

		try {
			tick(Minecraft.getMinecraft());
		} catch (Throwable failure) {
			// Never take the game along, and never fill its log either.
			this.broken = true;
			LogAI.LOGGER.warn("LogAI's screens are off for this session", failure);
		}
	}

	private static void tick(Minecraft client) throws ReflectiveOperationException {
		if (!(client.currentScreen instanceof GuiMainMenu)) {
			return;
		}

		LogAIRuntime.followGameLanguage();
		SettingsButton.addTo(client.currentScreen);

		if (settingsWanted) {
			settingsWanted = false;
			LegacyScreens.open(Menus.settings());
		} else if (!setupShown && LogAIRuntime.config().needsSetup(LogAIRuntime.modVersion())) {
			setupShown = true;
			LegacyScreens.open(Menus.firstScreen());
		}
	}

	private static final class RunningGame implements ExitWatch.Game {
		private Field running;

		@Override
		public boolean running() throws Exception {
			Minecraft client = Minecraft.getMinecraft();

			if (client == null) {
				// Still on its way up.
				return true;
			}

			if (this.running == null) {
				this.running = GameFields.find(Minecraft.class, "field_71425_J", "running");
			}

			return this.running.getBoolean(client);
		}

		@Override
		public boolean inWorld() {
			Minecraft client = Minecraft.getMinecraft();
			return client != null && Worlds.loaded(client);
		}
	}
}
