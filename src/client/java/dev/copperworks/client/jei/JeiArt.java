package dev.copperworks.client.jei;

import dev.copperworks.CopperWorks;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Los dibujos de las ventanas de JEI: el marco, las casillas, la flecha y los iconos pequeños. */
final class JeiArt {
	private static final Identifier PANEL = CopperWorks.id("textures/gui/jei/panel.png");
	private static final Identifier PARTS = CopperWorks.id("textures/gui/jei/piezas.png");
	private static final Identifier ICONS = CopperWorks.id("textures/gui/jei/iconos.png");

	/** Los iconos de iconos.png, de 9×9. */
	static final int SPIN = 0, CLOCK = 1, DROP = 2, CHANCE = 3, INK = 4;
	/** El ancho del marco de panel.png y el del trozo que se repite. */
	private static final int EDGE = 8, TILE = 32;

	private JeiArt() {
	}

	static IDrawable slot(IGuiHelper gui) {
		return gui.drawableBuilder(PARTS, 0, 0, 18, 18).setTextureSize(64, 48).build();
	}

	static IDrawable resultSlot(IGuiHelper gui) {
		return gui.drawableBuilder(PARTS, 18, 0, 26, 26).setTextureSize(64, 48).build();
	}

	/** El marco en nueve trozos: esquinas fijas, y los lados y el centro repetidos. */
	static void panel(GuiGraphicsExtractor g, int width, int height) {
		int[] xs = { 0, EDGE, width - EDGE }, ys = { 0, EDGE, height - EDGE };
		int[] widths = { EDGE, width - 2 * EDGE, EDGE }, heights = { EDGE, height - 2 * EDGE, EDGE };
		int[] us = { 0, EDGE, EDGE + TILE };
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				for (int y = 0; y < heights[row]; y += TILE) {
					for (int x = 0; x < widths[column]; x += TILE) {
						g.blit(RenderPipelines.GUI_TEXTURED, PANEL, xs[column] + x, ys[row] + y, us[column], us[row],
								Math.min(TILE, widths[column] - x), Math.min(TILE, heights[row] - y), 48, 48);
					}
				}
			}
		}
	}

	/** La flecha, que se va llenando: {@code filled} de 0 a 1. */
	static void arrow(GuiGraphicsExtractor g, int x, int y, float filled) {
		g.blit(RenderPipelines.GUI_TEXTURED, PARTS, x, y, 0, 26, 22, 15, 64, 48);
		g.blit(RenderPipelines.GUI_TEXTURED, PARTS, x, y, 22, 26, Math.round(22 * filled), 15, 64, 48);
	}

	static void icon(GuiGraphicsExtractor g, int x, int y, int which) {
		g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, which * 9, 0, 9, 9, 45, 9);
	}
}
