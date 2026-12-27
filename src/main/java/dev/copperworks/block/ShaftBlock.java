package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Eje de cobre: transmite el giro en línea recta, a lo largo de su eje. Muestra el nivel de potencia que le llega
 * (0 a 3) para poder girar con esa velocidad; se actualiza solo con ticks programados cuando algo cambia a su alrededor.
 */
public class ShaftBlock extends RotatedPillarBlock implements KineticBlock, SimpleWaterloggedBlock, EntityBlock {
	public static final MapCodec<ShaftBlock> CODEC = simpleCodec(ShaftBlock::new);
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);

	private static final VoxelShape SHAPE_Y = Block.box(6, 0, 6, 10, 16, 10);
	private static final VoxelShape SHAPE_X = Block.box(0, 6, 6, 16, 10, 10);
	private static final VoxelShape SHAPE_Z = Block.box(6, 6, 0, 10, 10, 16);

	public ShaftBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(POWER, 0)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(WATERLOGGED, POWER, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	public MapCodec<? extends ShaftBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// El eje se orienta solo hacia lo que tenga al lado; si no hay nada, según la cara que tocas.
		boolean water = context.getLevel().getFluidState(context.getClickedPos()).is(FluidTags.WATER);
		return defaultBlockState()
				.setValue(AXIS, autoAxis(context))
				.setValue(WATERLOGGED, water);
	}

	static Direction.Axis autoAxis(BlockPlaceContext context) {
		Direction.Axis clicked = context.getClickedFace().getAxis();
		Direction.Axis best = clicked;
		int bestScore = 0;
		for (Direction.Axis axis : Direction.Axis.values()) {
			int score = 0;
			for (Direction side : Direction.values()) {
				if (side.getAxis() == axis && canJoin(context.getLevel().getBlockState(context.getClickedPos().relative(side)), side)) {
					score += 2;
				}
			}
			// En caso de empate manda la cara tocada.
			if (score > 0 && axis == clicked) {
				score++;
			}
			if (score > bestScore) {
				best = axis;
				bestScore = score;
			}
		}
		return best;
	}

	/**
	 * Como {@link #autoAxis}, para las piezas que tienen un arriba: sobre el suelo o el techo se quedan tumbadas en la
	 * dirección del jugador, salvo que haya un eje esperando justo encima o debajo.
	 */
	static Direction.Axis flatAxis(BlockPlaceContext context) {
		Direction.Axis axis = autoAxis(context);
		if (axis != Direction.Axis.Y) {
			return axis;
		}
		for (Direction side : new Direction[] { Direction.UP, Direction.DOWN }) {
			if (canJoin(context.getLevel().getBlockState(context.getClickedPos().relative(side)), side)) {
				return axis;
			}
		}
		return context.getHorizontalDirection().getAxis();
	}

	private static boolean isLoose(BlockState state, LevelReader level, BlockPos pos) {
		for (Direction side : Direction.values()) {
			if (side.getAxis() == state.getValue(AXIS) && canJoin(level.getBlockState(pos.relative(side)), side)) {
				return false;
			}
		}
		return true;
	}

	/** ¿El vecino que está en la dirección {@code side} puede engancharse a un eje puesto aquí? */
	private static boolean canJoin(BlockState neighbor, Direction side) {
		if (neighbor.getBlock() instanceof ElbowBlock) {
			return true;
		}
		return neighbor.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(neighbor, side.getOpposite());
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
		// Un eje suelto se gira hacia la máquina que le pongan al lado.
		if (direction.getAxis() != state.getValue(AXIS) && !(neighborState.getBlock() instanceof ShaftBlock)
				&& !(neighborState.getBlock() instanceof ElbowBlock) && canJoin(neighborState, direction) && isLoose(state, level, pos)) {
			state = state.setValue(AXIS, direction.getAxis());
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side.getAxis() == state.getValue(AXIS);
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
	protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level,
			BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	// --- potencia: se recalcula con un tick programado cuando algo cambia cerca ---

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
				// Mientras gira, lo vuelve a comprobar cada segundo por si se corta la fuente en otro punto de la red.
		if (power > 0) {
			level.scheduleTick(pos, this, KineticNetwork.recheck(level));
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ShaftBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return null;
	}
}
