package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import dev.copperworks.kinetic.KineticNetwork;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Triturador: recibe giro por cualquier cara y tritura lo que tiene dentro.
 * Clic derecho con un ítem para meterlo, clic derecho con la mano vacía para sacarlo.
 * Las tolvas también pueden meterle ítems, y si hay un cofre o tolva debajo, el resultado va ahí.
 */
public class CrusherBlock extends BaseEntityBlock implements KineticBlock {
	public static final MapCodec<CrusherBlock> CODEC = simpleCodec(CrusherBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	/** Nivel de giro que recibe: 0 parado, 1 baja, 2 media, 3 alta. */
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	/** Verdadero mientras tritura algo: los rodillos giran y brillan. */
	public static final BooleanProperty WORKING = BooleanProperty.create("working");

	public CrusherBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(WORKING, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// La máquina mira hacia ti.
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
	protected MapCodec<? extends CrusherBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER, WORKING, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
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
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CrusherBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, ModBlockEntities.CRUSHER,
				level.isClientSide() ? CrusherBlockEntity::clientTick : CrusherBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		InteractionResult ox = Oxidation.use(stack, state, level, pos, player, hand);
		if (ox != InteractionResult.TRY_WITH_EMPTY_HAND) {
			return ox;
		}
		if (!(level.getBlockEntity(pos) instanceof CrusherBlockEntity crusher)) {
			return InteractionResult.PASS;
		}
		if (!CrusherRecipes.hasRecipe(stack)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide()) {
			int inserted = crusher.insert(stack);
			if (inserted > 0 && !player.hasInfiniteMaterials()) {
				stack.shrink(inserted);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof CrusherBlockEntity crusher)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			ItemStack taken = crusher.takeAll();
			if (!taken.isEmpty()) {
				if (!player.addItem(taken)) {
					player.drop(taken, false);
				}
			} else {
				int rpm = Kinetics.rpm(crusher);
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
