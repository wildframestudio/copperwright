package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Solo sirve para que el cliente mueva la aguja del dial con suavidad. */
public class RegulatorBlockEntity extends BlockEntity {
	private float from;
	private int limit = -1;
	private long changedAt = -100;

	public RegulatorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.REGULATOR, pos, state);
	}

	/** La aguja va de -60° (0 RPM) a 60° (200 RPM). */
	private static float angleFor(int rpm) {
		return -60f + 120f * rpm / Kinetics.MAX_RPM;
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, RegulatorBlockEntity regulator) {
		int now = RegulatorBlock.limit(regulator, state);
		if (now != regulator.limit) {
			if (regulator.limit >= 0) {
				regulator.from = regulator.needleAngle(0f);
				regulator.changedAt = level.getGameTime();
			}
			regulator.limit = now;
		}
	}

	public float needleAngle(float partialTick) {
		float target = angleFor(RegulatorBlock.limit(this, getBlockState()));
		if (level == null) {
			return target;
		}
		// 6 ticks de recorrido, pasándose un poco antes de asentarse.
		float t = (level.getGameTime() - changedAt + partialTick) / 6f;
		if (t >= 1f || t < 0f) {
			return target;
		}
		float eased = 1f + 2.7f * (t - 1f) * (t - 1f) * (t - 1f) + 1.7f * (t - 1f) * (t - 1f);
		return from + (target - from) * eased;
	}
}
