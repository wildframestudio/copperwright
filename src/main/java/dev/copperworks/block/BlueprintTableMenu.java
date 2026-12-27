package dev.copperworks.block;

import dev.copperworks.registry.ModComponents;
import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * La mesa de planos. Como la de trabajo, no guarda nada: al cerrar, todo vuelve al jugador. Se elige un plano, se pulsa
 * Dibujar y, si se unen bien los puntos, sale de la impresora; los materiales solo se gastan al terminarlo.
 */
public class BlueprintTableMenu extends AbstractContainerMenu {
	public static final int BLANK = 0, INK = 1, MATERIALS = 2, OUTPUT = 6, TRACE = 7, SIZE = 8;
	/** Botones: 0..n elige plano; el resto, estos. */
	public static final int DRAW = 100, SUCCESS = 101, FAIL = 102, COPY = 103;
	public static final int SLOT_Y = 128, INVENTORY_X = 48, INVENTORY_Y = 160;

	private final BlueprintTableData data;
	private final Container items = new SimpleContainer(SIZE) {
		@Override
		public void setChanged() {
			super.setChanged();
			slotsChanged(this);
		}
	};
	/** En el servidor, la mesa; en el cliente, null. */
	private final BlueprintTableBlockEntity table;
	private final DataSlot selected = DataSlot.standalone();
	/** El plano que se está dibujando, o -1. */
	private final DataSlot drawing = DataSlot.standalone();

	/** En el cliente. */
	public BlueprintTableMenu(int id, Inventory inventory, BlueprintTableData data) {
		this(id, inventory, data, null);
	}

