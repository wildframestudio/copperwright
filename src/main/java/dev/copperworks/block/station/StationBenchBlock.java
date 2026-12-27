package dev.copperworks.block.station;

import com.mojang.serialization.MapCodec;
import dev.copperworks.entity.StationSeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** El banco: varios en fila se juntan en uno largo, y se puede sentar uno en él. */
public class StationBenchBlock extends StationDecorBlock {
	public static final MapCodec<StationBenchBlock> CODEC = simpleCodec(StationBenchBlock::new);
	public static final EnumProperty<Run> SHAPE = EnumProperty.create("shape", Run.class);
	/** La altura del asiento, en píxeles. */
	public static final double SEAT = 9;

	/** Qué trozo de la fila es: el extremo de un lado, el medio, el del otro o un banco solo. */
	public enum Run implements StringRepresentable {
		SINGLE, LEFT, MIDDLE, RIGHT;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public StationBenchBlock(Properties properties) {
		// Asiento y respaldo por separado.
		super(StationShapes.of(new double[] { 0, 0, 1.5, 16, SEAT, 12 }, new double[] { 0, SEAT, 12.25, 16, 16, 14.4 }), false, properties);
		registerDefaultState(defaultBlockState().setValue(SHAPE, Run.SINGLE));
	}

	@Override
	protected MapCodec<StationBenchBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(SHAPE);
	}

	private BlockState joined(LevelReader level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		// Con el frente al norte, el modelo mira a -z: el extremo "left" está hacia -x y sigue hacia +x.
		boolean plus = same(level.getBlockState(pos.relative(facing.getClockWise())), facing);
		boolean minus = same(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing);
		return state.setValue(SHAPE, plus ? minus ? Run.MIDDLE : Run.LEFT : minus ? Run.RIGHT : Run.SINGLE);
	}

	private boolean same(BlockState other, Direction facing) {
		return other.is(this) && other.getValue(FACING) == facing;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return joined(context.getLevel(), context.getClickedPos(), super.getStateForPlacement(context));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return joined(level, pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.isShiftKeyDown() || player.isPassenger()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			StationSeat.sit(level, pos, player);
		}
		return InteractionResult.SUCCESS;
	}
}
