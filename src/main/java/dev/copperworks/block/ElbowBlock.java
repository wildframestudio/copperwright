package dev.copperworks.block;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Codo/unión de cobre: parte de dos puntas (un codo) y saca otra por cada eje o codo que se le ponga al lado.
 * Con la llave inglesa, clic derecho en una cara pone o quita la punta de ese lado.
 */
public class ElbowBlock extends BaseEntityBlock implements KineticBlock, net.minecraft.world.level.block.SimpleWaterloggedBlock {
	public static final MapCodec<ElbowBlock> CODEC = simpleCodec(ElbowBlock::new);
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
	public static final BooleanProperty UP = BlockStateProperties.UP;
	public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
	public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
	public static final BooleanProperty WEST = BlockStateProperties.WEST;
	public static final BooleanProperty EAST = BlockStateProperties.EAST;
	public static final net.minecraft.world.level.block.state.properties.BooleanProperty WATERLOGGED = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
	private static final VoxelShape SHAPE_BOX = Block.box(4, 4, 4, 12, 12, 12);
	/** Cada brazo, indexado por Direction.ordinal(): DOWN, UP, NORTH, SOUTH, WEST, EAST. */
	private static final VoxelShape[] ARMS = {
			Block.box(5, 0, 5, 11, 4, 11), Block.box(5, 12, 5, 11, 16, 11),
			Block.box(5, 5, 0, 11, 11, 4), Block.box(5, 5, 12, 11, 11, 16),
			Block.box(0, 5, 5, 4, 11, 11), Block.box(12, 5, 5, 16, 11, 11) };

	public ElbowBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(DOWN, true).setValue(NORTH, true).setValue(POWER, 0)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false).setValue(WATERLOGGED, false));
	}

	@Override
	protected MapCodec<? extends ElbowBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(DOWN, UP, NORTH, SOUTH, WEST, EAST, WATERLOGGED, POWER, Oxidation.STAGE, Oxidation.WAXED);
	}

	public static BooleanProperty prop(Direction dir) {
		return switch (dir) {
			case DOWN -> DOWN;
			case UP -> UP;
			case NORTH -> NORTH;
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			case EAST -> EAST;
		};
	}

	/** La punta a la que apuntas: el eje con más distancia al centro (fuera del núcleo 4..12) o, sobre el núcleo, la cara tocada. */
	public static Direction aimedSide(BlockPos pos, net.minecraft.world.phys.BlockHitResult hit) {
		net.minecraft.world.phys.Vec3 local = hit.getLocation().subtract(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).scale(16);
		double[] c = { local.x, local.y, local.z };
		int best = 0;
		for (int i = 1; i < 3; i++) {
			if (Math.abs(c[i]) > Math.abs(c[best])) {
				best = i;
			}
		}
		if (Math.abs(c[best]) <= 4.05) {
			return hit.getDirection();
		}
		Direction.Axis axis = Direction.Axis.values()[best];
		return Direction.fromAxisAndDirection(axis, c[best] > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
	}

	public static boolean hasArm(BlockState state, Direction dir) {
		return state.getValue(prop(dir));
	}

	private static boolean pointsTowards(net.minecraft.world.level.LevelReader level, BlockPos pos, Direction side) {
		BlockState neighbor = level.getBlockState(pos.relative(side));
		return neighbor.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(neighbor, side.getOpposite());
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Direction clicked = context.getClickedFace().getOpposite();
		// Una punta por cada vecino que apunta hacia aquí.
		List<Direction> arms = new ArrayList<>();
		for (Direction side : Direction.values()) {
			if (pointsTowards(level, pos, side)) {
				arms.add(side);
			}
		}
		// Si hay menos de dos, se completa como un codo: una punta a la cara tocada y otra hacia donde miras.
		if (arms.size() < 2) {
			Direction first = arms.isEmpty() ? clicked : arms.get(0);
			if (arms.isEmpty()) {
				arms.add(first);
			}
			Direction look = context.getHorizontalDirection();
			Direction second;
			if (first.getAxis().isVertical()) {
				second = look;
			} else {
				float pitch = context.getPlayer() != null ? context.getPlayer().getXRot() : 0f;
				if (pitch > 60f) {
					second = Direction.DOWN;
				} else if (pitch < -60f) {
					second = Direction.UP;
				} else {
					second = look.getAxis() != first.getAxis() ? look : look.getClockWise();
				}
			}
			arms.add(second);
		}
		BlockState state = defaultBlockState().setValue(WATERLOGGED, level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER));
		for (Direction side : Direction.values()) {
			state = state.setValue(prop(side), arms.contains(side));
		}
		return state;
	}

	@Override
	protected net.minecraft.world.level.material.FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? net.minecraft.world.level.material.Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, net.minecraft.world.level.material.Fluids.WATER, net.minecraft.world.level.material.Fluids.WATER.getTickDelay(level));
		}
		// Si al lado se coloca un eje o un codo apuntando hacia aquí, sale una punta hacia él.
		boolean pointing = neighborState.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(neighborState, direction.getOpposite());
		ElbowBlockEntity be = level.getBlockEntity(pos) instanceof ElbowBlockEntity e ? e : null;
		if (!pointing) {
			// El vecino ya no apunta aquí: la punta quitada a mano vuelve a ser automática.
			if (be != null && be.isOff(direction)) {
				be.setOff(direction, false);
			}
		} else if (!hasArm(state, direction) && (be == null || !be.isOff(direction))) {
			state = state.setValue(prop(direction), true);
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = SHAPE_BOX;
		for (Direction dir : Direction.values()) {
			if (hasArm(state, dir)) {
				shape = net.minecraft.world.phys.shapes.Shapes.or(shape, ARMS[dir.ordinal()]);
			}
		}
		return shape;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return hasArm(state, side);
	}

	@Override
	protected InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
			net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hit) {
		if (stack.is(dev.copperworks.registry.ModItems.COPPER_WRENCH)) {
			// Con la llave inglesa, clic en una cara pone o quita la punta de ese lado.
			Direction side = aimedSide(pos, hit);
			boolean add = !hasArm(state, side);
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ElbowBlockEntity be) {
				be.setOff(side, !add);
			}
			level.setBlock(pos, state.setValue(prop(side), add), Block.UPDATE_ALL);
			player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(add ? "message.copperworks.elbow_on" : "message.copperworks.elbow_off",
					net.minecraft.network.chat.Component.translatable("direction.copperworks." + side.getName())));
			level.playSound(null, pos, net.minecraft.sounds.SoundEvents.COPPER_HIT, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.2f);
			return InteractionResult.SUCCESS;
		}
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	// --- oxidación ---

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	// --- potencia: como el eje ---

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		scheduleCheck(level, pos);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation,
			boolean movedByPiston) {
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		scheduleCheck(level, pos);
	}

	private void scheduleCheck(Level level, BlockPos pos) {
		if (!level.isClientSide() && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 2);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int power = KineticNetwork.tickSync(level, pos);
				if (power > 0) {
			level.scheduleTick(pos, this, KineticNetwork.recheck(level));
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ElbowBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return null;
	}
}
