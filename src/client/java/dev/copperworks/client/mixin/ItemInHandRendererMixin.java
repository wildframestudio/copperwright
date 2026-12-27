package dev.copperworks.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.client.FirstPersonMoves;
import dev.copperworks.client.book.ManualHand;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * En primera persona, con la espada del Caballero, se ven los brazos animados. Se cambia cada mano por separado y se
 * manda al mismo sitio que la de siempre, para que los mods de shaders la dibujen igual. Y mientras se abre o se lee el
 * manual que se lleva en la mano, las manos las dibuja él.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Shadow
	private void renderMapHand(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm) {
		throw new AssertionError();
	}

	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void copperworks$arms(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swing, ItemStack stack,
			float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
		if (ManualHand.active()) {
			info.cancel();
			if (hand == InteractionHand.MAIN_HAND) {
				ManualHand.draw(this::renderMapHand, player, pose, collector, light);
			}
		} else if (player instanceof LocalPlayer local && FirstPersonMoves.render(local, partialTick, hand, pose, collector, light)) {
			info.cancel();
		}
	}
}
