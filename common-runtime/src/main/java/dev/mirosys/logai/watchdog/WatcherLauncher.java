package dev.mirosys.logai.watchdog;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;


import dev.mirosys.logai.LogAI;
import dev.mirosys.logai.Platform;

/**
 * Spawns the watcher process. Runs inside Minecraft and is the only place where the mod
 * side and the watcher side meet.
 */
public final class WatcherLauncher {
	/**
	 * Named rather than referred to, so that the game itself never loads it. It ends its
	 * own process with System.exit, and Forge prints a page of warnings about any class
	 * it sees doing that.
	 */
	private static final String WATCHER_CLASS = "dev.mirosys.logai.watchdog.CrashWatcher";

	private WatcherLauncher() {
	}

	public static void start(WatchSession session, Path sessionFile) throws IOException {
		Path classpath = findOwnJar();

		if (classpath == null) {
			throw new IOException("could not locate the LogAI jar to launch the watcher from");
		}

		session.write(sessionFile);

		// The watcher sleeps most of the time; a small heap is plenty.
		List<String> command = Arrays.asList(
				findJavaBinary().toString(),
				"-Xmx64M",
				"-cp", classpath.toString(),
				WATCHER_CLASS,
				sessionFile.toAbsolutePath().toString());

		ProcessBuilder builder = new ProcessBuilder(command);
		builder.directory(session.gameDir.toFile());
		builder.redirectOutput(ProcessBuilder.Redirect.to(sessionFile.resolveSibling("watcher.log").toFile()));
		builder.redirectErrorStream(true);

		Process process = builder.start();
		LogAI.LOGGER.info("Watcher process started (pid {}), watching Minecraft pid {}",
				Jdk8.currentPid(), session.pid);
	}

	/**
	 * Use the JVM Minecraft itself runs on, so the Java version is guaranteed to match.
	 * On Windows prefer javaw so no console window flashes up.
	 */
	private static Path findJavaBinary() {
		String current = Jdk8.currentJavaBinary();

		if (current != null) {
			Path path = Paths.get(current);

			if (Os.isWindows()) {
				Path windowless = path.resolveSibling("javaw.exe");

				if (Files.isExecutable(windowless)) {
					return windowless;
				}
			}

			if (Files.isExecutable(path)) {
				return path;
			}
		}

		return Paths.get(System.getProperty("java.home"), "bin", Os.isWindows() ? "javaw.exe" : "java");
	}

	/**
	 * The path to our own jar. In a development environment this is a class directory
	 * instead, which works just as well on the classpath.
	 */
	private static Path findOwnJar() {
		Path fromLoader = Platform.ownJar();

		if (fromLoader != null) {
			return fromLoader;
		}

		try {
			java.security.CodeSource source = WatcherLauncher.class.getProtectionDomain().getCodeSource();

			if (source != null && source.getLocation() != null) {
				return new File(source.getLocation().toURI()).toPath().toAbsolutePath();
			}
		} catch (Exception ignored) {
			// The caller reports the null.
		}

		return null;
	}
}
