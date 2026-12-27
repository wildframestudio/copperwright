package dev.copperworks.block.station;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Solo está para que el cliente dibuje las agujas. */
public class StationClockBlockEntity extends BlockEntity {
	public StationClockBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STATION_CLOCK, pos, state);
	}
}
