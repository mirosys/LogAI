package dev.mirosys.logai;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;

import dev.mirosys.logai.client.LanguageSupport;
import dev.mirosys.logai.config.LogAIConfig;
import dev.mirosys.logai.watchdog.Jdk8;
import dev.mirosys.logai.watchdog.LauncherDetector;
import dev.mirosys.logai.watchdog.WatchSession;
import dev.mirosys.logai.watchdog.WatcherLauncher;

/**
 * The part of the mod that has to run as early as possible: read the config and start
 * the watcher.
 *
 * <p>On Fabric that is the {@code preLaunch} entrypoint, before Minecraft itself starts, and
 * on Forge the mod's constructor. A crash during loading is covered too that way - that is
 * when things fail most often. Nothing in here may touch Minecraft classes.
 */
public final class LogAIRuntime {
	private static LogAIConfig config;
	private static Path stateDir;
	private static Path markerFile;
	private static String modVersion = "unknown";
	private static WatchSession session;
	private static Path sessionFile;
	private static boolean started;

	private LogAIRuntime() {
	}

	/**
	 * Safe to call more than once: the client entrypoint calls it again in case
	 * {@code preLaunch} did not run for whatever reason.
	 */
	public static synchronized void bootstrap() {
		if (started) {
			return;
		}

		started = true;

		try {
			Path gameDir = Platform.gameDir();
			stateDir = gameDir.resolve("logai");
			markerFile = stateDir.resolve("clean-exit");
			modVersion = Platform.modVersion();

			config = LogAIConfig.load(Platform.configDir().resolve("logai.json"));
			// Every saved change should reach the watcher right away, not on the next start.
			config.onSaved(LogAIRuntime::refreshWatchSession);
			// Every screen from here on speaks the chosen language.
			LanguageSupport.refresh();

			// Leftovers from the previous session mean nothing to this one.
			deleteQuietly(markerFile);
			deleteQuietly(stateDir.resolve("test-crash"));
			forgetRestartFiles();

			startWatcher(gameDir);
		} catch (Throwable failure) {
			// A broken crash reporter must never keep the game from starting.
			LogAI.LOGGER.error("LogAI could not start up, crashes will not be reported", failure);

			if (config == null) {
				config = LogAIConfig.load(Platform.configDir().resolve("logai.json"));
			}
		}
	}

	public static LogAIConfig config() {
		if (config == null) {
			bootstrap();
		}

		return config;
	}

	public static String modVersion() {
		return modVersion;
	}

	public static Path markerFile() {
		return markerFile;
	}

	/**
	 * Leaves a note for the watcher that the next crash is deliberate. Otherwise the report
	 * would send the AI looking for a cause that does not exist.
	 */
	public static void markTestCrash() {
		try {
			Files.createDirectories(stateDir);
			Jdk8.writeText(stateDir.resolve("test-crash"), Long.toString(System.currentTimeMillis()));
		} catch (IOException e) {
			LogAI.LOGGER.warn("Could not write the test-crash marker", e);
		}
	}

	private static void startWatcher(Path gameDir) {
		sessionFile = stateDir.resolve("watch-session.properties");

		session = new WatchSession();
		session.pid = Jdk8.currentPid();
		session.gameDir = gameDir;
		session.logFile = gameDir.resolve("logs").resolve("latest.log");
		session.markerFile = markerFile;
		session.testMarkerFile = stateDir.resolve("test-crash");
		session.reportDir = stateDir.resolve("reports");
		session.launcher = config.launcherOverride == null || config.launcherOverride.trim().isEmpty()
				? LauncherDetector.detect(gameDir)
				: config.launcherOverride;
		session.minecraftVersion = Platform.gameVersion();
		session.loaderVersion = Platform.loaderVersion();
		session.modVersion = modVersion;
		session.startedAt = System.currentTimeMillis();
		applySettings(session);

		try {
			WatcherLauncher.start(session, sessionFile);
		} catch (IOException e) {
			LogAI.LOGGER.error("Could not start the crash watcher, crashes will not be reported", e);
		}
	}

	private static void applySettings(WatchSession target) {
		target.provider = config.provider();
		// Resolved here: the watcher process has no Minecraft to ask what AUTO means.
		target.language = LanguageSupport.resolved();
		target.triggerOnCrash = config.triggerOnCrash;
		target.triggerOnAltF4 = config.triggerOnAltF4;
		target.triggerOnWindowClose = config.triggerOnWindowClose;
		target.triggerOnQuit = config.triggerOnQuit;
	}

	/**
	 * Catches up with the language Minecraft is set to.
	 *
	 * <p>The mod starts before there is a game to ask, so until then "Automatic" can only
	 * go by the system's language. Called whenever the title screen is up, which also
	 * covers someone changing the language in between.
	 */
	public static void followGameLanguage() {
		LanguageSupport.refresh();

		if (session != null && session.language != LanguageSupport.resolved()) {
			refreshWatchSession();
		}
	}

	/**
	 * Writes the changed settings out for the watcher that is already running.
	 *
	 * <p>Without this every change would only take effect on the next game start: the
	 * watcher gets its values as a snapshot at startup, and after a crash it is the only
	 * one still alive. So it re-reads the file at that moment.
	 */
	private static void refreshWatchSession() {
		if (session == null || sessionFile == null) {
			return;
		}

		applySettings(session);

		try {
			session.write(sessionFile);
		} catch (IOException e) {
			LogAI.LOGGER.warn("Could not hand the changed settings to the watcher", e);
		}
	}

	/**
	 * Clears out what versions up to 0.3.0 kept for restarting the game. One of those files
	 * held the full command line, access token included - no reason to leave it lying around.
	 */
	private static void forgetRestartFiles() {
		if (!Files.isDirectory(stateDir)) {
			return;
		}

		deleteQuietly(stateDir.resolve("restart.log"));
		deleteQuietly(stateDir.resolve("pending-auto-open"));

		try (DirectoryStream<Path> files = Files.newDirectoryStream(stateDir, "restart-command*")) {
			for (Path file : files) {
				deleteQuietly(file);
			}
		} catch (IOException | RuntimeException e) {
			LogAI.LOGGER.warn("Could not clear out old restart files", e);
		}
	}

	private static void deleteQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException e) {
			LogAI.LOGGER.warn("Could not remove {}", path, e);
		}
	}
}
