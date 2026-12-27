package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.water.WaterConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tubería de cobre: se une sola a lo que tenga al lado y acepte agua. */
public class WaterPipeBlock extends OxidizingBlock implements WaterConnectable, SimpleWaterloggedBlock {
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	public static final MapCodec<WaterPipeBlock> CODEC = simpleCodec(WaterPipeBlock::new);

	public static final BooleanProperty[] SIDES = { BlockStateProperties.DOWN, BlockStateProperties.UP, BlockStateProperties.NORTH,
			BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST };

	private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
	private static final VoxelShape[] ARMS = { Block.box(5, 0, 5, 11, 5, 11), Block.box(5, 11, 5, 11, 16, 11), Block.box(5, 5, 0, 11, 11, 5),
			Block.box(5, 5, 11, 11, 11, 16), Block.box(0, 5, 5, 5, 11, 11), Block.box(11, 5, 5, 16, 11, 11) };

	public WaterPipeBlock(Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false).setValue(WATERLOGGED, false);
		for (BooleanProperty side : SIDES) {
			state = state.setValue(side, false);
		}
		registerDefaultState(state);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(SIDES);
		builder.add(WATERLOGGED);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	public boolean acceptsPipe(BlockState state, Direction side) {
		return true;
	}

	private static boolean joins(BlockState neighbor, Direction side) {
		return neighbor.getBlock() instanceof WaterConnectable other && other.acceptsPipe(neighbor, side.getOpposite());
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState().setValue(WATERLOGGED,
				context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
		for (Direction side : Direction.values()) {
			state = state.setValue(SIDES[side.ordinal()], joins(context.getLevel().getBlockState(context.getClickedPos().relative(side)), side));
		}
		return state;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return state.setValue(SIDES[direction.ordinal()], joins(neighborState, direction));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = CORE;
		for (int i = 0; i < 6; i++) {
			if (state.getValue(SIDES[i])) {
				shape = Shapes.or(shape, ARMS[i]);
			}
		}
		return shape;
	}
}
