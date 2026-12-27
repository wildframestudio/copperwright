package dev.copperworks.block;

import dev.copperworks.item.AirTankItem;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class AirTurbineBlockEntity extends SourceBlockEntity {
	public static final int RPM = 96, FORCE = 768;
	/** Aire por tick a plena carga: un tanque dura 60 segundos. */
	private static final float FULL_DRAW = 0.5f;
	/** Lo mínimo que gasta girando en vacío, como parte de lo anterior. */
	private static final float IDLE = 0.1f;

	private ItemStack tank = ItemStack.EMPTY;
	private float owed;

	public AirTurbineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.AIR_TURBINE, pos, state);
	}

	public ItemStack tank() {
		return tank;
	}

	public void setTank(ItemStack stack) {
		tank = stack;
		changed();
	}

	/** El aire que le queda, del 0 al 100, o -1 si no tiene de dónde sacarlo. */
	public int percent() {
		ItemStack from = source(level, worldPosition);
		return from.isEmpty() ? -1 : Math.ceilDiv(100 * AirTankItem.air(from), AirTankItem.CAPACITY);
	}

	public Component status() {
		int left = percent();
		return Component.translatable("block.copperworks.air_turbine.air", left < 0 ? "-" : left + " %");
	}

	/** De dónde saca el aire: de su tanque o, si no tiene, del de un compresor pegado. */
	private ItemStack source(Level level, BlockPos pos) {
		if (!tank.isEmpty() && AirTankItem.air(tank) > 0) {
			return tank;
		}
		CompressorBlockEntity compressor = compressor(level, pos);
		return compressor != null ? compressor.tank() : tank;
	}

	private static CompressorBlockEntity compressor(Level level, BlockPos pos) {
		for (Direction dir : Direction.values()) {
			if (level.getBlockEntity(pos.relative(dir)) instanceof CompressorBlockEntity compressor && !compressor.tank().isEmpty()
					&& AirTankItem.air(compressor.tank()) > 0) {
				return compressor;
			}
		}
		return null;
	}

	@Override
	protected int speedNow(ServerLevel level, BlockPos pos, BlockState state) {
		ItemStack from = source(level, pos);
		return !from.isEmpty() && AirTankItem.air(from) > 0 ? RPM : 0;
	}

	@Override
	protected int forceNow(ServerLevel level, BlockPos pos, BlockState state) {
		return FORCE;
	}

	/** Cada medio segundo gasta según lo que le pida la red; llenar un volante cuenta como plena carga. */
	@Override
	protected void work(ServerLevel level, BlockPos pos, BlockState state) {
		if (speed() <= 0 || level.getGameTime() % 10 != 0) {
			return;
		}
		KineticNetwork.Result net = KineticNetwork.analyze(level, pos);
		float load = net.overloaded() || net.capacity() <= 0 ? 0f : Math.min(1f, net.stress() / net.capacity());
		for (BlockPos store : net.stores()) {
			if (level.getBlockEntity(store) instanceof FlywheelBlockEntity wheel && wheel.charge() < FlywheelBlockEntity.CAPACITY) {
				load = 1f;
			}
		}
		owed += 10 * FULL_DRAW * Math.max(IDLE, load);
		int units = (int) owed;
		owed -= units;
		ItemStack from = source(level, pos);
		// Antes de gastar: con el tanque ya vacío el compresor dejaría de contar.
		CompressorBlockEntity compressor = from == tank ? null : compressor(level, pos);
		if (units > 0 && !from.isEmpty()) {
			AirTankItem.setAir(from, Math.max(0, AirTankItem.air(from) - units));
			setChanged();
			if (level.getGameTime() % 20 == 0 || AirTankItem.air(from) <= 0) {
				changed();
				if (compressor != null) {
					level.sendBlockUpdated(compressor.getBlockPos(), compressor.getBlockState(), compressor.getBlockState(), 2);
					compressor.setChanged();
				}
			}
		}
		Direction front = state.getValue(AirTurbineBlock.FACING);
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5 + front.getStepX() * 0.55, pos.getY() + 0.5,
				pos.getZ() + 0.5 + front.getStepZ() * 0.55, 1, 0.08, 0.08, 0.08, 0.005);
		if (level.getGameTime() % 40 == 0) {
			level.playSound(null, pos, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, 0.2f, 1.8f);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !tank.isEmpty()) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), tank);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!tank.isEmpty()) {
			output.store("Tank", ItemStack.CODEC, tank);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		tank = input.read("Tank", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}
}
