package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.HospitalMenu;
import dev.copperworks.block.RobotType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** Panel de la baliza hospital: cómo va el mecánico, su cofre de placas y el botón para quitarlo. */
public class HospitalScreen extends AbstractContainerScreen<HospitalMenu> {
	private static final Identifier BACKGROUND = CopperWorks.id("textures/gui/hospital_gui.png");
	private static final int TITLE = 0xFF3B1D10;
	private static final int LIGHT = 0xFFE8DFC6;
	private static final int BAD = 0xFFFF7A5C;
	private static final int GOOD = 0xFF7CE07C;
	private static final int BUTTON_X = 50, BUTTON_Y = 94, BUTTON_W = 76, BUTTON_H = 18;

	/** Eliminar pide un segundo clic: hasta cuándo vale el primero. */
	private long confirmUntil;

	public HospitalScreen(HospitalMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 200);
	}

	private boolean confirming() {
		return System.currentTimeMillis() < confirmUntil;
	}

	private boolean overButton(double mouseX, double mouseY) {
		double x = mouseX - leftPos - BUTTON_X, y = mouseY - topPos - BUTTON_Y;
		return x >= 0 && x < BUTTON_W && y >= 0 && y < BUTTON_H;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && overButton(event.x(), event.y())) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			if (confirming()) {
				confirmUntil = 0;
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, HospitalMenu.REMOVE);
			} else {
				confirmUntil = System.currentTimeMillis() + 3000;
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0f, 0f, 176, 200, 256, 256);
		int v = overButton(mouseX, mouseY) ? 18 : 0;
		g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos + BUTTON_X, topPos + BUTTON_Y, 176f, v, BUTTON_W, BUTTON_H, 256, 256, 0xFFFF7060);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.hospital.title"), 88, 7, 160, TITLE);
		int plates = menu.plates(), cost = menu.cost(), broken = menu.broken();
		line(g, 0, Component.translatable("gui.copperworks.hospital.plates", plates, cost), plates < cost ? BAD : LIGHT);
		line(g, 1, Component.translatable("gui.copperworks.hospital.broken", broken), LIGHT);
		RobotType patient = menu.patient();
		if (menu.mechanicBroken()) {
			line(g, 2, Component.translatable("gui.copperworks.hospital.self_broken"), BAD);
		} else if (patient != null) {
			line(g, 2, Component.translatable("gui.copperworks.hospital.repairing",
					Component.translatable("gui.copperworks.beacon." + patient.name().toLowerCase(java.util.Locale.ROOT))), GOOD);
		} else if (broken > 0 && plates < cost) {
			line(g, 2, Component.translatable("gui.copperworks.hospital.no_plates"), BAD);
		} else {
			line(g, 2, Component.translatable("gui.copperworks.hospital.waiting"), LIGHT);
		}
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.beacon." + (confirming() ? "confirm" : "remove")),
				BUTTON_X + BUTTON_W / 2, BUTTON_Y + 5, BUTTON_W - 8, LIGHT);
	}

	/** Una línea de la pantalla de datos, encogida si no cabe. */
	private void line(GuiGraphicsExtractor g, int row, Component text, int color) {
		float scale = Math.min(1f, 156f / font.width(text));
		g.pose().pushMatrix();
		g.pose().translate(10f, 24f + row * 13 + 4f - 4f * scale);
		g.pose().scale(scale, scale);
		g.text(font, text, 0, 0, color, false);
		g.pose().popMatrix();
	}
}
