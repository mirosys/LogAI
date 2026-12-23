package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;
import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;

/**
 * The way into LogAI's settings: a small button in the corner of the title screen.
 *
 * <p>The newer versions leave this to Mod Menu, which these do not reliably have. The
 * button handles its own click, since the screen it sits on knows nothing about it.
 */
final class SettingsButton extends ButtonWidget {
	private static final int ID = 0x10A1;
	private static final int WIDTH = 44;
	private static final int MARGIN = 4;

	private static Field buttons;

	private SettingsButton(int screenWidth) {
		super(ID, screenWidth - WIDTH - MARGIN, MARGIN, WIDTH, 20, "LogAI");
	}

	/** Puts the button on the screen unless it is already there. */
	@SuppressWarnings("unchecked")
	static void addTo(Screen screen) throws ReflectiveOperationException {
		if (buttons == null) {
			buttons = GameFields.find(Screen.class, "field_1232", "buttons");
		}

		List<ButtonWidget> present = (List<ButtonWidget>) buttons.get(screen);

		for (ButtonWidget button : present) {
			if (button instanceof SettingsButton) {
				return;
			}
		}

		present.add(new SettingsButton(screen.width));
	}

	@Override
	public boolean isMouseOver(MinecraftClient client, int mouseX, int mouseY) {
		boolean clicked = super.isMouseOver(client, mouseX, mouseY);

		if (clicked) {
			// The title screen is still working through its buttons; next tick, then.
			YarnClient.openSettingsSoon();
		}

		return clicked;
	}
}
