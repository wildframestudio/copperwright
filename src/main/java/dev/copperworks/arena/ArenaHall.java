package dev.copperworks.arena;

import dev.copperworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * El salón del trono: una nave gótica oscura con columnas y arcos de cobre, lámparas colgando y el trono al fondo
 * sobre unas escaleras con alfombra roja. El origen es el centro del suelo, junto al trono está en -z y la puerta en +z.
 */
final class ArenaHall {
	static final int HALF_WIDTH = 15, BACK = -24, FRONT = 24, HEIGHT = 15;
	/** Dónde aparece el jugador y dónde sale el portal de vuelta. */
	static final int DOOR = 21, EXIT = 16;
	/** Dónde se sienta el Caballero. */
	static final int THRONE = -19, THRONE_Y = 4;

	private ArenaHall() {
	}

	static AABB box(BlockPos o) {
		return new AABB(o.getX() - HALF_WIDTH - 1, o.getY() - 1, o.getZ() + BACK - 1, o.getX() + HALF_WIDTH + 2, o.getY() + HEIGHT + 3,
				o.getZ() + FRONT + 2);
	}

	static void build(ServerLevel level, BlockPos o) {
		// Suelo, paredes, techo y aire.
		for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
			for (int z = BACK; z <= FRONT; z++) {
				boolean wall = Math.abs(x) == HALF_WIDTH || z == BACK || z == FRONT;
				Block floor = x == 0 || Math.abs(x) == 7 || z % 8 == 0 ? Blocks.WAXED_EXPOSED_CUT_COPPER : Blocks.DEEPSLATE_TILES;
				set(level, o, x, 0, z, floor);
				for (int y = 1; y < HEIGHT; y++) {
					set(level, o, x, y, z, wall ? (y == 1 || y == 8 ? Blocks.WAXED_CUT_COPPER : Blocks.DEEPSLATE_BRICKS) : Blocks.AIR);
				}
				set(level, o, x, HEIGHT, z, Blocks.DEEPSLATE_TILES);
			}
		}
		// Columnas con pie y capitel de cobre, y arcos que las unen con las paredes y entre sí.
		for (int z = -16; z <= 16; z += 8) {
			for (int side : new int[] { -1, 1 }) {
				int x = side * 9;
				for (int y = 1; y < HEIGHT; y++) {
					set(level, o, x, y, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
					set(level, o, x + side, y, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
				}
				for (int dx = -1; dx <= 2; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						set(level, o, x + side * dx, 1, z + dz, Blocks.WAXED_CUT_COPPER);
						set(level, o, x + side * dx, 9, z + dz, Blocks.WAXED_CHISELED_COPPER);
					}
				}
				// Arco hacia la pared.
				for (int i = 1; i <= 4; i++) {
					set(level, o, side * (9 + 1 + i), 9 + Math.min(i, 3), z, Blocks.WAXED_CUT_COPPER);
				}
				// Farol en la columna, hacia el pasillo.
				set(level, o, x - side, 6, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
				level.setBlock(o.offset(x - side, 7, z), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
			// Arco apuntado sobre el pasillo.
			for (int i = 1; i <= 8; i++) {
				int y = 9 + (i + 1) / 2;
				set(level, o, -9 + i, y, z, Blocks.WAXED_CUT_COPPER);
				set(level, o, 9 - i, y, z, Blocks.WAXED_CUT_COPPER);
			}
		}
		// Ventanales fríos en las paredes.
		for (int z = -12; z <= 12; z += 8) {
			for (int y = 5; y <= 7; y++) {
				set(level, o, -HALF_WIDTH, y, z, Blocks.SEA_LANTERN);
				set(level, o, HALF_WIDTH, y, z, Blocks.SEA_LANTERN);
			}
		}
		// Lámparas de araña: cadena y corona de faroles.
		for (int z : new int[] { -10, 4, 16 }) {
			for (int y = 11; y < HEIGHT; y++) {
				set(level, o, 0, y, z, Blocks.IRON_CHAIN);
			}
			set(level, o, 0, 10, z, Blocks.WAXED_CHISELED_COPPER);
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos arm = o.offset(direction.getStepX(), 10, z + direction.getStepZ());
				level.setBlock(arm, Blocks.WAXED_COPPER_GRATE.defaultBlockState(), Block.UPDATE_CLIENTS);
				BlockPos tip = o.offset(direction.getStepX() * 2, 10, z + direction.getStepZ() * 2);
				level.setBlock(tip, Blocks.WAXED_COPPER_GRATE.defaultBlockState(), Block.UPDATE_CLIENTS);
				level.setBlock(tip.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS);
			}
		}
		// El estrado: cuatro escalones con alfombra roja en el centro.
		for (int step = 0; step < THRONE_Y - 1; step++) {
			int front = -13 - step * 2;
			for (int x = -6 + step; x <= 6 - step; x++) {
				for (int z = BACK + 1; z <= front; z++) {
					set(level, o, x, step + 1, z, Math.abs(x) <= 1 ? Blocks.RED_WOOL : Blocks.POLISHED_BLACKSTONE_BRICKS);
				}
			}
		}
		// Alfombra por el pasillo.
		for (int z = -12; z <= 22; z++) {
			for (int x = -1; x <= 1; x++) {
				set(level, o, x, 1, z, Blocks.RED_CARPET);
			}
		}
		// El trono, y detrás y a los lados bloques invisibles para que no se atraviese.
		for (int y = THRONE_Y; y <= THRONE_Y + 5; y++) {
			for (int x = -1; x <= 1; x++) {
				set(level, o, x, y, THRONE - 1, Blocks.BARRIER);
			}
		}
		set(level, o, 0, THRONE_Y, THRONE, ModBlocks.KNIGHT_THRONE);
		// Dos pebeteros de fuego azul a los lados.
		for (int side : new int[] { -3, 3 }) {
			set(level, o, side, THRONE_Y, THRONE, Blocks.POLISHED_BLACKSTONE_BRICKS);
			set(level, o, side, THRONE_Y + 1, THRONE, Blocks.WAXED_CHISELED_COPPER);
			level.setBlock(o.offset(side, THRONE_Y + 2, THRONE), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private static void set(ServerLevel level, BlockPos o, int x, int y, int z, Block block) {
		BlockState state = block.defaultBlockState();
		BlockPos pos = o.offset(x, y, z);
		if (level.getBlockState(pos) != state) {
			level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}
}
