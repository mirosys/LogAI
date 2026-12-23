package dev.mirosys.logai.watchdog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * What the watcher actually observed.
 *
 * <p>Without this the AI has to guess how the game died: a log that simply stops looks
 * the same whether the game froze, ran out of memory, or was closed on purpose. This is
 * the part of the report that saves it the guessing.
 */
public final class CrashEvidence {
	private final ShutdownKind shutdownKind;
	private final LogScan scan;
	private final Path nativeCrashFile;
	private final long lastLogWriteMillis;
	private final long processEndMillis;
	private final boolean deliberateTest;

	public CrashEvidence(ShutdownKind shutdownKind, LogScan scan, Path nativeCrashFile, long lastLogWriteMillis, long processEndMillis, boolean deliberateTest) {
		this.shutdownKind = shutdownKind;
		this.scan = scan;
		this.nativeCrashFile = nativeCrashFile;
		this.lastLogWriteMillis = lastLogWriteMillis;
		this.processEndMillis = processEndMillis;
		this.deliberateTest = deliberateTest;
	}

	public ShutdownKind shutdownKind() {
		return shutdownKind;
	}

	public LogScan scan() {
		return scan;
	}

	public Path nativeCrashFile() {
		return nativeCrashFile;
	}

	public long lastLogWriteMillis() {
		return lastLogWriteMillis;
	}

	public long processEndMillis() {
		return processEndMillis;
	}

	public boolean deliberateTest() {
		return deliberateTest;
	}


	public static CrashEvidence collect(WatchSession session, ShutdownKind shutdownKind,
			boolean deliberateTest, long processEndMillis, LogScan scan) {
		return new CrashEvidence(
				shutdownKind,
				scan,
				ReportBuilder.findRecentHsErr(session),
				lastModified(session.logFile),
				processEndMillis,
				deliberateTest);
	}

	/** True when the log itself names a crash, not just the marker file. */
	public boolean crashSignatureInLog() {
		return scan.crashReport();
	}

	/**
	 * True when nothing at all was found: no crash report, no stack trace, no error line
	 * and no native crash file. Only then is a freeze or a driver fault worth raising.
	 */
	public boolean nothingFound() {
		return !scan.anythingFound() && nativeCrashFile == null;
	}

	/** Seconds between the last log write and the process disappearing, or -1 if unknown. */
	public long silenceSeconds() {
		if (lastLogWriteMillis <= 0) {
			return -1;
		}

		return Math.max(0, (processEndMillis - lastLogWriteMillis) / 1000);
	}

	private static long lastModified(Path path) {
		try {
			return Files.getLastModifiedTime(path).toMillis();
		} catch (IOException e) {
			return 0L;
		}
	}
}
