package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.config.Language;
import dev.mirosys.logai.config.Strings;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * The language list. Clicking one picks it and goes back - there is no confirm button,
 * the whole screen switches language under your finger and that is the confirmation.
 *
 * <p>Every language stands in its own writing, because that is what a speaker of it looks
 * for in a list: "Deutsch", not "German".
 */
public class LanguageChooserScreen extends SetupScreen {
	private static final int ROW_HEIGHT = 22;
	private static final int ROW_HEIGHT_TIGHT = 20;
	/** Gap between two columns. */
	private static final int GAP = 4;
	private static final int MAX_WIDTH = 150;
	/** Below this window width three columns would be too narrow to read. */
	private static final int THREE_COLUMNS_ABOVE = 330;

	/** True during the setup, where picking a language leads on instead of back. */
	private final boolean duringSetup;

	public LanguageChooserScreen(Screen parent) {
		this(parent, false);
	}

	private LanguageChooserScreen(Screen parent, boolean duringSetup) {
		super(parent, tr("language.title"));
		this.duringSetup = duringSetup;
	}

	/** The first setup step: everything after it is read in the language picked here. */
	public static Screen forSetup(Screen parent) {
		return new LanguageChooserScreen(parent, true);
	}

	/** What the settings row shows, with Automatic naming the language it landed on. */
	public static String currentName() {
		Language chosen = LanguageSupport.chosen();

		return chosen == Language.AUTO
				? tr("language.auto.current", Strings.language().nativeName())
				: chosen.nativeName();
	}

	@Override
	protected List<Component> body() {
		return List.of(
				Texts.emphasis(tr("language.body.1")),
				Texts.blank(),
				Texts.dim(tr("language.body.2")),
				Texts.dim(tr("language.body.3")),
				Texts.blank(),
				Texts.dim(tr("language.body.4")));
	}

	@Override
	protected int buttonTop() {
		int bottom = this.duringSetup ? 36 : (this.tight() ? 12 : 22);
		return this.height - bottom - this.rows() * this.rowHeight();
	}

	/** Three columns where the window is wide enough, two where it is not. */
	private int columns() {
		return this.width >= THREE_COLUMNS_ABOVE ? 3 : 2;
	}

	private int rows() {
		int columns = this.columns();
		return (Language.values().length + columns - 1) / columns;
	}

	private int buttonWidth() {
		int columns = this.columns();
		int available = Math.min(this.width - 20, columns * MAX_WIDTH + (columns - 1) * GAP);
		return (available - (columns - 1) * GAP) / columns;
	}

	private int rowHeight() {
		return this.tight() ? ROW_HEIGHT_TIGHT : ROW_HEIGHT;
	}

	@Override
	protected void init() {
		int columns = this.columns();
		int buttonWidth = this.buttonWidth();
		int blockWidth = columns * buttonWidth + (columns - 1) * GAP;

		if (this.duringSetup) {
			this.addRenderableWidget(Button
					.builder(Component.literal(tr("language.continue")),
							button -> this.minecraft.setScreenAndShow(SetupIntroScreen.create(this.parent)))
					.bounds(this.width / 2 - blockWidth / 2, this.height - 26, blockWidth, 20)
					.build());
		}

		int left = this.width / 2 - blockWidth / 2;
		int top = this.buttonTop();
		int rowHeight = this.rowHeight();
		Language chosen = LanguageSupport.chosen();
		Language[] languages = Language.values();

		for (int i = 0; i < languages.length; i++) {
			Language language = languages[i];
			String name = language == Language.AUTO ? tr("language.auto") : language.nativeName();
			Component label = language == chosen
					? Texts.emphasis(name).append(Texts.dim("  " + tr("common.current")))
					: Component.literal(name);

			int x = left + (i % columns) * (buttonWidth + GAP);
			int y = top + (i / columns) * rowHeight;

			this.addRenderableWidget(Button
					.builder(label, button -> this.pick(language))
					.bounds(x, y, buttonWidth, 20)
					.build());
		}
	}

	private void pick(Language language) {
		LanguageSupport.apply(language);
		this.config.save();
		// Built anew rather than closed: title, text and list are all in the new language
		// at once, which is the clearest proof that the click did what it said.
		this.minecraft.setScreenAndShow(new LanguageChooserScreen(this.parent, this.duringSetup));
	}

	@Override
	public void onClose() {
		this.config.save();

		if (this.duringSetup) {
			this.minecraft.setScreenAndShow(SetupIntroScreen.create(this.parent));
			return;
		}

		this.minecraft.setScreenAndShow(this.parent);
	}
}
