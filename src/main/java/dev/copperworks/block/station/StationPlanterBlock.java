package dev.copperworks.block.station;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** La jardinera: clic con una flor pequeña la planta; con la mano vacía la saca. */
public class StationPlanterBlock extends StationDecorBlock implements EntityBlock {
	public StationPlanterBlock(Properties properties) {
		super(Block.box(3, 0, 3, 13, 7.75, 13), false, properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StationPlanterBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (held.is(ItemTags.SMALL_FLOWERS) && held.getItem() instanceof BlockItem
				&& level.getBlockEntity(pos) instanceof StationPlanterBlockEntity planter && planter.flower().isEmpty()) {
			if (!level.isClientSide()) {
				planter.setFlower(held.copyWithCount(1));
				held.consume(1, player);
				level.playSound(null, pos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1f, 1f);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof StationPlanterBlockEntity planter && !planter.flower().isEmpty()) {
			if (!level.isClientSide()) {
				ItemStack flower = planter.flower();
				planter.setFlower(ItemStack.EMPTY);
				if (!player.getInventory().add(flower)) {
					player.drop(flower, false);
				}
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
