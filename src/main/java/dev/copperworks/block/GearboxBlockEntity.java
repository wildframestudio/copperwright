package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sin datos: existe para que el cliente dibuje los engranajes girando. */
public class GearboxBlockEntity extends BlockEntity {
	public GearboxBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.GEARBOX, pos, state);
	}

	public float getAngle(float partialTick) {
		return dev.copperworks.kinetic.Spin.angle(this, partialTick);
	}
}
