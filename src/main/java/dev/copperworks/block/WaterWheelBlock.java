package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Rueda hidráulica: genera 1 unidad de giro si una corriente de agua pasa por ella o la toca por un lado que no sea
 * su eje.
 * Su forma es un disco fino para que el agua pueda correr a través de ella. Saca el giro por los dos
 * extremos de su eje.
 */
public class WaterWheelBlock extends RotatedPillarBlock implements KineticBlock, SimpleWaterloggedBlock, EntityBlock {
	public static final MapCodec<WaterWheelBlock> CODEC = simpleCodec(WaterWheelBlock::new);
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	public static final BooleanProperty SPINNING = BooleanProperty.create("spinning");

	private static final VoxelShape AXLE_Z = Block.box(6, 6, 0, 10, 10, 16);
	private static final VoxelShape AXLE_X = Block.box(0, 6, 6, 16, 10, 10);
	private static final VoxelShape AXLE_Y = Block.box(6, 0, 6, 10, 16, 10);
	private static final VoxelShape SHAPE_Z = Shapes.or(Block.box(0, 0, 6, 16, 16, 10), AXLE_Z);
	private static final VoxelShape SHAPE_X = Shapes.or(Block.box(6, 0, 0, 10, 16, 16), AXLE_X);
	private static final VoxelShape SHAPE_Y = Shapes.or(Block.box(0, 6, 0, 16, 10, 16), AXLE_Y);

	public WaterWheelBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(SPINNING, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	public MapCodec<? extends WaterWheelBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(WATERLOGGED, SPINNING, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(AXIS)) {
			case X -> SHAPE_X;
			case Y -> SHAPE_Y;
			case Z -> SHAPE_Z;
		};
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// La rueda mira hacia ti: su eje apunta en la dirección en la que miras (siempre horizontal).
		Direction.Axis axis = context.getHorizontalDirection().getAxis();
		boolean water = context.getLevel().getFluidState(context.getClickedPos()).is(FluidTags.WATER);
		return defaultBlockState().setValue(AXIS, axis).setValue(WATERLOGGED, water);
	}

	/** Deja que también el agua que corre (no solo las fuentes) entre en la rueda, para que el agua la atraviese. */
	@Override
	public boolean canPlaceLiquid(LivingEntity entity, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
		return !state.getValue(WATERLOGGED) && (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER);
	}

	@Override
	public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
		if (!state.getValue(WATERLOGGED) && fluidState.is(FluidTags.WATER)) {
			if (!level.isClientSide()) {
				level.setBlock(pos, state.setValue(WATERLOGGED, true), Block.UPDATE_ALL);
				level.scheduleTick(pos, fluidState.getType(), fluidState.getType().getTickDelay(level));
			}
			return true;
		}
		return false;
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level,
			BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	/** Gira despacio pero con mucha fuerza. */
	public static final int RPM = 16, CAPACITY = 256;

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side.getAxis() == state.getValue(AXIS);
	}

	/** Solo la mueve una corriente: agua en marcha en su hueco o tocándola. El agua quieta de una balsa no. */
	@Override
	public int sourceRpm(Level level, BlockPos pos, BlockState state) {
		if (current(level, pos)) {
			return RPM;
		}
		Direction.Axis axis = state.getValue(AXIS);
		for (Direction dir : Direction.values()) {
			if (dir.getAxis() != axis && current(level, pos.relative(dir))) {
				return RPM;
			}
		}
		return 0;
	}

	@Override
	public int sourceCapacity(Level level, BlockPos pos, BlockState state) {
		return CAPACITY;
	}

	private static boolean current(Level level, BlockPos pos) {
		FluidState water = level.getFluidState(pos);
		return water.is(FluidTags.WATER) && (!water.isSource() || water.getFlow(level, pos).lengthSqr() > 1.0E-4);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WaterWheelBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type != ModBlockEntities.WATER_WHEEL) {
			return null;
		}
		BlockEntityTicker<WaterWheelBlockEntity> ticker = level.isClientSide()
				? WaterWheelBlockEntity::clientTick
				: WaterWheelBlockEntity::serverTick;
		@SuppressWarnings("unchecked")
		BlockEntityTicker<T> result = (BlockEntityTicker<T>) ticker;
		return result;
	}
}
