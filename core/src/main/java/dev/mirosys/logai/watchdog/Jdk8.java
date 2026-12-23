package dev.mirosys.logai.watchdog;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * What this code would use from a newer Java if it could.
 *
 * <p>The watcher runs on whatever java binary started the game, and on 1.8.9 and 1.12.2
 * that is a Java 8 one. The whole module is therefore compiled for 8.
 *
 * <p>Where the newer way is not merely shorter but genuinely better - waiting for a
 * process to end rather than asking every second whether it is still there - this looks
 * for it through reflection and only falls back when it is really absent. A player on a
 * current version gets exactly the behaviour they had before.
 */
public final class Jdk8 {
	/** java.lang.ProcessHandle, or null on Java 8. */
	private static final Class<?> PROCESS_HANDLE = classOrNull("java.lang.ProcessHandle");

	private Jdk8() {
	}

	// ---------------------------------------------------------------- collections

	@SafeVarargs
	public static <T> Set<T> setOf(T... items) {
		return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(items)));
	}

	public static <T> List<T> copyOf(List<T> list) {
		return Collections.unmodifiableList(new ArrayList<>(list));
	}

	// ---------------------------------------------------------------- strings

	public static String repeat(String text, int times) {
		StringBuilder out = new StringBuilder(text.length() * Math.max(0, times));

		for (int i = 0; i < times; i++) {
			out.append(text);
		}

		return out.toString();
	}

	/** Splits on line breaks the way {@code String.lines()} does, without the stream. */
	public static List<String> lines(String text) {
		return Arrays.asList(text.split("\r\n|\r|\n", -1));
	}

	// ---------------------------------------------------------------- files

	public static String readText(Path file) throws IOException {
		return readText(file, StandardCharsets.UTF_8);
	}

	public static String readText(Path file, Charset charset) throws IOException {
		return new String(Files.readAllBytes(file), charset);
	}

	public static void writeText(Path file, CharSequence text) throws IOException {
		writeText(file, text, StandardCharsets.UTF_8);
	}

	public static void writeText(Path file, CharSequence text, Charset charset) throws IOException {
		Files.write(file, text.toString().getBytes(charset));
	}

	public static byte[] readAllBytes(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];

		for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
			out.write(buffer, 0, read);
		}

		return out.toByteArray();
	}

	// ---------------------------------------------------------------- processes

	/** This process's own id. */
	public static long currentPid() {
		try {
			Object handle = PROCESS_HANDLE.getMethod("current").invoke(null);
			return (Long) PROCESS_HANDLE.getMethod("pid").invoke(handle);
		} catch (Exception | NoClassDefFoundError ignored) {
			// Java 8: the runtime's name is "<pid>@<host>". Not promised by the spec, but
			// true on every JVM this will ever meet.
			String name = ManagementFactory.getRuntimeMXBean().getName();
			int at = name.indexOf('@');

			try {
				return Long.parseLong(at > 0 ? name.substring(0, at) : name);
			} catch (NumberFormatException noPid) {
				return -1;
			}
		}
	}

	/** The java binary running this process, as close as the runtime will say. */
	public static String currentJavaBinary() {
		try {
			Object handle = PROCESS_HANDLE.getMethod("current").invoke(null);
			Object info = PROCESS_HANDLE.getMethod("info").invoke(handle);
			Object command = info.getClass().getMethod("command").invoke(info);
			Optional<?> maybe = (Optional<?>) command;

			if (maybe.isPresent()) {
				return String.valueOf(maybe.get());
			}
		} catch (Exception | NoClassDefFoundError ignored) {
			// Fall through to the home directory, which is always right enough to restart.
		}

		return Paths.get(System.getProperty("java.home"), "bin",
				Os.isWindows() ? "java.exe" : "java").toString();
	}

	/**
	 * Blocks until the process with this id has ended, or returns at once if it is
	 * already gone.
	 */
	public static void awaitExit(long pid) {
		CompletableFuture<?> exit = exitFuture(pid);

		if (exit != null) {
			exit.join();
			return;
		}

		// Java 8 has no way to be told; ask, but not often. A second's delay in noticing
		// costs nothing - the report is written after the game is gone either way.
		while (isAlive(pid)) {
			try {
				Thread.sleep(1000);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

	private static CompletableFuture<?> exitFuture(long pid) {
		try {
			Method of = PROCESS_HANDLE.getMethod("of", long.class);
			Optional<?> handle = (Optional<?>) of.invoke(null, pid);

			if (!handle.isPresent()) {
				return CompletableFuture.completedFuture(null);
			}

			return (CompletableFuture<?>) PROCESS_HANDLE.getMethod("onExit").invoke(handle.get());
		} catch (Exception | NoClassDefFoundError ignored) {
			return null;
		}
	}

	/**
	 * Whether a process is still running. Only ever used to answer "has the game gone?",
	 * and a wrong "it is gone" costs nothing: the watcher then goes by the marker file
	 * and the log, which is what decides the outcome anyway.
	 */
	public static boolean isAlive(long pid) {
		try {
			ProcessBuilder builder = Os.isWindows()
					? new ProcessBuilder("tasklist", "/FI", "PID eq " + pid, "/NH")
					: new ProcessBuilder("kill", "-0", String.valueOf(pid));
			builder.redirectErrorStream(true);

			Process process = builder.start();
			String output;

			try (InputStream in = process.getInputStream()) {
				output = new String(readAllBytes(in), StandardCharsets.UTF_8);
			}

			process.waitFor();

			// tasklist reports "INFO: No tasks are running..." rather than failing.
			return Os.isWindows()
					? output.contains(String.valueOf(pid))
					: process.exitValue() == 0;
		} catch (IOException | InterruptedException | RuntimeException e) {
			return false;
		}
	}

	/** Whether any process is running this exact binary. */
	public static boolean anyProcessRunning(String binary) {
		try {
			Object all = PROCESS_HANDLE.getMethod("allProcesses").invoke(null);
			java.util.stream.Stream<?> processes = (java.util.stream.Stream<?>) all;

			return processes.anyMatch(process -> {
				try {
					Object info = process.getClass().getMethod("info").invoke(process);
					Optional<?> command = (Optional<?>) info.getClass().getMethod("command")
							.invoke(info);
					return command.isPresent() && binary.equalsIgnoreCase(String.valueOf(command.get()));
				} catch (Exception | NoClassDefFoundError ignored) {
					return false;
				}
			});
		} catch (Exception | NoClassDefFoundError ignored) {
			return anyProcessRunningByListing(binary);
		}
	}

	private static boolean anyProcessRunningByListing(String binary) {
		try {
			ProcessBuilder builder = Os.isWindows()
					? new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
							"-Command", "Get-CimInstance Win32_Process | "
									+ "ForEach-Object { $_.ExecutablePath }")
					: new ProcessBuilder("ps", "-eo", "args=");
			builder.redirectErrorStream(true);

			Process process = builder.start();
			String output;

			try (InputStream in = process.getInputStream()) {
				output = new String(readAllBytes(in), StandardCharsets.UTF_8);
			}

			process.waitFor();
			return output.toLowerCase().contains(binary.toLowerCase());
		} catch (IOException | InterruptedException | RuntimeException e) {
			return false;
		}
	}

	private static Class<?> classOrNull(String name) {
		try {
			return Class.forName(name);
		} catch (ClassNotFoundException absent) {
			return null;
		}
	}
}
