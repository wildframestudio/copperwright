package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class WaterTapBlockEntity extends BlockEntity {
	/** Lo que dura un cubo sacado de un tanque: 10 segundos. */
	private static final int TICKS_PER_BUCKET = 200;

	private int credit;
	/** El agua de debajo la ha puesto este grifo (y por tanto la puede quitar). */
	private boolean pouring;

	public WaterTapBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WATER_TAP, pos, state);
	}

	/** Si ahora mismo sale agua por el caño (lo sabe también el cliente, para dibujar el chorro). */
	private boolean flowing;
	/** Solo cliente: últimos estados vistos y cuándo cambiaron, para animar la llave y el chorro. */
	private boolean seenOpen;
	private boolean seenFlowing;
	private boolean seenAny;
	private long openChangedAt = -100;
	private long flowChangedAt = -100;

	public static void clientTick(Level level, BlockPos pos, BlockState state, WaterTapBlockEntity tap) {
		boolean open = state.getValue(WaterTapBlock.OPEN);
		if (tap.seenAny && open != tap.seenOpen) {
			tap.openChangedAt = level.getGameTime();
		}
		if (tap.seenAny && tap.flowing != tap.seenFlowing) {
			tap.flowChangedAt = level.getGameTime();
		}
		tap.seenOpen = open;
		tap.seenFlowing = tap.flowing;
		tap.seenAny = true;
	}

	/** Segundos desde que se movió la llave. */
	public float sinceOpenChange(float partialTick) {
		return (level.getGameTime() - openChangedAt + partialTick) / 20f;
	}

	public float sinceFlowChange(float partialTick) {
		return (level.getGameTime() - flowChangedAt + partialTick) / 20f;
	}

	public boolean isFlowing() {
		return flowing;
	}

	private void setFlowing(boolean value) {
		if (flowing != value) {
			flowing = value;
			setChanged();
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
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

	public static void serverTick(Level level, BlockPos pos, BlockState state, WaterTapBlockEntity tap) {
		if (level.getGameTime() % 20 != 0) {
			return;
		}
		boolean supplied = state.getValue(WaterTapBlock.OPEN) && !level.hasNeighborSignal(pos) && tap.draw(level, pos);
		tap.setFlowing(supplied);
		BlockPos below = pos.below();
		BlockState under = level.getBlockState(below);
		if (supplied) {
			if (under.isAir()) {
				level.setBlock(below, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
				tap.pouring = true;
				tap.setChanged();
			}
		} else {
			tap.stopPouring(level, pos);
		}
	}

	/** Agua de una bomba en marcha (gratis) o, si no, de un tanque. */
	private boolean draw(Level level, BlockPos pos) {
		WaterNetwork.Result network = WaterNetwork.search(level, pos);
		for (BlockPos pump : network.pumps()) {
			if (WaterPumpBlockEntity.isPumping(level, pump)) {
				return true;
			}
		}
		if (credit <= 0) {
			for (BlockPos tank : network.tanks()) {
				if (WaterTankBlockEntity.extract(level, tank)) {
					credit = TICKS_PER_BUCKET;
					break;
				}
			}
		}
		if (credit <= 0) {
			return false;
		}
		credit -= 20;
		setChanged();
		return true;
	}

	private void stopPouring(Level level, BlockPos pos) {
		if (!pouring) {
			return;
		}
		pouring = false;
		setChanged();
		if (level.getBlockState(pos.below()).is(Blocks.WATER) && level.getFluidState(pos.below()).isSource()) {
			level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			stopPouring(level, pos);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Credit", credit);
		output.putBoolean("Pouring", pouring);
		output.putBoolean("Flowing", flowing);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		credit = input.getIntOr("Credit", 0);
		pouring = input.getBooleanOr("Pouring", false);
		flowing = input.getBooleanOr("Flowing", false);
	}
}
