package dev.copperworks.block.station;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * El suelo de estación. Los lados que dan fuera (sin otro suelo al lado) llevan un labio de cobre, y los que miran a una
 * vía, la franja amarilla de seguridad.
 */
public class StationFloorBlock extends Block implements StationPiece {
	public static final MapCodec<StationFloorBlock> CODEC = simpleCodec(StationFloorBlock::new);
	/** Sin suelo encima. */
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
	public static final BooleanProperty EAST = BlockStateProperties.EAST;
	public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
	public static final BooleanProperty WEST = BlockStateProperties.WEST;
	public static final EnumProperty<Stripe> STRIPE = EnumProperty.create("stripe", Stripe.class);

	/** El lado de la franja amarilla. */
	public enum Stripe implements StringRepresentable {
		NONE, NORTH, EAST, SOUTH, WEST;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public StationFloorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(TOP, true).setValue(NORTH, true).setValue(EAST, true)
				.setValue(SOUTH, true).setValue(WEST, true).setValue(STRIPE, Stripe.NONE));
	}

	@Override
	protected MapCodec<? extends StationFloorBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TOP, NORTH, EAST, SOUTH, WEST, STRIPE);
	}

	/** El estado que le toca según lo que tiene alrededor. */
	private static BlockState shaped(LevelReader level, BlockPos pos, BlockState state) {
		state = state.setValue(TOP, !(level.getBlockState(pos.above()).getBlock() instanceof StationFloorBlock));
		Stripe stripe = Stripe.NONE;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			boolean exposed = !(level.getBlockState(pos.relative(side)).getBlock() instanceof StationFloorBlock);
			state = state.setValue(switch (side) {
				case NORTH -> NORTH;
				case EAST -> EAST;
				case SOUTH -> SOUTH;
				default -> WEST;
			}, exposed);
			if (exposed && stripe == Stripe.NONE && railTowards(level, pos, side)) {
				stripe = Stripe.valueOf(side.name());
			}
		}
		return state.setValue(STRIPE, stripe);
	}

	private static boolean railTowards(LevelReader level, BlockPos pos, Direction side) {
		for (int away = 1; away <= 3; away++) {
			BlockPos at = pos.relative(side, away);
			if (BaseRailBlock.isRail(level.getBlockState(at)) || BaseRailBlock.isRail(level.getBlockState(at.below()))) {
				return true;
			}
		}
		return false;
	}

	/** Se ha puesto o quitado una vía ahí: el suelo de al lado repinta su franja. */
	public static void railChanged(Level level, BlockPos rail) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			for (int away = 1; away <= 3; away++) {
				for (int up = 0; up <= 1; up++) {
					BlockPos pos = rail.relative(side, away).above(up);
					if (!level.isLoaded(pos)) {
						continue;
					}
					BlockState state = level.getBlockState(pos);
					if (state.getBlock() instanceof StationFloorBlock) {
						level.setBlock(pos, shaped(level, pos, state), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return shaped(context.getLevel(), context.getClickedPos(), defaultBlockState());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return shaped(level, pos, state);
	}
}
