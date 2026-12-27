package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Rueda hidráulica grande: 5×5 y un bloque de grosor, con el eje en el centro. Gira muy despacio pero con mucha fuerza si
 * por debajo le pasa una corriente. El centro es el que cuenta; las otras 24 partes solo ocupan sitio.
 */
public class LargeWheelBlock extends SourceBlock {
	public static final MapCodec<LargeWheelBlock> CODEC = simpleCodec(LargeWheelBlock::new);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	/** (alto + 2) * 5 + (lado + 2): el 12 es el centro. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 24);
	public static final int CENTER = 12, PARTS = 25, RADIUS = 2;

	public LargeWheelBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(PART, CENTER)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(AXIS, PART);
	}

	// ------------------------------------------------------------ geometría del 5×5

	/** Hacia dónde crece la rueda a lo ancho. */
	public static Direction side(Direction.Axis axis) {
		return axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
	}

	private static int across(int part) {
		return part % 5 - RADIUS;
	}

	private static int up(int part) {
		return part / 5 - RADIUS;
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
		BlockPos center = face == Direction.UP ? clicked.above(RADIUS) : face == Direction.DOWN ? clicked.below(RADIUS) : clicked;
		Direction.Axis axis = face.getAxis().isHorizontal() ? face.getAxis() : context.getHorizontalDirection().getAxis();
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			BlockState neighbor = level.getBlockState(center.relative(dir));
			if (neighbor.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(neighbor, dir.getOpposite())) {
				axis = dir.getAxis();
				break;
			}
		}
		for (int part = 0; part < PARTS; part++) {
			BlockPos at = partPos(center, axis, part);
			if (at.getY() >= level.getMaxY() || at.getY() < level.getMinY() || !level.getBlockState(at).canBeReplaced(context)) {
				return null;
			}
		}
		// El juego coloca el bloque donde se ha hecho clic: ahí va la parte que toque, y el resto en setPlacedBy.
		int here = center.equals(clicked) ? CENTER : clicked.getY() < center.getY() ? 2 : 22;
		return defaultBlockState().setValue(AXIS, axis).setValue(PART, here);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		Direction.Axis axis = state.getValue(AXIS);
		BlockPos center = centerOf(state, pos);
		// Sin avisar a los vecinos hasta que esté entera, para que ninguna parte se crea suelta.
		for (int part = 0; part < PARTS; part++) {
			BlockPos at = partPos(center, axis, part);
			if (!at.equals(pos)) {
				level.setBlock(at, state.setValue(PART, part), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
		for (int part = 0; part < PARTS; part++) {
			level.updateNeighborsAt(partPos(center, axis, part), this);
		}
	}

	/** Si falta cualquier otra parte, esta desaparece (así se rompe la rueda entera a la vez). */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		Direction.Axis axis = state.getValue(AXIS);
		BlockPos center = centerOf(state, pos);
		for (int part = 0; part < PARTS; part++) {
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
		double a = -32 - across(part) * 16, b = 48 - across(part) * 16;
		double low = -32 - up(part) * 16, high = 48 - up(part) * 16;
		return state.getValue(AXIS) == Direction.Axis.X ? Block.box(4, low, a, 12, high, b) : Block.box(a, low, 4, b, high, 12);
	}

	/** Las esquinas solo ocupan el trozo que toca la rueda. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int part = state.getValue(PART);
		boolean corner = Math.abs(across(part)) == RADIUS && Math.abs(up(part)) == RADIUS;
		double a = corner && across(part) < 0 ? 10 : 0, b = corner && across(part) > 0 ? 6 : 16;
		double low = corner && up(part) < 0 ? 10 : 0, high = corner && up(part) > 0 ? 6 : 16;
		return state.getValue(AXIS) == Direction.Axis.X ? Block.box(4, low, a, 12, high, b) : Block.box(a, low, 4, b, high, 12);
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	// ------------------------------------------------------------ giro

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return state.getValue(PART) == CENTER && side.getAxis() == state.getValue(AXIS);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == CENTER ? new LargeWheelBlockEntity(pos, state) : null;
	}
}
