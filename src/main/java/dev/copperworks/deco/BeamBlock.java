package dev.copperworks.deco;

import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Viga en I: va en los tres ejes y saca una cartela hacia las vigas que le llegan de lado. */
public class BeamBlock extends Block {
	public static final MapCodec<BeamBlock> CODEC = simpleCodec(BeamBlock::new);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

	public BeamBlock(Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any().setValue(AXIS, Direction.Axis.Y);
		for (var property : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
			state = state.setValue(property, false);
		}
		registerDefaultState(state);
	}

	@Override
	protected MapCodec<BeamBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS);
		PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(builder::add);
	}

	private BlockState connect(BlockState state, LevelReader level, BlockPos pos) {
		for (Direction direction : Direction.values()) {
			BlockState other = level.getBlockState(pos.relative(direction));
			boolean joined = direction.getAxis() != state.getValue(AXIS) && other.getBlock() instanceof BeamBlock
					&& other.getValue(AXIS) == direction.getAxis();
			state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), joined);
		}
		return state;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return connect(defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis()), context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return connect(state, level, pos);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = switch (state.getValue(AXIS)) {
			case X -> box(0, 3, 3, 16, 13, 13);
			case Y -> box(3, 0, 3, 13, 16, 13);
			case Z -> box(3, 3, 0, 13, 13, 16);
		};
		for (Direction direction : Direction.values()) {
			if (state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction))) {
				double x = direction.getStepX() * 7, y = direction.getStepY() * 7, z = direction.getStepZ() * 7;
				shape = Shapes.or(shape, box(Math.max(0, 3 + x), Math.max(0, 3 + y), Math.max(0, 3 + z),
						Math.min(16, 13 + x), Math.min(16, 13 + y), Math.min(16, 13 + z)));
			}
		}
		return shape;
	}
}
