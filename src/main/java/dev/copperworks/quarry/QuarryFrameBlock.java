package dev.copperworks.quarry;

import java.util.Map;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.OxidizingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Las vigas del marco: se unen solas entre sí y a la cantera, y se oxidan como el resto del cobre. */
public class QuarryFrameBlock extends OxidizingBlock {
	public static final MapCodec<QuarryFrameBlock> CODEC = simpleCodec(QuarryFrameBlock::new);
	private static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
	private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);

	public QuarryFrameBlock(Properties properties) {
		super(properties);
		BlockState state = defaultBlockState().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false);
		for (BooleanProperty side : SIDES.values()) {
			state = state.setValue(side, false);
		}
		registerDefaultState(state);
	}

	@Override
	protected MapCodec<? extends QuarryFrameBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		SIDES.values().forEach(builder::add);
	}

	private static boolean joins(BlockState neighbor) {
		return neighbor.getBlock() instanceof QuarryFrameBlock || neighbor.getBlock() instanceof QuarryBlock;
	}

	/** Por debajo, además, se apoya en el suelo: así los postes llegan abajo del todo. */
	private static boolean joins(BlockGetter level, BlockPos neighborPos, BlockState neighbor, Direction side) {
		return joins(neighbor) || side == Direction.DOWN && neighbor.isFaceSturdy(level, neighborPos, Direction.UP);
	}

	/** La viga {@code state} con los brazos que le tocan ahí. */
	public BlockState joined(BlockGetter level, BlockPos pos, BlockState state) {
		for (Direction side : Direction.values()) {
			BlockPos next = pos.relative(side);
			state = state.setValue(SIDES.get(side), joins(level, next, level.getBlockState(next), side));
		}
		return state;
	}

	/** La viga como quedaría puesta ahí. */
	public BlockState at(BlockGetter level, BlockPos pos) {
		return joined(level, pos, defaultBlockState());
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return at(context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return state.setValue(SIDES.get(direction), joins(level, neighborPos, neighborState, direction));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = CORE;
		for (Direction side : Direction.values()) {
			if (state.getValue(SIDES.get(side))) {
				shape = Shapes.or(shape, Shapes.box(
						side == Direction.WEST ? 0 : 5 / 16.0, side == Direction.DOWN ? 0 : 5 / 16.0, side == Direction.NORTH ? 0 : 5 / 16.0,
						side == Direction.EAST ? 1 : 11 / 16.0, side == Direction.UP ? 1 : 11 / 16.0, side == Direction.SOUTH ? 1 : 11 / 16.0));
			}
		}
		return shape;
	}

	/** Cuánto está oxidada (0 a 3): un marco viejo frena el cabezal. */
	public static int stage(BlockState state) {
		return state.getValue(Oxidation.STAGE);
	}
}
