package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda el ángulo de giro (solo en el cliente) para animar las dos puntas del codo. */
public class ElbowBlockEntity extends BlockEntity {
	public ElbowBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ELBOW, pos, state);
	}

	/** Lados cuya punta se ha quitado a mano con la llave (no vuelven solas). */
	private int off;

	public boolean isOff(net.minecraft.core.Direction side) {
		return (off & (1 << side.ordinal())) != 0;
	}

	public void setOff(net.minecraft.core.Direction side, boolean value) {
		int next = value ? off | (1 << side.ordinal()) : off & ~(1 << side.ordinal());
		if (next != off) {
			off = next;
			setChanged();
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Off", off);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		off = in.getIntOr("Off", 0);
	}

	public float getAngle(float partialTick) {
		return dev.copperworks.kinetic.Spin.angle(this, partialTick);
	}
}