	public BlueprintTableMenu(int id, Inventory inventory, BlueprintTableData data, BlueprintTableBlockEntity table) {
		super(ModMenus.BLUEPRINT_TABLE, id);
		this.data = data;
		this.table = table;
		selected.set(-1);
		drawing.set(-1);
		addDataSlot(selected);
		addDataSlot(drawing);
		addSlot(new Only(BLANK, 75, ModItems.BLUEPRINT_BLANK));
		addSlot(new Only(INK, 93, Items.LAPIS_LAZULI));
		for (int i = 0; i < BlueprintDesigns.MAX_MATERIALS; i++) {
			addSlot(new Slot(items, MATERIALS + i, 113 + i * 18, SLOT_Y));
		}
		addSlot(new Slot(items, OUTPUT, 233, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		addSlot(new Only(TRACE, 9, ModItems.BLUEPRINT));
		addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
		if (table != null) {
			table.startViewing();
		}
	}

	/** Una ranura que solo admite un objeto. */
	private class Only extends Slot {
		private final net.minecraft.world.item.Item item;

		Only(int slot, int x, net.minecraft.world.item.Item item) {
			super(items, slot, x, SLOT_Y);
			this.item = item;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return stack.is(item);
		}
	}

	public BlueprintTableData data() {
		return data;
	}

	public int selected() {
		return selected.get();
	}

	public int drawing() {
		return drawing.get();
	}

	public BlueprintTableData.View view(int index) {
		return index >= 0 && index < data.designs().size() ? data.designs().get(index) : null;
	}

	private ItemStack item(int slot) {
		return slots.get(slot).getItem();
	}

	/** Cuánto hay en las ranuras de materiales de algo que valga como este. */
	public int have(ItemStack material) {
		boolean anyPlanks = material.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		int count = 0;
		for (int i = 0; i < BlueprintDesigns.MAX_MATERIALS; i++) {
			ItemStack stack = item(MATERIALS + i);
			if (anyPlanks ? stack.is(net.minecraft.tags.ItemTags.PLANKS) : stack.is(material.getItem())) {
				count += stack.getCount();
			}
		}
		return count;
	}

	/** ¿Está todo para dibujar este plano? */
	public boolean canDraw(int index, boolean free) {
		BlueprintTableData.View view = view(index);
		if (view == null || !view.unlocked() || !item(OUTPUT).isEmpty()) {
			return false;
		}
		if (free) {
			return true;
		}
		return !item(BLANK).isEmpty() && item(INK).getCount() >= view.ink()
				&& view.materials().stream().allMatch(material -> have(material) >= material.getCount());
	}

	public boolean canCopy(boolean free) {
		return item(TRACE).has(ModComponents.BLUEPRINT) && item(OUTPUT).isEmpty()
				&& (free || !item(BLANK).isEmpty() && !item(INK).isEmpty());
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		boolean free = player.hasInfiniteMaterials();
		if (id >= 0 && id < data.designs().size()) {
			if (drawing.get() < 0) {
				selected.set(id);
			}
			return true;
		}
		if (id == DRAW) {
			if (drawing.get() < 0 && canDraw(selected.get(), free)) {
				drawing.set(selected.get());
			}
			return true;
		}
		if (id == SUCCESS) {
			if (drawing.get() >= 0 && canDraw(drawing.get(), free)) {
				print(player, drawing.get(), free);
			}
			drawing.set(-1);
			return true;
		}
		if (id == FAIL) {
			if (drawing.get() >= 0 && !free) {
				items.removeItem(INK, 1);
			}
			drawing.set(-1);
			return true;
		}
		if (id == COPY) {
			if (drawing.get() < 0 && canCopy(free)) {
				ItemStack copy = item(TRACE).copyWithCount(1);
				if (!free) {
					items.removeItem(BLANK, 1);
					items.removeItem(INK, 1);
				}
				items.setItem(OUTPUT, copy);
				sound(player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
				broadcastChanges();
			}
			return true;
		}
		return false;
	}

	/** Gasta lo que cuesta y deja el plano en la salida. */
	private void print(Player player, int index, boolean free) {
		BlueprintTableData.View view = view(index);
		if (!free) {
			items.removeItem(BLANK, 1);
			items.removeItem(INK, view.ink());
			for (ItemStack material : view.materials()) {
				boolean anyPlanks = material.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
				int left = material.getCount();
				for (int i = 0; i < BlueprintDesigns.MAX_MATERIALS && left > 0; i++) {
					ItemStack stack = items.getItem(MATERIALS + i);
					if (anyPlanks ? stack.is(net.minecraft.tags.ItemTags.PLANKS) : stack.is(material.getItem())) {
						left -= items.removeItem(MATERIALS + i, left).getCount();
					}
				}
			}
		}
		ItemStack plan = new ItemStack(ModItems.BLUEPRINT);
		plan.set(ModComponents.BLUEPRINT, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(view.result().getItem()));
		items.setItem(OUTPUT, plan);
		sound(player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
		broadcastChanges();
	}

	private void sound(Player player, net.minecraft.sounds.SoundEvent sound) {
		if (player instanceof ServerPlayer && table != null) {
			player.level().playSound(null, table.getBlockPos(), sound, SoundSource.BLOCKS, 1f, 1f);
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		boolean moved;
		if (index < SIZE) {
			moved = moveItemStackTo(stack, SIZE, slots.size(), true);
		} else if (stack.is(ModItems.BLUEPRINT_BLANK)) {
			moved = moveItemStackTo(stack, BLANK, BLANK + 1, false);
		} else if (stack.is(ModItems.BLUEPRINT)) {
			moved = moveItemStackTo(stack, TRACE, TRACE + 1, false);
		} else if (stack.is(Items.LAPIS_LAZULI)) {
			moved = moveItemStackTo(stack, INK, INK + 1, false);
		} else {
			moved = moveItemStackTo(stack, MATERIALS, MATERIALS + BlueprintDesigns.MAX_MATERIALS, false);
		}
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
	public void removed(Player player) {
		super.removed(player);
		if (table != null) {
			table.stopViewing();
		}
		if (player instanceof ServerPlayer) {
			clearContainer(player, items);
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return table == null || !table.isRemoved() && player.isWithinBlockInteractionRange(table.getBlockPos(), 6.0);
	}
}
