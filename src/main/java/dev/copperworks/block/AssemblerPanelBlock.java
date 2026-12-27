package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.item.WrenchItem;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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

/** Terminal de la ensambladora: aquí se meten los planos y se manda fabricar. */
public class AssemblerPanelBlock extends OxidizingBlock implements EntityBlock, KineticBlock {
	public static final MapCodec<AssemblerPanelBlock> CODEC = simpleCodec(AssemblerPanelBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	/** Las tres cintas y los dos brazos están en su sitio. */
	public static final BooleanProperty FORMED = BooleanProperty.create("formed");

	public AssemblerPanelBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(FORMED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, POWER, FORMED);
	}

	@Override
	public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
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
	public boolean connectsTo(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
	}

	@Override
	public java.util.List<BlockPos> extraLinks(Level level, BlockPos pos, BlockState state) {
		if (!state.getValue(FORMED)) {
			return java.util.List.of();
		}
		AssemblerStructure machine = AssemblerStructure.find(level, pos, null);
		if (machine == null) {
			return java.util.List.of();
		}
		return java.util.List.of(machine.entry(), machine.middle(), machine.exit(), machine.left(), machine.right());
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(this)) {
			KineticNetwork.sync(level, pos);
		}
	}

	/** Al montarse o desmontarse, los brazos y las cintas de alrededor vuelven a mirar cuánto giro les llega. */
	static void resync(Level level, BlockPos panel) {
		for (BlockPos at : BlockPos.betweenClosed(panel.offset(-3, 0, -3), panel.offset(3, 0, 3))) {
			Block block = level.getBlockState(at).getBlock();
			if (block instanceof AssemblerArmBlock || block instanceof ConveyorBlock) {
				KineticNetwork.sync(level, at.immutable());
			}
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
		if (state.getValue(FORMED)) {
			resync(level, pos);
		}
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player.getMainHandItem().getItem() instanceof WrenchItem) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof AssemblerPanelBlockEntity panel) {
			AssemblerStructure.Missing[] missing = new AssemblerStructure.Missing[1];
			if (AssemblerStructure.find(level, pos, missing) == null) {
				player.sendOverlayMessage(Component.translatable("gui.copperworks.assembler.missing."
						+ missing[0].name().toLowerCase(java.util.Locale.ROOT)));
			}
			serverPlayer.openMenu(panel);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AssemblerPanelBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type != ModBlockEntities.ASSEMBLER) {
			return null;
		}
		BlockEntityTicker<AssemblerPanelBlockEntity> ticker = level.isClientSide()
				? AssemblerPanelBlockEntity::clientTick : AssemblerPanelBlockEntity::serverTick;
		return (BlockEntityTicker<T>) ticker;
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 4f;
	}
}
