package dev.copperworks.block.station;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Las cajas de las piezas, ceñidas a sus modelos. Se dan mirando al norte, en píxeles. */
public final class StationShapes {
	private StationShapes() {
	}

	/** Une varias cajas {x1, y1, z1, x2, y2, z2}. */
	public static VoxelShape of(double[]... boxes) {
		VoxelShape shape = Shapes.empty();
		for (double[] b : boxes) {
			shape = Shapes.or(shape, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
		}
		return shape;
	}

	/** La forma del norte, girada para mirar a otro lado. */
	public static VoxelShape facing(VoxelShape north, Direction facing) {
		if (facing == Direction.NORTH) {
			return north;
		}
		VoxelShape[] out = { Shapes.empty() };
		north.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
			VoxelShape box = switch (facing) {
				case EAST -> Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2);
				case SOUTH -> Shapes.box(1 - x2, y1, 1 - z2, 1 - x1, y2, 1 - z1);
				default -> Shapes.box(z1, y1, 1 - x2, z2, y2, 1 - x1);
			};
			out[0] = Shapes.or(out[0], box);
		});
		return out[0];
	}
}
