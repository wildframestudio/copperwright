package dev.copperworks.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.station.StationShapes;
import dev.copperworks.item.WrenchItem;
import dev.copperworks.train.RailBend;
import dev.copperworks.train.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La aguja: un cruce en T con una recta y un ramal hacia {@code facing}. En automático cada tren la pone como le
 * conviene para llegar a su estación; con la llave se puede fijar, y con redstone se queda en el desvío.
 */
public class CopperSwitchRailBlock extends BaseRailBlock {
	/** Cómo está fijada: sola, recta, o desviada hacia un extremo u otro de la recta. */
	public enum Mode implements StringRepresentable {
		AUTO, STRAIGHT, A, B;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final MapCodec<CopperSwitchRailBlock> CODEC = simpleCodec(CopperSwitchRailBlock::new);
	public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE;
	/** El lado al que sale el ramal. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public CopperSwitchRailBlock(Properties properties) {
		super(false, properties);
		registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(FACING, Direction.EAST)
				.setValue(MODE, Mode.AUTO).setValue(POWERED, false).setValue(WATERLOGGED, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<CopperSwitchRailBlock> codec() {
		return CODEC;
	}

	@Override
	public Property<RailShape> getShapeProperty() {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SHAPE, FACING, MODE, POWERED, WATERLOGGED, Oxidation.STAGE, Oxidation.WAXED);
	}

	/** Los dos extremos de la recta y el ramal. */
	private static Direction endA(BlockState state) {
		return state.getValue(FACING).getCounterClockWise();
	}

	private static Direction endB(BlockState state) {
		return state.getValue(FACING).getClockWise();
	}

	public static List<Direction> sides(BlockState state) {
		return List.of(endA(state), endB(state), state.getValue(FACING));
	}

	/** ¿Puede elegir el tren por dónde sale? */
	public static boolean free(BlockState state) {
		return state.getValue(MODE) == Mode.AUTO && !state.getValue(POWERED);
	}

	/** La forma de raíl que une esos dos lados. */
	private static RailShape joining(Direction one, Direction two) {
		for (RailShape shape : RailShape.values()) {
			if (Track.up(shape) == null) {
				Direction[] exits = Track.exits(shape);
				if (exits[0] == one && exits[1] == two || exits[0] == two && exits[1] == one) {
					return shape;
				}
			}
		}
		return RailShape.NORTH_SOUTH;
	}

	private static RailShape straight(BlockState state) {
		return joining(endA(state), endB(state));
	}

	/** La forma que le toca según cómo esté fijada; en automático vale la que tenga, si es una de las suyas. */
	private static RailShape settled(BlockState state) {
		Direction branch = state.getValue(FACING);
		RailShape toA = joining(endA(state), branch);
		RailShape toB = joining(endB(state), branch);
		Mode mode = state.getValue(MODE);
		if (state.getValue(POWERED)) {
			return mode == Mode.B ? toB : toA;
		}
		return switch (mode) {
			case STRAIGHT -> straight(state);
			case A -> toA;
			case B -> toB;
			case AUTO -> {
				RailShape now = state.getValue(SHAPE);
				yield now == toA || now == toB ? now : straight(state);
			}
		};
	}

	/** Por dónde sale lo que entra por ese lado cuando nadie elige. */
	public static Direction through(BlockState state, Direction from) {
		Direction[] exits = Track.exits(state.getValue(SHAPE));
		if (exits[0] == from) {
			return exits[1];
		}
		if (exits[1] == from) {
			return exits[0];
		}
		// Entra por el lado que no está puesto: desde el ramal va al primer extremo; desde un extremo, sigue recto.
		return from == state.getValue(FACING) ? endA(state) : from.getOpposite();
	}

