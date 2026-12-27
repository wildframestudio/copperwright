package dev.copperworks.block;

import dev.copperworks.item.BeltFilterItem;
import dev.copperworks.registry.ModMenus;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** La pantalla del filtro de cinta: 9 huecos de muestra que se guardan en el propio filtro. */
public class BeltFilterItemMenu extends AbstractContainerMenu {
	public static final int SIZE = 9, SLOT_X = 62, SLOT_Y = 18, INVENTORY_X = 8, INVENTORY_Y = 84;

	private final Player player;
	private final InteractionHand hand;
	/** El filtro abierto y el hueco de la barra en el que está (-1 si va en la otra mano). */
	private final ItemStack filter;
	private final int locked;
	private final SimpleContainer shown = new SimpleContainer(SIZE);

	public BeltFilterItemMenu(int id, Inventory inventory, boolean offhand) {
		super(ModMenus.BELT_FILTER_ITEM, id);
		this.player = inventory.player;
		this.hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		this.filter = player.getItemInHand(hand);
		this.locked = offhand ? -1 : inventory.getSelectedSlot();
		NonNullList<ItemStack> stored = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		filter.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(stored);
		for (int i = 0; i < SIZE; i++) {
			shown.setItem(i, stored.get(i));
			addSlot(new Slot(shown, i, SLOT_X + i % 3 * 18, SLOT_Y + i / 3 * 18) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}

				@Override
				public boolean mayPickup(Player player) {
					return false;
				}
			});
		}
		// El filtro que se está editando no se puede mover de su hueco.
		for (int row = 0; row < 4; row++) {
			for (int column = 0; column < 9; column++) {
				int index = row < 3 ? 9 + row * 9 + column : column;
				int y = INVENTORY_Y + (row < 3 ? row * 18 : 58);
				addSlot(new Slot(inventory, index, INVENTORY_X + column * 18, y) {
					@Override
					public boolean mayPickup(Player player) {
						return getContainerSlot() != locked;
					}

					@Override
					public boolean mayPlace(ItemStack stack) {
						return getContainerSlot() != locked;
					}
				});
			}
		}
	}

	private void set(int slot, ItemStack stack) {
		// Un filtro dentro de otro no tiene sentido.
		if (stack.getItem() instanceof BeltFilterItem) {
			return;
		}
		shown.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
		if (!player.level().isClientSide()) {
			NonNullList<ItemStack> stored = NonNullList.withSize(SIZE, ItemStack.EMPTY);
			for (int i = 0; i < SIZE; i++) {
				stored.set(i, shown.getItem(i).copy());
			}
			// Vacío se queda como recién hecho (así su icono vuelve a ser el de vacío).
			if (stored.stream().allMatch(ItemStack::isEmpty)) {
				filter.remove(DataComponents.CONTAINER);
			} else {
				filter.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(stored));
			}
		}
	}

	/** Pulsar un hueco con algo en el cursor lo apunta; con el cursor vacío lo quita. */
	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		if (slot >= 0 && slot < SIZE) {
			if (input == ContainerInput.PICKUP) {
				set(slot, getCarried());
			} else if (input == ContainerInput.QUICK_MOVE) {
				set(slot, ItemStack.EMPTY);
			}
			return;
		}
		// Cambiarlo de sitio con las teclas 1 a 9 o con la F tampoco vale.
		if (input == ContainerInput.SWAP && (button == locked || hand == InteractionHand.OFF_HAND && button == Inventory.SLOT_OFFHAND)) {
			return;
		}
		super.clicked(slot, button, input, player);
	}

	/** Con Mayús sobre el inventario, el objeto se apunta en el primer hueco libre. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (index >= SIZE) {
			ItemStack stack = slots.get(index).getItem();
			boolean already = false;
			for (int i = 0; i < SIZE; i++) {
				already |= ItemStack.isSameItem(shown.getItem(i), stack);
			}
			for (int i = 0; i < SIZE && !already && !stack.isEmpty(); i++) {
				if (shown.getItem(i).isEmpty()) {
					set(i, stack);
					break;
				}
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canDragTo(Slot slot) {
		return slot.index >= SIZE;
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
		return slot.index >= SIZE && super.canTakeItemForPickAll(stack, slot);
	}

	@Override
	public boolean stillValid(Player player) {
		return player.getItemInHand(hand).getItem() instanceof BeltFilterItem && (player.level().isClientSide() || player.getItemInHand(hand) == filter);
	}
}
