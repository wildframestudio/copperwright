package dev.copperworks.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** El contenido de una caja o un barril. Al romperlos se cae todo. */
public class StorageCrateBlockEntity extends BaseContainerBlockEntity {
	private static final int SIZE = 27;
	private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

	public StorageCrateBlockEntity(BlockPos pos, BlockState state) {
		super(DecoBlocks.CRATE_ENTITY, pos, state);
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	protected Component getDefaultName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
		sound(SoundEvents.BARREL_OPEN);
		return new ChestMenu(DecoBlocks.CRATE_MENU, id, inventory, this, 3);
	}

	@Override
	public void stopOpen(ContainerUser user) {
		if (!isRemoved()) {
			sound(SoundEvents.BARREL_CLOSE);
		}
	}

	private void sound(SoundEvent sound) {
		if (level != null) {
			level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.5f, 1f);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
	}
}
