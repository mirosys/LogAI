package dev.mirosys.logai.legacy;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import dev.mirosys.logai.config.Strings;

/**
 * Draws a {@link Menu} on Forge for 1.8.9 and 1.12.2.
 *
 * <p>Same idea as the Legacy Fabric screen, different names: these versions are mapped
 * with MCP, where the screen is a GuiScreen and its buttons are GuiButtons.
 *
 * <p>A menu with more rows than the window can hold is shown a page at a time, because
 * nothing here scrolls. The language menu, with its seventeen entries, is the only one
 * that ever needs it.
 */
public final class MenuScreen extends GuiScreen {
	private static final int WIDTH = 240;
	private static final int ROW_HEIGHT = 22;
	private static final int BUTTON_HEIGHT = 20;

	private static final int NEXT_PAGE = 1000;
	private static final int PREVIOUS_PAGE = 1001;
	private static final int BACK = 1002;

	private final Menu menu;
	private int page;

	private int rowsTop;
	private int perPage;
	private List<String> body = new ArrayList<String>();

	public MenuScreen(Menu menu) {
		this.menu = menu;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();

		int left = this.width / 2 - WIDTH / 2;
		this.body = wrap(this.menu.body(), WIDTH + 40);

		int lineHeight = Fonts.height(this) + 2;
		this.rowsTop = 28 + this.body.size() * lineHeight + 8;
		int bottom = this.height - 8 - this.menu.footer().size() * lineHeight;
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
			this.buttonList.add(new GuiButton(i, left, this.rowsTop + (i - first) * ROW_HEIGHT,
					WIDTH, BUTTON_HEIGHT, this.menu.rows().get(i).label()));
		}

		int pagerY = this.rowsTop + (last - first) * ROW_HEIGHT;

		if (paged) {
			int half = WIDTH / 2 - 2;
			GuiButton previous = new GuiButton(PREVIOUS_PAGE, left, pagerY, half, BUTTON_HEIGHT,
					"<");
			previous.enabled = this.page > 0;
			this.buttonList.add(previous);

			GuiButton next = new GuiButton(NEXT_PAGE, left + WIDTH - half, pagerY, half,
					BUTTON_HEIGHT, ">");
			next.enabled = last < this.menu.rows().size();
			this.buttonList.add(next);
			pagerY += ROW_HEIGHT;
		}

		if (this.menu.back() != null) {
			this.buttonList.add(new GuiButton(BACK, left, pagerY, WIDTH, BUTTON_HEIGHT,
					Strings.tr("common.back")));
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (!button.enabled) {
			return;
		}

		if (button.id == NEXT_PAGE) {
			this.page++;
			this.initGui();
			return;
		}

		if (button.id == PREVIOUS_PAGE) {
			this.page--;
			this.initGui();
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
			if (Minecraft.getMinecraft().currentScreen == this) {
				this.initGui();
			}
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.drawCenteredString(Fonts.of(this), this.menu.title(), this.width / 2, 12,
				0xFFFFFF);

		int lineHeight = Fonts.height(this) + 2;
		int y = 28;

		for (String line : this.body) {
			this.drawCenteredString(Fonts.of(this), line, this.width / 2, y, 0xC0C0C0);
			y += lineHeight;
		}

		super.drawScreen(mouseX, mouseY, partialTicks);

		int footerY = this.height - 6 - this.menu.footer().size() * lineHeight;

		for (String line : this.menu.footer()) {
			this.drawCenteredString(Fonts.of(this), line, this.width / 2, footerY, 0xA0A0A0);
			footerY += lineHeight;
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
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

				if (Fonts.of(this).getStringWidth(candidate) > maxWidth && current.length() > 0) {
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
