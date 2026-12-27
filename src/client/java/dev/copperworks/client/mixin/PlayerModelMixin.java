package dev.copperworks.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.client.PlayerPoser;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La espada gira en la mano según la animación. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
	@Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			at = @At("TAIL"))
	private void copperworks$sword(AvatarRenderState state, HumanoidArm arm, PoseStack pose, CallbackInfo info) {
		PlayerPoser.sword(pose, state, arm);
	}
}
