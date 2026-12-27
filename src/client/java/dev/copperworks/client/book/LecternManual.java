package dev.copperworks.client.book;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.client.MechAnimations;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Vector3f;

/** El manual abierto encima de un atril (ver los mixins del atril). */
public interface LecternManual {
	/** La fase de óxido de sus tapas, o -1 si en el atril no está el manual. */
	int copperworks$manual();

	void copperworks$manual(int oxidation);

	/** Lo grande que se ve comparado con el modelo. */
	float SCALE = 0.45f;

	/** Dibuja el libro abierto tumbado en la tapa inclinada; {@code yRot} es el del atril (su derecha). */
	static void draw(PoseStack pose, SubmitNodeCollector collector, float yRot, int oxidation, int light) {
		ManualMesh mesh = ManualMesh.get();
		MechAnimations.Animation open = MechAnimations.book("abrir");
		if (mesh.isEmpty() || open == null) {
			return;
		}
		Vector3f[] covers = mesh.bounds(open, open.length(), bone -> bone.startsWith("tapa_") || bone.equals("lomo"));
		Vector3f centre = new Vector3f(covers[0]).add(covers[1]).mul(0.5f);
		pose.pushPose();
		pose.translate(0.5f, 1.07f, 0.5f);
		// Primero mirando hacia quien lee y luego tumbado como la tapa del atril.
		pose.mulPose(Axis.YP.rotationDegrees(90f - yRot));
		pose.mulPose(Axis.XP.rotationDegrees(-67.5f));
		pose.scale(SCALE, SCALE, SCALE);
		pose.translate(-centre.x, -centre.y, -covers[0].z);
		mesh.draw(pose, collector, open, open.length(), oxidation, light, bone -> true);
		pose.popPose();
	}
}
