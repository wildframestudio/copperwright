package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.List;

import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class DrillBlockEntity extends BlockEntity implements dev.copperworks.kinetic.PoweredEntity {
	private float progress;
	private int powerLevel;
	private float angle;
	private float previousAngle;
	private float gearAngle;
	private float previousGearAngle;

	public DrillBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DRILL, pos, state);
	}

	/** ¿Puede el taladro picar este bloque? No rompe aire, líquidos, irrompibles ni piezas de la red de giro. */
	private static boolean canDrill(Level level, BlockPos target, BlockState targetState) {
		if (targetState.isAir() || !targetState.getFluidState().isEmpty()) {
			return false;
		}
		if (targetState.getBlock() instanceof KineticBlock) {
			return false;
		}
		return targetState.getDestroySpeed(level, target) >= 0f;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, DrillBlockEntity drill) {
		if (level.getGameTime() % 10 == 0) {
			int newPower = KineticNetwork.tickSync(level, pos);
			if (newPower != drill.powerLevel) {
				drill.powerLevel = newPower;
				drill.setChanged();
			}
		}
		Direction facing = state.getValue(DrillBlock.FACING);
		BlockPos target = pos.relative(facing);
		BlockState targetState = level.getBlockState(target);
		boolean working = drill.powerLevel > 0 && canDrill(level, target, targetState);
		if (state.getValue(DrillBlock.POWER) != drill.powerLevel || state.getValue(DrillBlock.WORKING) != working) {
			level.setBlock(pos, state.setValue(DrillBlock.POWER, drill.powerLevel).setValue(DrillBlock.WORKING, working), Block.UPDATE_ALL);
		}
		if (!working) {
			drill.progress = 0;
			return;
		}

		float hardness = targetState.getDestroySpeed(level, target);
		// Tiempo base a potencia baja: unos 40 ticks por punto de dureza (piedra 3 s), mínimo medio segundo.
		int needed = Math.max(10, Math.round(hardness * 40f));
		drill.progress += Kinetics.pace(drill);
		RandomSource random = level.getRandom();
		long time = level.getGameTime();
		if (time % 8 == 0) {
			level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.2f, 0.5f + random.nextFloat() * 0.3f);
		}
		if (time % 30 == 0) {
			level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.1f, 0.8f + random.nextFloat() * 0.2f);
		}
		if (drill.progress >= needed) {
			drill.progress = 0;
			drill.breakTarget((ServerLevel) level, pos, target, targetState);
		}
	}

	private void breakTarget(ServerLevel level, BlockPos pos, BlockPos target, BlockState targetState) {
		BlockEntity targetEntity = level.getBlockEntity(target);
		// Se comporta como un pico de hierro: respeta lo que ese pico puede recoger.
		List<ItemStack> drops = Block.getDrops(targetState, level, target, targetEntity, null, new ItemStack(Items.IRON_PICKAXE));
		level.levelEvent(2001, target, Block.getId(targetState));
		level.removeBlock(target, false);
		Container below = HopperBlockEntity.getContainerAt(level, pos.below());
		for (ItemStack drop : drops) {
			ItemStack rest = drop;
			if (below != null) {
				rest = HopperBlockEntity.addItem(null, below, rest, Direction.UP);
			}
			if (!rest.isEmpty()) {
				Block.popResource(level, target, rest);
			}
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, DrillBlockEntity drill) {
		drill.previousAngle = drill.angle;
		drill.previousGearAngle = drill.gearAngle;
		drill.gearAngle = (drill.gearAngle + 6f * Kinetics.pace(drill)) % 360f;
		if (state.getValue(DrillBlock.WORKING)) {
			drill.angle = (drill.angle + 12f * Kinetics.pace(drill)) % 360f;
		}
	}

	public float getAngle(float partialTick) {
		float from = previousAngle;
		float to = angle;
		if (to < from) {
			to += 360f;
		}
		return Mth.lerp(partialTick, from, to) % 360f;
	}

	/** Los engranajes giran con el mismo reloj que los ejes, para ir acompasados con ellos. */
	public float getGearAngle(float partialTick) {
		return dev.copperworks.kinetic.Spin.angle(this, partialTick);
	}

	public int getPowerLevel() {
		return powerLevel;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Power", powerLevel);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		powerLevel = in.getIntOr("Power", 0);
	}

	@Override
	public void setPowerLevel(int level) {
		if (powerLevel != level) {
			powerLevel = level;
			setChanged();
		}
	}
}
