package dev.copperworks.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Solo en el cliente lleva cuenta del giro del volante. */
public class DecoValveBlockEntity extends BlockEntity {
	private static final float PER_TICK = 0.12f;
	private float turn = -1f;
	private float previous;

	public DecoValveBlockEntity(BlockPos pos, BlockState state) {
		super(DecoBlocks.VALVE_ENTITY, pos, state);
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, DecoValveBlockEntity valve) {
		float target = state.getValue(DecoValveBlock.OPEN) ? 1f : 0f;
		if (valve.turn < 0f) {
			valve.turn = target;
		}
		valve.previous = valve.turn;
		valve.turn = valve.turn < target ? Math.min(target, valve.turn + PER_TICK) : Math.max(target, valve.turn - PER_TICK);
	}

	/** De 0 (cerrado) a 1 (abierto), suavizado. */
	public float turn(float partialTick) {
		if (turn < 0f) {
			return getBlockState().getValue(DecoValveBlock.OPEN) ? 1f : 0f;
		}
		float value = previous + (turn - previous) * partialTick;
		return value * value * (3f - 2f * value);
	}
}
