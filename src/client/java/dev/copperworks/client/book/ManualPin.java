package dev.copperworks.client.book;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * El libro dejado en una esquina, abierto por donde estaba: se ve jugando y encima de los inventarios, para mirar una
 * receta mientras se hace. Se pasa de lado con las flechas y con la tecla del manual vuelve a abrirse.
 */
final class ManualPin {
	private static ManualScreen book;

	private ManualPin() {
	}

	static boolean active() {
		return book != null;
	}

	static void pin(String where, int side) {
		book = ManualScreen.forCorner(where, side);
	}

	static void unpin() {
		book = null;
	}

	/** Abre el libro entero por donde iba la esquina y la quita. */
	static void reopen() {
		if (book != null) {
			String where = book.cornerPlace();
			book = null;
			Minecraft.getInstance().setScreen(ManualScreen.at(where));
		}
	}

	static void flip(int by) {
		if (book != null) {
			book.flip(by);
		}
	}

	/** Jugando (sin pantallas, o con el chat). */
	static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (book != null && !client.options.hideGui && (client.screen == null || client.screen instanceof ChatScreen)) {
			draw(g, -1, -1, false);
		}
	}

	private static void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean cursor) {
		Minecraft client = Minecraft.getInstance();
		// A una escala que dé píxeles enteros, para que la letra no se vea rota.
		double gui = client.getWindow().getGuiScale();
		double fits = Math.min(1.0, Math.min(g.guiWidth() * 0.3 / ManualScreen.CORNER_W, g.guiHeight() * 0.7 / ManualScreen.CORNER_H));
		float k = (float) (Math.max(1.0, Math.floor(fits * gui)) / gui);
		book.drawCorner(g, 4f, 4f, k, mouseX, mouseY, cursor);
	}

	/** Encima de los inventarios se ve igual, y además se puede pulsar. */
	static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof AbstractContainerScreen<?>)) {
				return;
			}
			ScreenEvents.afterExtract(screen).register((current, g, mouseX, mouseY, partialTick) -> {
				if (book != null) {
					g.nextStratum();
					draw(g, mouseX, mouseY, true);
				}
			});
			ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> book == null || !book.clickCorner(event.x(), event.y()));
			ScreenKeyboardEvents.allowKeyPress(screen).register((current, event) -> {
				int key = event.key();
				if (book == null || writing(current) || key != InputConstants.KEY_LEFT && key != InputConstants.KEY_RIGHT) {
					return true;
				}
				flip(key == InputConstants.KEY_RIGHT ? 1 : -1);
				return false;
			});
		});
	}

	private static boolean writing(Screen screen) {
		return screen.getFocused() instanceof EditBox box && box.canConsumeInput();
	}
}
