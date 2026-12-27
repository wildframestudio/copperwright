package dev.copperworks.block;

import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Panel de la baliza: elegir qué robot crear y pagarlo. */
public class BeaconMenu extends AbstractContainerMenu {
	private final BlockPos pos;
	private final Level level;
	private final DataSlot paired = DataSlot.standalone();
	private final DataSlot type = DataSlot.standalone();

	public BeaconMenu(int id, Inventory inv, BlockPos pos) {
		super(ModMenus.ROBOT_BEACON, id);
		this.pos = pos;
		this.level = inv.player.level();
		addDataSlot(paired);
		addDataSlot(type);
		refresh();
	}

	private void refresh() {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RobotBeaconBlockEntity beacon) {
			paired.set(beacon.base() != null ? 1 : 0);
			type.set(beacon.type() == null ? 0 : beacon.type().ordinal() + 1);
		}
	}

	@Override
	public void broadcastChanges() {
		refresh();
		super.broadcastChanges();
	}

	public boolean paired() {
		return paired.get() != 0;
	}

	/** El tipo de robot ya creado en esta baliza, o nada. */
	public RobotType type() {
		int value = type.get();
		return value > 0 && value <= RobotType.values().length ? RobotType.values()[value - 1] : null;
	}

	/** El botón de eliminar el robot. */
	public static final int REMOVE = RobotType.values().length;

	/** Cada botón es un tipo de robot, y el último quita el que haya. */
	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (!(player instanceof ServerPlayer) || !(level.getBlockEntity(pos) instanceof RobotBeaconBlockEntity beacon)) {
			return false;
		}
		return id == REMOVE ? beacon.remove(player) : id >= 0 && id < REMOVE && beacon.buy(player, RobotType.values()[id]);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!level.isClientSide() && !(level.getBlockState(pos).getBlock() instanceof RobotBeaconBlock)) {
			return false;
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
