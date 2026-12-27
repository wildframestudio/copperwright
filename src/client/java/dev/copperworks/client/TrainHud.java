package dev.copperworks.client;

import java.util.Locale;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.Locomotive;
import dev.copperworks.entity.TrainPart;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** El cuadro del maquinista: velocidad, modo, próxima estación y aire. */
public final class TrainHud implements HudElement {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/train_hud.png");
	private static final int WIDTH = 120, HEIGHT = 40;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof TrainPart seat) || seat.slot() != 0
				|| !(seat.car() instanceof Locomotive loco)) {
			return;
		}
		int x = (g.guiWidth() - WIDTH) / 2;
		int y = 4;
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, WIDTH, HEIGHT, 256, 256);
		Component mode = Component.translatable(loco.manual() ? "gui.copperworks.train.manual" : "gui.copperworks.train.auto");
		g.text(mc.font, String.format(Locale.ROOT, "%.0f b/s", Math.abs(loco.speed()) * 20), x + 8, y + 3, 0xFFEAF4FF, false);
		g.text(mc.font, mode, x + WIDTH - 8 - mc.font.width(mode), y + 3, loco.manual() ? 0xFFFFC46B : 0xFF8CE89A, false);
		String next = loco.next().isEmpty() ? Component.translatable("message.copperworks.train.no_sheet").getString() : "→ " + loco.next();
		g.text(mc.font, mc.font.plainSubstrByWidth(next, WIDTH - 16), x + 8, y + 12, 0xFFD8C4B4, false);
		int air = Math.round(104f * loco.air() / Locomotive.AIR_CAPACITY);
		g.fill(x + 8, y + 25, x + 8 + air, y + 31, air < 21 ? 0xFFE0603C : 0xFF7FD4E8);
	}
}
