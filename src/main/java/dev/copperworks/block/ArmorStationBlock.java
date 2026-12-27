package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Estación de armadura: fabrica la armadura mecánica completa y la guarda. Clic derecho la pone (o la recoge);
 * agachado, o si no hay nada que poner ni recoger, abre el panel.
 */
public class ArmorStationBlock extends OxidizingBlock implements EntityBlock, KineticBlock {
	public static final MapCodec<ArmorStationBlock> CODEC = simpleCodec(ArmorStationBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);

	/** Con la armadura en la plataforma, base y armadura son un solo bulto macizo, para que los mobs no se metan dentro. */
	public static final BooleanProperty SUIT = BooleanProperty.create("suit");

	public ArmorStationBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false).setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(HALF, DoubleBlockHalf.LOWER).setValue(SUIT, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, POWER, HALF, SUIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// Hace falta sitio para la parte de arriba.
		return context.getLevel().getBlockState(context.getClickedPos().above()).canBeReplaced(context)
				? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : null;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	/** El eje entra por detrás. */
	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER && side == state.getValue(FACING).getOpposite();
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(this)) {
			KineticNetwork.sync(level, pos);
		}
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
	}

	/** Si falta la otra mitad, esta se va con ella. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
		if (direction == (lower ? Direction.UP : Direction.DOWN) && !(neighbor.is(this) && neighbor.getValue(HALF) != state.getValue(HALF))) {
			return Blocks.AIR.defaultBlockState();
		}
		return state;
	}

	/** En creativo, romper la mitad de arriba no debe soltar la estación. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.hasInfiniteMaterials() && state.getValue(HALF) == DoubleBlockHalf.UPPER
				&& level.getBlockState(pos.below()).is(this)) {
			level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	/** Plataforma baja en la que se sube el jugador y, detrás, la columna (que sigue en el bloque de arriba). */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (state.getValue(SUIT)) {
			// El casco sobresale un poco por encima de los dos bloques.
			return state.getValue(HALF) == DoubleBlockHalf.LOWER ? Shapes.block() : box(0, 0, 0, 16, 20, 16);
		}
		VoxelShape column = switch (state.getValue(FACING)) {
			case SOUTH -> box(0, 0, 0, 16, 16, 4);
			case EAST -> box(0, 0, 0, 4, 16, 16);
			case WEST -> box(12, 0, 0, 16, 16, 16);
			default -> box(0, 0, 12, 16, 16, 16);
		};
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? Shapes.or(box(0, 0, 0, 16, 2, 16), column) : column;
	}

	private static BlockPos base(BlockState state, BlockPos pos) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER && super.isRandomlyTicking(state);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		BlockPos base = base(state, pos);
		BlockState lower = level.getBlockState(base);
		return lower.is(this) ? super.useItemOn(stack, lower, level, base, player, hand, hit) : InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(base(state, pos)) instanceof ArmorStationBlockEntity station) {
			station.use(serverPlayer);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ArmorStationBlockEntity(pos, state) : null;
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlockEntities.ARMOR_STATION) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<ArmorStationBlockEntity>) ArmorStationBlockEntity::serverTick;
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 4f;
	}
}
