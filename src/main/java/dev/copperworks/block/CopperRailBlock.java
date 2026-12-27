package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.station.StationShapes;
import dev.copperworks.train.RailBend;
import dev.copperworks.train.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La vía de cobre: se coloca y se orienta como un raíl de Minecraft (recta, curva y cuesta), pero se ve de tres bloques
 * de ancho. Una curva con un raíl recto a cada lado se abre en una curva amplia de tres por tres.
 */
public class CopperRailBlock extends BaseRailBlock {
	public static final MapCodec<CopperRailBlock> CODEC = simpleCodec(CopperRailBlock::new);
	public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE;
	public static final EnumProperty<RailBend> BEND = EnumProperty.create("bend", RailBend.class);

	public CopperRailBlock(Properties properties) {
		super(false, properties);
		registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(BEND, RailBend.NONE).setValue(WATERLOGGED, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<CopperRailBlock> codec() {
		return CODEC;
	}

	@Override
	public Property<RailShape> getShapeProperty() {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SHAPE, BEND, WATERLOGGED, Oxidation.STAGE, Oxidation.WAXED);
	}

	/** La hitbox es la vía entera que se ve, no solo su bloque. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		RailShape shape = state.getValue(SHAPE);
		Direction up = Track.up(shape);
		if (up != null) {
			return StationShapes.facing(RailShapes.SLOPE, up);
		}
		return switch (shape) {
			case NORTH_SOUTH -> RailShapes.FLAT;
			case EAST_WEST -> StationShapes.facing(RailShapes.FLAT, Direction.EAST);
			default -> {
				VoxelShape curve = state.getValue(BEND) == RailBend.WIDE ? RailShapes.CURVE_WIDE : RailShapes.CURVE_TIGHT;
				yield StationShapes.facing(curve, switch (shape) {
					case SOUTH_EAST -> Direction.EAST;
					case SOUTH_WEST -> Direction.SOUTH;
					case NORTH_WEST -> Direction.WEST;
					default -> Direction.NORTH;
				});
			}
		};
	}

	// La curva amplia depende de cómo queden los vecinos, así que se decide un tick después de cualquier cambio.

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		dev.copperworks.block.station.StationFloorBlock.railChanged(level, pos);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(state.getBlock())) {
			dev.copperworks.block.station.StationFloorBlock.railChanged(level, pos);
		}
		check(level, pos);
		if (!level.isClientSide() && !oldState.is(state.getBlock())) {
			CopperSwitchRailBlock.join(level, pos);
		}
	}

	// El cobre de la vía se oxida como el resto: la cera lo detiene y el hacha lo limpia.

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		check(level, pos);
	}

	private void check(Level level, BlockPos pos) {
		if (!level.isClientSide() && level.getBlockState(pos).is(this) && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 1);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		RailBend bend = bend(level, pos, state);
		if (bend != state.getValue(BEND)) {
			level.setBlock(pos, state.setValue(BEND, bend), Block.UPDATE_ALL);
		}
	}

	private RailBend bend(Level level, BlockPos pos, BlockState state) {
		RailShape shape = state.getValue(SHAPE);
		if (Track.up(shape) != null) {
			return RailBend.NONE;
		}
		Direction[] exits = Track.exits(shape);
		if (exits[0].getAxis() != exits[1].getAxis()) {
			return free(level, pos, exits[0]) && free(level, pos, exits[1]) ? RailBend.WIDE : RailBend.NONE;
		}
		// Recto: ¿forma parte de la curva amplia de al lado?
		RailBend found = RailBend.NONE;
		for (Direction side : exits) {
			if (wideCurve(level, pos.relative(side), side.getOpposite())) {
				if (state.getValue(BEND).toward == side) {
					return state.getValue(BEND);
				}
				found = RailBend.toward(side);
			}
		}
		return found;
	}

	/** ¿Hay en ese lado un raíl recto y llano que la curva pueda usar? */
	private boolean free(Level level, BlockPos curve, Direction side) {
		BlockPos pos = curve.relative(side);
		BlockState state = level.getBlockState(pos);
		if (!state.is(this)) {
			return false;
		}
		RailShape straight = side.getAxis() == Direction.Axis.Z ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
		Direction other = state.getValue(BEND).toward;
		return state.getValue(SHAPE) == straight && (other == null || other == side.getOpposite() || !wideCurve(level, pos.relative(other), other.getOpposite()));
	}

	/** ¿Es una curva amplia con una salida por {@code exit}? */
	private boolean wideCurve(Level level, BlockPos pos, Direction exit) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(this) || state.getValue(BEND) != RailBend.WIDE) {
			return false;
		}
		Direction[] exits = Track.exits(state.getValue(SHAPE));
		return exits[0].getAxis() != exits[1].getAxis() && (exits[0] == exit || exits[1] == exit);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		Direction toward = state.getValue(BEND).toward;
		return state.setValue(SHAPE, rotate(state.getValue(SHAPE), rotation))
				.setValue(BEND, toward == null ? state.getValue(BEND) : RailBend.toward(rotation.rotate(toward)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		Direction toward = state.getValue(BEND).toward;
		return state.setValue(SHAPE, mirror(state.getValue(SHAPE), mirror))
				.setValue(BEND, toward == null ? state.getValue(BEND) : RailBend.toward(mirror.mirror(toward)));
	}
}
