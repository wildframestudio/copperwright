package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.train.TrainStations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda el nombre de la estación y la mantiene apuntada en la lista del mundo. */
public class TrainStationBlockEntity extends BlockEntity {
	private String name = "";

	public TrainStationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TRAIN_STATION, pos, state);
	}

	/** El nombre; una estación puesta sin jugador recibe uno la primera vez que se mira. */
	public String name() {
		if (name.isEmpty() && level instanceof ServerLevel server) {
			setName(TrainStations.of(server).freeName("Estación"));
		}
		return name;
	}

	public void setName(String value) {
		name = value;
		setChanged();
		if (level instanceof ServerLevel server) {
			TrainStations.of(server).put(worldPosition, value);
			// El cartel lo dibuja el cliente.
			server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** Lo que sabe el cliente, sin inventarse ningún nombre. */
	public String shownName() {
		return name;
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** También se apunta al cargarse: las puestas con comandos o estructuras no pasan por nadie más. */
	@Override
	public void setLevel(net.minecraft.world.level.Level value) {
		super.setLevel(value);
		register();
	}

	private void register() {
		if (!name.isEmpty() && level instanceof ServerLevel server) {
			TrainStations.of(server).put(worldPosition, name);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof ServerLevel server) {
			TrainStations.of(server).remove(pos);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		name = input.getStringOr("Name", "");
		register();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putString("Name", name);
	}
}
