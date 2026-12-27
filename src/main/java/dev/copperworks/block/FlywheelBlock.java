package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.InertiaStore;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Volante de inercia: una rueda de 3×3 y un bloque de grosor, con el eje en el centro. El centro es el que cuenta (guarda
 * la fuerza, se conecta, se oxida y suelta el objeto); las otras ocho partes solo ocupan sitio.
 */
public class FlywheelBlock extends OxidizingBlock implements EntityBlock, KineticBlock, InertiaStore {
	public static final MapCodec<FlywheelBlock> CODEC = simpleCodec(FlywheelBlock::new);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	/** (alto + 1) * 3 + (lado + 1): el 4 es el centro. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, 3);
	public static final int CENTER = 4;

	public FlywheelBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(PART, CENTER).setValue(POWER, 0)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(AXIS, PART, POWER);
	}

	// ------------------------------------------------------------ geometría del 3×3

	/** Hacia dónde crece la rueda a lo ancho. */
	private static Direction side(Direction.Axis axis) {
		return axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
	}

	private static int across(int part) {
		return part % 3 - 1;
	}

	private static int up(int part) {
		return part / 3 - 1;
	}

	public static BlockPos partPos(BlockPos center, Direction.Axis axis, int part) {
		return center.relative(side(axis), across(part)).above(up(part));
	}

	/** El centro a partir de cualquier parte. */
	public static BlockPos centerOf(BlockState state, BlockPos pos) {
		int part = state.getValue(PART);
		return pos.relative(side(state.getValue(AXIS)), -across(part)).below(up(part));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		Direction face = context.getClickedFace();
		BlockPos clicked = context.getClickedPos();
		// Sobre el suelo, la rueda se apoya en él; contra un eje, el centro queda a su altura.
		BlockPos center = face == Direction.UP ? clicked.above() : face == Direction.DOWN ? clicked.below() : clicked;
		Direction.Axis axis = face.getAxis().isHorizontal() ? face.getAxis() : context.getHorizontalDirection().getAxis();
		// Si al lado del centro ya hay un eje esperando, manda el eje.
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			BlockState neighbor = level.getBlockState(center.relative(dir));
			if (neighbor.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(neighbor, dir.getOpposite())) {
				axis = dir.getAxis();
				break;
			}
		}
		for (int part = 0; part < 9; part++) {
			BlockPos at = partPos(center, axis, part);
			if (at.getY() >= level.getMaxY() || at.getY() < level.getMinY() || !level.getBlockState(at).canBeReplaced(context)) {
				return null;
			}
		}
		// El juego coloca el bloque donde se ha hecho clic: ahí va la parte que toque, y el resto en setPlacedBy.
		int here = center.equals(clicked) ? CENTER : clicked.getY() < center.getY() ? 1 : 7;
		return defaultBlockState().setValue(AXIS, axis).setValue(PART, here);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		Direction.Axis axis = state.getValue(AXIS);
		BlockPos center = centerOf(state, pos);
		// Sin avisar a los vecinos hasta que esté entera, para que ninguna parte se crea suelta.
		for (int part = 0; part < 9; part++) {
			BlockPos at = partPos(center, axis, part);
			if (!at.equals(pos)) {
				level.setBlock(at, state.setValue(PART, part), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
		for (int part = 0; part < 9; part++) {
			level.updateNeighborsAt(partPos(center, axis, part), this);
		}
	}

	/** Si falta cualquier otra parte, esta desaparece (así se rompe la rueda entera a la vez). */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		Direction.Axis axis = state.getValue(AXIS);
		BlockPos center = centerOf(state, pos);
		for (int part = 0; part < 9; part++) {
			if (part != state.getValue(PART) && partPos(center, axis, part).equals(neighborPos)
					&& !(neighborState.is(this) && neighborState.getValue(PART) == part && neighborState.getValue(AXIS) == axis)) {
				return Blocks.AIR.defaultBlockState();
			}
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	/** Romper cualquier parte da el objeto una sola vez: lo suelta el centro. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(PART) != CENTER) {
			BlockPos center = centerOf(state, pos);
			if (level.getBlockState(center).is(this)) {
				level.destroyBlock(center, !player.isCreative(), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** El hacha y el panal valen en cualquier parte: actúan sobre el centro, que es el que se ve. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		BlockPos center = centerOf(state, pos);
		BlockState main = level.getBlockState(center);
		return main.is(this) ? Oxidation.use(stack, main, level, center, player, hand) : InteractionResult.PASS;
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(PART) == CENTER && Oxidation.canAdvance(state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(PART) == CENTER ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	/** Una sola caja de selección para toda la rueda: cada parte devuelve la misma, desplazada a su sitio. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int part = state.getValue(PART);
		double a = -16 - across(part) * 16, b = 32 - across(part) * 16;
		double low = -16 - up(part) * 16, high = 32 - up(part) * 16;
		return state.getValue(AXIS) == Direction.Axis.X ? Block.box(3, low, a, 13, high, b) : Block.box(a, low, 3, b, high, 13);
	}

	/** Las esquinas solo ocupan el cuarto que toca la rueda. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int part = state.getValue(PART);
		boolean corner = across(part) != 0 && up(part) != 0;
		double a = corner && across(part) < 0 ? 5 : 0, b = corner && across(part) > 0 ? 11 : 16;
		double low = corner && up(part) < 0 ? 5 : 0, high = corner && up(part) > 0 ? 11 : 16;
		return state.getValue(AXIS) == Direction.Axis.X ? Block.box(3, low, a, 13, high, b) : Block.box(a, low, 3, b, high, 13);
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	// ------------------------------------------------------------ comparador

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
		return level.getBlockEntity(centerOf(state, pos)) instanceof FlywheelBlockEntity wheel
				? (int) Math.ceil(15 * wheel.charge() / FlywheelBlockEntity.CAPACITY) : 0;
	}

	// ------------------------------------------------------------ giro

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return state.getValue(PART) == CENTER && side.getAxis() == state.getValue(AXIS);
	}

	@Override
	public boolean hasCharge(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof FlywheelBlockEntity wheel && wheel.charge() > 0f;
	}

	@Override
	public int coastRpm(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof FlywheelBlockEntity wheel ? wheel.coastRpm() : 0;
	}

	@Override
	public int peak(BlockState state) {
		return FlywheelBlockEntity.PEAK;
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		// El óxido no le hace gastar fuerza de la red: le hace perder antes la que guarda.
		return 0f;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == CENTER ? new FlywheelBlockEntity(pos, state) : null;
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlockEntities.FLYWHEEL) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<FlywheelBlockEntity>) FlywheelBlockEntity::serverTick;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && state.getValue(PART) == CENTER && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 2);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(PART) == CENTER) {
			KineticNetwork.sync(level, pos);
		}
	}
}
