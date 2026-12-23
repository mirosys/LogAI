package dev.mirosys.logai.legacy;

import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.client.LanguageSupport;
import dev.mirosys.logai.config.AiProvider;
import dev.mirosys.logai.config.Language;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.UriOpener;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * Every screen LogAI shows on 1.8.9 and 1.12.2.
 *
 * <p>The same choices as on the newer versions, in the same words - the translations are
 * shared - but laid out as plain rows of buttons, which is all those versions offer. A
 * row that holds a setting shows its value in its own label and changes it on a click,
 * because there is no widget here that could draw a state of its own.
 */
public final class Menus {
	private Menus() {
	}

	private static LogAIConfig config() {
		return LogAIRuntime.config();
	}

	// ------------------------------------------------------------------ setup

	/** Shown once, the first time the game starts with LogAI in it. */
	public static Menu setupIntro() {
		return Menu.titled("LogAI  -  " + tr("common.brand.by"))
				.say(tr("setup.intro.1"), tr("setup.intro.2"))
				.blank()
				.say(tr("setup.intro.3"), tr("setup.intro.4"))
				.blank()
				.say(tr("setup.intro.5"), tr("setup.intro.6"))
				.row(tr("settings.ai"), new Runnable() {
					@Override
					public void run() {
						LegacyScreens.open(aiChooser(true));
					}
				})
				.build();
	}

	/** Shown when the mod has been set up before but has grown something new since. */
	public static Menu setupUpdate() {
		return Menu.titled(tr("setup.update.title"))
				.say(tr("setup.update.1"), tr("setup.update.2"))
				.blank()
				.say(tr("setup.update.ai") + "  " + config().provider().displayName(),
						tr("setup.update.autoopen") + "  " + onOff(config().autoOpen),
						tr("setup.update.autorestart") + "  " + onOff(config().autoRestart))
				.blank()
				.say(tr("setup.update.question"))
				.row(tr("setup.update.keep"), new Runnable() {
					@Override
					public void run() {
						config().markSetupDone(LogAIRuntime.modVersion());
						done();
					}
				})
				.row(tr("setup.update.again"), new Runnable() {
					@Override
					public void run() {
						LegacyScreens.open(setupIntro());
					}
				})
				.build();
	}

	/** After the AI is picked during setup: a word about being signed in. */
	public static Menu signIn() {
		final AiProvider provider = config().provider();

		return Menu.titled(tr("setup.signin.title"))
				.say(tr("setup.signin.opened.1"), tr("setup.signin.opened.2"),
						tr("setup.signin.opened.3"))
				.blank()
				.say(tr("setup.signin.picked", provider.displayName()))
				.blank()
				.say(tr("setup.signin.warning"), tr("setup.signin.warning.2"))
				.blank()
				.say(tr("setup.signin.ask"))
				.row(tr("setup.signin.open.again"), new Runnable() {
					@Override
					public void run() {
						UriOpener.open(provider.loginUrl());
					}
				})
				.row(tr("setup.signin.done"), new Runnable() {
					@Override
					public void run() {
						LegacyScreens.open(triggers(true));
					}
				})
				.row(tr("setup.signin.no"), new Runnable() {
					@Override
					public void run() {
						LegacyScreens.open(triggers(true));
					}
				})
				.build();
	}

	// ------------------------------------------------------------------ choices

	/**
	 * Which AI to hand the log to.
	 *
	 * @param duringSetup whether this is part of the first run, which decides where the
	 *                    player goes next
	 */
	public static Menu aiChooser(final boolean duringSetup) {
		Menu.Builder menu = Menu.titled(tr("settings.ai.title"))
				.say(tr("settings.ai.body.1"))
				.blank()
				.say(tr("settings.ai.body.2"), tr("settings.ai.body.3"));

		for (final AiProvider provider : AiProvider.values()) {
			menu.row(label(provider.displayName(), provider == config().provider()),
					new Runnable() {
						@Override
						public void run() {
							config().setProvider(provider);
							config().save();

							if (duringSetup) {
								UriOpener.open(provider.loginUrl());
								LegacyScreens.open(signIn());
							} else {
								LegacyScreens.open(settings());
							}
						}
					});
		}

		if (!duringSetup) {
			menu.back(backToSettings());
		}

		return menu.build();
	}

