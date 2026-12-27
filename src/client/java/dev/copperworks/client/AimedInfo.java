package dev.copperworks.client;

import dev.copperworks.net.BlockInfoPayload;
import dev.copperworks.net.BlockInfoServer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Lo último que el servidor ha contado del bloque que se mira: lo usan las gafas y los contornos de la llave. */
public final class AimedInfo {
	private static BlockInfoPayload info;
	private static long infoTime;

	private AimedInfo() {
	}

	public static void receive(BlockInfoPayload payload) {
		info = payload;
		infoTime = System.currentTimeMillis();
	}

	/** Lo último del tren que se mira (llega sin posición de bloque). */
	static BlockInfoPayload train() {
		return info != null && System.currentTimeMillis() - infoTime <= 1000 && info.pos().equals(net.minecraft.core.BlockPos.ZERO) ? info : null;
	}

	/** Los datos del bloque al que se apunta, si ya han llegado. */
	static BlockInfoPayload get(Minecraft mc) {
		if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		if (info == null || System.currentTimeMillis() - infoTime > 1000) {
			return null;
		}
		return info.pos().equals(BlockInfoServer.root(mc.level, hit.getBlockPos())) ? info : null;
	}
}
