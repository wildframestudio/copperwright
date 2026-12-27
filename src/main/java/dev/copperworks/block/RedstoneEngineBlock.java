package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Motor de redstone: pequeño y muy rápido. Gasta polvo de redstone y se para con señal. El eje sale por detrás. */
public class RedstoneEngineBlock extends SourceBlock {
	public static final MapCodec<RedstoneEngineBlock> CODEC = simpleCodec(RedstoneEngineBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public RedstoneEngineBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, shaftFacing(context));
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!RedstoneEngineBlockEntity.isFuel(stack)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level.getBlockEntity(pos) instanceof RedstoneEngineBlockEntity engine && !level.isClientSide()) {
			int put = engine.addFuel(stack);
			if (put > 0) {
				stack.consume(put, player);
				level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1f, 1f);
			}
			player.sendOverlayMessage(engine.status());
		}
		return InteractionResult.SUCCESS;
	}

	/** Con la mano vacía dice cuánta redstone queda; agachado, la saca. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof RedstoneEngineBlockEntity engine && !level.isClientSide()) {
			if (player.isSecondaryUseActive() && !engine.getItem(0).isEmpty()) {
				player.getInventory().placeItemBackInInventory(engine.removeItemNoUpdate(0));
				level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1f, 1f);
			}
			player.sendOverlayMessage(engine.status());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new RedstoneEngineBlockEntity(pos, state);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIT) && random.nextFloat() < 0.35f) {
			level.addParticle(DustParticleOptions.REDSTONE, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.02,
					pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0, 0);
		}
	}
}
