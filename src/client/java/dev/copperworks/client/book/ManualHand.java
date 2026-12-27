package dev.copperworks.client.book;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.client.MechAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;

/**
 * La apertura en primera persona: las dos manos (como con un mapa) suben el libro, se abre delante de los ojos justo donde
 * va a quedar la doble página, y la pantalla funde encima su mismo dibujo para que no se note el cambio. Al cerrar, al
 * revés.
 */
public final class ManualHand {
	/** A cuánto de los ojos queda el libro abierto, y las manos un poco por detrás. */
	private static final float DISTANCE = 0.66f, HANDS = 0.72f;
	/** El ángulo de visión con el que el juego dibuja las manos. */
	private static final float FOV = 70f;

	/** Lo que el juego usa para dibujar un brazo sujetando un mapa. */
	public interface Arms {
		void draw(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm);
	}

	private ManualHand() {
	}

	private static ManualScreen book() {
		return Minecraft.getInstance().screen instanceof ManualScreen book && book.holdsInHand() ? book : null;
	}

	/** Si las manos las lleva el manual (y el juego no dibuja lo de siempre). */
	public static boolean active() {
		return book() != null;
	}

	public static void draw(Arms arms, AbstractClientPlayer player, PoseStack pose, SubmitNodeCollector collector, int light) {
		ManualScreen book = book();
		if (book == null) {
			return;
		}
		ManualScreen.Held held = book.held();
		float raised = held == null ? 1f : held.raised();
		if (!player.isInvisible()) {
			pose.pushPose();
			pose.translate(0f, -0.04f - 0.55f * (1f - raised), -HANDS);
			pose.mulPose(Axis.XP.rotationDegrees(-40f * (1f - raised)));
			pose.mulPose(Axis.YP.rotationDegrees(90f));
			arms.draw(pose, collector, light, HumanoidArm.RIGHT);
			arms.draw(pose, collector, light, HumanoidArm.LEFT);
			pose.popPose();
		}
		if (held != null) {
			drawBook(book, held, pose, collector, light);
		}
	}

	private static void drawBook(ManualScreen book, ManualScreen.Held held, PoseStack pose, SubmitNodeCollector collector, int light) {
		ManualMesh mesh = ManualMesh.get();
		MechAnimations.Animation animation = MechAnimations.book(held.animation());
		if (mesh.isEmpty() || animation == null || MechAnimations.book("abrir") == null) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		int guiW = client.getWindow().getGuiScaledWidth(), guiH = client.getWindow().getGuiScaledHeight();
		// Cuántos bloques mide un píxel de la pantalla a la distancia del libro.
		float unit = 2f * DISTANCE * (float) Math.tan(Math.toRadians(FOV / 2f)) / guiH;
		float[] rect = book.spreadRect();
		ManualScreen.Fit fit = ManualScreen.fit();
		float open = ManualScreen.openness(animation, held.time()), raised = held.raised();
		float coverW = fit.max().x - fit.min().x, coverH = fit.max().y - fit.min().y;
		// Abierto del todo, las tapas miden lo mismo que la doble página con lo que asoman.
		float size = (0.8f + 0.2f * open) * (0.55f + 0.45f * raised);
		float sx = rect[2] * unit / coverW * size;
		float sy = sx + (rect[3] * unit / coverH * size - sx) * open;
		Vector3f centre = ManualScreen.shut().lerp(fit.centre(), open);
		float x = (rect[0] - guiW / 2f) * unit, y = -(rect[1] - guiH / 2f) * unit;
		// Sale de donde se ve el libro en la mano y llega delante.
		x += (0.62f - x) * (1f - raised);
		y += (-0.27f - y) * (1f - raised);
		// Abierto, lo que queda a la distancia justa es la cara de las hojas, no el grosor de las tapas.
		MechAnimations.Animation opened = MechAnimations.book("abrir");
		float pages = mesh.bounds(opened, opened.length(), bone -> bone.startsWith("hojas_"))[1].z;
		float depth = centre.z + (pages - centre.z) * open;
		float length = ManualScreen.length(held.animation());
		float bright = length <= 0f ? 1f : Math.clamp(held.animation().equals("abrir") ? held.time() / length : 1f - held.time() / length, 0f, 1f);
		int lit = towardsFull(light, bright);

		pose.pushPose();
		pose.translate(x, y, -DISTANCE);
		pose.mulPose(Axis.XP.rotationDegrees(-50f * (1f - raised)));
		pose.mulPose(Axis.YP.rotationDegrees(-55f * (1f - raised)));
		pose.scale(sx, sy, sx);
		pose.translate(-centre.x, -centre.y, -depth);
		mesh.draw(pose, collector, animation, held.time(), book.oxidation(), lit, bone -> true);
		pose.popPose();
	}

	/** La luz del sitio, subiendo hasta la de la pantalla. */
	private static int towardsFull(int light, float amount) {
		int block = LightCoordsUtil.block(light), sky = LightCoordsUtil.sky(light);
		return LightCoordsUtil.pack(block + Math.round((15 - block) * amount), sky + Math.round((15 - sky) * amount));
	}
}
