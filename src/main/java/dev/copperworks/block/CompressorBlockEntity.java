package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class CompressorBlockEntity extends BlockEntity {
	/** Lo que refrigera un cubo de agua: 10 segundos. */
	public static final int TICKS_PER_BUCKET = 200;
	/** Su depósito propio. El agua se guarda contada en ticks de refrigeración. */
	public static final int TANK_BUCKETS = 8;
	public static final int WATER_CAPACITY = TANK_BUCKETS * TICKS_PER_BUCKET;
	/** Ticks trabajando sin agua hasta que se para por calor. */
	private float fill;
	private static final int MAX_HEAT = 200;

	private ItemStack tank = ItemStack.EMPTY;
	private int water;
	private boolean wet;
	private int heat;
	private boolean overheated;
	private boolean running;
	/** Su red la mueve una turbina de aire: así no puede comprimir (se daría cuerda a sí misma). */
	private boolean fromTurbine;

	public CompressorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.COMPRESSOR, pos, state);
	}

	public ItemStack tank() {
		return tank;
	}

	public void setTank(ItemStack stack) {
		tank = stack;
		changed();
	}

	/** Agua guardada, en ticks de refrigeración. */
	public int water() {
		return water;
	}

	public boolean running() {
		return running;
	}

	public boolean overheated() {
		return overheated;
	}

	public boolean wet() {
		return wet;
	}

	public boolean fromTurbine() {
		return fromTurbine;
	}

	private void changed() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
			level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, CompressorBlockEntity be) {
		// Cada medio segundo recalcula la potencia de su red, como las demás máquinas.
		if (level.getGameTime() % 10 == 0) {
			dev.copperworks.kinetic.KineticNetwork.tickSync(level, pos);
			boolean turbine = turbinePowered(level, pos);
			if (turbine != be.fromTurbine) {
				be.fromTurbine = turbine;
				be.changed();
			}
		}
		float pace = Kinetics.pace(be);
		boolean wants = pace > 0 && !be.fromTurbine && !be.tank.isEmpty() && AirTankItem.air(be.tank) < AirTankItem.CAPACITY;
		if (level.getGameTime() % 20 == 0) {
			be.refill(level, pos);
			be.wet = be.water > 0;
			// Comprimiendo gasta un segundo de agua por segundo.
			if (wants && be.wet) {
				be.water = Math.max(0, be.water - 20);
				be.setChanged();
			}
			if (be.overheated && be.wet) {
				be.overheated = false;
				be.heat = 0;
			}
		}
		boolean working = wants && !be.overheated;
		if (working && !be.wet && ++be.heat >= MAX_HEAT) {
			be.overheated = true;
			working = false;
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 0.8f);
		} else if (!working || be.wet) {
			be.heat = Math.max(0, be.heat - 1);
		}
		// A 32 RPM, 0,4 de aire por tick; a 200, uno.
		int units = 0;
		if (working) {
			be.fill += pace * 0.4f;
			units = (int) be.fill;
			be.fill -= units;
		}
		if (units > 0) {
			AirTankItem.setAir(be.tank, Math.min(AirTankItem.CAPACITY, AirTankItem.air(be.tank) + units));
			if (AirTankItem.air(be.tank) >= AirTankItem.CAPACITY) {
				level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 0.7f);
				be.changed();
			} else if (level.getGameTime() % 20 == 0) {
				be.changed();
			}
		}
		if (be.overheated && level.getGameTime() % 10 == 0 && level instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 3, 0.2, 0, 0.2, 0.01);
		}
		if (working != be.running) {
			be.running = working;
			be.changed();
		}
	}

	private static boolean turbinePowered(Level level, BlockPos pos) {
		for (BlockPos member : dev.copperworks.kinetic.KineticNetwork.analyze(level, pos).wanted().keySet()) {
			BlockState state = level.getBlockState(member);
			if (state.getBlock() instanceof AirTurbineBlock turbine && turbine.sourceRpm(level, member, state) > 0) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Llena su depósito desde la tubería, un cubo por segundo: de una bomba en marcha
	 * o, si no la hay, sacándolo de un tanque de agua.
	 */
	private void refill(Level level, BlockPos pos) {
		if (water >= WATER_CAPACITY) {
			return;
		}
		WaterNetwork.Result network = WaterNetwork.search(level, pos);
		for (BlockPos pump : network.pumps()) {
			if (WaterPumpBlockEntity.isPumping(level, pump)) {
				water = Math.min(WATER_CAPACITY, water + TICKS_PER_BUCKET);
				setChanged();
				return;
			}
		}
		// De un tanque solo saca cubos que quepan enteros, para no tirar agua.
		if (water > WATER_CAPACITY - TICKS_PER_BUCKET) {
			return;
		}
		for (BlockPos source : network.tanks()) {
			if (WaterTankBlockEntity.extract(level, source)) {
				water += TICKS_PER_BUCKET;
				setChanged();
				return;
			}
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !tank.isEmpty()) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), tank);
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
		if (!tank.isEmpty()) {
			output.store("Tank", ItemStack.CODEC, tank);
		}
		output.putInt("Water", water);
		output.putBoolean("Wet", wet);
		output.putInt("Heat", heat);
		output.putBoolean("Overheated", overheated);
		output.putBoolean("Running", running);
		output.putBoolean("FromTurbine", fromTurbine);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		tank = input.read("Tank", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		water = input.getIntOr("Water", 0);
		wet = input.getBooleanOr("Wet", false);
		heat = input.getIntOr("Heat", 0);
		overheated = input.getBooleanOr("Overheated", false);
		running = input.getBooleanOr("Running", false);
		fromTurbine = input.getBooleanOr("FromTurbine", false);
	}
}
