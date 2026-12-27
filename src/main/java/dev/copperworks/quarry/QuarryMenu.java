package dev.copperworks.quarry;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.registry.ModItems;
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

/** Panel de la cantera: datos, botones, el hueco de las vigas y las tres mejoras. */
public class QuarryMenu extends AbstractContainerMenu {
	/** Botones. */
	public static final int BUTTON_MODE = 0, BUTTON_RUBBLE = 1, BUTTON_SHALLOWER = 2, BUTTON_DEEPER = 3, BUTTON_NEXT = 4;
	private static final int DATA_PHASE = 0, DATA_STATUS = 1, DATA_POWER = 2, DATA_VEINS = 3, DATA_DISCARD = 4, DATA_DEPTH = 5,
			DATA_WIDTH = 6, DATA_LENGTH = 7, DATA_LAYER = 8, DATA_LAYERS = 9, DATA_PERCENT = 10, DATA_BEAMS = 11, DATA_NEEDED = 12,
			DATA_LOCKED = 13, DATA_COUNT = 14;
	private static final int OWN_SLOTS = 1 + QuarryBlockEntity.UPGRADE_SLOTS;

	private final BlockPos pos;
	private final Level level;
	private final DataSlot[] data = new DataSlot[DATA_COUNT];

	public QuarryMenu(int id, Inventory inv, BlockPos pos) {
		super(ModMenus.QUARRY, id);
		this.pos = pos;
		this.level = inv.player.level();
		Container items = !level.isClientSide() && level.getBlockEntity(pos) instanceof QuarryBlockEntity quarry
				? quarry.items() : new SimpleContainer(OWN_SLOTS);
		addSlot(new Slot(items, QuarryBlockEntity.BEAM_SLOT, 8, 118) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(ModItems.QUARRY_BEAM);
			}
		});
		for (int i = 0; i < QuarryBlockEntity.UPGRADE_SLOTS; i++) {
			addSlot(new Slot(items, QuarryBlockEntity.FIRST_UPGRADE + i, 116 + i * 18, 118) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return fits(stack, this.getContainerSlot());
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		addStandardInventorySlots(inv, 8, 142);
		for (int i = 0; i < DATA_COUNT; i++) {
			data[i] = addDataSlot(DataSlot.standalone());
		}
		refresh();
	}

	/** Una mejora de cada; el toque de seda y el triturador no van juntos. */
	private boolean fits(ItemStack stack, int slot) {
		if (!stack.is(ModItems.DIAMOND_BIT) && !stack.is(ModItems.QUARRY_CRUSHER) && !stack.is(ModItems.SILK_BIT)) {
			return false;
		}
		for (int i = 1; i < OWN_SLOTS; i++) {
			ItemStack other = slots.get(i).getItem();
			if (slots.get(i).getContainerSlot() == slot || other.isEmpty()) {
				continue;
			}
			if (other.is(stack.getItem()) || stack.is(ModItems.SILK_BIT) && other.is(ModItems.QUARRY_CRUSHER)
					|| stack.is(ModItems.QUARRY_CRUSHER) && other.is(ModItems.SILK_BIT)) {
				return false;
			}
		}
		return true;
	}

	private void refresh() {
		if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof QuarryBlockEntity quarry)) {
			return;
		}
		QuarryZone zone = quarry.zone();
		int layers = quarry.layers();
		int layerSize = zone.width() * zone.depth();
		data[DATA_PHASE].set(quarry.phase());
		data[DATA_STATUS].set(quarry.status());
		data[DATA_POWER].set(Kinetics.rpm(quarry));
		data[DATA_VEINS].set(quarry.veins() ? 1 : 0);
		data[DATA_DISCARD].set(quarry.discards() ? 1 : 0);
		data[DATA_DEPTH].set(quarry.depthChoice());
		data[DATA_WIDTH].set(zone.width());
		data[DATA_LENGTH].set(zone.depth());
		data[DATA_LAYER].set(Math.min(layers, quarry.dug() / layerSize + 1));
		data[DATA_LAYERS].set(layers);
		data[DATA_PERCENT].set((int) (100L * quarry.dug() / Math.max(1, quarry.volume())));
		data[DATA_BEAMS].set(quarry.beams());
		// Contar el marco mira muchos bloques: con una vez por segundo basta.
		if (level.getGameTime() % 20 == 0 || data[DATA_NEEDED].get() == 0 && !quarry.locked()) {
			data[DATA_NEEDED].set(quarry.beamsNeeded());
		}
		data[DATA_LOCKED].set(quarry.locked() ? 1 : 0);
	}

	@Override
	public void broadcastChanges() {
		refresh();
		super.broadcastChanges();
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		if (!(level.getBlockEntity(pos) instanceof QuarryBlockEntity quarry)) {
			return false;
		}
		switch (button) {
			case BUTTON_MODE -> quarry.toggleVeins();
			case BUTTON_RUBBLE -> quarry.toggleDiscard();
			case BUTTON_SHALLOWER -> quarry.changeDepth(-1);
			case BUTTON_DEEPER -> quarry.changeDepth(1);
			case BUTTON_NEXT -> quarry.nextZone();
			default -> {
				return false;
			}
		}
		return true;
	}

	public int phase() {
		return data[DATA_PHASE].get();
	}

	public int status() {
		return data[DATA_STATUS].get();
	}

	public int power() {
		return data[DATA_POWER].get();
	}

	public boolean veins() {
		return data[DATA_VEINS].get() != 0;
	}

	public boolean discards() {
		return data[DATA_DISCARD].get() != 0;
	}

	/** Capas bajo el marco; 0 es hasta la roca madre. */
	public int depthChoice() {
		return data[DATA_DEPTH].get();
	}

	public int width() {
		return data[DATA_WIDTH].get();
	}

	public int length() {
		return data[DATA_LENGTH].get();
	}

	public int layer() {
		return data[DATA_LAYER].get();
	}

	public int layers() {
		return data[DATA_LAYERS].get();
	}

	public int percent() {
		return data[DATA_PERCENT].get();
	}

	public int beams() {
		return data[DATA_BEAMS].get();
	}

	public int beamsNeeded() {
		return data[DATA_NEEDED].get();
	}

	public boolean locked() {
		return data[DATA_LOCKED].get() != 0;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		if (index < OWN_SLOTS) {
			if (!moveItemStackTo(stack, OWN_SLOTS, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (stack.is(ModItems.QUARRY_BEAM)) {
			if (!moveItemStackTo(stack, 0, 1, false)) {
				return ItemStack.EMPTY;
			}
		} else if (!moveItemStackTo(stack, 1, OWN_SLOTS, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return before;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!level.isClientSide() && !(level.getBlockState(pos).getBlock() instanceof QuarryBlock)) {
			return false;
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
