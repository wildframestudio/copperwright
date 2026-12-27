package dev.copperworks.block;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Las piezas de cinta con varios lados: el divisor reparte por turnos entre sus tres salidas, el inteligente además
 * filtra cada una y el unificador junta tres entradas en una. Giran con las cintas que tienen pegadas.
 */
public class BeltJunctionBlock extends BaseEntityBlock implements KineticBlock {
	/** Qué hace cada una. */
	public enum Kind {
		SPLITTER, MERGER, SMART
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	/** La banda, y la capota del centro bajo la que pasan los objetos. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, ConveyorBlock.HEIGHT, 16), Block.box(3, 13, 3, 13, 16, 13));

	private final Kind kind;

	public BeltJunctionBlock(Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	public Kind kind() {
		return kind;
	}

	/** Hacia dónde salen los objetos. */
	public List<Direction> outputs(BlockState state) {
		Direction facing = state.getValue(FACING);
		return kind == Kind.MERGER ? List.of(facing) : List.of(facing.getCounterClockWise(), facing, facing.getClockWise());
	}

	/** En qué dirección van los objetos cuando entran (desde atrás, desde la izquierda o desde la derecha). */
	public List<Direction> inputs(BlockState state) {
		Direction facing = state.getValue(FACING);
		return kind == Kind.MERGER ? List.of(facing, facing.getClockWise(), facing.getCounterClockWise()) : List.of(facing);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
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
	protected MapCodec<? extends BeltJunctionBlock> codec() {
		return simpleCodec(properties -> new BeltJunctionBlock(kind, properties));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER, Oxidation.STAGE, Oxidation.WAXED);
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
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BeltJunctionBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, ModBlockEntities.BELT_JUNCTION,
				level.isClientSide() ? BeltJunctionBlockEntity::clientTick : BeltJunctionBlockEntity::serverTick);
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return false;
	}

	@Override
	public List<BlockPos> extraLinks(Level level, BlockPos pos, BlockState state) {
		List<BlockPos> links = new ArrayList<>(4);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos next = pos.relative(side);
			Block block = level.getBlockState(next).getBlock();
			if (block instanceof ConveyorBlock || block instanceof BeltJunctionBlock) {
				links.add(next);
			}
		}
		links.addAll(ConveyorBlock.slopesBelow(level, pos));
		return links;
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		// Como las cintas: se oxida solo por fuera.
		return 0f;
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
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (stack.is(ModItems.COPPER_WRENCH)) {
			// Con la llave inglesa se gira.
			BlockState turned = state.setValue(FACING, state.getValue(FACING).getClockWise());
			level.setBlock(pos, turned, Block.UPDATE_ALL);
			level.playSound(null, pos, net.minecraft.sounds.SoundEvents.COPPER_HIT, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.2f);
			return InteractionResult.SUCCESS;
		}
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	/** El inteligente abre sus filtros; en los otros, la mano vacía coge lo que se haya quedado dentro. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof BeltJunctionBlockEntity junction)) {
			return InteractionResult.PASS;
		}
		if (kind == Kind.SMART) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.openMenu(new ExtendedMenuProvider<BlockPos>() {
					@Override
					public BlockPos getScreenOpeningData(ServerPlayer opener) {
						return pos;
					}

					@Override
					public Component getDisplayName() {
						return Component.translatable("block.copperworks.smart_splitter");
					}

					@Override
					public AbstractContainerMenu createMenu(int id, Inventory inventory, Player opener) {
						return new BeltFilterMenu(id, inventory, pos);
					}
				});
			}
			return InteractionResult.SUCCESS;
		}
		if (junction.isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			player.getInventory().placeItemBackInInventory(junction.takeFirst());
		}
		return InteractionResult.SUCCESS;
	}

	// --- potencia: igual que las cintas ---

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
		if (KineticNetwork.tickSync(level, pos) > 0) {
			level.scheduleTick(pos, this, KineticNetwork.recheck(level));
		}
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 0.5f;
	}
}
