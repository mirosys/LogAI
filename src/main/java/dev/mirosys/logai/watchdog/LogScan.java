package dev.mirosys.logai.watchdog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One pass over the log, so the report can say what is in there instead of guessing.
 *
 * <p>The marker file says how the process ended; this says what the game wrote before it
 * did. Three outcomes matter, and they are not the same thing: a real crash report, an
 * error without a crash report, and genuinely nothing. Only the last one justifies
 * talking about freezes, drivers or memory.
 */
public record LogScan(
		boolean crashReport,
		boolean errors,
		List<String> culprits,
		List<String> highlights,
		GamePhase phase) {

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

	/** Lines that name a crash report. Finding one of these settles it. */
	private static final List<String> CRASH_MARKERS = List.of(
			"---- Minecraft Crash Report ----",
			"A fatal error has been detected by the Java Runtime Environment",
			"Minecraft has crashed!",
			"Failed to start Minecraft",
			"Exception in server tick loop",
			"Exception caught in server tick loop",
			"Unreported exception thrown!");

	/** Patterns whose first group is the mod that broke. */
	private static final List<Pattern> CULPRITS = List.of(
			Pattern.compile("Mixin apply for mod ([\\w.+-]+) failed"),
			Pattern.compile("Mixin prepare failed for mod ([\\w.+-]+)"),
			Pattern.compile("due to errors, provided by '([^']+)'"),
			Pattern.compile("Error loading mod '?([\\w.+-]+)'?"),
			Pattern.compile("from mod ([\\w.+-]+) failed"));

	/** Lines worth lifting to the top of the report even without a mod id in them. */
	private static final List<String> HIGHLIGHTS = List.of(
			"Mixin apply for mod",
			"Mixin prepare failed",
			"Mixin transformation of",
			"Could not execute entrypoint stage",
			"Incompatible mod set",
			"Mod resolution encountered an incompatible mod set",
			"requires any version of",
			"Exception in thread",
			"Caused by:");

	/** A stack frame, i.e. the indented "at package.Class.method(File.java:12)" lines. */
	private static final Pattern STACK_FRAME = Pattern.compile("^\\s+at [\\w$.<>/]+\\(");

	/** Keep the report readable: a handful of lines is a lead, fifty is another log. */
	private static final int MAX_HIGHLIGHTS = 8;
	private static final int MAX_CULPRITS = 4;
	/** Mixin writes single lines hundreds of characters long; the start says enough. */
	private static final int MAX_HIGHLIGHT_LENGTH = 320;

	public static LogScan of(Path logFile) {
		if (!Files.isReadable(logFile)) {
			return new LogScan(false, false, List.of(), List.of(), GamePhase.STARTING);
		}

		List<String> lines;

		try {
			lines = new String(Files.readAllBytes(logFile), StandardCharsets.UTF_8).lines().toList();
		} catch (IOException | OutOfMemoryError e) {
			return new LogScan(false, false, List.of(), List.of(), GamePhase.STARTING);
		}

		boolean crashReport = false;
		boolean errors = false;
		Set<String> culprits = new LinkedHashSet<>();
		List<String> highlights = new ArrayList<>();
		GamePhase phase = GamePhase.STARTING;

		for (String line : lines) {
			if (!crashReport && CRASH_MARKERS.stream().anyMatch(line::contains)) {
				crashReport = true;
			}

			if (!errors && looksLikeError(line)) {
				errors = true;
			}

			GamePhase reached = phaseOf(line);

			if (reached != null && reached.ordinal() > phase.ordinal()) {
				phase = reached;
			}

			if (culprits.size() < MAX_CULPRITS) {
				collectCulprits(line, culprits);
			}

			if (highlights.size() < MAX_HIGHLIGHTS && HIGHLIGHTS.stream().anyMatch(line::contains)) {
				highlights.add(shorten(line.strip()));
			}
		}

		return new LogScan(crashReport, errors || crashReport, List.copyOf(culprits),
				List.copyOf(highlights), phase);
	}

	/** True when the log holds something to read, whether or not it is a crash report. */
	public boolean anythingFound() {
		return crashReport || errors;
	}

	private static String shorten(String line) {
		return line.length() <= MAX_HIGHLIGHT_LENGTH
				? line
				: line.substring(0, MAX_HIGHLIGHT_LENGTH) + " [...]";
	}

	private static boolean looksLikeError(String line) {
		return line.contains("/ERROR]")
				|| line.contains("[ERROR]")
				|| line.contains("/FATAL]")
				|| line.contains("Caused by:")
				|| line.contains("Exception in thread")
				|| STACK_FRAME.matcher(line).find();
	}

	private static GamePhase phaseOf(String line) {
		if (line.contains("Starting integrated minecraft server")
				|| line.contains("Preparing spawn area")
				|| line.contains("Connecting to ")
				|| (line.contains("Loaded ") && line.contains(" advancements"))) {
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

	private static void collectCulprits(String line, Set<String> into) {
		for (Pattern pattern : CULPRITS) {
			Matcher matcher = pattern.matcher(line);

			if (matcher.find()) {
				String mod = matcher.group(1).strip();

				// Fabric's own ids are never the answer; they only carry the message.
				if (!mod.isEmpty() && !mod.equals("minecraft") && !mod.equals("fabricloader")) {
					into.add(mod);
				}
			}
		}
	}
}
