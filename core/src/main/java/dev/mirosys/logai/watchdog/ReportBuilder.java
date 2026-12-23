package dev.mirosys.logai.watchdog;

import dev.mirosys.logai.config.Language;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Builds the text file the user pastes into the chat: the prompt first, then the log.
 */

public final class ReportBuilder {
	/** Lines from the start of the log: Minecraft version, loader, and the full mod list. */
	private static final int HEAD_LINES = 300;
	/** Lines from the end of the log: where things actually went wrong. */
	private static final int TAIL_LINES = 1800;
	/** Only the head of an hs_err file is interesting; the rest is a memory dump. */
	private static final int HS_ERR_LINES = 220;
	/**
	 * Tail of the launcher's own log. Some failures never reach latest.log at all - they
	 * go to the launcher's console instead - so the end of that file is worth having.
	 */
	private static final int LAUNCHER_LINES = 150;

	/**
	 * Launcher logs and hs_err files print the whole java command line, access token and
	 * all. Every file that goes into the report runs through this first - the report is
	 * written to be handed to someone else.
	 */
	private static final List<String> SECRET_OPTIONS =
			Arrays.asList("--accesstoken", "--session", "--xuid", "--uuid", "--clientid");
	private static final Pattern SECRET_ARG = Pattern.compile(
			"(?i)(--(?:accessToken|session|xuid|uuid|clientId)[=:\\s\"']+)\\S+");
	/** A JSON web token, which is what a Minecraft access token looks like. */
	private static final Pattern TOKEN = Pattern.compile("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_.-]{8,}");

	public static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
	public static final DateTimeFormatter HUMAN_STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	private ReportBuilder() {
	}

	/** Writes the report and returns the file. */
	public static Path build(WatchSession session, CrashEvidence evidence, LocalDateTime crashedAt)
			throws IOException {
		StringBuilder out = new StringBuilder(64 * 1024);

		appendPrompt(out, evidence);
		appendAnswerLanguage(out, session.language);
		appendFindings(out, evidence);
		appendContext(out, session, evidence, crashedAt);
		appendLog(out, session.logFile);
		appendLauncherLog(out, session);

		if (evidence.nativeCrashFile() != null) {
			out.append("\n\n===== NATIVE JVM CRASH FILE (")
					.append(evidence.nativeCrashFile().getFileName()).append(") =====\n");
			appendLimited(out, evidence.nativeCrashFile(), HS_ERR_LINES);
		}

		Files.createDirectories(session.reportDir);
		Path target = session.reportDir.resolve("LogAI-crash-" + FILE_STAMP.format(crashedAt) + ".txt");
		Jdk8.writeText(target, out.toString(), StandardCharsets.UTF_8);
		return target;
	}

	private static void appendPrompt(StringBuilder out, CrashEvidence evidence) {
		if (evidence.deliberateTest()) {
			out.append("This is a TEST, not a real crash. I pressed the test button in the LogAI mod, ")
					.append("which terminates the game immediately, so the log ends mid-sentence on ")
					.append("purpose and contains no error. There is nothing to diagnose.\n\n")
					.append("Just confirm that you received the file, and tell me in two or three ")
					.append("sentences what you would look at first if this had been a real crash.\n\n");
			return;
		}

		if (evidence.shutdownKind().isForceClose()) {
			out.append("My Minecraft session did not crash on its own: it was force-closed - ")
					.append(evidence.shutdownKind() == ShutdownKind.ALT_F4
							? "I pressed Alt+F4. "
							: "the window was closed from outside the game. ")
					.append("I would not have done that without a reason - the game was most likely frozen, ")
					.append("unresponsive, stuttering or otherwise misbehaving, and quitting through ")
					.append("the in-game menu was not an option any more.\n\n")
					.append("Read the log with that in mind. Tell me what was going wrong shortly ")
					.append("before the end - a hang, a stall, a flood of warnings, a memory or ")
					.append("rendering problem - and what I should do about it. If the log genuinely ")
					.append("looks healthy, say so plainly instead of inventing a cause.\n\n");
			return;
		}

		if (evidence.shutdownKind() == ShutdownKind.QUIT) {
			out.append("Minecraft did not crash. I closed it normally with the quit button, and I ")
					.append("have LogAI set up to hand me the log every time anyway.\n\n")
					.append("So treat this as a routine check-up rather than a diagnosis: go through ")
					.append("the log and tell me whether anything deserves attention - errors that ")
					.append("were swallowed, mod conflicts, missing dependencies, repeated warnings, ")
					.append("or signs of a performance problem. If the session looks healthy, say so ")
					.append("plainly and keep it short.\n\n");
			return;
		}

		out.append(evidence.scan().phase() == LogScan.GamePhase.STARTING
						? "My Minecraft crashed while it was still starting up. "
						: "My Minecraft session just crashed. ")
				.append("Analyse this log file, tell me exactly what caused it and what I need to ")
				.append("do to fix it.\n\n");
	}

