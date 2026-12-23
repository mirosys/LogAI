package dev.mirosys.logai.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * A screen that paints itself. Up to 1.21 a screen still draws inside the frame, so the
 * contents go straight onto the graphics object once the widgets are up.
 */
public abstract class PaintedScreen extends Screen {
	protected PaintedScreen(Component title) {
		super(title);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		this.paint(new WrappedPainter(graphics));
	}

	/** Draws everything this screen adds on top of its widgets. */
	protected abstract void paint(Painter painter);

	private record WrappedPainter(GuiGraphics graphics) implements Painter {
		@Override
		public void centeredText(Font font, Component text, int centerX, int y, int color) {
			this.graphics.drawCenteredString(font, text, centerX, y, color);
		}

		@Override
		public void centeredText(Font font, FormattedCharSequence text, int centerX, int y,
				int color) {
			this.graphics.drawCenteredString(font, text, centerX, y, color);
		}

		@Override
		public void fill(int x1, int y1, int x2, int y2, int color) {
			this.graphics.fill(x1, y1, x2, y2, color);
		}
	}
}
