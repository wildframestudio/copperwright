package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.item.MechArmorItem;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** El aire de la mochila, dibujado como un tanque en la esquina inferior derecha. */
public final class AirHud implements HudElement {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/air_hud.png");

	private static final int WIDTH = 24, HEIGHT = 56, MARGIN = 4;
	private static final int WINDOW_X = 6, WINDOW_Y = 12, WINDOW_WIDTH = 12, WINDOW_HEIGHT = 36, SURFACE_HEIGHT = 3;

	private static void blit(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, u, v, width, height, 64, 64);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
			return;
		}
		ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof MechArmorItem) || !MechArmorItem.hasTank(chest)) {
			return;
		}
		float fraction = Math.clamp((float) MechArmorItem.air(chest) / AirTankItem.CAPACITY, 0f, 1f);
		int x = graphics.guiWidth() - WIDTH - MARGIN;
		int y = graphics.guiHeight() - HEIGHT - MARGIN;
		blit(graphics, x, y, 0, 0, WIDTH, HEIGHT);
		boolean low = fraction < 0.2f;
		int level = Math.round(WINDOW_HEIGHT * fraction);
		if (level > 0) {
			// El aire llena la ventana de abajo arriba.
			int top = WINDOW_HEIGHT - level;
			blit(graphics, x + WINDOW_X, y + WINDOW_Y + top, low ? 36 : 24, top, WINDOW_WIDTH, level);
			if (top >= SURFACE_HEIGHT) {
				// La superficie ondula justo encima del aire: un fotograma cada 0,2 s.
				int frame = (int) (System.currentTimeMillis() / 200 % 4);
				blit(graphics, x + WINDOW_X, y + WINDOW_Y + top - SURFACE_HEIGHT, frame * WINDOW_WIDTH, low ? 61 : 58, WINDOW_WIDTH, SURFACE_HEIGHT);
			}
		}
		blit(graphics, x + WINDOW_X, y + WINDOW_Y, 48, 0, WINDOW_WIDTH, WINDOW_HEIGHT);
	}
}
