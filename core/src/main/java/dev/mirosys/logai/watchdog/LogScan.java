package dev.mirosys.logai.watchdog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One pass over the logs, so the report can say what is in them instead of guessing.
 *
 * <p>The marker file says how the process ended; this says what the game wrote before it
 * did. Three outcomes matter, and they are not the same thing: a real crash report, an
 * error without a crash report, and genuinely nothing. Only the last one justifies
 * talking about freezes, drivers or memory.
 *
 * <p>Both logs are read. The crash report often exists only in the launcher's own log,
 * because the game was already past its own logger when it died.
 */
public final class LogScan {
	private final boolean crashReport;
	/** Which file the crash report was found in, or null if there is none. */
	private final String crashReportSource;
	private final boolean errors;
	/** The best guess at what broke, or null if the logs do not name anything. */
	private final String culprit;
	/** Other mods that turned up in error lines, without the culprit. */
	private final List<String> otherMods;
	private final List<String> highlights;
	private final GamePhase phase;

	public LogScan(boolean crashReport, String crashReportSource, boolean errors, String culprit,
			List<String> otherMods, List<String> highlights, GamePhase phase) {
		this.crashReport = crashReport;
		this.crashReportSource = crashReportSource;
		this.errors = errors;
		this.culprit = culprit;
		this.otherMods = otherMods;
		this.highlights = highlights;
		this.phase = phase;
	}

	public boolean crashReport() {
		return crashReport;
	}

	public String crashReportSource() {
		return crashReportSource;
	}

	public boolean errors() {
		return errors;
	}

	public String culprit() {
		return culprit;
	}

	public List<String> otherMods() {
		return otherMods;
	}

	public List<String> highlights() {
		return highlights;
	}

	public GamePhase phase() {
		return phase;
	}


	/** How far the game had got when the log ends. */
	public enum GamePhase {
		/** Still loading - Minecraft's shutdown code never runs here, so its absence proves nothing. */
		STARTING("the game was still starting up"),
		/** Window and sound were up, so it reached the menus at least. */
		RUNNING("the game had finished starting and was running"),
		/** A world or server was loaded. */
		IN_WORLD("the game was in a world or on a server");

		private final String description;

		GamePhase(String description) {
			this.description = description;
		}

		public String description() {
			return description;
		}
	}

	private static final String CRASH_REPORT_HEADER = "---- Minecraft Crash Report ----";

	/** Lines that name a crash. Finding one of these settles it. */
	private static final List<String> CRASH_MARKERS = Arrays.asList(
			CRASH_REPORT_HEADER,
			"A fatal error has been detected by the Java Runtime Environment",
			"Minecraft has crashed!",
			"Failed to start Minecraft",
			"Exception in server tick loop",
			"Exception caught in server tick loop",
			"Unreported exception thrown!");

	/**
	 * Who to blame, in order of how much the line is worth.
	 *
	 * <p>The deepest {@code Caused by:} is the best answer there is: it is the bottom of
	 * the stack, past every mod that only passed the failure on. A mixin that failed to
	 * apply comes next. {@code provided by '...'} is last on purpose - it names the mod
	 * whose entrypoint was running, which is usually the victim, not the cause.
	 */
	private static final Pattern FROM_MOD = Pattern.compile("from mod ([\\w.+-]+)");
	private static final Pattern MIXIN_APPLY =
			Pattern.compile("Mixin apply for mod ([\\w.+-]+) failed");
	private static final Pattern PROVIDED_BY = Pattern.compile("provided by '([^']+)'");
	/** Newer Forge, when a mod breaks while it is being loaded. Leaves nothing to guess. */
	private static final Pattern FAILED_TO_LOAD =
			Pattern.compile("Failed to create mod instance\\. ModID: ([\\w.+-]+)");
	/** Newer Forge names the mod in every stack frame: "at TRANSFORMER/somemod@1.2.3/...". */
	private static final Pattern MOD_FRAME = Pattern.compile("^\\s+at TRANSFORMER/([\\w.+-]+)@");

	/** A stack frame, i.e. the indented "at package.Class.method(File.java:12)" lines. */
	private static final Pattern STACK_FRAME = Pattern.compile("^\\s+at [\\w$.<>/]+\\(");
	/** Minecraft's own "Connecting to <host>, <port>", not any mod saying "connecting to". */
	private static final Pattern JOINING_SERVER = Pattern.compile("Connecting to \\S+, \\d+");
	/** Minecraft's own line on joining a world, not a mod loading something of its own. */
	private static final Pattern ADVANCEMENTS = Pattern.compile("Loaded \\d+ advancements");
	/**
	 * An ordinary log line. A crash report's own lines carry no timestamp. Newer Forge puts
	 * the date in front, with the month in the system's language: "[23Dec2026 16:18:27.803]".
	 */
	private static final Pattern TIMESTAMPED =
			Pattern.compile("^\\[(?:\\S+ )?\\d{2}:\\d{2}:\\d{2}[.\\]]");
	/** Where a session begins, so an appended log is only read from its last one. */
	private static final List<String> SESSION_START = Arrays.asList(
			"Loading Minecraft ", "Setting user: ");

