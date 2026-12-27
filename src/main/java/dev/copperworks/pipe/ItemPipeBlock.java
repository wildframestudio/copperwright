package dev.copperworks.pipe;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.ConveyorBlock;
import dev.copperworks.block.Oxidation;
import dev.copperworks.quarry.QuarryBlock;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tubería de objetos, de cristal: se une sola a otras tuberías, a cofres y máquinas. Por debajo tiene boca de salida
 * si hay una cinta, o si es el final de una bajada.
 */
public class ItemPipeBlock extends BaseEntityBlock {
	public static final MapCodec<ItemPipeBlock> CODEC = simpleCodec(ItemPipeBlock::new);

	/** Qué hay a un lado: nada, otra tubería o una máquina o cofre. */
	public enum Link implements StringRepresentable {
		NONE("none"), PIPE("pipe"), PLUG("plug");

		private final String name;

		Link(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	/** Por debajo, además, puede ser una boca de salida. */
	public enum Bottom implements StringRepresentable {
		NONE("none"), PIPE("pipe"), PLUG("plug"), OUTLET("outlet");

		private final String name;

		Bottom(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final EnumProperty<Link> NORTH = EnumProperty.create("north", Link.class);
	public static final EnumProperty<Link> EAST = EnumProperty.create("east", Link.class);
	public static final EnumProperty<Link> SOUTH = EnumProperty.create("south", Link.class);
	public static final EnumProperty<Link> WEST = EnumProperty.create("west", Link.class);
	public static final EnumProperty<Link> UP = EnumProperty.create("up", Link.class);
	public static final EnumProperty<Bottom> DOWN = EnumProperty.create("down", Bottom.class);
	private static final Map<Direction, EnumProperty<Link>> SIDES = new EnumMap<>(Map.of(Direction.NORTH, NORTH, Direction.EAST, EAST,
			Direction.SOUTH, SOUTH, Direction.WEST, WEST, Direction.UP, UP));

	private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
	private final Map<BlockState, VoxelShape> shapes = new java.util.HashMap<>();

	public ItemPipeBlock(Properties properties) {
		super(properties);
		BlockState state = stateDefinition.any().setValue(DOWN, Bottom.NONE).setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false);
		for (EnumProperty<Link> side : SIDES.values()) {
			state = state.setValue(side, Link.NONE);
		}
		registerDefaultState(state);
	}

	@Override
	protected MapCodec<? extends ItemPipeBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	/** Si por ese lado hay algo en lo que meter o de lo que recibir objetos. */
	private static boolean plugs(LevelReader level, BlockPos pos, Direction side) {
		BlockState neighbor = level.getBlockState(pos.relative(side));
		if (neighbor.getBlock() instanceof QuarryBlock) {
			// La cantera saca las cosas por debajo: solo se le une una tubería desde ahí.
			return side == Direction.UP;
		}
		return neighbor.getBlock() instanceof WorldlyContainerHolder || level.getBlockEntity(pos.relative(side)) instanceof Container;
	}

	/** Si una tubería pegada a la cara {@code side} del bloque en {@code pos} se uniría a él. */
	public static boolean accepts(LevelReader level, BlockPos pos, Direction side) {
		if (side == Direction.UP && level.getBlockState(pos).getBlock() instanceof ConveyorBlock) {
			return true;
		}
		return plugs(level, pos.relative(side), side.getOpposite());
	}

	private static Link link(LevelReader level, BlockPos pos, Direction side) {
		if (level.getBlockState(pos.relative(side)).getBlock() instanceof ItemPipeBlock) {
			return Link.PIPE;
		}
		return plugs(level, pos, side) ? Link.PLUG : Link.NONE;
	}

	/** El estado con las uniones que le tocan según lo que tiene alrededor. */
	private static BlockState connected(LevelReader level, BlockPos pos, BlockState state) {
		boolean sideways = false;
		for (Map.Entry<Direction, EnumProperty<Link>> side : SIDES.entrySet()) {
			Link link = link(level, pos, side.getKey());
			state = state.setValue(side.getValue(), link);
			sideways |= side.getKey() != Direction.UP && link != Link.NONE;
		}
		BlockPos below = pos.below();
		BlockState under = level.getBlockState(below);
		Bottom bottom;
		if (under.getBlock() instanceof ItemPipeBlock) {
			bottom = Bottom.PIPE;
		} else if (under.getBlock() instanceof ConveyorBlock) {
			bottom = Bottom.OUTLET;
		} else if (plugs(level, pos, Direction.DOWN)) {
			bottom = Bottom.PLUG;
		} else if (!sideways && state.getValue(UP) != Link.NONE && under.getCollisionShape(level, below).isEmpty()) {
			// El final de una bajada, con hueco debajo.
			bottom = Bottom.OUTLET;
		} else {
			bottom = Bottom.NONE;
		}
		return state.setValue(DOWN, bottom);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return connected(context.getLevel(), context.getClickedPos(), defaultBlockState());
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return connected(level, pos, state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.computeIfAbsent(state, ItemPipeBlock::shape);
	}

	private static VoxelShape shape(BlockState state) {
		VoxelShape shape = CORE;
		for (Direction side : Direction.values()) {
			boolean joined = side == Direction.DOWN ? state.getValue(DOWN) != Bottom.NONE : state.getValue(SIDES.get(side)) != Link.NONE;
			if (joined) {
				shape = Shapes.or(shape, Shapes.box(
						side == Direction.WEST ? 0 : 4 / 16.0, side == Direction.DOWN ? 0 : 4 / 16.0, side == Direction.NORTH ? 0 : 4 / 16.0,
						side == Direction.EAST ? 1 : 12 / 16.0, side == Direction.UP ? 1 : 12 / 16.0, side == Direction.SOUTH ? 1 : 12 / 16.0));
			}
		}
		return shape;
	}

	/** Por dentro se ve a través: no corta la luz. */
	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1f;
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ItemPipeBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, ModBlockEntities.ITEM_PIPE,
				level.isClientSide() ? ItemPipeBlockEntity::clientTick : ItemPipeBlockEntity::serverTick);
	}
}
