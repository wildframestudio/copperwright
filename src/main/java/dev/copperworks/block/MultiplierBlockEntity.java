package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.kinetic.Spin;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sin datos: existe para que el cliente dibuje sus dos engranajes girando. */
public class MultiplierBlockEntity extends BlockEntity {
	public MultiplierBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MULTIPLIER, pos, state);
	}

	/** Ángulo del engranaje grande, el de la entrada. El pequeño gira el doble y al revés. */
	public float getAngle(float partialTick) {
		return Spin.angle(this, partialTick);
	}
}
