package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class WindmillBlockEntity extends SourceBlockEntity {
	public static final int MIN_SAILS = 4, MAX_SAILS = 16;
	/** Fuerza que pone cada vela. */
	public static final int FORCE_PER_SAIL = 128;

	private int sails;
	/** Hay algo delante que estorba a las velas. */
	private boolean covered;

	public WindmillBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WINDMILL, pos, state);
	}

	public int sails() {
		return sails;
	}

	public boolean covered() {
		return covered;
	}

	public boolean addSail() {
		if (sails >= MAX_SAILS) {
			return false;
		}
		sails++;
		changed();
		return true;
	}

	public boolean removeSail() {
		if (sails <= 0) {
			return false;
		}
		sails--;
		changed();
		return true;
	}

	/** Cuántos tramos tiene el brazo más largo: las velas se reparten de una en una por los 4 brazos. */
	public static int length(int sails) {
		return (sails + 3) / 4;
	}

	/** Velocidad según la altura y el tiempo. */
	public static int windAt(Level level, BlockPos pos) {
		if (level.dimension() == Level.NETHER) {
			return 0;
		}
		int wind = pos.getY() <= 70 ? 8 : pos.getY() <= 100 ? 16 : 24;
		return wind + (level.isThundering() ? 8 : level.isRaining() ? 4 : 0);
	}

	@Override
	protected int speedNow(ServerLevel level, BlockPos pos, BlockState state) {
		boolean now = sails > 0 && blocked(level, pos, state.getValue(WindmillBlock.FACING), length(sails));
		if (now != covered) {
			covered = now;
			changed();
		}
		if (sails < MIN_SAILS) {
			return 0;
		}
		int wind = windAt(level, pos);
		return covered ? wind / 2 : wind;
	}

	@Override
	protected int forceNow(ServerLevel level, BlockPos pos, BlockState state) {
		return FORCE_PER_SAIL * sails;
	}

	/** Las velas barren un disco justo delante del buje. */
	private static boolean blocked(Level level, BlockPos pos, Direction facing, int length) {
		BlockPos hub = pos.relative(facing);
		Direction side = facing.getClockWise();
		double radius = 0.5 + length;
		int reach = length;
		for (int across = -reach; across <= reach; across++) {
			for (int up = -reach; up <= reach; up++) {
				if (across * across + up * up > radius * radius) {
					continue;
				}
				BlockPos at = hub.relative(side, across).above(up);
				if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	@Override
	protected void work(ServerLevel level, BlockPos pos, BlockState state) {
		if (speed() > 0 && level.getGameTime() % Math.max(20, 640 / speed()) == 0) {
			level.playSound(null, pos, SoundEvents.PHANTOM_FLAP, SoundSource.BLOCKS, 0.12f, 0.5f + level.getRandom().nextFloat() * 0.1f);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && sails > 0) {
			Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(ModItems.WINDMILL_SAIL, sails));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Sails", sails);
		output.putBoolean("Covered", covered);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		sails = input.getIntOr("Sails", 0);
		covered = input.getBooleanOr("Covered", false);
	}
}
