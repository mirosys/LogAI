package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * The four kinds of shutdown, each with its own on/off switch.
 *
 * <p>Used twice: as the last setup step and as a settings sub-screen. The only difference
 * is what the final button says and does.
 */
public class TriggerChooserScreen extends SetupScreen {
	private static final int ROW_HEIGHT = 24;
	/** Packed closer together when the window is too short for the usual spacing. */
	private static final int ROW_HEIGHT_TIGHT = 21;
	private static final int ROWS = 4;
	private static final int WIDTH = 250;

	private final Component doneLabel;
	private final boolean finishesSetup;

	private TriggerChooserScreen(Screen parent, Component doneLabel, boolean finishesSetup) {
		super(parent, tr("triggers.title"));
		this.doneLabel = doneLabel;
		this.finishesSetup = finishesSetup;
	}

	/** Last setup step: the button leads into the game. */
	public static TriggerChooserScreen forSetup(Screen parent) {
		return new TriggerChooserScreen(parent, Component.literal(tr("triggers.finish")), true);
	}

	/** Settings sub-screen: the button leads back. */
	public static TriggerChooserScreen forSettings(Screen parent) {
		return new TriggerChooserScreen(parent, Component.literal(tr("common.done")), false);
	}

	@Override
	protected List<Component> body() {
		return List.of(
				Texts.emphasis(tr("triggers.intro")),
				Texts.blank(),
				Texts.term(tr("triggers.crash.term"), " " + tr("triggers.crash.rest")),
				Texts.term(tr("triggers.altf4.term"), " " + tr("triggers.altf4.rest")),
				Texts.term(tr("triggers.window.term"), " " + tr("triggers.window.rest")),
				Texts.term(tr("triggers.quit.term"), " " + tr("triggers.quit.rest")));
	}

	@Override
	protected int buttonTop() {
		return this.height - (this.tight() ? 30 : 40) - ROWS * this.rowHeight();
	}

	private int rowHeight() {
		return this.tight() ? ROW_HEIGHT_TIGHT : ROW_HEIGHT;
	}

	@Override
	protected void init() {
		int left = this.width / 2 - WIDTH / 2;
		int top = this.buttonTop();
		int rowHeight = this.rowHeight();

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.triggerOnCrash)
				.create(left, top, WIDTH, 20,
						Texts.emphasis(tr("triggers.row.crash")).append(Texts.dim(" " + tr("triggers.row.crash.hint"))),
						(button, value) -> this.config.triggerOnCrash = value));

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.triggerOnAltF4)
				.create(left, top + rowHeight, WIDTH, 20, Component.literal(tr("triggers.row.altf4")),
						(button, value) -> this.config.triggerOnAltF4 = value));

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.triggerOnWindowClose)
				.create(left, top + 2 * rowHeight, WIDTH, 20,
						Component.literal(tr("triggers.row.window")),
						(button, value) -> this.config.triggerOnWindowClose = value));

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.triggerOnQuit)
				.create(left, top + 3 * rowHeight, WIDTH, 20,
						Texts.emphasis(tr("triggers.row.quit")).append(Texts.warn(" " + tr("triggers.row.quit.hint"))),
						(button, value) -> this.config.triggerOnQuit = value));

		this.addRenderableWidget(Button
				.builder(this.doneLabel, button -> this.leave())
				.bounds(left, this.height - 34, WIDTH, 20)
				.build());
	}

	@Override
	protected List<Component> footer() {
		if (!this.finishesSetup) {
			return List.of();
		}

		return List.of(
				Texts.dim(tr("triggers.footer.1")),
				Texts.emphasis(tr("triggers.footer.2")).append(Texts.dim("  " + tr("triggers.footer.3"))));
	}

	private void leave() {
		if (this.finishesSetup) {
			this.finishSetup();
			return;
		}

		this.config.save();
		this.minecraft.setScreenAndShow(this.parent);
	}

	@Override
	public void onClose() {
		// The defaults are sensible, so closing may pass here.
		this.leave();
	}
}
