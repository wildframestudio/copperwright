package dev.copperworks.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Textos de las ventanas que nunca se salen de su hueco. */
final class GuiText {
	private GuiText() {
	}

	/** Centrado y, si no cabe, encogido: así ningún idioma se sale. */
	static void fitted(GuiGraphicsExtractor g, Font font, Component text, int centre, int y, int width, int color) {
		float scale = Math.min(1f, (float) width / font.width(text));
		g.pose().pushMatrix();
		g.pose().translate(centre - font.width(text) * scale / 2f, y + 4f - 4f * scale);
		g.pose().scale(scale, scale);
		g.text(font, text, 0, 0, color, false);
		g.pose().popMatrix();
	}
}
