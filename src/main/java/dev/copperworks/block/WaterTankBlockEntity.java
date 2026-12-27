package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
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

import java.util.ArrayList;
import java.util.List;

public class WaterTankBlockEntity extends BlockEntity {
	public static final int CAPACITY = 16;

	private int buckets;

	public WaterTankBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WATER_TANK, pos, state);
	}

	/** Los tanques apilados que tocan a este, de abajo arriba. */
	private static List<WaterTankBlockEntity> column(Level level, BlockPos pos) {
		BlockPos bottom = pos;
		while (level.getBlockEntity(bottom.below()) instanceof WaterTankBlockEntity) {
			bottom = bottom.below();
		}
		List<WaterTankBlockEntity> tanks = new ArrayList<>();
		for (BlockPos p = bottom; level.getBlockEntity(p) instanceof WaterTankBlockEntity tank; p = p.above()) {
			tanks.add(tank);
		}
		return tanks;
	}

	/** {cubos que hay, cubos que caben} en toda la columna. */
	public static int[] total(Level level, BlockPos pos) {
		int held = 0;
		int room = 0;
		for (WaterTankBlockEntity tank : column(level, pos)) {
			held += tank.buckets;
			room += CAPACITY;
		}
		return new int[] { held, Math.max(CAPACITY, room) };
	}

	/** Mete un cubo en el tanque más bajo con sitio. */
	public static boolean insert(Level level, BlockPos pos) {
		for (WaterTankBlockEntity tank : column(level, pos)) {
			if (tank.buckets < CAPACITY) {
				tank.set(tank.buckets + 1);
				return true;
			}
		}
		return false;
	}

	/** Saca un cubo del tanque más alto que tenga agua. */
	public static boolean extract(Level level, BlockPos pos) {
		List<WaterTankBlockEntity> tanks = column(level, pos);
		for (int i = tanks.size() - 1; i >= 0; i--) {
			WaterTankBlockEntity tank = tanks.get(i);
			if (tank.buckets > 0) {
				tank.set(tank.buckets - 1);
				return true;
			}
		}
		return false;
	}

	private void set(int amount) {
		buckets = amount;
		setChanged();
		if (level != null && !level.isClientSide()) {
			BlockState state = getBlockState();
			BlockState next = state.setValue(WaterTankBlock.LEVEL, (amount + 1) / 2);
			if (next != state) {
				level.setBlock(worldPosition, next, Block.UPDATE_ALL);
			}
			level.sendBlockUpdated(worldPosition, next, next, Block.UPDATE_CLIENTS);
			level.updateNeighbourForOutputSignal(worldPosition, next.getBlock());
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
		output.putInt("Buckets", buckets);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		buckets = input.getIntOr("Buckets", 0);
	}
}
