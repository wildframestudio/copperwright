package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sin datos que guardar: en el servidor decide si la rueda gira (estado "spinning") y en el cliente
 * va acumulando el ángulo para la animación.
 */
public class WaterWheelBlockEntity extends BlockEntity {
	/** Grados por tick: 1 vuelta cada 8 segundos. */
	private static final float DEGREES_PER_TICK = 2.25f;

	private float angle;
	private float previousAngle;

	public WaterWheelBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WATER_WHEEL, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, WaterWheelBlockEntity wheel) {
		if (state.getValue(WaterWheelBlock.SPINNING)) {
			wheel.playSounds(level, pos);
		}
		if (level.getGameTime() % 10 != 0) {
			return;
		}
		boolean spinning = ((WaterWheelBlock) state.getBlock()).sourceRpm(level, pos, state) > 0;
		if (spinning && level instanceof net.minecraft.server.level.ServerLevel server) {
			dev.copperworks.guide.Guide.near(server, pos, "water_wheel");
		}
		boolean changed = state.getValue(WaterWheelBlock.SPINNING) != spinning;
		if (changed) {
			level.setBlock(pos, state.setValue(WaterWheelBlock.SPINNING, spinning), 3);
			dev.copperworks.kinetic.KineticNetwork.sync(level, pos);
		} else if (spinning || Kinetics.rpm(wheel) > 0) {
			dev.copperworks.kinetic.KineticNetwork.tickSync(level, pos);
		}
	}

	/** Chapoteo suave del agua y algún crujido de madera, sin ritmo fijo. */
	private void playSounds(Level level, BlockPos pos) {
		RandomSource random = level.getRandom();
		long time = level.getGameTime();
		if (time % 25 == 0 && random.nextFloat() < 0.7f) {
			level.playSound(null, pos, SoundEvents.BOAT_PADDLE_WATER, SoundSource.BLOCKS, 0.18f, 0.7f + random.nextFloat() * 0.3f);
		}
		if (time % 50 == 0 && random.nextFloat() < 0.5f) {
			level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.1f, 0.5f + random.nextFloat() * 0.2f);
		}
		if (time % 80 == 0 && random.nextFloat() < 0.5f) {
			level.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.2f, 1.0f);
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, WaterWheelBlockEntity wheel) {
		wheel.previousAngle = wheel.angle;
		if (state.getValue(WaterWheelBlock.SPINNING)) {
			wheel.angle = dev.copperworks.kinetic.Spin.angle(wheel, 0f);
		}
	}

	public float getAngle(float partialTick) {
		if (getBlockState().getValue(WaterWheelBlock.SPINNING)) {
			return dev.copperworks.kinetic.Spin.angle(this, partialTick);
		}
		return angle;
	}
}
