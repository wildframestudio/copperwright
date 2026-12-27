package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.BlockHitResult;

/** Taladro mecánico: pica el bloque que tiene delante. Recibe giro por todas las caras menos por la de la broca. */
public class DrillBlock extends BaseEntityBlock implements KineticBlock {
	public static final MapCodec<DrillBlock> CODEC = simpleCodec(DrillBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	public static final BooleanProperty WORKING = BooleanProperty.create("working");

	public DrillBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(WORKING, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// La broca apunta hacia ti (para picar una pared, colócalo mirando desde el lado de la pared).
		return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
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
	protected MapCodec<? extends DrillBlock> codec() {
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
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DrillBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, ModBlockEntities.DRILL,
				level.isClientSide() ? DrillBlockEntity::clientTick : DrillBlockEntity::serverTick);
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 4f;
	}
}
