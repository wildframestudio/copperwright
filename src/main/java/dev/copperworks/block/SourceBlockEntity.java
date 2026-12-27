package dev.copperworks.block;

import dev.copperworks.registry.ModBlocks;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.kinetic.Kinetics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda a cuántas RPM y con cuánta fuerza está empujando una fuente, y lo recalcula cada medio segundo. */
public abstract class SourceBlockEntity extends BlockEntity {
	private int speed;
	private int force;

	protected SourceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	public int speed() {
		return speed;
	}

	public int force() {
		return force;
	}

	/** A cuántas RPM puede girar ahora mismo (0 si está parada). */
	protected abstract int speedNow(ServerLevel level, BlockPos pos, BlockState state);

	/** Cuánta fuerza pone cuando gira. */
	protected abstract int forceNow(ServerLevel level, BlockPos pos, BlockState state);

	/** Lo que haga en cada tick: gastar combustible, sonar... */
	protected void work(ServerLevel level, BlockPos pos, BlockState state) {
	}

	static void serverTick(ServerLevel level, BlockPos pos, BlockState state, SourceBlockEntity source) {
		source.work(level, pos, state);
		if (level.getGameTime() % 10 != 0) {
			return;
		}
		state = level.getBlockState(pos);
		int rpm = source.speedNow(level, pos, state);
		int su = rpm > 0 ? source.forceNow(level, pos, state) : 0;
		if (su <= 0) {
			rpm = 0;
		}
		boolean changed = rpm != source.speed || su != source.force;
		if (changed) {
			source.speed = rpm;
			source.force = su;
			source.changed();
		}
		if (rpm > 0) {
			var block = state.getBlock();
			String lesson = block == ModBlocks.WINDMILL ? "windmill" : block == ModBlocks.STEAM_ENGINE ? "steam_engine"
					: block == ModBlocks.LARGE_WATER_WHEEL ? "large_wheel" : block == ModBlocks.AIR_TURBINE ? "air_turbine"
					: block == ModBlocks.REDSTONE_ENGINE ? "redstone_engine" : null;
			if (lesson != null) {
				dev.copperworks.guide.Guide.near(level, pos, lesson);
			}
		}
		// Si la fuente ha cambiado, la red se recalcula ya; si no, basta con una vez para toda la red.
		if (changed) {
			KineticNetwork.sync(level, pos);
		} else if (rpm > 0 || Kinetics.rpm(source) > 0) {
			KineticNetwork.tickSync(level, pos);
		}
	}

	/** Guarda y manda los datos a los clientes. */
	protected void changed() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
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
		output.putInt("Speed", speed);
		output.putInt("Force", force);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		speed = input.getIntOr("Speed", 0);
		force = input.getIntOr("Force", 0);
	}
}
