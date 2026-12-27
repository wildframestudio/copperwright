package dev.copperworks.block;

import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Pantalla de la terminal: batería del robot y huecos de mejoras. */
public class ChargerMenu extends AbstractContainerMenu {
	public static final int DATA_BATTERY = 0, DATA_MAX = 1, DATA_POWER = 2, DATA_ACTIVITY = 3, DATA_ROBOT = 4, DATA_STAGE = 5, DATA_WAXED = 6, DATA_SELECTED = 7, DATA_ROBOTS = 8, DATA_HARVESTERS = 9, DATA_GUARDIANS = 10, DATA_MECHANICS = 11, DATA_COUNT = 12;
	/** Botones de las pestañas: TAB + número de robot. */
	public static final int BUTTON_TAB = 100;
	private int[] selected = new int[1];

	private final BlockPos pos;
	private final Container upgrades;
	private final ContainerData data;

	public ChargerMenu(int id, Inventory inv, BlockPos pos) {
		this(id, inv, pos, new SimpleContainer(ChargerBlockEntity.UPGRADE_SLOTS), new SimpleContainerData(DATA_COUNT));
	}

	public ChargerMenu(int id, Inventory inv, BlockPos pos, Container upgrades, ContainerData data, int[] selected) {
		this(id, inv, pos, upgrades, data);
		this.selected = selected;
	}

	public ChargerMenu(int id, Inventory inv, BlockPos pos, Container upgrades, ContainerData data) {
		super(ModMenus.CHARGER, id);
		this.pos = pos;
		this.upgrades = upgrades;
		this.data = data;
		for (int i = 0; i < ChargerBlockEntity.UPGRADE_SLOTS; i++) {
			// Solo entran mejoras, y una de cada tipo.
			addSlot(new Slot(upgrades, i, 191 + (i % 2) * 30, 44 + (i / 2) * 24) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return stack.getItem() instanceof dev.copperworks.item.UpgradeItem item && !ChargerBlockEntity.has(upgrades, item.upgrade);
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inv, col + row * 9 + 9, 47 + col * 18, 144 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inv, col, 47 + col * 18, 202));
		}
		addDataSlots(data);
	}

	public int battery() {
		return data.get(DATA_BATTERY);
	}

	public int maxBattery() {
		return Math.max(1, data.get(DATA_MAX));
	}

	public int power() {
		return data.get(DATA_POWER);
	}

	public int activity() {
		return data.get(DATA_ACTIVITY);
	}

	/** Radio de trabajo del robot según las mejoras puestas. */
	public int radius() {
		return ChargerBlockEntity.has(upgrades, Upgrade.RANGE) ? ChargerBlockEntity.RANGE_RADIUS : dev.copperworks.entity.CleanerRobot.RADIUS;
	}

	public int stage() {
		return data.get(DATA_STAGE);
	}

	public boolean waxed() {
		return data.get(DATA_WAXED) != 0;
	}

	public int selected() {
		return data.get(DATA_SELECTED);
	}

	public int robots() {
		return data.get(DATA_ROBOTS);
	}

	/** Qué robot va en cada pestaña. */
	public RobotType type(int tab) {
		if (tab >= 15) {
			return RobotType.CLEANER;
		}
		if ((data.get(DATA_MECHANICS) & 1 << tab) != 0) {
			return RobotType.MECHANIC;
		}
		if ((data.get(DATA_GUARDIANS) & 1 << tab) != 0) {
			return RobotType.GUARDIAN;
		}
		return (data.get(DATA_HARVESTERS) & 1 << tab) != 0 ? RobotType.HARVESTER : RobotType.CLEANER;
	}

	public BlockPos pos() {
		return pos;
	}

	public boolean hasRobot() {
		return data.get(DATA_ROBOT) != 0;
	}

	/** Botón "Restablecer posición". */
	public static final int BUTTON_RESET = 0;

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (!(player.level() instanceof net.minecraft.server.level.ServerLevel server)) {
			return false;
		}
		if (id >= BUTTON_TAB) {
			selected[0] = id - BUTTON_TAB;
			return true;
		}
		var state = server.getBlockState(pos);
		if (id != BUTTON_RESET || !(state.getBlock() instanceof ChargerBlock)
				|| !(server.getBlockEntity(ChargerBlock.hangarOf(state, pos)) instanceof ChargerBlockEntity be)) {
			return false;
		}
		// Manda al robot elegido de vuelta a su baliza.
		int index = data.get(DATA_SELECTED);
		if (index < be.beacons().size() && server.getBlockEntity(be.beacons().get(index)) instanceof RobotBeaconBlockEntity beacon
				&& beacon.robot(server) != null) {
			beacon.robot(server).resetPosition();
		}
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		ItemStack result = ItemStack.EMPTY;
		Slot slot = slots.get(index);
		if (slot.hasItem()) {
			ItemStack stack = slot.getItem();
			result = stack.copy();
			int up = ChargerBlockEntity.UPGRADE_SLOTS;
			if (index < up) {
				if (!moveItemStackTo(stack, up, slots.size(), true)) {
					return ItemStack.EMPTY;
				}
			} else if (!moveItemStackTo(stack, 0, up, false)) {
				return ItemStack.EMPTY;
			}
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
		}
		return result;
	}

	@Override
	public boolean stillValid(Player player) {
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
