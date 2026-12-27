package dev.copperworks.water;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Un bloque al que se enganchan las tuberías de agua por alguna cara. */
public interface WaterConnectable {
	boolean acceptsPipe(BlockState state, Direction side);
}
