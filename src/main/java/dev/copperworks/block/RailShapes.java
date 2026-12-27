package dev.copperworks.block;

import dev.copperworks.block.station.StationShapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Las hitbox de las vías: cubren los tres bloques de ancho que se ven. Salen de los modelos (mirando al norte, en
 * píxeles) y siguen el arco en las curvas.
 */
final class RailShapes {
	private RailShapes() {
	}

	static final VoxelShape FLAT = StationShapes.of(
			new double[] { -16, 0, 0, 32, 2, 16 });

	static final VoxelShape BRAKE = StationShapes.of(
			new double[] { -16, 0, 0, 32, 2.5, 16 });

	static final VoxelShape SLOPE = StationShapes.of(
			new double[] { -16, 12, 0, 32, 18, 4 },
			new double[] { -16, 9, 4, 32, 15, 8 },
			new double[] { -16, 4, 8, 32, 11, 12 },
			new double[] { -16, 1, 12, 32, 7, 16 });

	static final VoxelShape SLOPE_BRAKE = StationShapes.of(
			new double[] { -16, 12, 0, 32, 18, 4 },
			new double[] { -16, 9, 4, 32, 16, 8 },
			new double[] { -16, 4, 8, 32, 12, 12 },
			new double[] { -16, 1, 12, 32, 8, 16 });

	static final VoxelShape CURVE_WIDE = StationShapes.of(
			new double[] { -16, 0, -16, -8, 2, -16 },
			new double[] { 24, 0, -16, 32, 2, -16 },
			new double[] { -16, 0, -16, 32, 2, 8 },
			new double[] { -8, 0, 8, 32, 2, 24 },
			new double[] { 8, 0, 24, 32, 2, 32 });

	static final VoxelShape CURVE_TIGHT = StationShapes.of(
			new double[] { -16, 0, -16, 32, 2, 32 });
}
