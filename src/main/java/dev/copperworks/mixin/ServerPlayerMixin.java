package dev.copperworks.mixin;

import dev.copperworks.arena.KnightArena;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quien muere en el reto del Caballero reaparece con todo lo que llevaba. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@Shadow
	private void transferInventoryXpAndScore(Player from) {
		throw new AssertionError();
	}

	@Inject(method = "die", at = @At("HEAD"))
	private void copperworks$gather(DamageSource source, CallbackInfo info) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		if (player.level().dimension().equals(KnightArena.DIMENSION)) {
			// Lo que tenga en el cursor o en la rejilla de fabricar vuelve al inventario antes de morir: si no, se
			// quedaría tirado en una sala a la que ya no puede volver.
			player.closeContainer();
		}
	}

	@Inject(method = "restoreFrom", at = @At("TAIL"))
	private void copperworks$restore(ServerPlayer old, boolean alive, CallbackInfo info) {
		if (!alive && KnightArena.keepsInventory(old)) {
			transferInventoryXpAndScore(old);
		}
	}
}
