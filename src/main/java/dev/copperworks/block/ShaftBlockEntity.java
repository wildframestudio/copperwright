package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Solo guarda el ángulo de giro en el cliente, para la animación del eje. */
public class ShaftBlockEntity extends BlockEntity {
	public ShaftBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SHAFT, pos, state);
	}

	public float getAngle(float partialTick) {
		return dev.copperworks.kinetic.Spin.angle(this, partialTick);
	}
}
