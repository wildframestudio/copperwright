package dev.copperworks.block;

import java.util.List;

import dev.copperworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La forma de la ensambladora: tres cintas planas en línea, un brazo a cada lado de la del medio mirándola y el panel
 * pegado al lado de la primera o de la última cinta.
 */
public record AssemblerStructure(BlockPos panel, Direction facing, BlockPos entry, BlockPos middle, BlockPos exit,
		BlockPos left, BlockPos right) {
	/** Lo que falta, para decírselo al jugador. */
	public enum Missing {
		BELTS, ARMS
	}

	/** Un punto del bloque de la cinta del medio (en píxeles, con la entrada hacia -Z) puesto en el mundo. */
	public net.minecraft.world.phys.Vec3 at(double x, double y, double z) {
		double turn = Math.toRadians(-facing.toYRot());
		double dx = x / 16 - 0.5, dz = z / 16 - 0.5;
		return new net.minecraft.world.phys.Vec3(middle.getX() + 0.5 + dx * Math.cos(turn) + dz * Math.sin(turn), middle.getY() + y / 16,
				middle.getZ() + 0.5 - dx * Math.sin(turn) + dz * Math.cos(turn));
	}

	/** Dónde puede ir el cofre: al lado del brazo de la pinza, junto a la primera cinta o, si no, junto a la última. */
	public List<BlockPos> chestSpots() {
		Direction side = facing.getClockWise();
		return List.of(entry.relative(side), exit.relative(side));
	}

	public List<BlockPos> belts() {
		return List.of(entry, middle, exit);
	}

	private static Direction flatBelt(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof ConveyorBlock && state.getValue(ConveyorBlock.SLOPE) == ConveyorBlock.Slope.FLAT
				&& state.getValue(ConveyorBlock.TURN) == ConveyorBlock.Turn.STRAIGHT ? state.getValue(ConveyorBlock.FACING) : null;
	}

	private static boolean arm(Level level, BlockPos pos, Direction towards) {
		BlockState state = level.getBlockState(pos);
		return state.is(ModBlocks.ASSEMBLER_ARM) && state.getValue(AssemblerArmBlock.FACING) == towards;
	}

	/** La máquina montada alrededor de este panel, o null. {@code missing} (opcional, de un hueco) dice qué falta. */
	public static AssemblerStructure find(Level level, BlockPos panel, Missing[] missing) {
		Missing lacking = Missing.BELTS;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos belt = panel.relative(side);
			Direction facing = flatBelt(level, belt);
			if (facing == null || facing.getAxis() == side.getAxis()) {
				continue;
			}
			// El panel está junto a la primera cinta o junto a la última.
			for (BlockPos entry : new BlockPos[] { belt, belt.relative(facing, -2) }) {
				BlockPos middle = entry.relative(facing);
				BlockPos exit = middle.relative(facing);
				if (flatBelt(level, entry) != facing || flatBelt(level, middle) != facing || flatBelt(level, exit) != facing) {
					continue;
				}
				lacking = Missing.ARMS;
				Direction right = facing.getClockWise();
				BlockPos r = middle.relative(right);
				BlockPos l = middle.relative(right.getOpposite());
				if (arm(level, r, right.getOpposite()) && arm(level, l, right)) {
					return new AssemblerStructure(panel, facing, entry, middle, exit, l, r);
				}
			}
		}
		if (missing != null) {
			missing[0] = lacking;
		}
		return null;
	}

	/** La máquina montada de la que forma parte esta cinta o este brazo, o null. */
	public static AssemblerStructure around(Level level, BlockPos pos) {
		// El panel queda como mucho a dos cintas y un lado de distancia.
		for (Direction along : Direction.Plane.HORIZONTAL) {
			for (int step = 0; step <= 2; step++) {
				for (Direction side : new Direction[] { along.getClockWise(), along.getCounterClockWise() }) {
					BlockPos at = pos.relative(along, step).relative(side);
					BlockState state = level.getBlockState(at);
					if (!state.is(ModBlocks.ASSEMBLER_PANEL) || !state.getValue(AssemblerPanelBlock.FORMED)) {
						continue;
					}
					AssemblerStructure found = find(level, at, null);
					if (found != null && (found.belts().contains(pos) || found.left.equals(pos) || found.right.equals(pos))) {
						return found;
					}
				}
			}
		}
		return null;
	}
}
