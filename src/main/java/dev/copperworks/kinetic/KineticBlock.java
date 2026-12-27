package dev.copperworks.kinetic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Un bloque que forma parte de una red de giro (ejes, engranajes, generadores y máquinas).
 */
public interface KineticBlock {
	/** ¿Este bloque acepta o transmite giro por la cara indicada? */
	boolean connectsTo(BlockState state, Direction side);

	/** Otras posiciones (no pegadas por una cara) con las que esta pieza comparte giro, p. ej. las cuestas de la cinta. */
	default java.util.List<BlockPos> extraLinks(Level level, BlockPos pos, BlockState state) {
		return java.util.List.of();
	}

	/** A cuántas RPM gira este bloque por sí mismo ahora (0 si no es una fuente o está parada). */
	default int sourceRpm(Level level, BlockPos pos, BlockState state) {
		return 0;
	}

	/** Cuánta fuerza (SU) aporta como fuente. */
	default int sourceCapacity(Level level, BlockPos pos, BlockState state) {
		return 0;
	}

	/** Fuerza (SU) que consume por cada RPM a la que gira. */
	default float stressPerRpm(BlockState state) {
		return 0f;
	}

	/** Velocidad máxima que esta pieza deja pasar (el regulador la baja). */
	default int rpmCap(Level level, BlockPos pos, BlockState state) {
		return Kinetics.MAX_RPM;
	}

	/** Cuánto cambia la velocidad al entrar por una cara y salir por otra (el multiplicador). */
	default float ratio(BlockState state, Direction in, Direction out) {
		return 1f;
	}

	/** La velocidad que enseña la pieza, sabiendo por qué cara le llega el giro (null si ella es la fuente). */
	default int shownRpm(BlockState state, Direction in, int rpm) {
		return rpm;
	}

	/** Rozamiento por estar oxidada: 0,1 por cada etapa. La pieza gasta esa parte de más. */
	default float getOxidationLoss(BlockState state) {
		return 0f;
	}
}
