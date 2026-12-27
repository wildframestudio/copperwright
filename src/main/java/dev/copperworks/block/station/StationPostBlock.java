package dev.copperworks.block.station;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Columnas y farolas: se apilan y cada tramo se dibuja según tenga otro igual debajo o encima. */
public class StationPostBlock extends Block implements StationPiece {
	public static final MapCodec<StationPostBlock> CODEC = simpleCodec(StationPostBlock::new);
	public static final EnumProperty<StationStack> PART = EnumProperty.create("part", StationStack.class);
	private static final double[] SHAFT = { 5.4, 0, 5.4, 10.6, 16, 10.6 };
	private static final VoxelShape COLUMN_SINGLE = StationShapes.of(SHAFT, new double[] { 3.5, 0, 3.5, 12.5, 3, 12.5 },
			new double[] { 3.5, 12, 3.5, 12.5, 16, 12.5 });
	private static final VoxelShape COLUMN_LOW = StationShapes.of(SHAFT, new double[] { 3, 0, 3, 13, 3, 13 });
	private static final VoxelShape COLUMN_MID = StationShapes.of(SHAFT);
	private static final VoxelShape COLUMN_HIGH = StationShapes.of(SHAFT, new double[] { 2.5, 12, 2.5, 13.5, 16, 13.5 });

	public StationPostBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PART, StationStack.SINGLE));
	}

	@Override
	protected MapCodec<? extends StationPostBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}

	protected StationStack stack(LevelReader level, BlockPos pos) {
		boolean below = level.getBlockState(pos.below()).is(this);
		boolean above = level.getBlockState(pos.above()).is(this);
		return below ? above ? StationStack.MID : StationStack.HIGH : above ? StationStack.LOW : StationStack.SINGLE;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(PART, stack(context.getLevel(), context.getClickedPos()));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return state.setValue(PART, stack(level, pos));
	}

	/** La forma del tramo; por defecto, la de la columna. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(PART)) {
			case SINGLE -> COLUMN_SINGLE;
			case LOW -> COLUMN_LOW;
			case MID -> COLUMN_MID;
			case HIGH -> COLUMN_HIGH;
		};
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
