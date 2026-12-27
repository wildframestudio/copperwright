package dev.copperworks.guide;

import dev.copperworks.CopperWorks;
import dev.copperworks.kinetic.KineticNetwork;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * La guía del mod son logros ({@code advancement/guide}, los genera {@code tools/guide_assets.py}). Los que no se
 * pueden comprobar solo con datos (algo girando, volar, vencer al jefe...) se dan desde aquí.
 */
public final class Guide {
	/** A esta distancia un jugador se entera de lo que acaba de poner en marcha. */
	private static final double NEAR = 16;

	private Guide() {
	}

	/** Da el logro de la guía con ese nombre; si ya lo tiene no pasa nada. En el cliente no hace nada. */
	public static void award(Player player, String id) {
		if (!(player instanceof ServerPlayer server)) {
			return;
		}
		AdvancementHolder holder = server.level().getServer().getAdvancements().get(CopperWorks.id("guide/" + id));
		if (holder != null) {
			server.getAdvancements().award(holder, "code");
		}
	}

	/** El logro para todos los que estén cerca de la pieza. */
	public static void near(ServerLevel level, BlockPos pos, String id) {
		for (ServerPlayer player : level.players()) {
			if (player.blockPosition().closerThan(pos, NEAR)) {
				award(player, id);
			}
		}
	}

	/** Lo que se aprende mirando una red entera: que va muy deprisa o que se ha sobrecargado. */
	public static void network(ServerLevel level, BlockPos pos, KineticNetwork.Result result) {
		if (result.overloaded()) {
			near(level, pos, "overload");
		} else if (result.rpm().values().stream().anyMatch(rpm -> rpm >= 128)) {
			near(level, pos, "fast");
		}
	}
}
