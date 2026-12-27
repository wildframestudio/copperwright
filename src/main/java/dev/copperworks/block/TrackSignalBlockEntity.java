package dev.copperworks.block;

import dev.copperworks.entity.Locomotive;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Mira si el tramo de su vía está libre y, en el cliente, mueve el brazo poco a poco. */
public class TrackSignalBlockEntity extends BlockEntity {
	/** Cuánto está levantado el brazo: 0 parar, 1 paso. */
	private float raised;
	private float previous;
	private boolean started;

	public TrackSignalBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TRACK_SIGNAL, pos, state);
	}

	public float raised(float partialTick) {
		return Mth.lerp(partialTick, previous, raised);
	}

	public static void tick(Level level, BlockPos pos, BlockState state, TrackSignalBlockEntity signal) {
		if (level.isClientSide()) {
			float goal = state.getValue(TrackSignalBlock.CLEAR) ? 1 : 0;
			if (!signal.started) {
				signal.started = true;
				signal.raised = goal;
			}
			signal.previous = signal.raised;
			signal.raised += Math.clamp(goal - signal.raised, -0.1f, 0.1f);
		} else if (level.getGameTime() % 10 == 0 && level instanceof ServerLevel server) {
			boolean clear = !Locomotive.busy(server, pos, state.getValue(TrackSignalBlock.FACING));
			if (clear != state.getValue(TrackSignalBlock.CLEAR)) {
				level.setBlock(pos, state.setValue(TrackSignalBlock.CLEAR, clear), Block.UPDATE_CLIENTS);
				BlockState above = level.getBlockState(pos.above());
				if (above.is(state.getBlock())) {
					level.setBlock(pos.above(), above.setValue(TrackSignalBlock.CLEAR, clear), Block.UPDATE_CLIENTS);
				}
				level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4f, clear ? 1.6f : 1.2f);
			}
		}
	}
}
