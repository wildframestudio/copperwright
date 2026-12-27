package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Los brazos en primera persona: los del modelo del jugador, con su skin, vistos desde sus ojos, con lo que lleva en
 * cada mano. Sustituyen a la mano de siempre solo mientras hay una animación de la espada.
 */
public final class FirstPersonMoves {
	/** El jugador se dibuja a este tamaño, y sus ojos quedan así de arriba en píxeles del modelo (y hacia abajo). */
	private static final float SCALE = 0.9375f, EYES = 24f - 1.62f / SCALE * 16f;

	/** Modelos propios, para que nadie les cambie la pose antes de dibujarse. */
	private static PlayerModel wide, slim;

	private FirstPersonMoves() {
	}

	/** Dibuja el brazo de esa mano; false si toca dejar la de siempre. */
	public static boolean render(LocalPlayer player, float partialTick, InteractionHand hand, PoseStack stack, SubmitNodeCollector collector,
			int light) {
		PlayerMoves.Pose pose = PlayerMoves.pose(player.getId(), partialTick, true);
		if (pose == null || player.isSpectator() || player.isScoping() || player.isSleeping()) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		var skin = player.getSkin();
		boolean thin = skin.model() == PlayerModelType.SLIM;
		if (wide == null) {
			wide = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
			slim = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
		}
		PlayerModel model = thin ? slim : wide;
		stack.pushPose();
		stack.scale(-SCALE, -SCALE, SCALE);
		stack.translate(0f, -EYES / 16f, 0f);
		HumanoidArm main = player.getMainArm();
		// Vanilla puede dibujar solo la mano que usa el objeto: la otra, que también agarra la espada, va con ella.
		for (HumanoidArm side : hand == InteractionHand.MAIN_HAND ? HumanoidArm.values() : new HumanoidArm[0]) {
			boolean right = side == HumanoidArm.RIGHT;
			ItemStack held = main == side ? player.getMainHandItem() : player.getOffhandItem();
			int bone = right ? PlayerMoves.RIGHT_ARM : PlayerMoves.LEFT_ARM;
			if (pose.weight[bone] <= 0f) {
				continue;
			}
			ModelPart arm = right ? model.rightArm : model.leftArm;
			arm.resetPose();
			arm.visible = true;
			(right ? model.rightSleeve : model.leftSleeve).visible = player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE
					: PlayerModelPart.LEFT_SLEEVE);
			PlayerPoser.set(arm, pose, bone);
			if (!player.isInvisible()) {
				collector.submitModelPart(arm, stack, RenderTypes.entityTranslucent(skin.body().texturePath()), light, OverlayTexture.NO_OVERLAY, null);
			}
			if (held.isEmpty()) {
				continue;
			}
			stack.pushPose();
			if (thin) {
				stack.translate((right ? 0.5f : -0.5f) / 16f, 0f, 0f);
			}
			arm.translateAndRotate(stack);
			PlayerPoser.sword(stack, pose, side);
			stack.mulPose(Axis.XP.rotationDegrees(-90f));
			stack.mulPose(Axis.YP.rotationDegrees(180f));
			stack.translate((right ? 1f : -1f) / 16f, 0.125f, -0.625f);
			mc.gameRenderer.itemInHandRenderer.renderItem(player, held,
					right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, stack, collector, light);
			stack.popPose();
		}
		stack.popPose();
		return true;
	}
}
