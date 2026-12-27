package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.arena.KnightArena;
import dev.copperworks.client.mixin.BossOverlayAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * La gota morada con fuego que se gana al matar al Caballero: aparece en grande al vencerlo y se queda arriba en el
 * centro de la pantalla, una por victoria, hasta que el jugador muera dentro de la sala. En el aviso del reto también
 * salen.
 */
public final class KnightDrop implements HudElement {
	/** Fotogramas del fuego, apilados de arriba abajo. */
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/knight_drop.png");
	private static final int SIZE = 32, FRAMES = 8;
	private static final long SHOWN_MILLIS = 6000;
	/** Arriba van algo más pequeñas, y como mucho cinco: el resto, en número. */
	private static final float SMALL = 0.75f;
	private static final int SPACE = 20, MOST = 5;

	private static long wonAt;
	private static int wins;

	/** Acaba de matarlo: sale la gota. */
	static void won(int total) {
		wins = total;
		wonAt = System.currentTimeMillis();
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_POWER_SELECT, 1f));
	}

	/** Una gota con su fuego moviéndose, de 32 por 32. */
	static void draw(GuiGraphicsExtractor graphics, int x, int y, float alpha, int offset) {
		int frame = (int) ((System.currentTimeMillis() / 90 + offset) % FRAMES);
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, frame * SIZE, SIZE, SIZE, SIZE, SIZE * FRAMES, ARGB.white(alpha));
	}

	/** Las que lleva ganadas, arriba en el centro, debajo de las barras de jefe si las hay. */
	private static void kept(GuiGraphicsExtractor graphics, Minecraft mc) {
		int has = KnightArena.wins(mc.player);
		if (has <= 0) {
			return;
		}
		int drops = Math.min(has, MOST), size = Math.round(SIZE * SMALL);
		int width = (drops - 1) * SPACE + size;
		int bars = ((BossOverlayAccessor) mc.gui.getBossOverlay()).copperworks$events().size();
		int y = Math.max(2 + (bars > 0 ? 10 + bars * 19 : 0), KnightBar.bottom);
		int x = (graphics.guiWidth() - width) / 2;
		for (int i = 0; i < drops; i++) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + i * SPACE, y);
			graphics.pose().scale(SMALL, SMALL);
			draw(graphics, 0, 0, 1f, i * 3);
			graphics.pose().popMatrix();
		}
		if (has > MOST) {
			graphics.text(mc.font, "+" + (has - MOST), x + width + 2, y + size / 2 - 2, 0xFFE0A8FF);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) {
			return;
		}
		kept(graphics, mc);
		long age = System.currentTimeMillis() - wonAt;
		if (age >= SHOWN_MILLIS) {
			return;
		}
		// Entra de golpe, un poco pasada de tamaño, y al final se desvanece.
		float in = Mth.clamp(age / 350f, 0f, 1f);
		float scale = 2f * (in < 1f ? 1.4f * in - 0.4f * in * in + 0.3f * Mth.sin(in * Mth.PI) : 1f);
		float alpha = Mth.clamp((SHOWN_MILLIS - age) / 800f, 0f, 1f);
		int x = graphics.guiWidth() / 2, y = graphics.guiHeight() / 3;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		draw(graphics, -SIZE / 2, -SIZE / 2, alpha, 0);
		graphics.pose().popMatrix();
		if (in >= 1f && alpha > 0.1f) {
			graphics.centeredText(mc.font, Component.translatable("gui.copperworks.drop", wins), x, y + 36, ARGB.color((int) (alpha * 255), 0xE0A8FF));
		}
	}
}
