package dev.copperworks.block;

import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.entity.MechanicRobot;
import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Panel de la baliza hospital: el cofre de placas, cuántos robots hay rotos y a quién está atendiendo el mecánico. */
public class HospitalMenu extends AbstractContainerMenu {
	/** Datos: robots rotos de la base, a quién atiende (tipo + 1), placas por robot y si hay robot mecánico. */
	private static final int BROKEN = 0, PATIENT = 1, COST = 2, ROBOT = 3, COUNT = 4;
	/** El botón de eliminar el mecánico. */
	public static final int REMOVE = 0;

	private final BlockPos pos;
	private final Player player;
	private final Container plates;
	private final ContainerData data;

	/** En el cliente. */
	public HospitalMenu(int id, Inventory inv, BlockPos pos) {
		super(ModMenus.HOSPITAL, id);
		this.pos = pos;
		this.player = inv.player;
		Container found = null;
		ContainerData live = null;
		if (inv.player.level() instanceof ServerLevel server && server.getBlockEntity(pos) instanceof RobotBeaconBlockEntity beacon) {
			found = beacon;
			live = watch(server, beacon);
		}
		this.plates = found != null ? found : new SimpleContainer(RobotBeaconBlockEntity.PLATE_SLOTS);
		this.data = live != null ? live : new SimpleContainerData(COUNT);
		for (int col = 0; col < RobotBeaconBlockEntity.PLATE_SLOTS; col++) {
			addSlot(new Slot(plates, col, 8 + col * 18, 72) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return stack.is(ModItems.COPPER_PLATE);
				}
			});
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 118 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inv, col, 8 + col * 18, 176));
		}
		addDataSlots(data);
	}

	private static ContainerData watch(ServerLevel level, RobotBeaconBlockEntity beacon) {
		return new ContainerData() {
			@Override
			public int get(int i) {
				MechanicRobot mine = beacon.robot(level) instanceof MechanicRobot m ? m : null;
				CleanerRobot patient = mine == null ? null : mine.patient();
				return switch (i) {
					case BROKEN -> MechanicRobot.brokenRobots(level, beacon).size();
					case PATIENT -> patient == null ? 0 : patient.robotType().ordinal() + 1;
					case COST -> MechanicRobot.plateCost(level, beacon);
					default -> mine == null ? 0 : mine.isBroken() ? 2 : 1;
				};
			}

			@Override
			public void set(int i, int value) {
			}

			@Override
			public int getCount() {
				return COUNT;
			}
		};
	}

	public int plates() {
		int total = 0;
		for (int i = 0; i < RobotBeaconBlockEntity.PLATE_SLOTS; i++) {
			total += slots.get(i).getItem().getCount();
		}
		return total;
	}

	public int broken() {
		return data.get(BROKEN);
	}

	/** El robot al que está yendo o reparando, o nada. */
	public RobotType patient() {
		int value = data.get(PATIENT);
		return value > 0 && value <= RobotType.values().length ? RobotType.values()[value - 1] : null;
	}

	public int cost() {
		return data.get(COST);
	}

	/** El propio mecánico está roto: hay que arreglarlo con la llave inglesa. */
	public boolean mechanicBroken() {
		return data.get(ROBOT) == 2;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		return id == REMOVE && player instanceof ServerPlayer && player.level().getBlockEntity(pos) instanceof RobotBeaconBlockEntity beacon
				&& beacon.remove(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack result = stack.copy();
		int chest = RobotBeaconBlockEntity.PLATE_SLOTS;
		if (index < chest) {
			if (!moveItemStackTo(stack, chest, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (!stack.is(ModItems.COPPER_PLATE) || !moveItemStackTo(stack, 0, chest, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return result;
	}

	@Override
	public boolean stillValid(Player player) {
		// Si le quitan el mecánico, el panel se cierra.
		if (!player.level().isClientSide()
				&& !(player.level().getBlockEntity(pos) instanceof RobotBeaconBlockEntity beacon && beacon.type() == RobotType.MECHANIC)) {
			return false;
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
