package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Pone las poses de PlayerMoves en el modelo del jugador (vale para cualquier skin y para su armadura). */
public final class PlayerPoser {
	private static final float RAD = Mth.DEG_TO_RAD;

	private PlayerPoser() {
	}

	private static PlayerMoves.Pose pose(HumanoidRenderState state) {
		if (!(state instanceof AvatarRenderState avatar)) {
			return null;
		}
		var mc = Minecraft.getInstance();
		return PlayerMoves.pose(avatar.id, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), false);
	}

	/** Tercera persona: tras la pose de siempre, encima la de la animación. */
	public static void apply(HumanoidModel<?> model, HumanoidRenderState state) {
		PlayerMoves.Pose pose = pose(state);
		if (pose == null) {
			return;
		}
		// Agachado, volando o nadando solo mandan los brazos: el cuerpo ya tiene su postura.
		boolean upright = !state.isCrouching && !state.isFallFlying && !state.isVisuallySwimming && !state.isPassenger;
		if (upright) {
			root(model.root(), pose);
			set(model.body, pose, PlayerMoves.BODY);
			set(model.rightLeg, pose, PlayerMoves.RIGHT_LEG);
			set(model.leftLeg, pose, PlayerMoves.LEFT_LEG);
			turn(model.head, pose);
		}
		set(model.rightArm, pose, PlayerMoves.RIGHT_ARM);
		set(model.leftArm, pose, PlayerMoves.LEFT_ARM);
	}

	/** El hueso entero sustituye a lo que hubiera, según su peso. */
	static void set(ModelPart part, PlayerMoves.Pose pose, int bone) {
		float k = Math.min(1f, pose.weight[bone]);
		if (k <= 0f) {
			return;
		}
		PartPose rest = part.getInitialPose();
		float[] r = pose.rotation[bone], p = pose.position[bone];
		part.xRot = Mth.lerp(k, part.xRot, rest.xRot() - r[0] * RAD);
		part.yRot = Mth.lerp(k, part.yRot, rest.yRot() - r[1] * RAD);
		part.zRot = Mth.lerp(k, part.zRot, rest.zRot() + r[2] * RAD);
		part.x = Mth.lerp(k, part.x, rest.x() - p[0]);
		part.y = Mth.lerp(k, part.y, rest.y() - p[1]);
		part.z = Mth.lerp(k, part.z, rest.z() + p[2]);
	}

	/** La cabeza sigue mirando donde mira: la animación solo se le suma. */
	private static void turn(ModelPart head, PlayerMoves.Pose pose) {
		float k = Math.min(1f, pose.weight[PlayerMoves.HEAD]);
		if (k <= 0f) {
			return;
		}
		float[] r = pose.rotation[PlayerMoves.HEAD], p = pose.position[PlayerMoves.HEAD];
		head.xRot -= r[0] * RAD * k;
		head.yRot -= r[1] * RAD * k;
		head.zRot += r[2] * RAD * k;
		head.x -= p[0] * k;
		head.y -= p[1] * k;
		head.z += p[2] * k;
	}

	/** El cuerpo entero gira sobre los pies, no sobre el cuello. */
	private static void root(ModelPart root, PlayerMoves.Pose pose) {
		float k = Math.min(1f, pose.weight[PlayerMoves.ROOT]);
		if (k <= 0f) {
			return;
		}
		float[] r = pose.rotation[PlayerMoves.ROOT], p = pose.position[PlayerMoves.ROOT];
		root.xRot = -r[0] * RAD * k;
		root.yRot = -r[1] * RAD * k;
		root.zRot = r[2] * RAD * k;
		Vector3f feet = new Vector3f(0f, 24f, 0f);
		Vector3f turned = new Quaternionf().rotationZYX(root.zRot, root.yRot, root.xRot).transform(new Vector3f(feet));
		root.x = feet.x - turned.x - p[0] * k;
		root.y = feet.y - turned.y - p[1] * k;
		root.z = feet.z - turned.z + p[2] * k;
	}

	/** El giro de la espada respecto a la mano, alrededor del puño. La pila está en el hombro del brazo. */
	public static void sword(PoseStack stack, PlayerMoves.Pose pose, HumanoidArm arm) {
		float k = pose == null ? 0f : Math.min(1f, pose.weight[PlayerMoves.SWORD]);
		if (k <= 0f || arm != HumanoidArm.RIGHT) {
			return;
		}
		float[] r = pose.rotation[PlayerMoves.SWORD], p = pose.position[PlayerMoves.SWORD];
		// El puño tal como está el hueso de la espada en Blockbench, visto desde el hombro.
		float x = -1f / 16f, y = 8.67f / 16f, z = -1.27f / 16f;
		stack.translate(x - p[0] * k / 16f, y - p[1] * k / 16f, z + p[2] * k / 16f);
		stack.mulPose(new Quaternionf().rotationZYX(r[2] * RAD * k, -r[1] * RAD * k, -r[0] * RAD * k));
		stack.translate(-x, -y, -z);
	}

	public static void sword(PoseStack stack, AvatarRenderState state, HumanoidArm arm) {
		sword(stack, pose(state), arm);
	}
}
