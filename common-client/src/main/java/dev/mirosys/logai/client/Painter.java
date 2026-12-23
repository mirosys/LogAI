package dev.mirosys.logai.client;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The drawing the screens need, named the same on every Minecraft version.
 *
 * <p>Minecraft 26 renamed the object a screen draws with and moved the method a screen
 * draws from. Everything else these screens touch - widgets, text, layout - is identical
 * all the way back to 1.21.5, so this interface and {@link PaintedScreen} are the whole
 * of the difference, and the screens themselves are one set of files for every version.
 */
public interface Painter {
	/** Draws one line of text with its middle at {@code centerX}. */
	void centeredText(Font font, Component text, int centerX, int y, int color);

	/** The same for a line that has already been wrapped to a width. */
	void centeredText(Font font, FormattedCharSequence text, int centerX, int y, int color);

	/** Fills a rectangle, top-left to bottom-right, with an ARGB colour. */
	void fill(int x1, int y1, int x2, int y2, int color);
}
