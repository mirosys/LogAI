package dev.mirosys.logai.client;

import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * Settings that only work with some launchers, and therefore do not belong with the
 * regular ones.
 */
public class ExperimentalScreen extends SetupScreen {
	/** Anything that has a scheme, like {@code name://something}. */
	private static final String LINK_PATTERN = "(?i)[a-z][a-z0-9+.-]*://.+";

	private EditBox launchLink;

	public ExperimentalScreen(Screen parent) {
		super(parent, tr("experimental.title"));
	}

	@Override
	protected List<Component> body() {
		return List.of(
				Texts.warn(tr("experimental.1")),
				Texts.blank(),
				Texts.term(tr("experimental.2"), " " + tr("experimental.3")),
				Texts.blank(),
				Texts.dim(tr("experimental.4")),
				Texts.blank(),
				Texts.emphasis(tr("experimental.5")),
				Texts.warn(tr("experimental.6")));
	}

	@Override
	protected int buttonTop() {
		return this.height - 84;
	}

	@Override
	protected void init() {
		int left = this.width / 2 - 170;
		int top = this.buttonTop();

		this.launchLink = new EditBox(this.font, left, top, 340, 20,
				Component.literal(tr("experimental.field")));
		this.launchLink.setMaxLength(512);
		this.launchLink.setValue(this.config.launchLink == null ? "" : this.config.launchLink);
		this.launchLink.setResponder(value -> this.config.launchLink = value.strip());
		this.addRenderableWidget(this.launchLink);

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("experimental.clear")), button -> {
					this.launchLink.setValue("");
					this.config.launchLink = "";
				})
				.bounds(left, top + 26, 165, 20)
				.build());

		this.addRenderableWidget(Button
				.builder(Component.literal(tr("common.done")), button -> this.onClose())
				.bounds(left + 175, top + 26, 165, 20)
				.build());
	}

	@Override
	protected List<Component> footer() {
		String value = this.config.launchLink == null ? "" : this.config.launchLink.strip();

		if (value.isEmpty()) {
			return List.of(Texts.dim(tr("experimental.footer.empty")));
		}

		// Just an id without a scheme is the most common mistake: the OS would take it for a
		// file name, and the restart would silently do nothing.
		if (!value.matches(LINK_PATTERN)) {
			return List.of(
					Texts.warn(tr("experimental.footer.invalid")),
					Texts.dim(tr("experimental.footer.invalid.2")));
		}

		return List.of(Texts.dim(tr("experimental.footer.ok")));
	}

	@Override
	public void onClose() {
		this.config.save();
		this.minecraft.setScreenAndShow(this.parent);
	}
}
