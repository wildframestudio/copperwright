package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Grifo: al final de una tubería suelta agua corriente debajo. Clic derecho o redstone lo cierran. */
public class WaterTapBlock extends OxidizingBlock implements EntityBlock, WaterConnectable, SimpleWaterloggedBlock {
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	public static final MapCodec<WaterTapBlock> CODEC = simpleCodec(WaterTapBlock::new);
	/** Cara por la que le entra la tubería. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	private static final VoxelShape NORTH = Block.box(5, 3, 0, 11, 13, 12);
	private static final VoxelShape SOUTH = Block.box(5, 3, 4, 11, 13, 16);
	private static final VoxelShape WEST = Block.box(0, 3, 5, 12, 13, 11);
	private static final VoxelShape EAST = Block.box(4, 3, 5, 16, 13, 11);

	public WaterTapBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH).setValue(OPEN, true).setValue(WATERLOGGED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, OPEN, WATERLOGGED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// Contra una tubería o un tanque, la entrada queda pegada a ellos.
		Direction side = context.getClickedFace().getOpposite();
		if (side.getAxis().isVertical()) {
			side = context.getHorizontalDirection();
		}
		// Si hay tubería o tanque al lado, el grifo se engancha solo, mires donde mires.
		if (!joins(context, side)) {
			for (Direction other : Direction.Plane.HORIZONTAL) {
				if (joins(context, other)) {
					side = other;
					break;
				}
			}
		}
		return defaultBlockState().setValue(FACING, side)
				.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
	}

	private static boolean joins(BlockPlaceContext context, Direction side) {
		BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
		return neighbor.getBlock() instanceof WaterConnectable other && !(neighbor.getBlock() instanceof WaterTapBlock)
				&& (neighbor.getBlock() instanceof WaterPipeBlock || other.acceptsPipe(neighbor, side.getOpposite()));
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	public boolean acceptsPipe(BlockState state, Direction side) {
		return side == state.getValue(FACING);
	}

	@Override
	protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, net.minecraft.util.RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			case EAST -> EAST;
			default -> NORTH;
		};
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			level.setBlock(pos, state.cycle(OPEN), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, state.getValue(OPEN) ? 0.8f : 1.2f);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WaterTapBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type != ModBlockEntities.WATER_TAP) {
			return null;
		}
		if (level.isClientSide()) {
			return (BlockEntityTicker<T>) (BlockEntityTicker<WaterTapBlockEntity>) WaterTapBlockEntity::clientTick;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<WaterTapBlockEntity>) WaterTapBlockEntity::serverTick;
	}
}
