package dev.copperworks.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.book.Manual;
import dev.copperworks.client.book.LecternManual;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.LecternRenderer;
import net.minecraft.client.renderer.blockentity.state.LecternRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Si lo que hay en el atril es el manual, se dibuja nuestro libro 3D en vez del libro de siempre. */
@Mixin(LecternRenderer.class)
public class LecternRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/level/block/entity/LecternBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V", at = @At("TAIL"))
	private void copperworks$manual(LecternBlockEntity lectern, LecternRenderState state, float partialTick, Vec3 camera,
			ModelFeatureRenderer.CrumblingOverlay crumbling, CallbackInfo ci) {
		Integer oxidation = lectern.getAttached(Manual.ON_LECTERN);
		((LecternManual) state).copperworks$manual(oxidation == null ? -1 : oxidation);
		if (oxidation != null) {
			// El libro de siempre no se dibuja; el suelo del atril sí.
			state.hasBook = false;
		}
	}

	@Inject(method = "submit(Lnet/minecraft/client/renderer/blockentity/state/LecternRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At("HEAD"))
	private void copperworks$drawManual(LecternRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera,
			CallbackInfo ci) {
		int oxidation = ((LecternManual) state).copperworks$manual();
		if (oxidation >= 0) {
			LecternManual.draw(pose, collector, state.yRot, oxidation, state.lightCoords);
		}
	}
}
