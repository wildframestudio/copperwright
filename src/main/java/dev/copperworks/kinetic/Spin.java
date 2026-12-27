package dev.copperworks.kinetic;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Ángulo de giro compartido por todas las piezas de una red: depende solo del reloj del mundo y de la velocidad,
 * así que ejes, codos y rueda siempre llevan la misma fase.
 */
public final class Spin {
	private Spin() {
	}

	public static float angle(Level level, int rpm, float partialTick) {
		if (level == null || rpm <= 0) {
			return 0f;
		}
		return (float) (((level.getGameTime() + (double) partialTick) * Kinetics.DEGREES_PER_TICK_PER_RPM * rpm) % 360.0);
	}

	/** El ángulo de una pieza: el común a su velocidad más su desfase. */
	public static float angle(BlockEntity be, float partialTick) {
		int rpm = Kinetics.rpm(be);
		if (be == null || be.getLevel() == null || rpm <= 0) {
			return 0f;
		}
		return (angle(be.getLevel(), rpm, partialTick) + be.getAttachedOrElse(Kinetics.PHASE, 0f)) % 360f;
	}
}
