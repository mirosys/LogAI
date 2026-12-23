package dev.mirosys.logai.legacy;

import java.lang.reflect.Field;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * The way into LogAI's settings: a small button in the corner of the main menu.
 *
 * <p>Forge's mod list could open them too, but the interface for that changed between
 * 1.8.9 and 1.12.2, and a button in plain sight is easier to find. It handles its own
 * click, since the screen it sits on knows nothing about it.
 */
final class SettingsButton extends GuiButton {
	private static final int ID = 0x10A1;
	private static final int WIDTH = 44;
	private static final int MARGIN = 4;

	private static Field buttons;

	private SettingsButton(int screenWidth) {
		super(ID, screenWidth - WIDTH - MARGIN, MARGIN, WIDTH, 20, "LogAI");
	}

	/** Puts the button on the screen unless it is already there. */
	@SuppressWarnings("unchecked")
	static void addTo(GuiScreen screen) throws ReflectiveOperationException {
		if (buttons == null) {
			buttons = GameFields.find(GuiScreen.class, "field_146292_n", "buttonList");
		}

		List<GuiButton> present = (List<GuiButton>) buttons.get(screen);

		for (GuiButton button : present) {
			if (button instanceof SettingsButton) {
				return;
			}
		}

		present.add(new SettingsButton(screen.width));
	}

	@Override
	public boolean mousePressed(Minecraft client, int mouseX, int mouseY) {
		boolean clicked = super.mousePressed(client, mouseX, mouseY);

		if (clicked) {
			// The main menu is still working through its buttons; next tick, then.
			LogAIForge.openSettingsSoon();
		}

		return clicked;
	}
}
