package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.UriOpener;

/**
 * The settings screen, reached through Mod Menu.
 *
 * <p>The two choices with more than two options - the AI and the triggers - live on
 * sub-screens, so nothing here has to be clicked through.
 */
public class LogAISettingsScreen extends Screen {
	private static final int WIDTH = 250;

	/**
	 * How the rows are placed, picked to suit the window.
	 *
	 * <p>Nine rows of buttons need their room, and a small window - Minecraft started
	 * windowed on a laptop, or a large GUI scale - does not have it. So the spacing is
	 * tightened step by step, the warning line goes, and in the end the Done button
	 * follows the list instead of sitting at the bottom of the screen.
	 *
	 * @param top       where the first row starts
	 * @param rowHeight distance between two rows
	 * @param warning   whether the line about the test button is shown
	 * @param doneY     where the Done button sits
	 */
	private record Layout(int top, int rowHeight, boolean warning, int doneY) {
		private static final int BUTTON_HEIGHT = 20;

		/** The index of the test button: right after the warning line, where there is one. */
		int testRow() {
			return this.warning ? 8 : 7;
		}

		int bottom() {
			return this.top + this.testRow() * this.rowHeight + BUTTON_HEIGHT;
		}

		boolean fits(int height) {
			return this.bottom() <= this.doneY - 6 && this.doneY + BUTTON_HEIGHT <= height - 4;
		}

		static Layout fit(int height) {
			List<Layout> options = List.of(
					new Layout(60, 24, true, height - 34),
					new Layout(44, 22, true, height - 34),
					new Layout(36, 21, false, height - 28),
					new Layout(30, 20, false, height - 24));

			for (Layout option : options) {
				if (option.fits(height)) {
					return option;
				}
			}

			// Nothing fits: let the Done button follow the list rather than overlap it.
			Layout last = options.get(options.size() - 1);
			return new Layout(last.top(), last.rowHeight(), false, last.bottom() + 4);
		}
	}

	private Layout layout = Layout.fit(240);

	private static final List<Component> AI_CHOOSER_BODY = List.of(
			Texts.dim("The AI that opens when Minecraft crashes."),
			Texts.blank(),
			Texts.dim("You need to be signed in to it in your browser -"),
			Texts.dim("LogAI never handles your account itself."));

	private final Screen parent;
	private final LogAIConfig config = LogAIRuntime.config();

	public LogAISettingsScreen(Screen parent) {
		super(Component.literal("LogAI"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = this.width / 2 - WIDTH / 2;
		this.layout = Layout.fit(this.height);
		int top = this.layout.top();
		int rowHeight = this.layout.rowHeight();

		this.addRenderableWidget(Button
				.builder(Texts.dim("AI of choice:  ").append(Texts.emphasis(this.config.provider().displayName())),
						button -> this.minecraft.setScreenAndShow(new AiChooserScreen(this,
								Component.literal("AI of choice"), AI_CHOOSER_BODY,
								provider -> this.minecraft.setScreenAndShow(this))))
				.bounds(left, top, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Texts.dim("What gets you a report:  ").append(Texts.emphasis(enabledTriggers() + " of 4")),
						button -> this.minecraft.setScreenAndShow(TriggerChooserScreen.forSettings(this)))
				.bounds(left, top + rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.autoOpen)
				.create(left, top + 2 * rowHeight, WIDTH, 20,
						Component.literal("Copy and open automatically"),
						(button, value) -> this.config.autoOpen = value));

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.autoRestart)
				.create(left, top + 3 * rowHeight, WIDTH, 20,
						Component.literal("Restart after a crash"),
						(button, value) -> this.config.autoRestart = value));

		this.addRenderableWidget(Button
				.builder(Component.literal("Make sure I am signed in"),
						button -> UriOpener.open(this.config.provider().loginUrl()))
				.bounds(left, top + 4 * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal("Run setup again"), button -> {
					this.config.save();
					this.minecraft.setScreenAndShow(SetupIntroScreen.create(this.parent));
				})
				.bounds(left, top + 5 * rowHeight, WIDTH, 20)
				.build());

		boolean linkSet = this.config.launchLink != null && !this.config.launchLink.isBlank();
		this.addRenderableWidget(Button
				.builder(Texts.dim("Experimental").append(linkSet ? Texts.emphasis(":  1 in use") : Component.empty()),
						button -> {
							this.config.save();
							this.minecraft.setScreenAndShow(new ExperimentalScreen(this));
						})
				.bounds(left, top + 6 * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Texts.warn("Test: crash this game now"), button -> {
					// halt() skips the orderly shutdown, so to the watcher this looks exactly
					// like a real hard crash.
					this.config.save();
					LogAIRuntime.markTestCrash();
					Runtime.getRuntime().halt(1);
				})
				.bounds(left, top + this.layout.testRow() * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.bounds(left, this.layout.doneY(), WIDTH, 20)
				.build());
	}

	private int enabledTriggers() {
		int count = 0;

		for (boolean on : new boolean[] { this.config.triggerOnCrash, this.config.triggerOnAltF4,
				this.config.triggerOnWindowClose, this.config.triggerOnQuit }) {
			if (on) {
				count++;
			}
		}

		return count;
	}

	@Override
	public void onClose() {
		this.config.save();
		this.minecraft.setScreenAndShow(this.parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		int centerX = this.width / 2;
		// Never above the top edge: the tightest layout starts its rows very high up.
		graphics.centeredText(this.font, this.title, centerX,
				Math.max(4, this.layout.top() - 34), 0xFFFFFFFF);

		if (this.layout.warning()) {
			graphics.centeredText(this.font,
					Texts.dim("Settings are stored per instance, in config/logai.json"),
					centerX, this.layout.top() - 20, 0xFFA0A0A0);
			graphics.centeredText(this.font,
					Texts.warn("The test button closes Minecraft on purpose. Save your world first."),
					centerX, this.layout.top() + 7 * this.layout.rowHeight() + 8, 0xFFA0A0A0);
		}
	}
}
