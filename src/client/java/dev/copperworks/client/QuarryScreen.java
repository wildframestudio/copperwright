package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.quarry.QuarryBlockEntity;
import dev.copperworks.quarry.QuarryMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** Ventana de la cantera (diseño de Blockbench: textura 256x256 con el panel de 176x222 y los botones a la derecha). */
public class QuarryScreen extends AbstractContainerScreen<QuarryMenu> {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/quarry_gui.png");
	private static final int TITLE = 0xFFFFE08A, VALUE = 0xFFE8DFC6, BAD = 0xFFFF7A5C, GOOD = 0xFF7CE07C, WARN = 0xFFFFC24A, OFF = 0xFF9A8F80;
	/** Dónde está cada botón: x, y, ancho; el alto es siempre 18. */
	private static final int[][] BUTTONS = { { 8, 76, 78 }, { 90, 76, 78 }, { 8, 96, 18 }, { 68, 96, 18 }, { 90, 96, 78 } };

	public QuarryScreen(QuarryMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 222);
		inventoryLabelY = -1000;
	}

	private boolean enabled(int button) {
		return button != QuarryMenu.BUTTON_NEXT || menu.locked();
	}

	private int buttonAt(double mouseX, double mouseY) {
		for (int i = 0; i < BUTTONS.length; i++) {
			int x = leftPos + BUTTONS[i][0], y = topPos + BUTTONS[i][1];
			if (mouseX >= x && mouseX < x + BUTTONS[i][2] && mouseY >= y && mouseY < y + 18) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = buttonAt(event.x(), event.y());
		if (event.button() == 0 && button >= 0 && enabled(button)) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, 176, 222, 256, 256);
		int hovered = buttonAt(mouseX, mouseY);
		for (int i = 0; i < BUTTONS.length; i++) {
			boolean wide = BUTTONS[i][2] > 18;
			// El de modo y el de escombros se quedan hundidos cuando están en la opción no habitual.
			boolean active = i == QuarryMenu.BUTTON_MODE && menu.veins() || i == QuarryMenu.BUTTON_RUBBLE && menu.discards();
			int u, v;
			if (wide) {
				u = 176;
				v = !enabled(i) ? 54 : hovered == i ? 18 : active ? 36 : 0;
			} else {
				u = !enabled(i) ? 212 : hovered == i ? 194 : 176;
				v = 72;
			}
			g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + BUTTONS[i][0], topPos + BUTTONS[i][1], (float) u, (float) v,
					BUTTONS[i][2], 18, 256, 256);
		}
		if (hovered == QuarryMenu.BUTTON_RUBBLE) {
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.quarry.rubble.hint"), mouseX, mouseY);
		} else if (hovered == QuarryMenu.BUTTON_NEXT) {
			g.setTooltipForNextFrame(font, Component.translatable("gui.copperworks.quarry.next.hint"), mouseX, mouseY);
		}
	}

	private Component status() {
		return Component.translatable("gui.copperworks.quarry.status." + QuarryBlockEntity.statusKey(menu.status()));
	}

	private int statusColor() {
		return switch (menu.status()) {
			case QuarryBlockEntity.WORKING, QuarryBlockEntity.FINISHED -> GOOD;
			case QuarryBlockEntity.ASSEMBLING, QuarryBlockEntity.SOMEONE_BELOW -> WARN;
			default -> BAD;
		};
	}

	/** Un texto alineado a la izquierda que se encoge si no cabe. */
	private void line(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
		int real = Math.min(width, font.width(text));
		GuiText.fitted(g, font, text, x + real / 2, y, width, color);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		GuiText.fitted(g, font, title, 88, 8, 140, TITLE);
		line(g, status(), 10, 24, 130, statusColor());
		line(g, Component.translatable("gui.copperworks.quarry.zone", menu.width(), menu.length()), 10, 36, 130, VALUE);
		line(g, Component.translatable("gui.copperworks.quarry.layer", menu.layer(), menu.layers()), 10, 48, 130, VALUE);
		line(g, Component.translatable("gui.copperworks.quarry.progress", menu.percent()), 10, 60, 130, VALUE);
		GuiText.fitted(g, font, Component.translatable(menu.veins() ? "gui.copperworks.quarry.mode.veins" : "gui.copperworks.quarry.mode.all"),
				47, 81, 72, VALUE);
		GuiText.fitted(g, font, Component.translatable(menu.discards() ? "gui.copperworks.quarry.rubble.drop" : "gui.copperworks.quarry.rubble.keep"),
				129, 81, 72, VALUE);
		GuiText.fitted(g, font, Component.literal("-"), 17, 101, 14, VALUE);
		GuiText.fitted(g, font, Component.literal("+"), 77, 101, 14, VALUE);
		GuiText.fitted(g, font, menu.depthChoice() <= 0 ? Component.translatable("gui.copperworks.quarry.depth.bottom")
				: Component.translatable("gui.copperworks.quarry.depth", menu.depthChoice()), 47, 101, 38, VALUE);
		GuiText.fitted(g, font, Component.translatable("gui.copperworks.quarry.next"), 129, 101, 72, menu.locked() ? VALUE : OFF);
		Component beams = menu.beamsNeeded() > 0 ? Component.translatable("gui.copperworks.quarry.beams.missing", menu.beamsNeeded())
				: menu.beams() > 0 ? Component.translatable("gui.copperworks.quarry.beams.stored", menu.beams())
				: Component.translatable("gui.copperworks.quarry.beams.ready");
		line(g, beams, 28, 123, 62, menu.beamsNeeded() > 0 ? WARN : VALUE);
	}
}
