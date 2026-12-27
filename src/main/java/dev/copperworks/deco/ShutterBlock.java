package dev.copperworks.deco;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Persiana de nave: todos los trozos pegados forman una sola. Se abre con clic o redstone, enrollándose de abajo
 * arriba media altura cada vez.
 */
public class ShutterBlock extends Block {
	public static final MapCodec<ShutterBlock> CODEC = simpleCodec(ShutterBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/** 0 bajada, 1 a medias, 2 recogida. */
	public static final IntegerProperty LIFT = IntegerProperty.create("lift", 0, 2);
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	public static final BooleanProperty LEFT = BooleanProperty.create("left");
	public static final BooleanProperty RIGHT = BooleanProperty.create("right");
	private static final int MAX_SIZE = 96;
	private static final int STEP_TICKS = 2;

	public ShutterBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(POWERED, false)
				.setValue(LIFT, 0).setValue(TOP, true).setValue(LEFT, true).setValue(RIGHT, true));
	}

	@Override
	protected MapCodec<ShutterBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, OPEN, POWERED, LIFT, TOP, LEFT, RIGHT);
	}

	private boolean same(BlockState state, BlockState other) {
		return other.is(this) && other.getValue(FACING) == state.getValue(FACING);
	}

	/** Remate arriba y guías solo en los bordes de la persiana entera. */
	private BlockState edges(BlockState state, LevelReader level, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		return state.setValue(TOP, !same(state, level.getBlockState(pos.above())))
				.setValue(LEFT, !same(state, level.getBlockState(pos.relative(facing.getClockWise()))))
				.setValue(RIGHT, !same(state, level.getBlockState(pos.relative(facing.getCounterClockWise()))));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
		// Si se pega a una persiana que ya hay, toma su orientación y su estado.
		for (Direction side : Direction.values()) {
			BlockState other = context.getLevel().getBlockState(context.getClickedPos().relative(side));
			if (other.is(this) && (side.getAxis().isVertical() || side.getAxis() != other.getValue(FACING).getAxis())) {
				state = state.setValue(FACING, other.getValue(FACING)).setValue(OPEN, other.getValue(OPEN))
						.setValue(LIFT, other.getValue(OPEN) ? 2 : 0);
				break;
			}
		}
		return edges(state, context.getLevel(), context.getClickedPos());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return edges(state, level, pos);
	}

	private Set<BlockPos> group(Level level, BlockPos start, BlockState state) {
		Direction side = state.getValue(FACING).getClockWise();
		Set<BlockPos> found = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		found.add(start);
		queue.add(start);
		while (!queue.isEmpty() && found.size() < MAX_SIZE) {
			BlockPos pos = queue.poll();
			for (BlockPos next : new BlockPos[] { pos.above(), pos.below(), pos.relative(side), pos.relative(side.getOpposite()) }) {
				if (same(state, level.getBlockState(next)) && found.add(next)) {
					queue.add(next);
				}
			}
		}
		return found;
	}

	private void set(Level level, BlockPos start, BlockState state, boolean open) {
		Set<BlockPos> group = group(level, start, state);
		int low = group.stream().mapToInt(BlockPos::getY).min().orElse(start.getY());
		int high = group.stream().mapToInt(BlockPos::getY).max().orElse(start.getY());
		boolean changed = false;
		for (BlockPos pos : group) {
			BlockState here = level.getBlockState(pos);
			if (here.getValue(OPEN) != open) {
				level.setBlock(pos, here.setValue(OPEN, open), Block.UPDATE_CLIENTS);
				changed = true;
				level.scheduleTick(pos, this, 1 + (open ? pos.getY() - low : high - pos.getY()) * STEP_TICKS * 2);
			}
		}
		if (changed) {
			level.playSound(null, start, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.6f);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			set(level, pos, state, !state.getValue(OPEN));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
		boolean powered = level.hasNeighborSignal(pos);
		if (!level.isClientSide() && state.getValue(POWERED) != powered) {
			BlockState now = state.setValue(POWERED, powered);
			level.setBlock(pos, now, Block.UPDATE_CLIENTS);
			set(level, pos, now, powered);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int target = state.getValue(OPEN) ? 2 : 0;
		int lift = state.getValue(LIFT);
		if (lift != target) {
			lift += Integer.signum(target - lift);
			level.setBlock(pos, state.setValue(LIFT, lift), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.5f, 0.8f);
			if (lift != target) {
				level.scheduleTick(pos, this, STEP_TICKS);
			}
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(LIFT)) {
			case 0 -> DecoShapes.facing(facing, 0, 0, 6, 16, 16, 10);
			case 1 -> DecoShapes.facing(facing, 0, 8, 6, 16, 16, 10);
			default -> {
				VoxelShape shape = state.getValue(TOP) ? DecoShapes.facing(facing, 0, 10, 5, 16, 16, 11) : Shapes.empty();
				if (state.getValue(LEFT)) {
					shape = Shapes.or(shape, DecoShapes.facing(facing, 14, 0, 6, 16, 16, 10));
				}
				if (state.getValue(RIGHT)) {
					shape = Shapes.or(shape, DecoShapes.facing(facing, 0, 0, 6, 2, 16, 10));
				}
				// Sin nada que dibujar en el centro de una persiana ancha: se deja una tira para poder romperla.
				yield shape.isEmpty() ? DecoShapes.facing(facing, 0, 15, 6, 16, 16, 10) : shape;
			}
		};
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(LIFT) == 2 ? Shapes.empty() : getShape(state, level, pos, context);
	}
}
