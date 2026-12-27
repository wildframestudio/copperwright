package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Multiplicador: va en una línea de ejes y dobla la velocidad que entra por detrás. Lo que queda delante gira el
 * doble de rápido y por eso gasta el doble de fuerza. Si el giro le llega por delante, hace lo contrario.
 */
public class MultiplierBlock extends OxidizingBlock implements KineticBlock, EntityBlock {
	public static final MapCodec<MultiplierBlock> CODEC = simpleCodec(MultiplierBlock::new);
	/** Hacia dónde sale el giro doblado. La entrada está en la cara contraria. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

	public MultiplierBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	/** Se coloca solo en la línea que tenga al lado, con la salida hacia el lado que no tiene giro; si no, derecho. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction.Axis axis = ShaftBlock.flatAxis(context);
		Direction positive = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		int ahead = Kinetics.rpm(level, pos.relative(positive));
		int behind = Kinetics.rpm(level, pos.relative(positive.getOpposite()));
		Direction output;
		if (ahead != behind) {
			output = ahead > behind ? positive.getOpposite() : positive;
		} else {
			Direction look = context.getNearestLookingDirection();
			Direction forward = context.getHorizontalDirection();
			output = look.getAxis() == axis ? look : forward.getAxis() == axis ? forward
					: context.getClickedFace().getAxis() == axis ? context.getClickedFace() : positive;
		}
		return defaultBlockState().setValue(FACING, output);
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side.getAxis() == state.getValue(FACING).getAxis();
	}

	@Override
	public float ratio(BlockState state, Direction in, Direction out) {
		Direction facing = state.getValue(FACING);
		if (in == facing.getOpposite() && out == facing) {
			return 2f;
		}
		return in == facing && out == facing.getOpposite() ? 0.5f : 1f;
	}

	/** Enseña siempre la velocidad de su entrada, venga el giro por donde venga. */
	@Override
	public int shownRpm(BlockState state, Direction in, int rpm) {
		return in == state.getValue(FACING) ? rpm / 2 : rpm;
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.COPPER_WRENCH) && player.mayBuild()) {
			// La llave le da la vuelta: la salida pasa a ser la entrada.
			if (!level.isClientSide()) {
				level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getOpposite()), Block.UPDATE_ALL);
				KineticNetwork.sync(level, pos);
				level.playSound(null, pos, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 0.8f, 1.4f);
			}
			return InteractionResult.SUCCESS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		scheduleCheck(level, pos);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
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
		KineticNetwork.sync(level, pos);
		level.scheduleTick(pos, this, 40);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MultiplierBlockEntity(pos, state);
	}
}
