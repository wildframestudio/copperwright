package dev.copperworks.mixin;

import dev.copperworks.arena.KnightArena;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** En el reto del Caballero no se cae nada al morir, ni objetos ni experiencia. */
@Mixin(Player.class)
public class PlayerMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
	private void copperworks$keepItems(ServerLevel level, CallbackInfo info) {
		if ((Object) this instanceof ServerPlayer player && KnightArena.keepsInventory(player)) {
			info.cancel();
		}
	}

	@Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
	private void copperworks$keepExperience(ServerLevel level, CallbackInfoReturnable<Integer> info) {
		if ((Object) this instanceof ServerPlayer player && KnightArena.keepsInventory(player)) {
			info.setReturnValue(0);
		}
	}
}
