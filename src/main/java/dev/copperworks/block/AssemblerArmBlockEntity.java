package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Solo recuerda de qué terminal es y qué herramienta lleva, para que el cliente sepa cómo moverlo. */
public class AssemblerArmBlockEntity extends BlockEntity {
	private BlockPos panel;
	private boolean welder;

	public AssemblerArmBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ASSEMBLER_ARM, pos, state);
	}

	public BlockPos panel() {
		return panel;
	}

	public boolean welder() {
		return welder;
	}

	void link(BlockPos panel, boolean welder) {
		if (panel.equals(this.panel) && welder == this.welder) {
			return;
		}
		this.panel = panel.immutable();
		this.welder = welder;
		setChanged();
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (panel != null) {
			output.store("Panel", BlockPos.CODEC, panel);
		}
		output.putBoolean("Welder", welder);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		panel = input.read("Panel", BlockPos.CODEC).orElse(null);
		welder = input.getBooleanOr("Welder", false);
	}
}
