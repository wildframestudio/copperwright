package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Turbina de aire: devuelve en giro el aire de un tanque puesto encima o del compresor que tenga pegado. Gasta más
 * cuanto más le pide la red, así que sirve de batería. El eje sale por detrás.
 */
public class AirTurbineBlock extends SourceBlock {
	public static final MapCodec<AirTurbineBlock> CODEC = simpleCodec(AirTurbineBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	public AirTurbineBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(Oxidation.STAGE, 0)
				.setValue(Oxidation.WAXED, false));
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
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, shaftFacing(context));
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.AIR_TANK)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level.getBlockEntity(pos) instanceof AirTurbineBlockEntity turbine && !level.isClientSide()) {
			ItemStack old = turbine.tank();
			turbine.setTank(stack.copyWithCount(1));
			stack.consume(1, player);
			if (!old.isEmpty()) {
				player.getInventory().placeItemBackInInventory(old);
			}
			level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1f, 1.2f);
			player.sendOverlayMessage(turbine.status());
		}
		return InteractionResult.SUCCESS;
	}

	/** Con la mano vacía dice cuánto aire queda; agachado, saca el tanque. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof AirTurbineBlockEntity turbine && !level.isClientSide()) {
			if (player.isSecondaryUseActive() && !turbine.tank().isEmpty()) {
				player.getInventory().placeItemBackInInventory(turbine.tank());
				turbine.setTank(ItemStack.EMPTY);
				level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.BLOCKS, 1f, 0.8f);
			}
			player.sendOverlayMessage(turbine.status());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AirTurbineBlockEntity(pos, state);
	}
}
