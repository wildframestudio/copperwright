package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** No guarda nada: está para que el trono se pueda dibujar con su modelo. */
public class KnightThroneBlockEntity extends BlockEntity {
	public KnightThroneBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.KNIGHT_THRONE, pos, state);
	}
}
