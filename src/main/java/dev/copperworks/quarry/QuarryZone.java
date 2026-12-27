package dev.copperworks.quarry;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * La zona que se excava: un rectángulo (con los dos extremos dentro) y, alrededor, el anillo donde va el marco.
 */
public record QuarryZone(int x0, int z0, int x1, int z1) {
	public static final int MIN_SIZE = 3, MAX_SIZE = 32;
	/** Sin hitos: 9×9 detrás de la cantera. */
	public static final int DEFAULT_SIZE = 9;
	/** El marco mide tres bloques: el anillo de arriba va a esta altura sobre la cantera. */
	public static final int FRAME_HEIGHT = 2;
	private static final int POST_EVERY = 8;

	public int width() {
		return x1 - x0 + 1;
	}

	public int depth() {
		return z1 - z0 + 1;
	}

	public boolean contains(int x, int z) {
		return x >= x0 && x <= x1 && z >= z0 && z <= z1;
	}

	/** ¿Está en el anillo del marco (pegado a la zona, por fuera) y no en una de sus esquinas? */
	public boolean borders(BlockPos pos) {
		boolean side = (pos.getX() == x0 - 1 || pos.getX() == x1 + 1) && pos.getZ() >= z0 && pos.getZ() <= z1;
		boolean end = (pos.getZ() == z0 - 1 || pos.getZ() == z1 + 1) && pos.getX() >= x0 && pos.getX() <= x1;
		return side || end;
	}

	/** La zona por defecto de una cantera cuya pantalla mira hacia {@code facing}: queda detrás de ella. */
	public static QuarryZone behind(BlockPos quarry, Direction facing) {
		Direction back = facing.getOpposite();
		Direction side = back.getClockWise();
		BlockPos a = quarry.relative(back).relative(side, -(DEFAULT_SIZE / 2));
		BlockPos b = quarry.relative(back, DEFAULT_SIZE).relative(side, DEFAULT_SIZE / 2);
		return of(a, b);
	}

	public static QuarryZone of(BlockPos a, BlockPos b) {
		return new QuarryZone(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
	}

	/** La zona de al lado, alejándose de la cantera. */
	public QuarryZone next(Direction away) {
		int dx = away.getStepX() * width(), dz = away.getStepZ() * depth();
		return new QuarryZone(x0 + dx, z0 + dz, x1 + dx, z1 + dz);
	}

	/**
	 * Dónde va cada viga, en el orden en que se monta: primero los postes (de abajo arriba) en las esquinas y cada
	 * pocos bloques, y después el anillo de arriba dando la vuelta.
	 */
	public List<BlockPos> frame(BlockPos quarry) {
		int left = x0 - 1, right = x1 + 1, top = z0 - 1, bottom = z1 + 1;
		int y = quarry.getY();
		List<int[]> ring = new ArrayList<>();
		for (int x = left; x < right; x++) {
			ring.add(new int[] { x, top, x - left });
		}
		for (int z = top; z < bottom; z++) {
			ring.add(new int[] { right, z, z - top });
		}
		for (int x = right; x > left; x--) {
			ring.add(new int[] { x, bottom, right - x });
		}
		for (int z = bottom; z > top; z--) {
			ring.add(new int[] { left, z, bottom - z });
		}
		Set<BlockPos> plan = new LinkedHashSet<>();
		for (int level = 0; level < FRAME_HEIGHT; level++) {
			for (int[] cell : ring) {
				// Cada lado empieza en una esquina (distancia 0).
				if (cell[2] % POST_EVERY == 0) {
					plan.add(new BlockPos(cell[0], y + level, cell[1]));
				}
			}
		}
		for (int[] cell : ring) {
			plan.add(new BlockPos(cell[0], y + FRAME_HEIGHT, cell[1]));
		}
		plan.remove(quarry);
		// Encima de la cantera va el embudo: ahí no puede haber un poste.
		plan.remove(quarry.above());
		return new ArrayList<>(plan);
	}

	public void save(ValueOutput output) {
		output.putInt("X0", x0);
		output.putInt("Z0", z0);
		output.putInt("X1", x1);
		output.putInt("Z1", z1);
	}

	public static QuarryZone load(ValueInput input) {
		return input.getInt("X0").map(x -> new QuarryZone(x, input.getIntOr("Z0", 0), input.getIntOr("X1", x), input.getIntOr("Z1", 0))).orElse(null);
	}
}
