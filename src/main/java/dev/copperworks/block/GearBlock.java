package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Caja de engranajes de cobre: reparte el giro hacia las seis caras. Sirve para girar esquinas y dividir líneas. */
public class GearBlock extends Block implements KineticBlock, net.minecraft.world.level.block.EntityBlock {
	public static final net.minecraft.world.level.block.state.properties.IntegerProperty POWER = net.minecraft.world.level.block.state.properties.IntegerProperty.create("power", 0, dev.copperworks.kinetic.KineticNetwork.MAX_LEVEL);

	public static final MapCodec<GearBlock> CODEC = simpleCodec(GearBlock::new);

	public GearBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false).setValue(POWER, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(Oxidation.STAGE, Oxidation.WAXED, POWER);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	@Override
	protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level,
			BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	@Override
	protected MapCodec<? extends GearBlock> codec() {
		return CODEC;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return true;
	}

	// --- potencia, para que giren los engranajes de las caras ---

	@Override
	protected void onPlace(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		scheduleCheck(level, pos);
	}

	@Override
	protected void neighborChanged(BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.Block block,
			net.minecraft.world.level.redstone.Orientation orientation, boolean movedByPiston) {
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		scheduleCheck(level, pos);
	}

	private void scheduleCheck(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		if (!level.isClientSide() && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 2);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
		if (dev.copperworks.kinetic.KineticNetwork.tickSync(level, pos) > 0) {
			level.scheduleTick(pos, this, dev.copperworks.kinetic.KineticNetwork.recheck(level));
		}
	}

	@Override
	public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(net.minecraft.core.BlockPos pos, BlockState state) {
		return new GearboxBlockEntity(pos, state);
	}
}
