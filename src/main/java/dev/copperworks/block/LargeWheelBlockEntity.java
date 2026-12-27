package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public class LargeWheelBlockEntity extends SourceBlockEntity {
	public static final int RPM = 8, FORCE = 3072;
	/** Cuántos de los 5 bloques de debajo tienen que llevar corriente. */
	public static final int NEEDED = 3;

	public LargeWheelBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.LARGE_WATER_WHEEL, pos, state);
	}

	/** Cuántos bloques de debajo de la rueda llevan corriente. */
	public static int currents(Level level, BlockPos center, BlockState state) {
		Direction side = LargeWheelBlock.side(state.getValue(LargeWheelBlock.AXIS));
		int found = 0;
		for (int across = -LargeWheelBlock.RADIUS; across <= LargeWheelBlock.RADIUS; across++) {
			BlockPos under = center.relative(side, across).below(LargeWheelBlock.RADIUS + 1);
			FluidState water = level.getFluidState(under);
			if (water.is(FluidTags.WATER) && (!water.isSource() || water.getFlow(level, under).lengthSqr() > 1.0E-4)) {
				found++;
			}
		}
		return found;
	}

	@Override
	protected int speedNow(ServerLevel level, BlockPos pos, BlockState state) {
		return currents(level, pos, state) >= NEEDED ? RPM : 0;
	}

	@Override
	protected int forceNow(ServerLevel level, BlockPos pos, BlockState state) {
		return FORCE;
	}

	@Override
	protected void work(ServerLevel level, BlockPos pos, BlockState state) {
		if (speed() > 0 && level.getGameTime() % 30 == 0) {
			level.playSound(null, pos.below(LargeWheelBlock.RADIUS), SoundEvents.BOAT_PADDLE_WATER, SoundSource.BLOCKS, 0.3f,
					0.5f + level.getRandom().nextFloat() * 0.2f);
		}
		if (speed() > 0 && level.getGameTime() % 70 == 0) {
			level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.15f, 0.5f);
		}
	}
}
