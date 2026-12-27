package dev.copperworks.quarry;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.Oxidation;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Cantera de cobre: monta un marco sobre la zona y la excava capa a capa. Recibe giro por los dos laterales;
 * la pantalla mira hacia quien la pone y la zona queda detrás.
 */
public class QuarryBlock extends BaseEntityBlock implements KineticBlock {
	public static final MapCodec<QuarryBlock> CODEC = simpleCodec(QuarryBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	/** La luz: 0 apagada, 1 montando el marco (amarilla), 2 excavando (verde), 3 parada (roja). */
	public static final IntegerProperty LAMP = IntegerProperty.create("lamp", 0, 3);

	/** El bloque y, encima, el embudo por el que entran los objetos. */
	private static final VoxelShape SHAPE = Shapes.or(Shapes.block(), Block.box(2, 16, 2, 14, 26, 14));

	public QuarryBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(LAMP, 0)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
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
	protected MapCodec<? extends QuarryBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER, LAMP, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side.getAxis() == state.getValue(FACING).getClockWise().getAxis();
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
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof QuarryBlockEntity quarry) {
			player.openMenu(quarry);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new QuarryBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, ModBlockEntities.QUARRY,
				level.isClientSide() ? QuarryBlockEntity::clientTick : QuarryBlockEntity::serverTick);
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 16f;
	}
}
