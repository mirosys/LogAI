package dev.mirosys.logai.legacy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One screen of LogAI as 1.8.9 and 1.12.2 can show it: a title, some lines of text, and
 * a column of buttons.
 *
 * <p>Those versions have none of the widgets the newer screens are built from - no
 * toggles that draw their own state, no text that lays itself out. What they do have is
 * a button with a label, which is enough for everything this mod asks of a player. So
 * the screens are described here, without a single Minecraft type, and each platform -
 * Legacy Fabric or Forge, on either version - only has to draw this.
 *
 * <p>A label is read again after every click, because that is how a row shows what it is
 * currently set to.
 */
public final class Menu {
	/** A button: what it says right now, and what it does. */
	public interface Row {
		String label();

		void press();
	}

	private final String title;
	private final List<String> body;
	private final List<Row> rows;
	private final List<String> footer;
	private final Runnable back;

	private Menu(String title, List<String> body, List<Row> rows, List<String> footer,
			Runnable back) {
		this.title = title;
		this.body = body;
		this.rows = rows;
		this.footer = footer;
		this.back = back;
	}

	public static Builder titled(String title) {
		return new Builder(title);
	}

	public String title() {
		return this.title;
	}

	public List<String> body() {
		return this.body;
	}

	public List<Row> rows() {
		return this.rows;
	}

	public List<String> footer() {
		return this.footer;
	}

	/** What the Back button does, or null where the screen simply closes. */
	public Runnable back() {
		return this.back;
	}

	/** Collects a menu together, so the menus themselves read as a list of rows. */
	public static final class Builder {
		private final String title;
		private final List<String> body = new ArrayList<String>();
		private final List<Row> rows = new ArrayList<Row>();
		private final List<String> footer = new ArrayList<String>();
		private Runnable back;

		private Builder(String title) {
			this.title = title;
		}

		public Builder say(String... lines) {
			this.body.addAll(Arrays.asList(lines));
			return this;
		}

		/** An empty line, for air between paragraphs. */
		public Builder blank() {
			this.body.add("");
			return this;
		}

		public Builder note(String... lines) {
			this.footer.addAll(Arrays.asList(lines));
			return this;
		}

		public Builder row(Row row) {
			this.rows.add(row);
			return this;
		}

		/** A row whose label never changes. */
		public Builder row(final String label, final Runnable action) {
			return this.row(new Row() {
				@Override
				public String label() {
					return label;
				}

				@Override
				public void press() {
					action.run();
				}
			});
		}

		public Builder back(Runnable action) {
			this.back = action;
			return this;
		}

		public Menu build() {
			return new Menu(this.title, Collections.unmodifiableList(this.body),
					Collections.unmodifiableList(this.rows),
					Collections.unmodifiableList(this.footer), this.back);
		}
	}
}
