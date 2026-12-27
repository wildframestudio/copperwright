package dev.copperworks.block;

import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * El panel del divisor inteligente. Los huecos de filtro son de muestra: apuntan qué objeto se quiere sin gastarlo.
 * Los botones 0 a 2 cambian el modo de la salida izquierda, del frente y de la derecha.
 */
public class BeltFilterMenu extends AbstractContainerMenu {
	public static final int SLOT_X = 58, FIRST_Y = 22, ROW = 22, INVENTORY_X = 8, INVENTORY_Y = 118;

	private final BlockPos pos;
	private final Level level;
	private final SimpleContainer shown = new SimpleContainer(3);
	private final DataSlot[] modes = { DataSlot.standalone(), DataSlot.standalone(), DataSlot.standalone() };

	public BeltFilterMenu(int id, Inventory inventory, BlockPos pos) {
		super(ModMenus.BELT_FILTER, id);
		this.pos = pos;
		this.level = inventory.player.level();
		for (int i = 0; i < 3; i++) {
			addSlot(new Slot(shown, i, SLOT_X, FIRST_Y + 1 + i * ROW) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}

				@Override
				public boolean mayPickup(Player player) {
					return false;
				}
			});
			addDataSlot(modes[i]);
		}
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
		refresh();
	}

	private BeltJunctionBlockEntity junction() {
		return level.getBlockEntity(pos) instanceof BeltJunctionBlockEntity junction ? junction : null;
	}

	private void refresh() {
		BeltJunctionBlockEntity junction = junction();
		if (level.isClientSide() || junction == null) {
			return;
		}
		for (int i = 0; i < 3; i++) {
			shown.setItem(i, junction.filter(i).copy());
			modes[i].set(junction.mode(i).ordinal());
		}
	}

	@Override
	public void broadcastChanges() {
		refresh();
		super.broadcastChanges();
	}

	public BeltJunctionBlockEntity.Filter mode(int output) {
		return BeltJunctionBlockEntity.Filter.values()[modes[output].get()];
	}

	/** Pulsar un hueco de filtro con algo en el cursor lo apunta; con el cursor vacío lo quita. */
	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		if (slot >= 0 && slot < 3) {
			BeltJunctionBlockEntity junction = junction();
			if (!level.isClientSide() && junction != null && input == ContainerInput.PICKUP) {
				junction.setFilter(slot, getCarried());
				refresh();
			}
			return;
		}
		super.clicked(slot, button, input, player);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		BeltJunctionBlockEntity junction = junction();
		if (level.isClientSide() || junction == null || id < 0 || id > 2) {
			return false;
		}
		junction.cycleMode(id);
		refresh();
		return true;
	}

	/** Con Mayús sobre el inventario, el objeto va al primer filtro libre. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		BeltJunctionBlockEntity junction = junction();
		if (index >= 3 && junction != null && !level.isClientSide()) {
			ItemStack stack = slots.get(index).getItem();
			for (int i = 0; i < 3 && !stack.isEmpty(); i++) {
				if (junction.filter(i).isEmpty()) {
					junction.setFilter(i, stack);
					refresh();
					break;
				}
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!level.isClientSide() && junction() == null) {
			return false;
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
