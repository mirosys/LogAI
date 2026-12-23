package dev.mirosys.logai.legacy;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;

/**
 * Draws a {@link Menu} on Legacy Fabric, for both 1.8.9 and 1.12.2 - their screen API is
 * the same down to the method names.
 *
 * <p>These versions have no scrolling list worth the name, so a menu with more rows than
 * the window can hold is shown a page at a time. The language menu, with its seventeen
 * entries, is the only one that ever needs it.
 */
public final class MenuScreen extends Screen {
	private static final int WIDTH = 240;
	private static final int ROW_HEIGHT = 22;
	private static final int BUTTON_HEIGHT = 20;

	private static final int NEXT_PAGE = 1000;
	private static final int PREVIOUS_PAGE = 1001;
	private static final int BACK = 1002;

	private final Menu menu;
	private int page;

	/** Where the rows start, worked out in init() from how much text there is. */
	private int rowsTop;
	private int perPage;
	private List<String> body = new ArrayList<String>();

	public MenuScreen(Menu menu) {
		this.menu = menu;
	}

	@Override
	public void init() {
		this.buttons.clear();

		int left = this.width / 2 - WIDTH / 2;
		this.body = wrap(this.menu.body(), WIDTH + 40);

		// Title, then the text, then the rows, and the footer at the bottom.
		this.rowsTop = 28 + this.body.size() * (this.textRenderer.fontHeight + 2) + 8;
		int bottom = this.height - 8 - this.menu.footer().size() * (this.textRenderer.fontHeight + 2);
		boolean paged = false;
		this.perPage = Math.max(1, (bottom - this.rowsTop) / ROW_HEIGHT);

		if (this.menu.rows().size() > this.perPage) {
			// One row's worth of room goes to the pager.
			this.perPage = Math.max(1, this.perPage - 1);
			paged = true;
		}

		this.page = Math.min(this.page, (this.menu.rows().size() - 1) / this.perPage);
		int first = this.page * this.perPage;
		int last = Math.min(first + this.perPage, this.menu.rows().size());

		for (int i = first; i < last; i++) {
			this.buttons.add(new ButtonWidget(i, left, this.rowsTop + (i - first) * ROW_HEIGHT,
					WIDTH, BUTTON_HEIGHT, this.menu.rows().get(i).label()));
		}

		int pagerY = this.rowsTop + (last - first) * ROW_HEIGHT;

		if (paged) {
			int half = WIDTH / 2 - 2;
			ButtonWidget previous = new ButtonWidget(PREVIOUS_PAGE, left, pagerY, half,
					BUTTON_HEIGHT, "<");
			previous.active = this.page > 0;
			this.buttons.add(previous);

			ButtonWidget next = new ButtonWidget(NEXT_PAGE, left + WIDTH - half, pagerY, half,
					BUTTON_HEIGHT, ">");
			next.active = last < this.menu.rows().size();
			this.buttons.add(next);
			pagerY += ROW_HEIGHT;
		}

		if (this.menu.back() != null) {
			this.buttons.add(new ButtonWidget(BACK, left, pagerY, WIDTH, BUTTON_HEIGHT,
					dev.mirosys.logai.config.Strings.tr("common.back")));
		}
	}

	@Override
	protected void buttonClicked(ButtonWidget button) {
		if (!button.active) {
			return;
		}

		if (button.id == NEXT_PAGE) {
			this.page++;
			this.init();
			return;
		}

		if (button.id == PREVIOUS_PAGE) {
			this.page--;
			this.init();
			return;
		}

		if (button.id == BACK) {
			this.menu.back().run();
			return;
		}

		if (button.id >= 0 && button.id < this.menu.rows().size()) {
			this.menu.rows().get(button.id).press();

			// A row that holds a setting shows its value in its own label, so the labels
			// are built again rather than left as they were.
			if (MinecraftClient.getInstance().currentScreen == this) {
				this.init();
			}
		}
	}

	@Override
	public void render(int mouseX, int mouseY, float delta) {
		this.renderBackground();
		this.drawCenteredString(this.textRenderer, this.menu.title(), this.width / 2, 12,
				0xFFFFFF);

		int y = 28;

		for (String line : this.body) {
			this.drawCenteredString(this.textRenderer, line, this.width / 2, y, 0xC0C0C0);
			y += this.textRenderer.fontHeight + 2;
		}

		super.render(mouseX, mouseY, delta);

		int footerY = this.height - 6
				- this.menu.footer().size() * (this.textRenderer.fontHeight + 2);

		for (String line : this.menu.footer()) {
			this.drawCenteredString(this.textRenderer, line, this.width / 2, footerY, 0xA0A0A0);
			footerY += this.textRenderer.fontHeight + 2;
		}
	}

	@Override
	public boolean shouldPauseGame() {
		return true;
	}

	/** Breaks the lines to the width on hand; an empty line stays an empty line. */
	private List<String> wrap(List<String> lines, int maxWidth) {
		List<String> out = new ArrayList<String>();

		for (String line : lines) {
			if (line.isEmpty()) {
				out.add("");
				continue;
			}

			StringBuilder current = new StringBuilder();

			for (String word : line.split(" ")) {
				String candidate = current.length() == 0 ? word : current + " " + word;

				if (this.textRenderer.getStringWidth(candidate) > maxWidth
						&& current.length() > 0) {
					out.add(current.toString());
					current = new StringBuilder(word);
				} else {
					current = new StringBuilder(candidate);
				}
			}

			out.add(current.toString());
		}

		return out;
	}
}
