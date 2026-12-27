package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.CopperKnight;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** La barra de vida del Caballero: su espada tumbada, con la vida dentro de la hoja, color por fase, rastro del daño y temblor al golpearle. */
public final class KnightBar implements HudElement {
	private static final Identifier FRAME = CopperWorks.id("textures/gui/knight_bar_frame.png");
	private static final Identifier FILL = CopperWorks.id("textures/gui/knight_bar_fill.png");
	/** El fuego morado de la última fase: fotogramas apilados que sobresalen por encima de la espada. */
	private static final Identifier FIRE = CopperWorks.id("textures/gui/knight_bar_fire.png");
	private static final int FIRE_HEIGHT = 48, FIRE_FRAMES = 8, FIRE_RISE = 8;
	/** Lo que tarda en cambiar de color al pasar de fase. */
	private static final float CHANGE_MILLIS = 700f;
	/** El canal de la hoja donde va la vida: se vacía desde la punta hacia la guarda. */
	private static final int WIDTH = 256, HEIGHT = 40, WINDOW_X = 58, WINDOW_Y = 16, WINDOW = 168;

	private int knight = -1;
	/** Lo lleno que se dibuja y el rastro blanco que baja detrás. */
	/** Lo que ocupa la barra desde arriba si se está viendo, para que las gotas vayan debajo. */
	static int bottom;

	private float ghost = 1f, shown = 0f, last = 1f;
	private long hitAt, appearedAt, ghostAt, changedAt;
	private int phaseShown, phaseBefore;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || mc.options.hideGui) {
			return;
		}
		CopperKnight boss = null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof CopperKnight k && k.rise() >= 1f && k.distanceToSqr(mc.player) < 48 * 48) {
				boss = k;
				break;
			}
		}
		long now = System.currentTimeMillis();
		if (boss == null) {
			knight = -1;
			bottom = 0;
			return;
		}
		float health = Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0f, 1f);
		if (boss.getId() != knight) {
			knight = boss.getId();
			appearedAt = now;
			ghost = health;
			shown = 0f;
			last = health;
			phaseShown = phaseBefore = boss.phase();
			changedAt = 0;
		}
		float passed = Math.min(0.1f, (now - ghostAt) / 1000f);
		ghostAt = now;
		if (health < last - 0.0005f) {
			hitAt = now;
		}
		last = health;
		// Al aparecer se llena; luego sigue a la vida y el rastro va detrás.
		float fill = Math.min(1f, (now - appearedAt) / 900f);
		shown = health * fill;
		if (now - hitAt > 450) {
			ghost = Math.max(health, ghost - passed * 0.35f);
		}
		ghost = Math.max(ghost, health);

		int phase = boss.phase();
		if (phase != phaseShown) {
			phaseBefore = phaseShown;
			phaseShown = phase;
			changedAt = now;
		}
		// De 0 a 1 mientras la espada pasa del color de antes al nuevo.
		float change = Mth.clamp((now - changedAt) / CHANGE_MILLIS, 0f, 1f);
		float shake = Math.max(0f, 1f - (now - hitAt) / 220f);
		int x = (graphics.guiWidth() - WIDTH) / 2 + Math.round(Mth.sin(now / 17f) * 3f * shake);
		int y = 4 + Math.round(Mth.sin(now / 11f) * 2f * shake);
		// Hasta dónde llega: el nombre de la fase va 32 por debajo.
		bottom = 4 + 32 + mc.font.lineHeight;
		int left = x + WINDOW_X, top = y + WINDOW_Y;
		graphics.fill(left, top, left + WINDOW, top + 8, 0xE0080A14);
		int trail = Math.round(WINDOW * ghost * fill), full = Math.round(WINDOW * shown);
		if (trail > full) {
			graphics.fill(left + full, top, left + trail, top + 8, 0xFFF2F6FF);
		}
		if (full > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, FILL, left, top, 0, phase * 8, full, 8, WINDOW, 24);
			// Un brillo que la recorre y el filo de la energía.
			int sweep = (int) (now / 6 % (WINDOW + 60)) - 30;
			graphics.fill(left + Mth.clamp(sweep, 0, full), top, left + Mth.clamp(sweep + 10, 0, full), top + 8, 0x40FFFFFF);
			graphics.fill(left + Math.max(0, full - 2), top, left + full, top + 8, 0xFFFFFFFF);
		}
		// Donde cambia de fase. En la última la vida vuelve a estar entera y ya no hay más cambios.
		for (float mark : phase == 2 ? new float[0] : new float[] { 0.33f, 0.66f }) {
			int at = left + Math.round(WINDOW * mark);
			graphics.fill(at, top, at + 1, top + 8, 0xFF0A0C18);
		}
		if (change < 1f) {
			sword(graphics, x, y, phaseBefore, 1f);
		}
		sword(graphics, x, y, phase, change);
		if (change < 1f) {
			// Un fogonazo que recorre la hoja mientras cambia.
			int front = x + Math.round(WIDTH * change);
			graphics.fill(Math.max(x, front - 14), top - 2, Math.min(x + WIDTH, front), top + 10, 0xA0FFFFFF);
		}
		if (phase == 2) {
			int frame = (int) (now / 80 % FIRE_FRAMES);
			graphics.blit(RenderPipelines.GUI_TEXTURED, FIRE, x, y - FIRE_RISE, 0, frame * FIRE_HEIGHT, WIDTH, FIRE_HEIGHT, WIDTH,
					FIRE_HEIGHT * FIRE_FRAMES, ARGB.white(change));
		}
		int color = phase == 0 ? 0xFF8FD8FF : phase == 1 ? 0xFF8CF0C0 : 0xFFE0A8FF;
		Component name = Component.translatable("entity.copperworks.copper_knight").withStyle(net.minecraft.ChatFormatting.BOLD);
		graphics.centeredText(mc.font, name, x + WIDTH / 2, y + 1, 0xFFF5D9C0);
		graphics.centeredText(mc.font, Component.translatable("boss.copperworks.knight.phase" + phase), x + WIDTH / 2, y + 32, color);
	}

	/** La espada del color de esa fase. */
	private static void sword(GuiGraphicsExtractor graphics, int x, int y, int phase, float alpha) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, FRAME, x, y, 0, phase * HEIGHT, WIDTH, HEIGHT, WIDTH, HEIGHT * 3, ARGB.white(alpha));
	}
}
