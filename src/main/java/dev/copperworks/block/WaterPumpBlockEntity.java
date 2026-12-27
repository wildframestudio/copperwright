package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.kinetic.PoweredEntity;
import dev.copperworks.kinetic.Spin;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WaterPumpBlockEntity extends BlockEntity implements PoweredEntity {
	private int powerLevel;
	private float progress;

	public WaterPumpBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WATER_PUMP, pos, state);
	}

	/** ¿Está sacando agua ahora mismo? */
	public static boolean isPumping(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof WaterPumpBlock && state.getValue(WaterPumpBlock.POWER) > 0 && hasSource(level, pos);
	}

	public static boolean hasSource(Level level, BlockPos pos) {
		// Le vale cualquier agua debajo, quieta o corriendo.
		return level.getFluidState(pos.below()).is(FluidTags.WATER);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, WaterPumpBlockEntity pump) {
		if (level.getGameTime() % 10 == 0) {
			KineticNetwork.tickSync(level, pos);
		}
		if (pump.powerLevel == 0 || !hasSource(level, pos)) {
			pump.progress = 0;
			return;
		}
		// Un cubo cada 2 s con potencia baja, 1 s con media y 0,7 s con alta.
		pump.progress += Kinetics.pace(pump);
		if (pump.progress < 40) {
			return;
		}
		pump.progress = 0;
		for (BlockPos tank : WaterNetwork.search(level, pos).tanks()) {
			if (WaterTankBlockEntity.insert(level, tank)) {
				return;
			}
		}
	}

	/** En el cliente: burbujas que suben hacia el filtro y ondas en la superficie mientras chupa agua. */
	public static void clientTick(Level level, BlockPos pos, BlockState state, WaterPumpBlockEntity pump) {
		if (state.getValue(WaterPumpBlock.POWER) == 0 || !hasSource(level, pos)) {
			return;
		}
		var random = level.getRandom();
		// Boca del filtro: bajo la superficie, en el centro del bloque de agua.
		double mouthX = pos.getX() + 0.5, mouthY = pos.getY() - 0.75, mouthZ = pos.getZ() + 0.5;
		// Bajo el agua: burbujas que entran en el filtro desde los lados y desde el fondo.
		for (int i = 0; i < 4; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double radius = 0.25 + random.nextDouble() * 0.55;
			double x = mouthX + Math.cos(angle) * radius;
			double y = mouthY - 0.22 + random.nextDouble() * 0.3;
			double z = mouthZ + Math.sin(angle) * radius;
			level.addParticle(ParticleTypes.BUBBLE, x, y, z, (mouthX - x) * 0.3, (mouthY - y) * 0.3 + 0.04, (mouthZ - z) * 0.3);
		}
		// En la superficie: remolino de estelas y salpicaduras hacia la bomba, que se ven aunque el agua tape lo de abajo.
		double surface = pos.getY() - 0.09;
		double turn = level.getGameTime() * 0.35;
		for (int i = 0; i < 2; i++) {
			double angle = turn + Math.PI * i;
			double dx = Math.cos(angle), dz = Math.sin(angle);
			level.addParticle(ParticleTypes.FISHING, mouthX + dx * 0.85, surface, mouthZ + dz * 0.85,
					-dx * 0.03 - dz * 0.04, 0, -dz * 0.03 + dx * 0.04);
		}
		if (level.getGameTime() % 3 == 0) {
			double angle = random.nextDouble() * Math.PI * 2;
			level.addParticle(ParticleTypes.SPLASH, mouthX + Math.cos(angle) * 0.62, surface, mouthZ + Math.sin(angle) * 0.62, 0, 0, 0);
			level.addParticle(ParticleTypes.BUBBLE_POP, mouthX + Math.cos(angle) * 0.7, surface + 0.03, mouthZ + Math.sin(angle) * 0.7,
					-Math.cos(angle) * 0.02, 0.01, -Math.sin(angle) * 0.02);
		}
		if (level.getGameTime() % 40 == 0) {
			level.playLocalSound(mouthX, mouthY, mouthZ, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.0f, false);
		}
	}

	public float getAngle(float partialTick) {
		return Spin.angle(this, partialTick);
	}

	@Override
	public void setPowerLevel(int level) {
		powerLevel = level;
	}
}