	/**
	 * The one line that makes the report bilingual.
	 *
	 * <p>Everything else in this file stays English on purpose: the log is English, the
	 * mod names are English, and that is what every AI reads best. Only the answer comes
	 * back in the language the user actually reads.
	 */
	private static void appendAnswerLanguage(StringBuilder out, Language language) {
		if (language == null || language == Language.ENGLISH || language == Language.AUTO) {
			return;
		}

		out.append("Answer in ").append(language.englishName())
				.append(". This file is written in English because the log is, but write your ")
				.append("whole reply in ").append(language.englishName()).append(".\n\n");
	}

	/**
	 * The headline. The culprit's name is usually sitting a few hundred lines deep in the
	 * log, so it goes to the top where neither the AI nor the user can miss it.
	 */
	private static void appendFindings(StringBuilder out, CrashEvidence evidence) {
		if (evidence.deliberateTest()) {
			return;
		}

		LogScan scan = evidence.scan();

		if (scan.culprit() == null && scan.highlights().isEmpty()) {
			return;
		}

		out.append("What LogAI found in the logs:\n");

		if (scan.culprit() != null) {
			out.append("- Most likely culprit: ").append(scan.culprit())
					.append(" - taken from the deepest cause of the failure, not from the first ")
					.append("error line. Check it against the log rather than taking it on trust.\n");
		}

		if (!scan.otherMods().isEmpty()) {
			out.append("- Other mods that turned up in error lines: ")
					.append(String.join(", ", scan.otherMods()))
					.append(". Some of those are only passing the failure on.\n");
		}

		if (!scan.highlights().isEmpty()) {
			out.append("- The lines these come from (quoted, not interpreted; the full logs ")
					.append("are below):\n");

			for (String line : scan.highlights()) {
				out.append("    ").append(line).append('\n');
			}
		}

		out.append('\n');
	}

	/** The section that keeps the AI from guessing how the game died. */
	private static void appendContext(StringBuilder out, WatchSession session,
			CrashEvidence evidence, LocalDateTime crashedAt) {
		out.append("Context:\n")
				.append("- Launcher: ").append(session.launcher).append('\n')
				.append("- Minecraft: ").append(session.minecraftVersion).append('\n')
				.append("- Fabric Loader: ").append(session.loaderVersion).append('\n')
				.append("- Crash detected at: ").append(HUMAN_STAMP.format(crashedAt)).append('\n')
				.append("- Collected by LogAI ").append(session.modVersion).append('\n');

		LogScan scan = evidence.scan();

		out.append("\nWhat LogAI observed (it watches the game from a separate process, so this is ")
				.append("first-hand, not guessed from the log):\n")
				.append("- How the game ended: ")
				.append(describe(evidence.shutdownKind(), scan))
				.append("- How far the game got: ").append(scan.phase().description())
				.append(" when the log ends.\n")
				.append("- In the log itself: ").append(describeLog(scan))
				.append("- Native JVM crash file (hs_err_pid*.log) from this session: ")
				.append(evidence.nativeCrashFile() != null
						? evidence.nativeCrashFile().getFileName() + ", appended at the end.\n"
						: "none.\n");

		long silence = evidence.silenceSeconds();

		if (silence >= 0) {
			out.append("- The log stopped being written ").append(silence)
					.append(" seconds before the process disappeared.\n");
		}

		// Only say "there is nothing" when there really is nothing. A missing crash report
		// is not the same as a clean log, and guessing at drivers or memory on top of an
		// error that is sitting right there in the log sends the AI the wrong way.
		if (evidence.nothingFound() && !evidence.deliberateTest()
				&& evidence.shutdownKind() != ShutdownKind.QUIT) {
			out.append("\nSo the log holds no exception, no stack trace and no error line at all. ")
					.append("Do not go looking for one - look at what the game was doing in the last ")
					.append(evidence.shutdownKind().isForceClose()
							? "log lines before I closed the window.\n"
							: "log lines instead. With nothing in the log, a freeze, an "
									+ "out-of-memory kill, a graphics driver fault or a manual kill "
									+ "are the possibilities worth weighing - as possibilities, not "
									+ "as a conclusion.\n");
		}

		out.append('\n');
	}

