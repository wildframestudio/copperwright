package dev.copperworks.client.mixin;

import dev.copperworks.client.KnightEffects;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** El temblor de la cámara en los golpes fuertes del Caballero. */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void copperworks$shake(float partialTick, CallbackInfo info) {
		float[] shake = KnightEffects.shake(partialTick);
		if (shake != null) {
			setRotation(yRot + shake[0], xRot + shake[1]);
		}
	}
}
