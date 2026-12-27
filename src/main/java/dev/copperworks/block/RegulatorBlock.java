package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.kinetic.Kinetics;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Regulador de velocidad: va en medio de una línea de ejes y limita el giro que pasa al otro lado
 * a la posición elegida en su panel. Con señal de redstone lo corta del todo.
 */
public class RegulatorBlock extends OxidizingBlock implements KineticBlock, EntityBlock {
	public static final MapCodec<RegulatorBlock> CODEC = simpleCodec(RegulatorBlock::new);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
	/** El ajuste de antes (parada, baja, media, alta). Solo se lee en reguladores puestos antes de las RPM. */
	public static final IntegerProperty SETTING = IntegerProperty.create("setting", 0, KineticNetwork.MAX_LEVEL);
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);

	public RegulatorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(AXIS, Direction.Axis.Z).setValue(SETTING, KineticNetwork.MAX_LEVEL).setValue(POWER, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(AXIS, SETTING, POWER);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(AXIS, ShaftBlock.flatAxis(context));
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side.getAxis() == state.getValue(AXIS);
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	@Override
	public int rpmCap(Level level, BlockPos pos, BlockState state) {
		return level.hasNeighborSignal(pos) ? 0 : limit(level.getBlockEntity(pos), state);
	}

	/** El tope elegido en el slider, de 0 a 200. */
	public static int limit(BlockEntity entity, BlockState state) {
		Integer chosen = entity == null ? null : entity.getAttached(Kinetics.LIMIT);
		return chosen != null ? chosen : new int[] { 0, 32, 64, Kinetics.MAX_RPM }[state.getValue(SETTING)];
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		InteractionResult result = super.useItemOn(stack, state, level, pos, player, hand, hit);
		return result == InteractionResult.PASS ? InteractionResult.TRY_WITH_EMPTY_HAND : result;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.openMenu(new ExtendedMenuProvider<BlockPos>() {
				@Override
				public BlockPos getScreenOpeningData(ServerPlayer p) {
					return pos;
				}

				@Override
				public Component getDisplayName() {
					return getName();
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
					return new RegulatorMenu(id, inv, pos);
				}
			});
		}
		return InteractionResult.SUCCESS;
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
		// Sigue mirando aunque esté parado: la red de un lado puede volver a girar.
		level.scheduleTick(pos, this, 40);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new RegulatorBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (!level.isClientSide() || type != dev.copperworks.registry.ModBlockEntities.REGULATOR) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<RegulatorBlockEntity>) RegulatorBlockEntity::clientTick;
	}
}
