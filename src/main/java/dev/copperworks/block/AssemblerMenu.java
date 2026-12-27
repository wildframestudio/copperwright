package dev.copperworks.block;

import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Terminal de la ensambladora: cuatro ranuras de planos, el almacén de materiales (a un lado) y el inventario. */
public class AssemblerMenu extends AbstractContainerMenu {
	public static final int PLAN_X = 8;
	public static final int PLAN_Y = 24;
	public static final int INVENTORY_Y = 145;
	/** Esquina del primer hueco del almacén. */
	public static final int STORE_X = 185;
	public static final int STORE_Y = 38;

	private final BlockPos pos;
	/** Planos y almacén. */
	private final Container slotsOfPanel;

	/** En el cliente. */
	public AssemblerMenu(int id, Inventory inventory, BlockPos pos) {
		this(id, inventory, pos, new SimpleContainer(AssemblerPanelBlockEntity.PLANS + AssemblerPanelBlockEntity.STORE));
	}

	public AssemblerMenu(int id, Inventory inventory, BlockPos pos, Container panel) {
		super(ModMenus.ASSEMBLER, id);
		this.pos = pos;
		this.slotsOfPanel = panel;
		for (int i = 0; i < AssemblerPanelBlockEntity.PLANS; i++) {
			addSlot(new Slot(panel, i, PLAN_X, PLAN_Y + i * 25) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return stack.is(ModItems.BLUEPRINT);
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		for (int i = 0; i < AssemblerPanelBlockEntity.STORE; i++) {
			addSlot(new Slot(panel, AssemblerPanelBlockEntity.PLANS + i, STORE_X + i % 3 * 18, STORE_Y + i / 3 * 18) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return !stack.is(ModItems.BLUEPRINT);
				}
			});
		}
		addStandardInventorySlots(inventory, 9, INVENTORY_Y);
	}

	public BlockPos pos() {
		return pos;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		return player.level().getBlockEntity(pos) instanceof AssemblerPanelBlockEntity panel && panel.press(id);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		int plansEnd = AssemblerPanelBlockEntity.PLANS;
		int storeEnd = plansEnd + AssemblerPanelBlockEntity.STORE;
		// De la terminal al inventario; del inventario, los planos a sus ranuras y lo demás al almacén.
		boolean moved = index < storeEnd ? moveItemStackTo(stack, storeEnd, slots.size(), true)
				: stack.is(ModItems.BLUEPRINT) ? moveItemStackTo(stack, 0, plansEnd, false) : moveItemStackTo(stack, plansEnd, storeEnd, false);
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return slotsOfPanel.stillValid(player);
	}
}
