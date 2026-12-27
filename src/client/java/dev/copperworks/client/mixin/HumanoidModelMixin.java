package dev.copperworks.client.mixin;

import dev.copperworks.client.JetpackClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Al volar con la mochila, el jugador abre los brazos y echa las piernas atrás (como en la animación "fly"). */
@Mixin(HumanoidModel.class)
public class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void copperworks$flightPose(HumanoidRenderState state, CallbackInfo info) {
		dev.copperworks.client.PlayerPoser.apply((HumanoidModel<?>) (Object) this, state);
		JetpackClient.pose((HumanoidModel<?>) (Object) this, state);
	}
}
