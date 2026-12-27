package dev.copperworks.deco;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Pasarela de rejilla. Cada propiedad de lado dice si ahí HAY barandilla: se quita donde sigue otra pasarela o hay
 * una pared, y el final de un tramo recto queda abierto para entrar.
 */
public class CatwalkBlock extends Block {
	public static final MapCodec<CatwalkBlock> CODEC = simpleCodec(CatwalkBlock::new);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

	public CatwalkBlock(Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any().setValue(AXIS, Direction.Axis.Z);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			state = state.setValue(rail(side), false);
		}
		registerDefaultState(state);
	}

	private static BooleanProperty rail(Direction side) {
		return PipeBlock.PROPERTY_BY_DIRECTION.get(side);
	}

	@Override
	protected MapCodec<CatwalkBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS);
		for (Map.Entry<Direction, BooleanProperty> entry : PipeBlock.PROPERTY_BY_DIRECTION.entrySet()) {
			if (entry.getKey().getAxis().isHorizontal()) {
				builder.add(entry.getValue());
			}
		}
	}

	private BlockState rails(BlockState state, LevelReader level, BlockPos pos) {
		List<Direction> joined = new ArrayList<>();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (level.getBlockState(pos.relative(side)).getBlock() instanceof CatwalkBlock) {
				joined.add(side);
			}
		}
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos next = pos.relative(side);
			boolean open = joined.contains(side) || level.getBlockState(next).isFaceSturdy(level, next, side.getOpposite());
			if (joined.isEmpty()) {
				open |= side.getAxis() == state.getValue(AXIS);
			} else if (joined.size() == 1) {
				open |= side == joined.get(0).getOpposite();
			}
			state = state.setValue(rail(side), !open);
		}
		return state;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return rails(defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis()), context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return direction.getAxis().isHorizontal() ? rails(state, level, pos) : state;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = box(0, 0, 0, 16, 2, 16);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (state.getValue(rail(side))) {
				shape = Shapes.or(shape, DecoShapes.facing(side, 0, 2, 0, 16, 16, 2));
			}
		}
		return shape;
	}
}
