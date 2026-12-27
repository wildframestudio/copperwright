package dev.copperworks.deco;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.BlockHitResult;

/** Tubería de adorno con grifo: el volante se abre y se cierra con clic derecho, aunque no lleve nada. */
public class DecoValveBlock extends DecoPipeBlock implements EntityBlock {
	public static final MapCodec<DecoValveBlock> VALVE_CODEC = simpleCodec(DecoValveBlock::new);
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	public DecoValveBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(OPEN, false));
	}

	@Override
	protected MapCodec<DecoValveBlock> codec() {
		return VALVE_CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OPEN);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			level.setBlock(pos, state.cycle(OPEN), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, state.getValue(OPEN) ? 0.8f : 1.2f);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DecoValveBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (!level.isClientSide() || type != DecoBlocks.VALVE_ENTITY) {
			return null;
		}
		BlockEntityTicker<DecoValveBlockEntity> ticker = DecoValveBlockEntity::clientTick;
		return (BlockEntityTicker<T>) (BlockEntityTicker<?>) ticker;
	}
}