	/** Lines worth lifting to the top of the report. */
	private static final List<String> HIGHLIGHTS = Arrays.asList(
			"Mixin apply for mod",
			"Mixin prepare failed",
			"Mixin transformation of",
			"Could not execute entrypoint stage",
			"Failed to create mod instance",
			"Incompatible mod set",
			"requires any version of",
			"Exception in thread",
			"Caused by:");

	/** Mod ids that only ever carry the message, never cause it. */
	private static final Set<String> NEVER_THE_CULPRIT = Jdk8.setOf("minecraft", "fabricloader", "java",
			"forge", "net.minecraftforge.forge");

	/** Keep the report readable: a handful of lines is a lead, fifty is another log. */
	private static final int MAX_HIGHLIGHTS = 8;
	private static final int MAX_OTHER_MODS = 5;
	/** Mixin writes single lines hundreds of characters long; the start says enough. */
	private static final int MAX_HIGHLIGHT_LENGTH = 320;

	public static LogScan of(Path mainLog) {
		return of(mainLog, null);
	}

	public static LogScan of(Path mainLog, Path launcherLog) {
		Scanner scanner = new Scanner();
		scanner.read(mainLog);
		scanner.read(launcherLog);
		return scanner.result();
	}

	/** True when the logs hold something to read, whether or not it is a crash report. */
	public boolean anythingFound() {
		return crashReport || errors;
	}

	/** Collects the findings across both files; the launcher log is read last. */
	private static final class Scanner {
		private boolean crashReport;
		private String crashReportSource;
		private boolean errors;
		private boolean insideCrashReport;

		private String failedToLoad;
		private String deepestCause;
		private String failedMixin;
		private String crashingMod;
		private String erroringMod;
		private String runningEntrypoint;
		private String crashDescription;

		private final Set<String> mods = new LinkedHashSet<>();
		private final List<String> highlights = new ArrayList<>();
		/** The same line turns up in both logs, with a different prefix each time. */
		private final Set<String> seenMessages = new LinkedHashSet<>();
		private GamePhase phase = GamePhase.STARTING;

