package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.watchdog.UriOpener;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * Step 2: insist that the user is signed in.
 *
 * <p>Landing on a login page at the moment of a crash makes the whole mod pointless, so
 * this is a deliberate choice, not a passing hint.
 */
public class SetupSignInScreen extends SetupScreen {
	/** Once the login page has been opened, the choices change. */
	private boolean openedLoginPage;

	public SetupSignInScreen(Screen parent) {
		super(parent, tr("setup.signin.title"));
	}

	@Override
	protected List<Component> body() {
		String ai = this.config.provider().displayName();

		if (this.openedLoginPage) {
			return List.of(
					Texts.emphasis(tr("setup.signin.opened.1", ai)),
					Texts.blank(),
					Texts.dim(tr("setup.signin.opened.2")),
					Texts.dim(tr("setup.signin.opened.3")));
		}

		return List.of(
				Texts.dim(tr("setup.signin.picked") + " ").append(Texts.emphasis(ai)),
				Texts.blank(),
				Texts.warn(tr("setup.signin.warning")),
				Texts.dim(tr("setup.signin.warning.2")),
				Texts.blank(),
				Texts.dim(tr("setup.signin.ask")));
	}

	@Override
	protected void init() {
		int left = this.width / 2 - 130;
		int top = this.buttonTop();

		if (this.openedLoginPage) {
			this.addRenderableWidget(Button
					.builder(Component.literal(tr("setup.signin.open.again")),
							button -> UriOpener.open(this.config.provider().loginUrl()))
					.bounds(left, top, 260, 20)
					.build());

			this.addRenderableWidget(Button
					.builder(Component.literal(tr("setup.signin.done")), button -> this.next())
					.bounds(left, top + 30, 260, 20)
					.build());
			return;
		}

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("setup.signin.no")), button -> {
					UriOpener.open(this.config.provider().loginUrl());
					this.openedLoginPage = true;
					this.rebuildWidgets();
				})
				.bounds(left, top, 260, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("setup.signin.yes")),
						button -> this.next())
				.bounds(left, top + 24, 260, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("common.back")),
						button -> this.minecraft.setScreenAndShow(SetupIntroScreen.create(this.parent)))
				.bounds(left, top + 54, 260, 20)
				.build());
	}

	private void next() {
		this.config.save();
		this.minecraft.setScreenAndShow(TriggerChooserScreen.forSetup(this.parent));
	}

	@Override
	public void onClose() {
		// Closing does not count as done; the question comes back on the next start.
		this.config.save();
		this.minecraft.setScreenAndShow(this.parent);
	}
}
