package dev.mirosys.logai.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * A screen that paints itself. From 26.4 on the extractor is handed the screen alone,
 * without where the mouse happens to be.
 */
public abstract class PaintedScreen extends Screen {
	protected PaintedScreen(Component title) {
		super(title);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		this.paint(new WrappedPainter(graphics));
	}

	/** Draws everything this screen adds on top of its widgets. */
	protected abstract void paint(Painter painter);

	private record WrappedPainter(GuiGraphicsExtractor graphics) implements Painter {
		@Override
		public void centeredText(Font font, Component text, int centerX, int y, int color) {
			this.graphics.centeredText(font, text, centerX, y, color);
		}

		@Override
		public void centeredText(Font font, FormattedCharSequence text, int centerX, int y,
				int color) {
			this.graphics.centeredText(font, text, centerX, y, color);
		}

		@Override
		public void fill(int x1, int y1, int x2, int y2, int color) {
			this.graphics.fill(x1, y1, x2, y2, color);
		}
	}
}
