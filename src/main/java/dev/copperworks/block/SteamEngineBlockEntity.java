package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class SteamEngineBlockEntity extends SourceBlockEntity {
	public static final int RPM = 64;
	/** Fuerza que da cada caldera encendida. */
	public static final int FORCE_PER_BOILER = 1024;

	private int boilers;

	public SteamEngineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STEAM_ENGINE, pos, state);
	}

	/** Calderas que le están dando vapor. */
	public int boilers() {
		return boilers;
	}

	@Override
	protected int speedNow(ServerLevel level, BlockPos pos, BlockState state) {
		int now = BoilerBlockEntity.boilersOf(level, pos, at -> level.getBlockState(at).getValue(BoilerBlock.LIT)).size();
		if (now != boilers) {
			boilers = now;
			changed();
		}
		return boilers > 0 ? RPM : 0;
	}

	@Override
	protected int forceNow(ServerLevel level, BlockPos pos, BlockState state) {
		return FORCE_PER_BOILER * boilers;
	}

	@Override
	protected void work(ServerLevel level, BlockPos pos, BlockState state) {
		if (speed() > 0 && level.getGameTime() % 10 == 0) {
			level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.1f, 1.5f + level.getRandom().nextFloat() * 0.1f);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Boilers", boilers);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		boilers = input.getIntOr("Boilers", 0);
	}
}