	/** The three outcomes that actually differ, kept apart. */
	private static String describeLog(LogScan scan) {
		if (scan.crashReport()) {
			return "a crash report, in " + scan.crashReportSource() + ", see below.\n";
		}

		if (scan.errors()) {
			return "no crash report in either log, but there are errors - stack traces, failed "
					+ "mixins or ERROR lines. Minecraft does not always write a crash report for "
					+ "those. They are below and are the first thing to read.\n";
		}

		return "no crash report, no stack trace and no error lines.\n";
	}

	private static String describe(ShutdownKind kind, LogScan scan) {
		String forceCloseTail = " Minecraft then shut down normally, so the log ends tidily - that "
				+ "tidy ending is NOT evidence that everything was fine.\n";

		switch (kind) {
			case QUIT:
				return scan.crashReport()
						? "through Minecraft's own quit button, but the log shows a crash anyway.\n"
						: "through Minecraft's own quit button - an ordinary, deliberate exit. Nothing "
								+ "went wrong here; this report exists because I asked for one on every "
								+ "session.\n";
			case ALT_F4:
				return "I pressed Alt+F4. LogAI saw the key combination itself, so this is "
						+ "certain, not a guess." + forceCloseTail;
			case WINDOW_CLOSE:
				return "the window was closed from outside the game - the window's close "
						+ "button, the task manager, or something similar. Those all look identical to "
						+ "a program, so LogAI cannot narrow it down further." + forceCloseTail;
			default:
				return "the process disappeared without going through Minecraft's own shutdown. "
						+ "That covers a crash, a freeze that was killed, and an outright kill alike - "
						+ "and a game that dies while still loading never reaches that shutdown code "
						+ "either, so its absence on its own says nothing about which of those it was.\n";
		}
	}

	private static void appendLog(StringBuilder out, Path logFile) {
		out.append("===== MINECRAFT LOG (").append(logFile.getFileName()).append(") =====\n");

		if (!Files.isReadable(logFile)) {
			out.append("[LogAI could not read the log file at ").append(logFile).append("]\n");
			return;
		}

		List<String> lines = readLines(logFile);

		if (lines.size() <= HEAD_LINES + TAIL_LINES) {
			appendLines(out, lines, 0, lines.size());
			return;
		}

		appendLines(out, lines, 0, HEAD_LINES);

		out.append("\n[... LogAI removed ").append(lines.size() - HEAD_LINES - TAIL_LINES)
				.append(" lines from the middle of the log to keep this file readable ...]\n\n");

		appendLines(out, lines, lines.size() - TAIL_LINES, lines.size());
	}

	/**
	 * The launcher's own log, where it keeps one next to latest.log. Anything the JVM
	 * wrote before Fabric's logger was up - and the crash report itself, when the game
	 * died past its own logger - only exists in there. Returns null when there is none,
	 * or when the file is left over from an earlier session.
	 */
	public static Path findLauncherLog(WatchSession session) {
		Path dir = session.logFile.getParent();

		if (dir == null) {
			return null;
		}

		for (String name : Arrays.asList("launcher_log.txt", "launcher.log")) {
			Path file = dir.resolve(name);

			if (Files.isReadable(file) && lastModified(file) >= session.startedAt) {
				return file;
			}
		}

		return null;
	}

