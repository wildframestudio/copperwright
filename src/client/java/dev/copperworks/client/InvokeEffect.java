package dev.copperworks.client;

import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.copperworks.arena.Invocation;
import dev.copperworks.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** Lo que se ve en el pedestal mientras invoca: la espada rota en el aire, los anillos, las runas y la clavada. */
final class InvokeEffect {
	/** Tamaño de la espada, cuánto baja el filo roto por debajo del centro del objeto, y lo que se hunde en la ranura. */
	private static final float SCALE = 1f, TIP = 9.75f / 16f, DEPTH = 3f / 16f;
	static final float TILT = 180f;
	/** A qué altura sobre la base del bloque queda el centro de la espada ya clavada. */
	static final float REST = Invocation.SLOT_Y + TIP * SCALE - DEPTH;

	private InvokeEffect() {
	}

	/** El origen de la pila es la base del bloque, en su centro. */
	static void submit(KnightEffects.Effect effect, float age, PoseStack pose, SubmitNodeCollector collector) {
		Minecraft mc = Minecraft.getInstance();
		float slot = Invocation.SLOT_Y, stab = Invocation.STAB;
		float gather = Mth.clamp(age / (stab - 6f), 0f, 1f);
		float plunge = Mth.clamp((age - (stab - 6f)) / 6f, 0f, 1f);
		// Flota y sube girando; al final se clava de golpe.
		float hover = slot + TIP + 0.9f + 0.9f * gather + 0.08f * Mth.sin(age * 0.3f);
		float height = Mth.lerp(plunge * plunge, hover, slot + TIP * SCALE - DEPTH);
		// Gira cada vez más deprisa y al caer se endereza para entrar de canto en la ranura.
		float turning = Math.min(age, stab - 6f) * (8f + gather * 14f);
		float spin = Mth.lerp(plunge, turning, 360f * Math.round(turning / 360f));
		ItemStackRenderState item = new ItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(item, new ItemStack(ModItems.BROKEN_SWORD), ItemDisplayContext.NONE, mc.level, null, 0);
		float grow = Mth.clamp(age / 8f, 0f, 1f) * SCALE;
		pose.pushPose();
		pose.translate(0f, height, 0f);
		pose.mulPose(Axis.YP.rotationDegrees(spin));
		pose.mulPose(Axis.ZP.rotationDegrees(TILT));
		pose.scale(grow, grow, grow);
		item.submit(pose, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		float fade = Mth.clamp((effect.life() - age) / 10f, 0f, 1f);
		collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> energy(at, out, age, gather, fade, height, effect.seed()));
	}

	private static void energy(PoseStack.Pose at, VertexConsumer out, float age, float gather, float fade, float height, int seed) {
		float[] color = KnightEffects.energy(0);
		float open = Mth.clamp(age / 14f, 0f, 1f) * fade;
		float radius = 3.2f * open;
		// El círculo del suelo.
		KnightEffects.band(at, out, radius - 0.09f, radius, 0.05f, 0.05f, KnightEffects.WHITE, fade, color, fade);
		KnightEffects.band(at, out, radius * 0.72f - 0.05f, radius * 0.72f, 0.055f, 0.055f, color, fade, color, fade);
		KnightEffects.band(at, out, 0f, radius, 0.04f, 0.04f, color, 0.1f * fade, color, 0.3f * gather * fade);
		for (int i = 0; i < 12; i++) {
			float a = age * 0.06f + Mth.TWO_PI * i / 12;
			float c = Mth.cos(a), s = Mth.sin(a);
			boolean lit = i < gather * 12f;
			Vector3f in = new Vector3f(c * radius * 0.76f, 0.06f, s * radius * 0.76f), outer = new Vector3f(c * radius * 0.96f, 0.06f, s * radius * 0.96f);
			Vector3f mid = new Vector3f(in).lerp(outer, 0.5f), side = new Vector3f(-s * 0.16f, 0f, c * 0.16f);
			float alpha = (lit ? 1f : 0.25f) * fade;
			KnightEffects.segment(at, out, in, new Vector3f(mid).add(side), 0.02f, lit ? KnightEffects.WHITE : color, alpha);
			KnightEffects.segment(at, out, new Vector3f(mid).add(side), outer, 0.02f, lit ? KnightEffects.WHITE : color, alpha);
			KnightEffects.segment(at, out, in, new Vector3f(mid).sub(side), 0.02f, color, alpha);
			KnightEffects.segment(at, out, new Vector3f(mid).sub(side), outer, 0.02f, color, alpha);
		}
		// Tres anillos que giran a distintas alturas alrededor de la espada.
		for (int ring = 0; ring < 3; ring++) {
			float r = (1.5f - 0.35f * ring) * open * (1f - 0.35f * gather);
			float y = height - 0.7f + ring * 0.7f + 0.12f * Mth.sin(age * 0.2f + ring * 2f);
			float turn = age * (0.12f + 0.05f * ring) * (ring % 2 == 0 ? 1f : -1f);
			for (int k = 0; k < 10; k++) {
				float a = turn + Mth.TWO_PI * k / 10, b = a + 0.42f;
				KnightEffects.segment(at, out, new Vector3f(Mth.cos(a) * r, y, Mth.sin(a) * r), new Vector3f(Mth.cos(b) * r, y, Mth.sin(b) * r), 0.025f,
						k % 2 == 0 ? KnightEffects.WHITE : color, fade * open);
			}
		}
		// Rayos del suelo a la espada, cada vez más.
		Random random = new Random(seed + (int) (age / 2f) * 31L);
		int arcs = 1 + (int) (gather * 6f);
		Vector3f sword = new Vector3f(0f, height, 0f);
		for (int i = 0; i < arcs; i++) {
			float a = random.nextFloat() * Mth.TWO_PI;
			Vector3f from = new Vector3f(Mth.cos(a) * radius * 0.72f, 0.1f, Mth.sin(a) * radius * 0.72f);
			KnightEffects.arc(at, out, from, sword, (0.4f + 0.6f * gather) * fade, 0, random.nextInt());
		}
		// Una columna de luz que crece.
		float column = 0.12f + 0.45f * gather;
		KnightEffects.band(at, out, column, column * 0.6f, 0f, 9f * gather, color, 0.45f * fade, color, 0f);
	}
}