		void read(Path file) {
			if (file == null || !Files.isReadable(file)) {
				return;
			}

			List<String> lines;

			try {
				lines = Jdk8.lines(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
			} catch (IOException | OutOfMemoryError e) {
				return;
			}

			String name = String.valueOf(file.getFileName());
			insideCrashReport = false;

			for (int i = lastSessionStart(lines); i < lines.size(); i++) {
				scan(lines.get(i), name);
			}
		}

		/**
		 * Where this game's own output begins. Most launchers start their log afresh
		 * every time, but one that appends would otherwise hand us the crash report of a
		 * session that ended hours ago - and that one would be blamed for this one.
		 */
		private static int lastSessionStart(List<String> lines) {
			for (int i = lines.size() - 1; i > 0; i--) {
				String line = lines.get(i);

				if (SESSION_START.stream().anyMatch(line::contains)) {
					return i;
				}
			}

			return 0;
		}

		private void scan(String line, String fileName) {
			String stripped = line.trim();

			if (line.contains(CRASH_REPORT_HEADER)) {
				insideCrashReport = true;
			} else if (insideCrashReport && TIMESTAMPED.matcher(stripped).find()) {
				// Normal logging has resumed, so the report is over. Without this every
				// later line would count as part of the failure.
				insideCrashReport = false;
			}

			if (!crashReport && CRASH_MARKERS.stream().anyMatch(line::contains)) {
				crashReport = true;
				crashReportSource = fileName;
			}

			// Everything inside a crash report is part of the failure, and a "Caused by:"
			// line carries no log level of its own. Everything else has to say ERROR.
			boolean cause = stripped.startsWith("Caused by:") || stripped.startsWith("Suppressed:");
			boolean severe = cause || insideCrashReport || isSevere(line);

			if (severe || STACK_FRAME.matcher(line).find()) {
				errors = true;
			}

			if (crashDescription == null && stripped.startsWith("Description: ")) {
				crashDescription = stripped.substring("Description: ".length()).trim();
			}

			if (severe) {
				collectBlame(line, cause);
			}

			if (crashReport && crashingMod == null) {
				collectCrashingMod(line, stripped);
			}

			GamePhase reached = phaseOf(line);

			if (reached != null && reached.ordinal() > phase.ordinal()) {
				phase = reached;
			}

			// Only severe lines: a mixin that failed at WARN level is a mod misbehaving,
			// not the reason the game died, and quoting it at the top points the wrong way.
			if (severe && highlights.size() < MAX_HIGHLIGHTS
					&& HIGHLIGHTS.stream().anyMatch(line::contains)
					&& seenMessages.add(message(stripped))) {
				highlights.add(shorten(stripped));
			}
		}

		/**
		 * The first mod in the stack of the crash itself. Only from the crash on: the
		 * stack traces before it are failures the game survived.
		 */
		private void collectCrashingMod(String line, String stripped) {
			Matcher frame = MOD_FRAME.matcher(line);

			if (!frame.find() || !usable(frame.group(1))) {
				return;
			}

			crashingMod = frame.group(1);
			mods.add(crashingMod);

			if (highlights.size() < MAX_HIGHLIGHTS) {
				highlights.add(shorten(stripped));
			}
		}

		private void collectBlame(String line, boolean cause) {
			Matcher broken = FAILED_TO_LOAD.matcher(line);
			Matcher fromMod = FROM_MOD.matcher(line);
			Matcher mixin = MIXIN_APPLY.matcher(line);
			Matcher provided = PROVIDED_BY.matcher(line);

			if (broken.find() && failedToLoad == null && usable(broken.group(1))) {
				failedToLoad = broken.group(1);
				mods.add(failedToLoad);
			}

			if (fromMod.find()) {
				String mod = clean(fromMod.group(1));

				if (usable(mod)) {
					mods.add(mod);

					// The deepest cause wins, so keep overwriting: the last one is it.
					if (cause) {
						deepestCause = mod;
					} else if (erroringMod == null) {
						erroringMod = mod;
					}
				}
			}

			if (mixin.find()) {
				String mod = clean(mixin.group(1));

				if (usable(mod)) {
					mods.add(mod);

					if (failedMixin == null) {
						failedMixin = mod;
					}
				}
			}

			if (provided.find() && runningEntrypoint == null) {
				String mod = clean(provided.group(1));

				if (usable(mod)) {
					runningEntrypoint = mod;
				}
			}
		}

		LogScan result() {
			String culprit = firstOf(failedToLoad, deepestCause, failedMixin,
					crashingMod, erroringMod, runningEntrypoint);
			List<String> others = mods.stream()
					.filter(mod -> !mod.equals(culprit))
					.limit(MAX_OTHER_MODS)
					.collect(Collectors.toList());

			// A crash report says outright what the game was busy with. Where it does,
			// that beats guessing from which log lines have appeared so far.
			// Forge shows a screen of its own when a mod did not load, sound and all, so there
			// the usual lines appear although the game never got as far as its menu.
			boolean neverStarted = failedToLoad != null
					|| crashDescription != null && crashDescription.contains("Initializing");
			GamePhase finalPhase = neverStarted ? GamePhase.STARTING : phase;

			return new LogScan(crashReport, crashReportSource, errors, culprit, others,
					Jdk8.copyOf(highlights), finalPhase);
		}

		private static String firstOf(String... candidates) {
			for (String candidate : candidates) {
				if (candidate != null) {
					return candidate;
				}
			}

			return null;
		}

		/**
		 * A mod id as the log leaves it. "from mod blur->@Inject" hands over "blur-",
		 * because the arrow runs straight into the name.
		 */
		private static String clean(String mod) {
			int end = mod.length();

			while (end > 0 && !Character.isLetterOrDigit(mod.charAt(end - 1))) {
				end--;
			}

			return mod.substring(0, end);
		}

		private static boolean usable(String mod) {
			return !mod.trim().isEmpty() && !NEVER_THE_CULPRIT.contains(mod.toLowerCase());
		}

		private static boolean isSevere(String line) {
			return line.contains("/ERROR]") || line.contains("[ERROR]")
					|| line.contains("/FATAL]") || line.contains("[FATAL]");
		}

		private static GamePhase phaseOf(String line) {
			if (line.contains("Starting integrated minecraft server")
					|| line.contains("Preparing spawn area")
					|| ADVANCEMENTS.matcher(line).find()
					|| JOINING_SERVER.matcher(line).find()) {
				return GamePhase.IN_WORLD;
			}

			if (line.contains("Sound engine started")
					|| line.contains("OpenAL initialized")
					|| line.contains("Narrator library successfully loaded")
					|| line.contains("Backend library: LWJGL")) {
				return GamePhase.RUNNING;
			}

			return null;
		}

		/** The line without its timestamp and logger prefix, for comparing the two logs. */
		private static String message(String stripped) {
			int prefix = stripped.lastIndexOf("]: ");
			return prefix < 0 ? stripped : stripped.substring(prefix + 3);
		}

		private static String shorten(String line) {
			return line.length() <= MAX_HIGHLIGHT_LENGTH
					? line
					: line.substring(0, MAX_HIGHLIGHT_LENGTH) + " [...]";
		}
	}
}
