package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.RegulatorMenu;
import dev.copperworks.kinetic.Kinetics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** Panel del regulador de velocidad: un riel continuo de 0 a 200 RPM (diseño de Blockbench). */
public class RegulatorScreen extends AbstractContainerScreen<RegulatorMenu> {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/regulator_gui.png");
	private static final int TITLE = 0xFFFFE08A, LABEL = 0xFF4FB878, VALUE = 0xFF7DFFA0;
	/** Dónde queda el centro del pomo a 0 y a 200 RPM, y la altura del riel. */
	private static final int LEFT = 18, RIGHT = 158, RAIL_Y = 50;
	/** El pomo va de 4 en 4 RPM. */
	private static final int STEP = 4;

	private boolean dragging;
	private int asked = -1;

	public RegulatorScreen(RegulatorMenu menu, Inventory inv, Component title) {
		super(menu, inv, title, 176, 96);
		inventoryLabelY = 1000;
	}

	private void choose(double mouseX) {
		double part = Math.clamp((mouseX - leftPos - LEFT) / (RIGHT - LEFT), 0.0, 1.0);
		set((int) Math.round(part * Kinetics.MAX_RPM / STEP) * STEP);
	}

	private void set(int rpm) {
		int now = asked >= 0 ? asked : menu.setting();
		if (rpm == now) {
			return;
		}
		asked = rpm;
		// Un chasquido cada 20 RPM, como una rueda dentada.
		if (rpm / 20 != now / 20) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.8f + rpm / 400f));
		}
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, rpm);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x() - leftPos, y = event.y() - topPos;
		if (event.button() == 0 && x >= LEFT - 8 && x <= RIGHT + 8 && y >= RAIL_Y - 14 && y <= RAIL_Y + 14) {
			dragging = true;
			asked = -1;
			choose(event.x());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			choose(event.x());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		asked = -1;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		asked = -1;
		set(Math.clamp(menu.setting() + (int) Math.signum(scrollY) * STEP, 0, Kinetics.MAX_RPM));
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, 176, 96, 256, 128);
		int knob = LEFT + Math.round(shown() * (RIGHT - LEFT) / (float) Kinetics.MAX_RPM);
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + knob - 6, topPos + RAIL_Y - 10, 176f, 0f, 12, 20, 256, 128);
	}

	/** Mientras se arrastra, el pomo sigue al ratón sin esperar al servidor. */
	private int shown() {
		return dragging && asked >= 0 ? asked : menu.setting();
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.centeredText(font, title, 88, 11, TITLE);
		g.centeredText(font, Component.translatable("gui.copperworks.regulator.limit", shown()), 88, 66, VALUE);
		g.centeredText(font, Component.translatable("gui.copperworks.regulator.output", menu.output()), 88, 77, LABEL);
	}
}
