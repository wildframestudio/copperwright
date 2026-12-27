package dev.copperworks.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sin datos: existe para que el cliente dibuje la rueda girando. */
public class DecoGearBlockEntity extends BlockEntity {
	public DecoGearBlockEntity(BlockPos pos, BlockState state) {
		super(DecoBlocks.DECO_GEAR_ENTITY, pos, state);
	}
}
