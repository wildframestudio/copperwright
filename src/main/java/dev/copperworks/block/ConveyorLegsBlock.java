package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.station.StationShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Las patas de las cintas: se apilan debajo de una cinta en alto y siguen sus patas hasta el suelo. Copian la forma de lo
 * que tienen encima (cinta recta, en cuesta o en curva) y el bloque de abajo del todo lleva los pies.
 */
public class ConveyorLegsBlock extends Block {
	public static final MapCodec<ConveyorLegsBlock> CODEC = simpleCodec(ConveyorLegsBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<Legs> LEGS = EnumProperty.create("legs", Legs.class);
	/** Sin más patas debajo. */
	public static final BooleanProperty FOOT = BooleanProperty.create("foot");

	/** Una caja por pata, mirando al norte. */
	private static final VoxelShape STRAIGHT = StationShapes.of(leg(0.4, 1.2, 2.4, 3.2), leg(13.6, 1.2, 15.6, 3.2),
			leg(0.4, 12.8, 2.4, 14.8), leg(13.6, 12.8, 15.6, 14.8));
	private static final VoxelShape SLOPE = Shapes.or(STRAIGHT, StationShapes.of(leg(0.4, 6.6, 2.2, 9.4), leg(13.8, 6.6, 15.6, 9.4)));
	private static final VoxelShape CURVE_LEFT = StationShapes.of(leg(4.7, 12.77, 6.7, 14.77), leg(12.77, 4.7, 14.77, 6.7),
			leg(4, 4, 6, 6));
	private static final VoxelShape CURVE_RIGHT = StationShapes.of(leg(9.3, 12.77, 11.3, 14.77), leg(1.23, 4.7, 3.23, 6.7),
			leg(10, 4, 12, 6));

	private static double[] leg(double x1, double z1, double x2, double z2) {
		return new double[] { x1, 0, z1, x2, 16, z2 };
	}

	/** Cómo caen las patas. */
	public enum Legs implements StringRepresentable {
		STRAIGHT, SLOPE, CURVE_LEFT, CURVE_RIGHT;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public ConveyorLegsBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEGS, Legs.STRAIGHT).setValue(FOOT, true));
	}

	@Override
	protected MapCodec<ConveyorLegsBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LEGS, FOOT);
	}

	/** Copia la orientación y la forma de la cinta o las patas de encima; sin nada encima se queda como está. */
	private BlockState shaped(LevelReader level, BlockPos pos, BlockState state) {
		BlockState above = level.getBlockState(pos.above());
		if (above.is(this)) {
			state = state.setValue(FACING, above.getValue(FACING)).setValue(LEGS, above.getValue(LEGS));
		} else if (above.getBlock() instanceof ConveyorBlock) {
			Direction facing = above.getValue(ConveyorBlock.FACING);
			ConveyorBlock.Slope slope = above.getValue(ConveyorBlock.SLOPE);
			ConveyorBlock.Turn turn = above.getValue(ConveyorBlock.TURN);
			Legs legs = Legs.STRAIGHT;
			if (slope != ConveyorBlock.Slope.FLAT) {
				legs = Legs.SLOPE;
				// La de bajada es la de subida vista del otro lado.
				if (slope == ConveyorBlock.Slope.DOWN) {
					facing = facing.getOpposite();
				}
			} else if (turn != ConveyorBlock.Turn.STRAIGHT) {
				legs = turn == ConveyorBlock.Turn.LEFT ? Legs.CURVE_LEFT : Legs.CURVE_RIGHT;
			}
			state = state.setValue(FACING, facing).setValue(LEGS, legs);
		}
		return state.setValue(FOOT, !level.getBlockState(pos.below()).is(this));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return shaped(context.getLevel(), context.getClickedPos(),
				defaultBlockState().setValue(FACING, context.getHorizontalDirection()));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return shaped(level, pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// Se apunta al bloque entero, para colocar unas sobre otras sin buscar la barra.
		return Shapes.block();
	}

	/** Pero entre las patas se puede pasar: solo se choca con ellas. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return StationShapes.facing(switch (state.getValue(LEGS)) {
			case STRAIGHT -> STRAIGHT;
			case SLOPE -> SLOPE;
			case CURVE_LEFT -> CURVE_LEFT;
			case CURVE_RIGHT -> CURVE_RIGHT;
		}, state.getValue(FACING));
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}
}
