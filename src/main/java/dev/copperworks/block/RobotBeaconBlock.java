package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Baliza de trabajo, de dos bloques de alto: en su panel se crea un robot que trabaja a su alrededor. */
public class RobotBeaconBlock extends OxidizingBlock implements EntityBlock, net.minecraft.world.WorldlyContainerHolder {
	public static final MapCodec<RobotBeaconBlock> CODEC = simpleCodec(RobotBeaconBlock::new);
	/** Luz: 0 parado (amarilla), 1 trabajando (verde), 2 robot roto (roja), 3 sin robot (apagada). */
	public static final IntegerProperty LAMP = IntegerProperty.create("lamp", 0, 3);
	/** El guardián está peleando: la baliza da señal de redstone. */
	public static final net.minecraft.world.level.block.state.properties.BooleanProperty ALARM = net.minecraft.world.level.block.state.properties.BooleanProperty.create("alarm");
	/** Es la baliza del mecánico: otro dibujo, con su cofre de placas. */
	public static final net.minecraft.world.level.block.state.properties.BooleanProperty HOSPITAL = net.minecraft.world.level.block.state.properties.BooleanProperty.create("hospital");
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	/** Hacia dónde mira el frente, con su indicador y sus luces. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);
	private static final VoxelShape TOP_SHAPE = Block.box(3, 0, 3, 13, 14, 13);
	/** Una sola caja de selección para las dos mitades. */
	private static final VoxelShape OUTLINE = Block.box(1, 0, 1, 15, 32, 15);
	private static final VoxelShape TOP_OUTLINE = OUTLINE.move(0, -1, 0);

	public RobotBeaconBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false).setValue(LAMP, 3).setValue(ALARM, false).setValue(HALF, DoubleBlockHalf.LOWER).setValue(FACING, Direction.NORTH).setValue(HOSPITAL, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, Direction direction) {
		return state.getValue(ALARM) ? 15 : 0;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LAMP, ALARM, HALF, FACING, HOSPITAL);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? OUTLINE : TOP_OUTLINE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? SHAPE : TOP_SHAPE;
	}

	/** El modelo entero va en la mitad de abajo. */
	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// Hace falta sitio para la parte de arriba.
		return context.getLevel().getBlockState(context.getClickedPos().above()).canBeReplaced(context)
				? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
	}

	/**
	 * La parte de arriba se va si le quitan la base. Al revés no: la base la repone sola (así las balizas puestas
	 * cuando medían un bloque no desaparecen).
	 */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		if (state.getValue(HALF) == DoubleBlockHalf.UPPER && direction == Direction.DOWN && !neighbor.is(this)) {
			return Blocks.AIR.defaultBlockState();
		}
		return state;
	}

	/** Romper la parte de arriba rompe la baliza entera (en creativo, sin soltar nada). */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
			BlockState lower = level.getBlockState(pos.below());
			if (lower.is(this)) {
				level.destroyBlock(pos.below(), !player.hasInfiniteMaterials() && player.hasCorrectToolForDrops(lower), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** El cofre de placas del hospital: se puede llenar por cualquiera de las dos mitades. */
	@Override
	public net.minecraft.world.WorldlyContainer getContainer(BlockState state, net.minecraft.world.level.LevelAccessor level, BlockPos pos) {
		return level.getBlockEntity(base(state, pos)) instanceof RobotBeaconBlockEntity beacon ? beacon : null;
	}

	private static BlockPos base(BlockState state, BlockPos pos) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER && super.isRandomlyTicking(state);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new RobotBeaconBlockEntity(pos, state) : null;
	}

	/** Lo pone el cliente: enseña u oculta la zona de trabajo de esta baliza. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		// Lo que se haga en la parte de arriba se hace en la base.
		pos = base(state, pos);
		state = level.getBlockState(pos);
		if (!state.is(this)) {
			return InteractionResult.PASS;
		}
		if (stack.is(dev.copperworks.registry.ModItems.COPPER_WRENCH)) {
			if (level.isClientSide()) {
				ChargerBlock.toggleRange.accept(pos);
			}
			return InteractionResult.SUCCESS;
		}
		InteractionResult result = super.useItemOn(stack, state, level, pos, player, hand, hit);
		return result == InteractionResult.PASS ? InteractionResult.TRY_WITH_EMPTY_HAND : result;
	}

	/** Clic derecho: el panel para crear su robot. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			BlockPos root = base(state, pos);
			// La del mecánico abre el hospital: el cofre de placas y sus datos.
			boolean hospital = level.getBlockEntity(root) instanceof RobotBeaconBlockEntity b && b.type() == RobotType.MECHANIC;
			serverPlayer.openMenu(new net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider<BlockPos>() {
				@Override
				public BlockPos getScreenOpeningData(net.minecraft.server.level.ServerPlayer p) {
					return root;
				}

				@Override
				public Component getDisplayName() {
					return getName();
				}

				@Override
				public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player p) {
					return hospital ? new HospitalMenu(id, inv, root) : new BeaconMenu(id, inv, root);
				}
			});
		}
		return InteractionResult.SUCCESS;
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (!(level instanceof ServerLevel) || type != ModBlockEntities.ROBOT_BEACON) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<RobotBeaconBlockEntity>) RobotBeaconBlockEntity::serverTick;
	}
}
