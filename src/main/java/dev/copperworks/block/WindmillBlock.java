package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Molino de viento: un buje al que se le ponen velas con clic derecho. Las velas giran delante y el giro sale por
 * detrás. No gasta nada; va más deprisa cuanto más alto está y con mal tiempo.
 */
public class WindmillBlock extends SourceBlock {
	public static final MapCodec<WindmillBlock> CODEC = simpleCodec(WindmillBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	public WindmillBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(Oxidation.STAGE, 0)
				.setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING);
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
		if (!stack.is(ModItems.WINDMILL_SAIL)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level.getBlockEntity(pos) instanceof WindmillBlockEntity mill && !level.isClientSide()) {
			if (mill.addSail()) {
				stack.consume(1, player);
				level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
			}
			player.sendOverlayMessage(Component.translatable("block.copperworks.windmill.sails", mill.sails(), WindmillBlockEntity.MAX_SAILS));
		}
		return InteractionResult.SUCCESS;
	}

	/** Con la mano vacía dice cuántas velas lleva; agachado, quita una. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof WindmillBlockEntity mill && !level.isClientSide()) {
			if (player.isSecondaryUseActive() && mill.removeSail()) {
				player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.WINDMILL_SAIL));
				level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1f, 0.8f);
			}
			player.sendOverlayMessage(Component.translatable("block.copperworks.windmill.sails", mill.sails(), WindmillBlockEntity.MAX_SAILS));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WindmillBlockEntity(pos, state);
	}
}
