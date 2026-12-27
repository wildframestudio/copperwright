package dev.copperworks.deco;

import java.util.EnumSet;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Tubería de adorno: hace codos y cruces sola; suelta o en la punta queda como un tramo recto. */
public class DecoPipeBlock extends PipeBlock {
	public static final MapCodec<DecoPipeBlock> CODEC = simpleCodec(DecoPipeBlock::new);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
	/** Lleva nudo (codo, T o cruz); en un tramo recto el tubo pasa de largo. */
	public static final BooleanProperty JOINT = BooleanProperty.create("joint");

	public DecoPipeBlock(Properties properties) {
		super(8f, properties);
		BlockState state = stateDefinition.any().setValue(AXIS, Direction.Axis.Y);
		for (var property : PROPERTY_BY_DIRECTION.values()) {
			state = state.setValue(property, false);
		}
		registerDefaultState(state.setValue(JOINT, false));
	}

	@Override
	protected MapCodec<? extends DecoPipeBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, JOINT);
		PROPERTY_BY_DIRECTION.values().forEach(builder::add);
	}

	private BlockState connect(BlockState state, LevelReader level, BlockPos pos) {
		EnumSet<Direction> ends = EnumSet.noneOf(Direction.class);
		for (Direction direction : Direction.values()) {
			if (level.getBlockState(pos.relative(direction)).getBlock() instanceof DecoPipeBlock) {
				ends.add(direction);
			}
		}
		if (ends.isEmpty()) {
			Direction along = Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
			ends.add(along);
			ends.add(along.getOpposite());
		} else if (ends.size() == 1) {
			ends.add(ends.iterator().next().getOpposite());
		}
		for (Direction direction : Direction.values()) {
			state = state.setValue(PROPERTY_BY_DIRECTION.get(direction), ends.contains(direction));
		}
		boolean straight = ends.size() == 2 && ends.contains(ends.iterator().next().getOpposite());
		return state.setValue(JOINT, !straight);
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
}
