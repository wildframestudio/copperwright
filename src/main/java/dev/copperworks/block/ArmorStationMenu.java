package dev.copperworks.block;

import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Panel de la estación: lo que cuesta la armadura y el botón para fabricarla. */
public class ArmorStationMenu extends AbstractContainerMenu {
	private final BlockPos pos;
	private final Level level;
	private final DataSlot holding = DataSlot.standalone();

	public ArmorStationMenu(int id, Inventory inv, BlockPos pos) {
		super(ModMenus.ARMOR_STATION, id);
		this.pos = pos;
		this.level = inv.player.level();
		addStandardInventorySlots(inv, 29, 129);
		addDataSlot(holding);
		refresh();
	}

	private void refresh() {
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ArmorStationBlockEntity station) {
			holding.set(station.holding() ? 1 : 0);
		}
	}

	@Override
	public void broadcastChanges() {
		refresh();
		super.broadcastChanges();
	}

	public BlockPos pos() {
		return pos;
	}

	public boolean holding() {
		return holding.get() != 0;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		return id == 0 && player instanceof ServerPlayer serverPlayer
				&& level.getBlockEntity(pos) instanceof ArmorStationBlockEntity station && station.craft(serverPlayer);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!level.isClientSide() && !(level.getBlockState(pos).getBlock() instanceof ArmorStationBlock)) {
			return false;
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
