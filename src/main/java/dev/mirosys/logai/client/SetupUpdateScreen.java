package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.LogAIRuntime;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * Shown after an update instead of the full setup: keep the existing settings, or go
 * through everything again.
 */
public class SetupUpdateScreen extends SetupScreen {
	public SetupUpdateScreen(Screen parent) {
		super(parent, Texts.brand().append(Texts.dim(" - " + tr("setup.update.title"))));
	}

	@Override
	protected List<Component> body() {
		return List.of(
				Texts.dim(tr("setup.update.1", LogAIRuntime.modVersion())),
				Texts.blank(),
				Texts.emphasis(tr("setup.update.2")),
				Texts.dim(tr("setup.update.ai") + " ").append(Texts.emphasis(this.config.provider().displayName())),
				Texts.dim(tr("setup.update.autoopen") + " ").append(onOff(this.config.autoOpen)),
				Texts.dim(tr("setup.update.autorestart") + " ").append(onOff(this.config.autoRestart)),
				Texts.blank(),
				Texts.warn(tr("setup.update.question")));
	}

	private static Component onOff(boolean value) {
		return Texts.emphasis(tr(value ? "common.on" : "common.off"));
	}

	@Override
	protected void init() {
		int left = this.width / 2 - 110;
		int top = this.buttonTop();

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("setup.update.keep")), button -> this.finishSetup())
				.bounds(left, top, 220, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("setup.update.again")),
						button -> this.minecraft.setScreenAndShow(SetupIntroScreen.create(this.parent)))
				.bounds(left, top + 30, 220, 20)
				.build());
	}

	@Override
	public void onClose() {
		// Closing means: everything stays as it was.
		this.finishSetup();
	}
}
