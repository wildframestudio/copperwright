package dev.copperworks.kinetic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Una pieza que guarda fuerza (el volante de inercia). No es una fuente mientras haya alguna en la red: se carga con lo que
 * sobra y pone la diferencia cuando falta. Sin ninguna fuente, es ella la que mueve la red hasta vaciarse.
 */
public interface InertiaStore {
	/** ¿Le queda algo guardado? */
	boolean hasCharge(Level level, BlockPos pos);

	/** La velocidad a la que soltaría lo guardado (0 si está vacío). */
	int coastRpm(Level level, BlockPos pos);

	/** Cuánta fuerza (SU) puede dar de golpe. */
	int peak(BlockState state);
}
