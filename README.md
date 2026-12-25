# LogAI

LogAI is a tool that - as the name suggests - uses an AI of your choice to analyse your
crash details and tells you exactly what you need to do in order to avoid this exact problem.

Client-side mod. No API key, no backend, no account inside the mod - it uses the AI
account you already have, in your own browser.

**Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.**

Claude, ChatGPT, Copilot, DeepSeek and Gemini belong to their respective owners. LogAI is not
affiliated with or endorsed by any of them. Their own terms and age limits apply when you use them.

## Versions

| Minecraft | Loader |
| --- | --- |
| 1.21.5, 1.21.8, 1.21.11, 26.1.2, 26.2, 26.3, 26.4.1 | Fabric or Forge |
| 1.8.9, 1.12.2 | Legacy Fabric or Forge |

Every combination has a jar of its own. For the newer versions the Forge ones end in `-forge` and
the ones without a suffix are for Fabric.

The settings are behind Mod Menu on Fabric and behind "Config" in the mod list on Forge. On 1.8.9
and 1.12.2 there is a small LogAI button on the title screen instead.

## How it works

1. On startup the mod launches a small **companion process** in its own JVM and hands it the
   Minecraft process id. Because that process is not part of Minecraft, it survives every kind
   of crash - exception, freeze, native JVM crash, even a kill from the task manager.
   Fabric lets a mod do that before Minecraft itself starts. Forge only does once it creates its
   mods, so a game that dies earlier - a missing dependency, for one - gets no report there.
2. On shutdown the mod records HOW the game ended: `QUIT` for the in-game quit button,
   `ALT_F4` when the key press was seen, `WINDOW_CLOSE` for the window X or the task manager
   (those two are indistinguishable to any program), and no marker at all when the process died
   outright. Minecraft.stop() never touches the GLFW close flag, so reading `Window.shouldClose()`
   separates the quit button from a force-close. Each of the four is a separate on/off setting.
   On 1.8.9 and 1.12.2 that flag is used up before a mod can read it, so there the mouse pointer
   decides: the quit button is inside the window, the X is not.
3. On a crash it writes `logai/reports/LogAI-crash-<timestamp>.txt`: the prompt first, then the
   log, plus the `hs_err_pid*.log` if the JVM produced one.
4. That file goes on the clipboard **as a file**, so a single Ctrl+V in the chat attaches it.
5. A dialog appears - it stays open until closed, which also keeps the clipboard valid on Linux.

## Building

Needs a JDK 25: Minecraft 26.4.1 requires it, and Fabric Loom needs Gradle itself to run on it.
Point `JAVA_HOME` at one, or set `org.gradle.java.home` in your own `~/.gradle/gradle.properties`.

```
./gradlew build
```

The finished jars land in `versions/<version>/build/libs/`. The first build of each newer Forge
version runs Forge's own installer into `.gradle/forge/`, to have something to compile against.
Forge for 1.12.2 needs a build of its
own, `./gradlew buildForge1122`, and a JDK 8 named as `jdk8_home` in the same file.

To have the newest version copied straight into a Minecraft instance
after every build, set `mods_dir` in `~/.gradle/gradle.properties`:

```
mods_dir=/path/to/instance/mods
org.gradle.java.home=/path/to/jdk-25
```

Those belong in the user-wide file on purpose - the project itself contains no paths from any
particular machine.

## Setup flow

Step 1 explains the mod and asks which AI to use. Step 2 insists on being signed in - either
open the login page, or explicitly confirm you already are. Step 3 picks which of the three
endings should produce a report, and points at the mod settings for everything else. The setup
runs again after every version change, but then only as a short "keep your settings or redo it"
question.

## Testing a crash

LogAI's settings -> "Test: crash this game now". That calls `Runtime.halt()`, which skips
the orderly shutdown and therefore looks exactly like a hard crash to the watcher.

## Notes

- Client only. A dedicated server has no screen for the dialog.
- Do not run this together with Crash Assistant, both will open a window on the same crash.
- The mod never uploads anything itself and never asks for a password or an API key.

## Privacy

LogAI itself sends nothing anywhere. You paste the report into the AI's website yourself, and
from then on that website's rules apply. Access tokens are blanked out before the report is
written, but a log can still contain your player name, chat messages, server addresses and
folder names. Have a look at the file first if that matters to you.

Issues on GitHub are public. Remove anything private before you attach a report there.

## License

MIT - see [LICENSE](LICENSE). Do what you like with it, just keep the copyright notice.

The concept of a separate watcher process is borrowed from Crash Assistant, but no code
from it was used; that project is under its own license.