	/** El tren la pone para pasar de un lado a otro (si no está fijada). */
	public static void set(Level level, BlockPos pos, Direction one, Direction two) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof CopperSwitchRailBlock) || !free(state)) {
			return;
		}
		RailShape shape = joining(one, two);
		if (shape != state.getValue(SHAPE)) {
			level.setBlock(pos, state.setValue(SHAPE, shape), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7f, 0.8f);
		}
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context);
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Direction look = context.getHorizontalDirection();
		// El ramal, hacia donde haya vía a un lado; si no, hacia la derecha de quien la pone.
		List<Direction> rails = new ArrayList<>();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (BaseRailBlock.isRail(level.getBlockState(pos.relative(side))) || pointsBack(level, pos, side)) {
				rails.add(side);
			}
		}
		Direction branch = look.getClockWise();
		if (rails.size() == 3) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (!rails.contains(side)) {
					branch = side.getOpposite();
				}
			}
		} else if (rails.contains(look.getCounterClockWise()) && !rails.contains(look.getClockWise())) {
			branch = look.getCounterClockWise();
		} else if (rails.contains(look.getCounterClockWise()) && rails.contains(look.getClockWise())) {
			// Puesta mirando de lado a una vía: la vía sigue recta y el ramal sale hacia quien la pone.
			branch = look.getOpposite();
		}
		state = state.setValue(FACING, branch).setValue(POWERED, level.hasNeighborSignal(pos));
		return state.setValue(SHAPE, settled(state.setValue(SHAPE, straight(state))));
	}

	/** ¿Hay a dos bloques por ese lado, dejando un hueco, una vía que venga hacia aquí? */
	private static boolean pointsBack(Level level, BlockPos pos, Direction side) {
		BlockState far = level.getBlockState(pos.relative(side, 2));
		if (!level.getBlockState(pos.relative(side)).canBeReplaced() || !(far.getBlock() instanceof BaseRailBlock rail)
				|| far.getBlock() instanceof CopperSwitchRailBlock) {
			return false;
		}
		return List.of(Track.exits(far.getValue(rail.getShapeProperty()))).contains(side.getOpposite());
	}

	/** La vía que se pone junto a una salida de una aguja, pegada o dejando un hueco, se orienta hacia ella. */
	static void join(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof CopperRailBlock)) {
			return;
		}
		List<Direction> links = new ArrayList<>();
		boolean beside = false;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockState other = level.getBlockState(pos.relative(side));
			if (other.canBeReplaced() && level.getBlockState(pos.relative(side, 2)).getBlock() instanceof CopperSwitchRailBlock) {
				other = level.getBlockState(pos.relative(side, 2));
			}
			if (other.getBlock() instanceof CopperSwitchRailBlock && sides(other).contains(side.getOpposite())) {
				links.addFirst(side);
				beside = true;
			} else if (other.getBlock() instanceof BaseRailBlock rail && !(other.getBlock() instanceof CopperSwitchRailBlock)) {
				for (Direction exit : Track.exits(other.getValue(rail.getShapeProperty()))) {
					if (exit == side.getOpposite()) {
						links.add(side);
					}
				}
			}
		}
		if (!beside || Track.up(state.getValue(CopperRailBlock.SHAPE)) != null) {
			return;
		}
		Direction first = links.getFirst();
		// De frente si puede; si no, con la primera vía que le llegue por un lado.
		Direction second = links.contains(first.getOpposite()) || links.size() == 1 ? first.getOpposite() : links.get(1);
		RailShape shape = joining(first, second);
		if (shape != state.getValue(CopperRailBlock.SHAPE)) {
			level.setBlock(pos, state.setValue(CopperRailBlock.SHAPE, shape).setValue(CopperRailBlock.BEND, RailBend.NONE), Block.UPDATE_ALL);
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		check(level, pos);
		if (!level.isClientSide() && !oldState.is(this)) {
			for (Direction side : sides(state)) {
				join(level, pos.relative(side));
				join(level, pos.relative(side, 2));
			}
		}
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

	/** Las vías de al lado no pueden sacarla de sus tres salidas, y la redstone la desvía. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		BlockState next = state.setValue(POWERED, level.hasNeighborSignal(pos));
		next = next.setValue(SHAPE, settled(next));
		if (next != state) {
			level.setBlock(pos, next, Block.UPDATE_ALL);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof WrenchItem)) {
			return Oxidation.use(stack, state, level, pos, player, hand);
		}
		if (!level.isClientSide()) {
			Component message;
			if (player.isShiftKeyDown()) {
				BlockState turned = state.setValue(FACING, state.getValue(FACING).getClockWise());
				turned = turned.setValue(SHAPE, settled(turned));
				level.setBlock(pos, turned, Block.UPDATE_ALL);
				message = Component.translatable("message.copperworks.switch.turned", compass(turned.getValue(FACING)));
			} else {
				Mode mode = Mode.values()[(state.getValue(MODE).ordinal() + 1) % Mode.values().length];
				BlockState next = state.setValue(MODE, mode);
				level.setBlock(pos, next.setValue(SHAPE, settled(next)), Block.UPDATE_ALL);
				message = switch (mode) {
					case AUTO -> Component.translatable("message.copperworks.switch.auto");
					case STRAIGHT -> Component.translatable("message.copperworks.switch.straight");
					case A -> Component.translatable("message.copperworks.switch.branch", compass(endA(next)));
					case B -> Component.translatable("message.copperworks.switch.branch", compass(endB(next)));
				};
			}
			player.sendOverlayMessage(message);
			level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 1f);
		}
		return InteractionResult.SUCCESS;
	}

	private static Component compass(Direction side) {
		return Component.translatable("direction.copperworks." + side.getSerializedName());
	}

	/** Las tres salidas se ven siempre, así que la hitbox es la recta más la curva. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction branch = state.getValue(FACING);
		VoxelShape line = branch.getAxis() == Direction.Axis.X ? RailShapes.FLAT : StationShapes.facing(RailShapes.FLAT, Direction.EAST);
		return Shapes.or(line, StationShapes.facing(RailShapes.CURVE_TIGHT, branch), StationShapes.facing(RailShapes.CURVE_TIGHT, branch.getCounterClockWise()));
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		BlockState next = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
		return next.setValue(SHAPE, rotate(state.getValue(SHAPE), rotation));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		BlockState next = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
		Mode mode = state.getValue(MODE);
		next = next.setValue(MODE, mode == Mode.A ? Mode.B : mode == Mode.B ? Mode.A : mode);
		return next.setValue(SHAPE, mirror(state.getValue(SHAPE), mirror));
	}
}
