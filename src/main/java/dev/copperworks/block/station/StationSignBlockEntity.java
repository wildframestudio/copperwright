package dev.copperworks.block.station;

import dev.copperworks.block.TrainStationBlockEntity;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.train.StationNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** El nombre que enseña un cartel; lo copia de su estación cada par de segundos. */
public class StationSignBlockEntity extends BlockEntity {
	private String name = "";

	public StationSignBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STATION_SIGN, pos, state);
	}

	public String shownName() {
		return name;
	}

	static void tick(Level level, BlockPos pos, StationSignBlockEntity sign) {
		// Repartidos entre ticks, y el primero enseguida.
		if (!sign.name.isEmpty() && (level.getGameTime() + pos.hashCode()) % 40 != 0) {
			return;
		}
		if (sign.name.isEmpty() && level.getGameTime() % 10 != 0) {
			return;
		}
		BlockPos core = StationNetwork.core(level, pos);
		String now = core != null && level.getBlockEntity(core) instanceof TrainStationBlockEntity station ? station.name() : "";
		if (!now.equals(sign.name)) {
			sign.name = now;
			sign.setChanged();
			level.sendBlockUpdated(pos, sign.getBlockState(), sign.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		name = input.getStringOr("Name", "");
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putString("Name", name);
	}
}
