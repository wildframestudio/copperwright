package dev.copperworks.water;

import dev.copperworks.block.Oxidation;
import dev.copperworks.block.WaterPipeBlock;
import dev.copperworks.block.WaterPumpBlock;
import dev.copperworks.block.WaterTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Recorre las tuberías desde una bomba o un grifo y apunta qué tanques y bombas alcanza. */
public final class WaterNetwork {
	/** Longitud máxima de tubería. Cada fase de óxido hace que un tramo cuente como más largo. */
	public static final float RANGE = 32f;

	private WaterNetwork() {
	}

	/** Tanques y bombas alcanzados, del más cercano al más lejano. */
	public record Result(List<BlockPos> tanks, List<BlockPos> pumps) {
	}

	private record Node(BlockPos pos, float distance) {
	}

	public static Result search(Level level, BlockPos start) {
		List<BlockPos> tanks = new ArrayList<>();
		List<BlockPos> pumps = new ArrayList<>();
		Map<BlockPos, Float> best = new HashMap<>();
		PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> Float.compare(a.distance(), b.distance()));
		best.put(start, 0f);
		queue.add(new Node(start, 0f));
		while (!queue.isEmpty()) {
			Node node = queue.poll();
			if (node.distance() > best.get(node.pos())) {
				continue;
			}
			BlockState state = level.getBlockState(node.pos());
			if (!node.pos().equals(start)) {
				if (state.getBlock() instanceof WaterTankBlock) {
					tanks.add(node.pos());
					continue;
				}
				if (state.getBlock() instanceof WaterPumpBlock) {
					pumps.add(node.pos());
					continue;
				}
			}
			for (Direction side : Direction.values()) {
				if (!(state.getBlock() instanceof WaterConnectable here) || !here.acceptsPipe(state, side)) {
					continue;
				}
				BlockPos next = node.pos().relative(side);
				BlockState nextState = level.getBlockState(next);
				if (!(nextState.getBlock() instanceof WaterConnectable other) || !other.acceptsPipe(nextState, side.getOpposite())) {
					continue;
				}
				float length = nextState.getBlock() instanceof WaterPipeBlock ? 1f + 0.5f * nextState.getValue(Oxidation.STAGE) : 0f;
				float distance = node.distance() + length;
				if (distance <= RANGE && distance < best.getOrDefault(next, Float.MAX_VALUE)) {
					best.put(next, distance);
					queue.add(new Node(next, distance));
				}
			}
		}
		return new Result(tanks, pumps);
	}
}
