package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Manivela: da potencia baja mientras alguien mantiene el clic derecho, gastando algo de hambre. Solo se pone en una
 * entrada de eje, en cualquier cara. {@code FACING} es hacia dónde queda el mango; el eje entra por la cara contraria.
 */
public class CrankBlock extends OxidizingBlock implements EntityBlock, KineticBlock {
	public static final int RPM = 16, CAPACITY = 256;
	public static final MapCodec<CrankBlock> CODEC = simpleCodec(CrankBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final BooleanProperty TURNING = BooleanProperty.create("turning");

	private static final VoxelShape UP_SHAPE = Block.box(1.5, 0, 1.5, 14.5, 11, 14.5);
	private static final VoxelShape DOWN_SHAPE = Block.box(1.5, 5, 1.5, 14.5, 16, 14.5);
	private static final VoxelShape NORTH_SHAPE = Block.box(1.5, 1.5, 5, 14.5, 14.5, 16);
	private static final VoxelShape SOUTH_SHAPE = Block.box(1.5, 1.5, 0, 14.5, 14.5, 11);
	private static final VoxelShape WEST_SHAPE = Block.box(5, 1.5, 1.5, 16, 14.5, 14.5);
	private static final VoxelShape EAST_SHAPE = Block.box(0, 1.5, 1.5, 11, 14.5, 14.5);

	public CrankBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH).setValue(TURNING, false));
	}

	@Override
	protected MapCodec<? extends CrankBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, TURNING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case UP -> UP_SHAPE;
			case DOWN -> DOWN_SHAPE;
			case SOUTH -> SOUTH_SHAPE;
			case WEST -> WEST_SHAPE;
			case EAST -> EAST_SHAPE;
			case NORTH -> NORTH_SHAPE;
		};
	}

	/**
	 * Con la manivela en la mano, un clic en la entrada de eje de una máquina la monta ahí, sin tener que agacharse
	 * (si no, la máquina se quedaría con el clic).
	 */
	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			BlockState state = level.getBlockState(hit.getBlockPos());
			if (player.isSpectator() || !stack.is(ModBlocks.COPPER_CRANK.asItem()) || !isEntry(state, hit.getDirection())) {
				return InteractionResult.PASS;
			}
			return stack.useOn(new UseOnContext(player, hand, hit));
		});
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	/** ¿Entra un eje por esa cara del bloque? El codo admite puntas por todas. */
	private static boolean isEntry(BlockState state, Direction face) {
		return state.getBlock() instanceof ElbowBlock
				|| state.getBlock() instanceof KineticBlock kinetic && !(state.getBlock() instanceof CrankBlock) && kinetic.connectsTo(state, face);
	}

	/** Solo se sostiene en una entrada de eje. */
	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		return isEntry(level.getBlockState(pos.relative(facing.getOpposite())), facing);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		return direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.hasInfiniteMaterials() && player.getFoodData().getFoodLevel() <= 0) {
			// Sin fuerzas no se puede.
			return InteractionResult.CONSUME;
		}
		if (level.getBlockEntity(pos) instanceof CrankBlockEntity crank) {
			if (level.isClientSide()) {
				crank.tap();
			} else {
				crank.turn(player);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
	}

	@Override
	public int sourceRpm(Level level, BlockPos pos, BlockState state) {
		return state.getValue(TURNING) ? RPM : 0;
	}

	@Override
	public int sourceCapacity(Level level, BlockPos pos, BlockState state) {
		return CAPACITY;
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CrankBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type != ModBlockEntities.CRANK) {
			return null;
		}
		BlockEntityTicker<CrankBlockEntity> ticker = level.isClientSide() ? CrankBlockEntity::clientTick : CrankBlockEntity::serverTick;
		return (BlockEntityTicker<T>) (BlockEntityTicker<?>) ticker;
	}
}
