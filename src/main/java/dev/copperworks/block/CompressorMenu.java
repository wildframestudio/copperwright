package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Panel del compresor: el hueco del tanque de aire, el agua que le llega y cómo está. */
public class CompressorMenu extends AbstractContainerMenu {
	private final BlockPos pos;
	private final Level level;
	private final DataSlot water = DataSlot.standalone();
	private final DataSlot power = DataSlot.standalone();
	private final DataSlot running = DataSlot.standalone();
	private final DataSlot overheated = DataSlot.standalone();

	public CompressorMenu(int id, Inventory inv, BlockPos pos) {
		super(ModMenus.COMPRESSOR, id);
		this.pos = pos;
		this.level = inv.player.level();
		Container tank = !level.isClientSide() && level.getBlockEntity(pos) instanceof CompressorBlockEntity be
				? new TankContainer(be) : new SimpleContainer(1);
		addSlot(new Slot(tank, 0, 92, 46) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.getItem() instanceof AirTankItem;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		addStandardInventorySlots(inv, 20, 116);
		addDataSlot(water);
		addDataSlot(power);
		addDataSlot(running);
		addDataSlot(overheated);
		refresh();
	}

	/** El tanque que está puesto en el compresor, visto como un inventario de un hueco. */
	private static final class TankContainer extends SimpleContainer {
		private final CompressorBlockEntity be;

		TankContainer(CompressorBlockEntity be) {
			super(1);
			this.be = be;
		}

		@Override
		public ItemStack getItem(int slot) {
			return be.tank();
		}

		@Override
		public boolean isEmpty() {
			return be.tank().isEmpty();
		}

		@Override
		public ItemStack removeItem(int slot, int amount) {
			return removeItemNoUpdate(slot);
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			ItemStack tank = be.tank();
			be.setTank(ItemStack.EMPTY);
			return tank;
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			be.setTank(stack);
		}

		@Override
		public void setChanged() {
			be.setChanged();
		}
	}

	private void refresh() {
		if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof CompressorBlockEntity be)) {
			return;
		}
		power.set(Kinetics.rpm(be));
		running.set(be.running() ? 1 : 0);
		overheated.set(be.overheated() ? 1 : 0);
		water.set(be.water());
	}

	@Override
	public void broadcastChanges() {
		refresh();
		super.broadcastChanges();
	}

	/** Agua en el depósito del compresor, en ticks de refrigeración. */
	public int water() {
		return water.get();
	}

	public int power() {
		return power.get();
	}

	public boolean running() {
		return running.get() != 0;
	}

	public boolean overheated() {
		return overheated.get() != 0;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem().copy();
		if (index == 0) {
			if (!moveItemStackTo(stack, 1, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			Slot tank = slots.get(0);
			if (tank.hasItem() || !tank.mayPlace(stack)) {
				return ItemStack.EMPTY;
			}
			tank.setByPlayer(stack.split(1));
		}
		slot.setByPlayer(index == 0 ? ItemStack.EMPTY : stack);
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!level.isClientSide() && !(level.getBlockState(pos).getBlock() instanceof CompressorBlock)) {
			return false;
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
