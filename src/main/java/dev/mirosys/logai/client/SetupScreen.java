package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.LogAIRuntime;
import dev.mirosys.logai.config.LogAIConfig;

/**
 * Common ground for the setup steps and the settings sub-screens.
 *
 * <p>The text sits on a dark band like the lists in Minecraft's own menus, rather than
 * floating over the world: over a bright landscape or a shader sky, grey text on nothing
 * is hard to read.
 *
 * <p>The band takes the room that is left between the title and the buttons, and never
 * more. A small window - Minecraft started windowed on a laptop, or a large GUI scale -
 * used to leave the two drawn on top of each other. Where the text still does not fit,
 * the blank spacer lines go first, and whatever is left over can be scrolled.
 */
public abstract class SetupScreen extends Screen {
	private static final int BAND_FILL = 0xA0000000;
	private static final int BAND_EDGE = 0xFF000000;
	private static final int TITLE_COLOR = 0xFFFFFFFF;
	private static final int BODY_COLOR = 0xFFA0A0A0;
	private static final int FOOTER_COLOR = 0xFF808080;
	private static final int HINT_COLOR = 0xFFFFFF55;

	private static final int BAND_HALF_WIDTH = 200;
	private static final int LINE_HEIGHT = 12;
	/** Space between the band's edge and its first and last line. */
	private static final int BAND_PADDING = 7;
	/** Where the band starts, with room for the title above it. */
	private static final int BAND_TOP = 46;
	/** The same, for a window too short for the usual spacing. */
	private static final int BAND_TOP_TIGHT = 38;
	/** Breathing room between the band and the first button. */
	private static final int GAP_ABOVE_BUTTONS = 8;
	/** Below this height the screen switches to its tight spacing. */
	private static final int TIGHT_BELOW = 300;

	protected final Screen parent;
	protected final LogAIConfig config = LogAIRuntime.config();

	/** How many body lines are scrolled past the top of the band. */
	private int scroll;

	protected SetupScreen(Screen parent, String title) {
		this(parent, Component.literal(title));
	}

	protected SetupScreen(Screen parent, Component title) {
		super(title);
		this.parent = parent;
	}

	/** The lines shown on the band. */
	protected abstract List<Component> body();

	/** Optional lines right above the buttons, set a little quieter. */
	protected List<Component> footer() {
		return List.of();
	}

	/** True when the window is too short for the usual spacing. */
	protected boolean tight() {
		return this.height < TIGHT_BELOW;
	}

	/** Leaves the setup and remembers that it is done for this version. */
	protected void finishSetup() {
		this.config.markSetupDone(LogAIRuntime.modVersion());
		this.minecraft.setScreenAndShow(this.parent);
	}

	/**
	 * Where the buttons start. The default leaves room for three rows, which is the most
	 * any of these screens puts below this line.
	 */
	protected int buttonTop() {
		return this.height - (this.tight() ? 80 : 92);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		Band band = this.band();

		if (band.hidden() > 0 && scrollY != 0) {
			this.scroll = clamp(this.scroll - (int) Math.signum(scrollY), band.hidden());
			return true;
		}

		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);

		int centerX = this.width / 2;
		Band band = this.band();
		this.scroll = clamp(this.scroll, band.hidden());

		drawBand(graphics, centerX - BAND_HALF_WIDTH, band.top(),
				centerX + BAND_HALF_WIDTH, band.bottom());

		graphics.centeredText(this.font, this.title, centerX, this.tight() ? 20 : 26, TITLE_COLOR);

		int y = band.top() + BAND_PADDING;
		int last = Math.min(this.scroll + band.capacity(), band.lines().size());

		for (int i = this.scroll; i < last; i++) {
			graphics.centeredText(this.font, band.lines().get(i), centerX, y, BODY_COLOR);
			y += LINE_HEIGHT;
		}

		if (band.showHint()) {
			graphics.centeredText(this.font, Component.literal("v  scroll for the rest  ("
					+ last + " of " + band.lines().size() + " lines)"), centerX, y, HINT_COLOR);
		}

		this.drawFooter(graphics, centerX);
	}

	private void drawFooter(GuiGraphicsExtractor graphics, int centerX) {
		List<Component> footer = this.footer();

		if (footer.isEmpty()) {
			return;
		}

		int footerY = this.buttonTop() - 12 - footer.size() * LINE_HEIGHT;

		for (Component line : footer) {
			graphics.centeredText(this.font, line, centerX, footerY, FOOTER_COLOR);
			footerY += LINE_HEIGHT;
		}
	}

	/**
	 * Works out what of the body actually fits above the buttons.
	 *
	 * <p>Three steps, each only taken when the one before was not enough: the band ends
	 * early, the blank spacer lines go, and the rest scrolls.
	 */
	private Band band() {
		int top = this.tight() ? BAND_TOP_TIGHT : BAND_TOP;
		int room = this.buttonTop() - GAP_ABOVE_BUTTONS - top;
		List<Component> lines = this.body();

		if (heightOf(lines.size()) > room) {
			lines = lines.stream().filter(line -> !line.getString().isBlank()).toList();
		}

		int fits = Math.max(1, (room - 2 * BAND_PADDING) / LINE_HEIGHT);

		// The hint that there is more takes a line of its own, so it cannot be scrolled
		// out of sight along with the text it is talking about.
		int capacity = lines.size() > fits ? Math.max(1, fits - 1) : lines.size();
		int hidden = Math.max(0, lines.size() - capacity);
		// At the very smallest window sizes not even the hint fits; scrolling still works.
		int shown = Math.min(capacity + (hidden > 0 ? 1 : 0), fits);
		int bottom = Math.min(top + heightOf(shown), this.buttonTop() - GAP_ABOVE_BUTTONS);

		return new Band(top, bottom, capacity, hidden, shown > capacity, lines);
	}

	private static int heightOf(int lines) {
		return 2 * BAND_PADDING + lines * LINE_HEIGHT;
	}

	private static int clamp(int value, int max) {
		return Math.max(0, Math.min(value, max));
	}

	private static void drawBand(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2) {
		graphics.fill(x1, y1, x2, y2, BAND_FILL);
		graphics.fill(x1, y1, x2, y1 + 1, BAND_EDGE);
		graphics.fill(x1, y2 - 1, x2, y2, BAND_EDGE);
	}

	/** The band as it is actually drawn: where it sits and how much of the body it holds. */
	private record Band(int top, int bottom, int capacity, int hidden, boolean showHint,
			List<Component> lines) {
	}
}
