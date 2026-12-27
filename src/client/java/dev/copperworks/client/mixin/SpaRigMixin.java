package dev.copperworks.client.mixin;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.client.PlayerMoves;
import dev.copperworks.client.PlayerPoser;
import dev.copperworks.item.KnightArmorItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Con SmoothPlayerAnimations instalado: ese mod no dibuja al jugador mientras la espada carga o descarga, porque pisaba el
 * brazo, ni mientras lleva la armadura del Caballero, porque dobla codos y rodillas y la piel asomaba por las placas. Sin el
 * mod, este mixin no hace nada.
 */
@Pseudo
@Mixin(targets = "com.huaxiaosheng.spapacks.client.RigPlayerModel", remap = false)
public class SpaRigMixin {
	@Shadow(remap = false)
	@Final
	private static Map<Object, Object> FRAMES;

	@Inject(method = "extracted(Ljava/lang/Object;Lnet/minecraft/client/player/AbstractClientPlayer;)V", at = @At("HEAD"),
			cancellable = true, require = 0, remap = false)
	private static void copperworks$stepAside(Object state, AbstractClientPlayer player, CallbackInfo info) {
		if (PlayerMoves.active(player.getId()) || player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof KnightArmorItem
				|| player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof KnightArmorItem
				|| player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof KnightArmorItem) {
			// El estado se reutiliza de un fotograma a otro: hay que olvidar lo que tenía apuntado.
			FRAMES.remove(state);
			info.cancel();
		}
	}

	/** Su modelo no pasa por PlayerModel.translateToHand, así que la espada gira en la mano desde aquí. */
	@Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
			at = @At("TAIL"), require = 0, remap = false)
	private void copperworks$sword(AvatarRenderState state, HumanoidArm arm, PoseStack pose, CallbackInfo info) {
		PlayerPoser.sword(pose, state, arm);
	}
}