	private static void appendLauncherLog(StringBuilder out, WatchSession session) {
		Path file = findLauncherLog(session);

		if (file == null) {
			return;
		}

		out.append("\n\n===== LAUNCHER LOG, LAST ").append(LAUNCHER_LINES).append(" LINES (")
				.append(file.getFileName()).append(") =====\n")
				.append("[The launcher's own output. Errors that happen before or outside ")
				.append("Minecraft's logger end up here and nowhere else.]\n");
		appendTail(out, file, LAUNCHER_LINES);
	}

	/** The tail of a file, the longer head of it left out. */
	private static void appendTail(StringBuilder out, Path file, int maxLines) {
		List<String> lines = readLines(file);
		int from = Math.max(0, lines.size() - maxLines);

		if (from > 0) {
			out.append("[... ").append(from).append(" earlier lines omitted ...]\n");
		}

		appendLines(out, lines, from, lines.size());
	}

	/** The head of a file; the rest of an hs_err file is a memory dump. */
	private static void appendLimited(StringBuilder out, Path file, int maxLines) {
		List<String> lines = readLines(file);
		int limit = Math.min(lines.size(), maxLines);

		appendLines(out, lines, 0, limit);

		if (lines.size() > limit) {
			out.append("[... ").append(lines.size() - limit).append(" further lines omitted ...]\n");
		}
	}

	/**
	 * Writes the lines out with anything secret blanked out.
	 *
	 * <p>Both the launcher log and an hs_err file carry the java command line, and that
	 * line holds the Minecraft access token: a live key to the account, right next to the
	 * crash the user is about to paste into a chat. Launchers that print one argument per
	 * line put the value below its option, so the state has to carry over between lines.
	 */
	private static void appendLines(StringBuilder out, List<String> lines, int from, int to) {
		boolean hideNext = false;

		for (int i = from; i < to; i++) {
			String line = lines.get(i);
			String stripped = line.trim();

			if (hideNext && !stripped.isEmpty()) {
				line = line.substring(0, line.indexOf(stripped)) + hideValue(stripped);
			}

			hideNext = SECRET_OPTIONS.stream().anyMatch(stripped.toLowerCase()::endsWith);
			line = SECRET_ARG.matcher(line).replaceAll("$1<hidden by LogAI>");
			line = TOKEN.matcher(line).replaceAll("<hidden by LogAI>");

			out.append(line).append('\n');
		}
	}

	/** Keeps a list marker like "- " so the line still reads as part of the list. */
	private static String hideValue(String stripped) {
		return stripped.startsWith("- ") ? "- <hidden by LogAI>" : "<hidden by LogAI>";
	}

	private static List<String> readLines(Path file) {
		try {
			// Logs occasionally contain broken bytes from mod output; read them leniently.
			return Jdk8.lines(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
		} catch (IOException e) {
			return Arrays.asList("[LogAI could not read " + file + ": " + e + "]");
		}
	}

	/**
	 * Finds an hs_err file written after the game started. Only that one belongs to this
	 * crash; older ones tend to linger in the game folder.
	 */
	static Path findRecentHsErr(WatchSession session) {
		try (Stream<Path> files = Files.list(session.gameDir)) {
			return files
					.filter(path -> path.getFileName().toString().startsWith("hs_err_pid"))
					.filter(path -> path.getFileName().toString().endsWith(".log"))
					.filter(path -> lastModified(path) >= session.startedAt)
					.max(Comparator.comparingLong(ReportBuilder::lastModified))
					.orElse(null);
		} catch (IOException e) {
			return null;
		}
	}

	private static long lastModified(Path path) {
		try {
			return Files.getLastModifiedTime(path).toMillis();
		} catch (IOException e) {
			return 0L;
		}
	}
}
