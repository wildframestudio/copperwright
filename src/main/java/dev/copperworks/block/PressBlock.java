package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Prensa de cobre: convierte lingotes en placas. Recibe giro por los lados y por detrás (el frente queda libre).
 * Clic derecho con un lingote para meterlo, con la mano vacía para sacarlo; las tolvas también la alimentan.
 */
public class PressBlock extends BaseEntityBlock implements KineticBlock {
	public static final MapCodec<PressBlock> CODEC = simpleCodec(PressBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final BooleanProperty WORKING = BooleanProperty.create("working");

	public PressBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(WORKING, false)
				.setValue(HALF, DoubleBlockHalf.LOWER).setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Level level = context.getLevel();
		if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
			return null;
		}
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
	}

	/** La mitad de arriba y la de abajo se sostienen la una a la otra. */
	@Override
	protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		DoubleBlockHalf half = state.getValue(HALF);
		if (direction.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP)) {
			boolean ok = neighborState.is(this) && neighborState.getValue(HALF) != half;
			return ok ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	/** Si se rompe la mitad de arriba, la de abajo se rompe con el objeto (una sola vez). */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockPos lower = pos.below();
			if (level.getBlockState(lower).is(this)) {
				level.destroyBlock(lower, !player.isCreative(), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Posición de la mitad de abajo (donde está la lógica), sea cual sea la mitad que se mire. */
	public static BlockPos lowerOf(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof PressBlock ? lowerPos(state, pos) : pos;
	}

	private static BlockPos lowerPos(BlockState state, BlockPos pos) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
	}

	/** Copia la oxidación y la cera de la mitad de abajo a la de arriba. */
	public static void syncUpper(Level level, BlockPos lowerPos) {
		BlockState lower = level.getBlockState(lowerPos);
		BlockState upper = level.getBlockState(lowerPos.above());
		if (lower.getBlock() instanceof PressBlock && upper.getBlock() instanceof PressBlock) {
			level.setBlock(lowerPos.above(), upper.setValue(Oxidation.STAGE, lower.getValue(Oxidation.STAGE))
					.setValue(Oxidation.WAXED, lower.getValue(Oxidation.WAXED)), Block.UPDATE_ALL);
		}
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected MapCodec<? extends PressBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER, WORKING, HALF, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER && side == state.getValue(FACING).getOpposite();
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER && Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
		syncUpper(level, pos);
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER ? null : new PressBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			return null;
		}
		return createTickerHelper(type, ModBlockEntities.PRESS,
				level.isClientSide() ? PressBlockEntity::clientTick : PressBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		pos = lowerPos(state, pos);
		state = level.getBlockState(pos);
		InteractionResult ox = Oxidation.use(stack, state, level, pos, player, hand);
		if (ox != InteractionResult.TRY_WITH_EMPTY_HAND) {
			if (!level.isClientSide()) {
				syncUpper(level, pos);
			}
			return ox;
		}
		if (!(level.getBlockEntity(pos) instanceof PressBlockEntity press)) {
			return InteractionResult.PASS;
		}
		if (!PressBlockEntity.hasRecipe(stack)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide()) {
			int inserted = press.insert(stack);
			if (inserted > 0 && !player.hasInfiniteMaterials()) {
				stack.shrink(inserted);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		pos = lowerPos(state, pos);
		if (!(level.getBlockEntity(pos) instanceof PressBlockEntity press)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			ItemStack taken = press.takeAll();
			if (!taken.isEmpty()) {
				if (!player.addItem(taken)) {
					player.drop(taken, false);
				}
			} else {
				int rpm = Kinetics.rpm(press);
				player.sendOverlayMessage(rpm > 0 ? Component.translatable("message.copperworks.crusher_power", rpm)
						: Component.translatable("message.copperworks.no_spin"));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 8f;
	}
}
