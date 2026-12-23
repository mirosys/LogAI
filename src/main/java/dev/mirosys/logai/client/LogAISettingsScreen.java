package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.UriOpener;

import static dev.mirosys.logai.config.Strings.tr;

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
	 * <p>Ten rows of buttons need their room, and a small window - Minecraft started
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
			return this.warning ? 9 : 8;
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
				.builder(Texts.dim(tr("settings.ai") + "  ").append(Texts.emphasis(this.config.provider().displayName())),
						button -> this.minecraft.setScreenAndShow(new AiChooserScreen(this,
								Component.literal(tr("settings.ai.title")), aiChooserBody(),
								provider -> this.minecraft.setScreenAndShow(this))))
				.bounds(left, top, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Texts.dim(tr("settings.triggers") + "  ")
								.append(Texts.emphasis(tr("settings.triggers.count", enabledTriggers()))),
						button -> this.minecraft.setScreenAndShow(TriggerChooserScreen.forSettings(this)))
				.bounds(left, top + rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Texts.dim(tr("settings.language") + "  ").append(Texts.emphasis(LanguageChooserScreen.currentName())),
						button -> this.minecraft.setScreenAndShow(new LanguageChooserScreen(this)))
				.bounds(left, top + 2 * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.autoOpen)
				.create(left, top + 3 * rowHeight, WIDTH, 20,
						Component.literal(tr("settings.autoopen")),
						(button, value) -> this.config.autoOpen = value));

		this.addRenderableWidget(CycleButton.onOffBuilder(this.config.autoRestart)
				.create(left, top + 4 * rowHeight, WIDTH, 20,
						Component.literal(tr("settings.autorestart")),
						(button, value) -> this.config.autoRestart = value));

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("settings.signin")),
						button -> UriOpener.open(this.config.provider().loginUrl()))
				.bounds(left, top + 5 * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("settings.setup.again")), button -> {
					this.config.save();
					this.minecraft.setScreenAndShow(SetupIntroScreen.create(this.parent));
				})
				.bounds(left, top + 6 * rowHeight, WIDTH, 20)
				.build());

		boolean linkSet = this.config.launchLink != null && !this.config.launchLink.isBlank();
		this.addRenderableWidget(Button
				.builder(Texts.dim(tr("settings.experimental"))
								.append(linkSet ? Texts.emphasis(":  " + tr("settings.experimental.inuse")) : Component.empty()),
						button -> {
							this.config.save();
							this.minecraft.setScreenAndShow(new ExperimentalScreen(this));
						})
				.bounds(left, top + 7 * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Texts.warn(tr("settings.test")), button -> {
					// halt() skips the orderly shutdown, so to the watcher this looks exactly
					// like a real hard crash.
					this.config.save();
					LogAIRuntime.markTestCrash();
					Runtime.getRuntime().halt(1);
				})
				.bounds(left, top + this.layout.testRow() * rowHeight, WIDTH, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("common.done")), button -> this.onClose())
				.bounds(left, this.layout.doneY(), WIDTH, 20)
				.build());
	}

	private static List<Component> aiChooserBody() {
		return List.of(
				Texts.dim(tr("settings.ai.body.1")),
				Texts.blank(),
				Texts.dim(tr("settings.ai.body.2")),
				Texts.dim(tr("settings.ai.body.3")));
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
			graphics.centeredText(this.font, Texts.dim(tr("settings.stored")),
					centerX, this.layout.top() - 20, 0xFFA0A0A0);
			graphics.centeredText(this.font, Texts.warn(tr("settings.test.warning")),
					centerX, this.layout.top() + 8 * this.layout.rowHeight() + 8, 0xFFA0A0A0);
		}
	}
}
