package dev.copperworks.train;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import dev.copperworks.block.TrainStationBlockEntity;
import dev.copperworks.block.station.StationFloorBlock;
import dev.copperworks.block.station.StationPiece;
import dev.copperworks.block.station.StationSignalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Una estación son todas las piezas pegadas entre sí, partiendo de su primer trozo de suelo. */
public final class StationNetwork {
	/** Tope de piezas que se recorren. */
	private static final int LIMIT = 4096;
	/** Hasta qué altura sobre el suelo se considera dentro de la estación. */
	private static final int INSIDE_HEIGHT = 4;

	private StationNetwork() {
	}

	public static boolean piece(Level level, BlockPos pos) {
		return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof StationPiece;
	}

	/** Todas las piezas pegadas a esa, de la más cercana a la más lejana. */
	public static Set<BlockPos> pieces(Level level, BlockPos start) {
		Set<BlockPos> found = new LinkedHashSet<>();
		if (!piece(level, start)) {
			return found;
		}
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		found.add(start.immutable());
		queue.add(start.immutable());
		while (!queue.isEmpty() && found.size() < LIMIT) {
			BlockPos pos = queue.poll();
			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);
				if (!found.contains(next) && piece(level, next)) {
					found.add(next);
					queue.add(next);
				}
			}
		}
		return found;
	}

	/** El primer trozo (el que tiene el nombre) de la estación de esa pieza, o nada. */
	public static BlockPos core(Level level, BlockPos start) {
		for (BlockPos pos : pieces(level, start)) {
			if (level.getBlockEntity(pos) instanceof TrainStationBlockEntity) {
				return pos;
			}
		}
		return null;
	}

	/**
	 * Lo que alcanza la estación para cargar, descargar y repostar: lo que haya dentro de ella (encima del suelo) y lo que
	 * toque el suelo por los lados o por debajo. Cada sitio va con el lado por el que la estación lo toca.
	 */
	public static Map<BlockPos, Direction> around(Level level, BlockPos core) {
		Map<BlockPos, Direction> found = new LinkedHashMap<>();
		for (BlockPos pos : pieces(level, core)) {
			if (!(level.getBlockState(pos).getBlock() instanceof StationFloorBlock)) {
				continue;
			}
			// Primero lo de dentro, de abajo arriba.
			for (int height = 1; height < INSIDE_HEIGHT; height++) {
				BlockPos inside = pos.above(height);
				if (!piece(level, inside)) {
					found.putIfAbsent(inside, Direction.UP);
				}
			}
			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);
				if (side != Direction.UP && !piece(level, next)) {
					found.putIfAbsent(next, side);
				}
			}
		}
		// Las maletas de la estación también se cargan y descargan.
		for (BlockPos pos : pieces(level, core)) {
			if (level.getBlockEntity(pos) instanceof net.minecraft.world.Container) {
				found.putIfAbsent(pos, Direction.UP);
			}
		}
		return found;
	}

	/** Los semáforos, en verde o en rojo. */
	public static void occupy(Level level, BlockPos core, boolean value) {
		for (BlockPos pos : pieces(level, core)) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof StationSignalBlock && state.getValue(StationSignalBlock.OCCUPIED) != value) {
				level.setBlock(pos, state.setValue(StationSignalBlock.OCCUPIED, value), Block.UPDATE_CLIENTS);
			}
		}
	}
}