	/** Which ways of ending the game should produce a report. */
	public static Menu triggers(final boolean duringSetup) {
		final LogAIConfig config = config();

		Menu.Builder menu = Menu.titled(tr("triggers.title"))
				.say(tr("triggers.intro"))
				.note(tr("triggers.footer.1"), tr("triggers.footer.2"), tr("triggers.footer.3"))
				.row(new Menu.Row() {
					@Override
					public String label() {
						return toggle(tr("triggers.row.crash"), config.triggerOnCrash);
					}

					@Override
					public void press() {
						config.triggerOnCrash = !config.triggerOnCrash;
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return toggle(tr("triggers.row.altf4"), config.triggerOnAltF4);
					}

					@Override
					public void press() {
						config.triggerOnAltF4 = !config.triggerOnAltF4;
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return toggle(tr("triggers.row.window"), config.triggerOnWindowClose);
					}

					@Override
					public void press() {
						config.triggerOnWindowClose = !config.triggerOnWindowClose;
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return toggle(tr("triggers.row.quit"), config.triggerOnQuit);
					}

					@Override
					public void press() {
						config.triggerOnQuit = !config.triggerOnQuit;
					}
				});

		if (duringSetup) {
			menu.row(tr("triggers.finish"), new Runnable() {
				@Override
				public void run() {
					config.markSetupDone(LogAIRuntime.modVersion());
					done();
				}
			});
		} else {
			menu.row(tr("common.done"), backToSettings()).back(backToSettings());
		}

		return menu.build();
	}

	/** The language the report asks the AI to answer in. */
	public static Menu language(final boolean duringSetup) {
		Menu.Builder menu = Menu.titled(tr("language.title"))
				.say(tr("language.body.1"), tr("language.body.2"))
				.blank()
				.say(tr("language.body.3"), tr("language.body.4"));

		menu.row(label(tr("language.auto"), LanguageSupport.chosen() == Language.AUTO),
				pick(Language.AUTO, duringSetup));

		for (final Language language : Language.values()) {
			if (language == Language.AUTO) {
				continue;
			}

			menu.row(label(language.nativeName(), LanguageSupport.chosen() == language),
					pick(language, duringSetup));
		}

		if (!duringSetup) {
			menu.back(backToSettings());
		}

		return menu.build();
	}

	private static Runnable pick(final Language language, final boolean duringSetup) {
		return new Runnable() {
			@Override
			public void run() {
				LanguageSupport.apply(language);
				config().save();
				LegacyScreens.open(duringSetup ? setupIntro() : settings());
			}
		};
	}

	// ------------------------------------------------------------------ settings

	/** Everything at once, reached from the button on the title screen. */
	public static Menu settings() {
		final LogAIConfig config = config();

		return Menu.titled("LogAI")
				.note(tr("settings.stored"))
				.row(new Menu.Row() {
					@Override
					public String label() {
						return tr("settings.ai") + "  " + config.provider().displayName();
					}

					@Override
					public void press() {
						LegacyScreens.open(aiChooser(false));
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return tr("settings.triggers") + "  "
								+ tr("settings.triggers.count", enabledTriggers());
					}

					@Override
					public void press() {
						LegacyScreens.open(triggers(false));
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return tr("settings.language") + "  " + currentLanguageName();
					}

					@Override
					public void press() {
						LegacyScreens.open(language(false));
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return toggle(tr("settings.autoopen"), config.autoOpen);
					}

					@Override
					public void press() {
						config.autoOpen = !config.autoOpen;
					}
				})
				.row(new Menu.Row() {
					@Override
					public String label() {
						return toggle(tr("settings.autorestart"), config.autoRestart);
					}

					@Override
					public void press() {
						config.autoRestart = !config.autoRestart;
					}
				})
				.row(tr("settings.signin"), new Runnable() {
					@Override
					public void run() {
						UriOpener.open(config.provider().loginUrl());
					}
				})
				.row(tr("settings.setup.again"), new Runnable() {
					@Override
					public void run() {
						config.save();
						LegacyScreens.open(setupIntro());
					}
				})
				.row(tr("settings.test"), new Runnable() {
					@Override
					public void run() {
						// halt() skips the orderly shutdown, so to the watcher this looks
						// exactly like a real hard crash.
						config.save();
						LogAIRuntime.markTestCrash();
						Runtime.getRuntime().halt(1);
					}
				})
				.row(tr("common.done"), new Runnable() {
					@Override
					public void run() {
						done();
					}
				})
				.build();
	}

	// ------------------------------------------------------------------ helpers

	private static Runnable backToSettings() {
		return new Runnable() {
			@Override
			public void run() {
				config().save();
				LegacyScreens.open(settings());
			}
		};
	}

	private static void done() {
		config().save();
		LegacyScreens.close();
	}

	private static String onOff(boolean on) {
		return on ? tr("common.on") : tr("common.off");
	}

	private static String toggle(String name, boolean on) {
		return name + ":  " + onOff(on);
	}

	/** Marks the entry that is currently in force. */
	private static String label(String name, boolean current) {
		return current ? name + "  <" + tr("common.current") + ">" : name;
	}

	private static String currentLanguageName() {
		Language chosen = LanguageSupport.chosen();
		return chosen == Language.AUTO
				? tr("language.auto.current", LanguageSupport.resolved().nativeName())
				: chosen.nativeName();
	}

	private static int enabledTriggers() {
		LogAIConfig config = config();
		int count = 0;

		for (boolean on : new boolean[] { config.triggerOnCrash, config.triggerOnAltF4,
				config.triggerOnWindowClose, config.triggerOnQuit }) {
			if (on) {
				count++;
			}
		}

		return count;
	}
}
