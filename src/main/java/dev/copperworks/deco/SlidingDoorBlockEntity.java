package dev.copperworks.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Solo en el cliente lleva cuenta de lo abierta que va la hoja. */
public class SlidingDoorBlockEntity extends BlockEntity {
	private static final float PER_TICK = 0.125f;
	private float slide = -1f;
	private float previous;

	public SlidingDoorBlockEntity(BlockPos pos, BlockState state) {
		super(DecoBlocks.SLIDING_DOOR_ENTITY, pos, state);
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, SlidingDoorBlockEntity door) {
		float target = state.getValue(DoorBlock.OPEN) ? 1f : 0f;
		if (door.slide < 0f) {
			door.slide = target;
		}
		door.previous = door.slide;
		door.slide = door.slide < target ? Math.min(target, door.slide + PER_TICK) : Math.max(target, door.slide - PER_TICK);
	}

	/** De 0 (cerrada) a 1 (abierta), con arranque y frenada suaves. */
	public float slide(float partialTick) {
		if (slide < 0f) {
			return getBlockState().getValue(DoorBlock.OPEN) ? 1f : 0f;
		}
		float value = previous + (slide - previous) * partialTick;
		return value * value * (3f - 2f * value);
	}
}
