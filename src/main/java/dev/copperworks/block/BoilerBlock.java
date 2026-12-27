package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Caldera de cobre: quema lo mismo que un horno y bebe agua por la toma de detrás. Pegada a un motor de vapor (o a otra
 * caldera que lo esté) le da vapor; sin motor no gasta nada. Sin agua pita y se apaga. Con señal de redstone se apaga.
 */
public class BoilerBlock extends OxidizingBlock implements EntityBlock, WaterConnectable {
	public static final MapCodec<BoilerBlock> CODEC = simpleCodec(BoilerBlock::new);
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public BoilerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	/** El agua entra por detrás. */
	@Override
	public boolean acceptsPipe(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler)) {
			return InteractionResult.PASS;
		}
		if (stack.is(Items.WATER_BUCKET)) {
			if (!level.isClientSide() && boiler.pourBucket()) {
				level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
				if (!player.hasInfiniteMaterials()) {
					player.setItemInHand(hand, new ItemStack(Items.BUCKET));
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (level.fuelValues().isFuel(stack)) {
			if (!level.isClientSide()) {
				int put = boiler.addFuel(stack);
				if (put > 0) {
					stack.consume(put, player);
					level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1f, 0.8f);
				}
				player.sendOverlayMessage(boiler.status());
			}
			return InteractionResult.SUCCESS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	/** Con la mano vacía dice cómo está; agachado, saca el combustible. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof BoilerBlockEntity boiler && !level.isClientSide()) {
			if (player.isSecondaryUseActive() && !boiler.getItem(0).isEmpty()) {
				player.getInventory().placeItemBackInInventory(boiler.removeItemNoUpdate(0));
				level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1f, 0.8f);
			}
			player.sendOverlayMessage(boiler.status());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new BoilerBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != ModBlockEntities.BOILER) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<BoilerBlockEntity>) BoilerBlockEntity::serverTick;
	}

	/** Humo por la chimenea, llamas en la puerta y el chisporroteo del hogar. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}
		Direction facing = state.getValue(FACING);
		double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
		if (random.nextFloat() < 0.6f) {
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x - facing.getStepX() * 0.1875 - facing.getStepZ() * 0.1875,
					pos.getY() + 1.05, z - facing.getStepZ() * 0.1875 + facing.getStepX() * 0.1875, 0, 0.04, 0);
		}
		if (random.nextFloat() < 0.3f) {
			double across = random.nextDouble() * 0.3 - 0.15;
			level.addParticle(ParticleTypes.SMALL_FLAME, x + facing.getStepX() * 0.52 - facing.getStepZ() * across,
					pos.getY() + 0.25, z + facing.getStepZ() * 0.52 + facing.getStepX() * across, 0, 0.005, 0);
		}
		if (random.nextInt(14) == 0) {
			level.playLocalSound(x, pos.getY() + 0.3, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1f, false);
		}
	}
}
