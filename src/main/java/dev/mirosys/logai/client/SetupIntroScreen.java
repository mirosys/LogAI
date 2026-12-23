package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * Step 1: explain what the mod does and let the user pick an AI. Picking one is the
 * "continue" button.
 */
public final class SetupIntroScreen {
	private SetupIntroScreen() {
	}

	private static List<Component> body() {
		return List.of(
				Texts.emphasis(tr("setup.intro.1")),
				Texts.blank(),
				Texts.dim(tr("setup.intro.2")),
				Texts.dim(tr("setup.intro.3")),
				Texts.blank(),
				Texts.term(tr("setup.intro.4"), " " + tr("setup.intro.5")),
				Texts.blank(),
				Texts.warn(tr("setup.intro.6")));
	}

	public static Screen create(Screen parent) {
		return new AiChooserScreen(parent, Texts.brand(), body(),
				provider -> Minecraft.getInstance().setScreenAndShow(new SetupSignInScreen(parent)));
	}
}
