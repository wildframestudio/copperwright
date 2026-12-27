package dev.copperworks.quarry;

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

/** Un hito sabe qué rectángulo marca junto a los demás. */
public class QuarryMarkerBlockEntity extends BlockEntity {
	private QuarryZone zone;
	/** Solo uno de los hitos unidos dibuja los rayos, para no pintarlos varias veces. */
	private boolean draws;

	public QuarryMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.QUARRY_MARKER, pos, state);
	}

	public QuarryZone zone() {
		return zone;
	}

	public boolean draws() {
		return draws;
	}

	public void link(QuarryZone value, boolean drawsRays) {
		zone = value;
		draws = drawsRays;
		setChanged();
		if (level != null) {
			BlockState state = getBlockState();
			boolean lit = value != null;
			if (state.getValue(QuarryMarkerBlock.LIT) != lit) {
				level.setBlock(worldPosition, state.setValue(QuarryMarkerBlock.LIT, lit), Block.UPDATE_ALL);
			}
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		zone = QuarryZone.load(input);
		draws = input.getBooleanOr("Draws", false);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (zone != null) {
			zone.save(output);
		}
		output.putBoolean("Draws", draws);
	}
}
