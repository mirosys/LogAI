package dev.mirosys.logai.watchdog;

import java.awt.BorderLayout;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.WindowConstants;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * The window that appears after the game ended. It stays open until the user closes it -
 * on all platforms, which is also what keeps the clipboard valid on Linux.
 */
public final class CrashDialog {
	/** Buttons stay disabled this long, so a key still held from the game hits nothing. */
	private static final int ARM_DELAY_MILLIS = 750;

	static {
		// Otherwise the watcher shows up in the macOS dock under the wrong name.
		System.setProperty("apple.awt.application.name", "LogAI");
	}

	private CrashDialog() {
	}

	/** What the user ticked in the window. */
	public static final class Choice {
		private final boolean alwaysAuto;
		private final boolean restart;

		public Choice(boolean alwaysAuto, boolean restart) {
			this.alwaysAuto = alwaysAuto;
			this.restart = restart;
		}

		public boolean alwaysAuto() {
			return alwaysAuto;
		}

		public boolean restart() {
			return restart;
		}

		static final Choice NOTHING = new Choice(false, false);
	}

	public static Choice show(WatchSession session, CrashEvidence evidence, Path report,
			LocalDateTime crashedAt, boolean copiedAsFile, boolean canRestart) {
		if (GraphicsEnvironment.isHeadless()) {
			// No screen, nothing to show. The report is on disk regardless.
			System.out.println(tr("dialog.headless", report));
			return Choice.NOTHING;
		}

		Choice[] choice = { Choice.NOTHING };
		CountDownLatch closed = new CountDownLatch(1);

		SwingUtilities.invokeLater(() -> {
			try {
				buildDialog(session, evidence, report, crashedAt, copiedAsFile, canRestart, choice, closed);
			} catch (Throwable failure) {
				// No window, no waiting: the report is on disk regardless.
				System.err.println("LogAI: could not show the crash dialog: " + failure);
				closed.countDown();
			}
		});

		try {
			closed.await();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}

		return choice[0];
	}

	private static void buildDialog(WatchSession session, CrashEvidence evidence, Path report,
			LocalDateTime crashedAt, boolean copiedAsFile, boolean canRestart, Choice[] choice,
			CountDownLatch closed) {
		applySystemLookAndFeel();

		String ai = session.provider.displayName();
		ShutdownKind kind = evidence.shutdownKind();

		JDialog dialog = new JDialog((Frame) null,
				"LogAI - " + titleWord(kind) + " " + ReportBuilder.HUMAN_STAMP.format(crashedAt), false);
		dialog.applyComponentOrientation(ComponentOrientation.getOrientation(
				Locale.forLanguageTag(session.language.code())));
		dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		dialog.setAlwaysOnTop(true);
		applyIcon(dialog);

		JPanel content = new JPanel(new BorderLayout(0, 14));
		content.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
		content.add(new JLabel("<html><body style='width: 380px'>"
				+ escape(message(ai, kind, copiedAsFile))
				// Not every force-close is a problem; sometimes you just want out.
				+ "<br><br>" + escape(tr("dialog.ignorable"))
				+ "<br><br><span style='color:#666'>" + escape(tr("dialog.saved", report))
				+ "</span></body></html>"), BorderLayout.CENTER);

		JCheckBox always = new JCheckBox(tr("dialog.always"));
		always.setAlignmentX(JPanel.LEFT_ALIGNMENT);

		JCheckBox restart = new JCheckBox(tr("dialog.restart"), canRestart && session.autoRestart);
		restart.setAlignmentX(JPanel.LEFT_ALIGNMENT);

		if (!canRestart) {
			restart.setEnabled(false);
			restart.setText(tr("dialog.restart.unavailable"));
		}

		JButton open = new JButton(tr("dialog.open", ai));
		JButton copyOnly = new JButton(tr("dialog.copy"));
		JButton ignore = new JButton(tr("dialog.ignore"));

		Runnable finish = () -> {
			choice[0] = new Choice(always.isSelected(), restart.isEnabled() && restart.isSelected());
			dialog.dispose();
		};

		open.addActionListener(event -> {
			// Close first, then open: this window is always on top and would take the
			// focus away from the browser otherwise.
			finish.run();
			UriOpener.open(session.provider.newChatUrl());
		});
		copyOnly.addActionListener(event -> finish.run());
		ignore.addActionListener(event -> finish.run());
		dialog.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent event) {
				finish.run();
			}

			@Override
			public void windowClosed(WindowEvent event) {
				closed.countDown();
			}
		});

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		buttons.setAlignmentX(JPanel.LEFT_ALIGNMENT);
		buttons.add(ignore);
		buttons.add(copyOnly);
		buttons.add(open);
		dialog.getRootPane().setDefaultButton(open);

		// The window pops up mid-game and grabs the focus. A key still held down would
		// otherwise trigger the default button before anyone has read a word.
		armAfterDelay(open, copyOnly, ignore);

		JPanel bottom = new JPanel();
		bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
		bottom.add(restart);
		bottom.add(always);
		bottom.add(Box.createVerticalStrut(10));
		bottom.add(buttons);
		content.add(bottom, BorderLayout.SOUTH);

		dialog.setContentPane(content);
		dialog.pack();
		dialog.setMinimumSize(new Dimension(dialog.getWidth(), dialog.getHeight()));
		dialog.setLocationRelativeTo(null);
		dialog.setVisible(true);
		dialog.toFront();
	}

	private static void armAfterDelay(JButton... buttons) {
		for (JButton button : buttons) {
			button.setEnabled(false);
		}

		Timer arm = new Timer(ARM_DELAY_MILLIS, event -> {
			for (JButton button : buttons) {
				button.setEnabled(true);
			}
		});
		arm.setRepeats(false);
		arm.start();
	}

	private static String message(String ai, ShutdownKind kind, boolean copiedAsFile) {
		String opening = tr(openingKey(kind));

		// After a normal quit there is no cause to find, just a log to look through.
		String job = tr(kind == ShutdownKind.QUIT ? "dialog.job.look" : "dialog.job.analyse", ai);

		String clipboard = tr(copiedAsFile ? "dialog.clipboard.file" : "dialog.clipboard.text");

		return opening + " " + job + " " + clipboard;
	}

	private static String openingKey(ShutdownKind kind) {
		switch (kind) {
			case CRASH:
				return "dialog.opening.crash";
			case ALT_F4:
				return "dialog.opening.altf4";
			case WINDOW_CLOSE:
				return "dialog.opening.window";
			case QUIT:
				return "dialog.opening.quit";
			default:
				throw new IllegalStateException("unknown shutdown kind " + kind);
		}
	}

	/** The word in the title bar; "crashed" would be a lie for three of the four cases. */
	private static String titleWord(ShutdownKind kind) {
		switch (kind) {
			case CRASH:
				return tr("dialog.title.crashed");
			case ALT_F4:
			case WINDOW_CLOSE:
				return tr("dialog.title.forceclosed");
			case QUIT:
				return tr("dialog.title.closed");
			default:
				throw new IllegalStateException("unknown shutdown kind " + kind);
		}
	}

	private static void applySystemLookAndFeel() {
		try {
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		} catch (Exception ignored) {
			// The default look and feel will do.
		}
	}

	private static void applyIcon(JDialog dialog) {
		try (InputStream stream = CrashDialog.class.getResourceAsStream("/assets/logai/icon.png")) {
			if (stream != null) {
				Image image = ImageIO.read(stream);

				if (image != null) {
					dialog.setIconImage(image);
				}
			}
		} catch (Exception ignored) {
			// A window without an icon just looks a little plain.
		}
	}

	private static String escape(String value) {
		return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
