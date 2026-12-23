package dev.mirosys.logai.client;

import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.mirosys.logai.config.AiProvider;

import static dev.mirosys.logai.config.Strings.tr;

/**
 * The open list of AI services. Clicking one picks it and moves on - the same screen in
 * the setup as in the settings.
 */
public class AiChooserScreen extends SetupScreen {
	private static final int ROW_HEIGHT = 24;
	/** Packed closer together when the window is too short for the usual spacing. */
	private static final int ROW_HEIGHT_TIGHT = 21;

	private final List<Component> body;
	private final Consumer<AiProvider> onPick;

	public AiChooserScreen(Screen parent, Component title, List<Component> body,
			Consumer<AiProvider> onPick) {
		super(parent, title);
		this.body = body;
		this.onPick = onPick;
	}

	@Override
	protected List<Component> body() {
		return this.body;
	}

	@Override
	protected int buttonTop() {
		return this.height - (this.tight() ? 14 : 26)
				- AiProvider.values().length * this.rowHeight();
	}

	private int rowHeight() {
		return this.tight() ? ROW_HEIGHT_TIGHT : ROW_HEIGHT;
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int top = this.buttonTop();
		int rowHeight = this.rowHeight();
		AiProvider current = this.config.provider();

		AiProvider[] providers = AiProvider.values();

		for (int i = 0; i < providers.length; i++) {
			AiProvider provider = providers[i];
			// Mark the current choice, so the settings show where you stand.
			Component label = provider == current
					? Texts.emphasis(provider.displayName()).append(Texts.dim("  " + tr("common.current")))
					: Component.literal(provider.displayName());

			this.addRenderableWidget(Button
					.builder(label, button -> {
						this.config.setProvider(provider);
						this.config.save();
						this.onPick.accept(provider);
					})
					.bounds(centerX - 100, top + i * rowHeight, 200, 20)
					.build());
		}
	}

	@Override
	public void onClose() {
		this.config.save();
		this.minecraft.setScreenAndShow(this.parent);
	}
}
