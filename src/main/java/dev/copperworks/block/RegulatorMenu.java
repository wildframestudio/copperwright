package dev.copperworks.block;

import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Panel del regulador: cada botón es una posición del slider. */
public class RegulatorMenu extends AbstractContainerMenu {
	private final BlockPos pos;
	private final Level level;

	/** Abierto con el mando: no hace falta estar cerca. */
	private final boolean remote;
	/** El cliente puede no tener cargado el bloque (con el mando), así que posición y salida viajan con el panel. */
	private final DataSlot setting = DataSlot.standalone();
	private final DataSlot output = DataSlot.standalone();

	public RegulatorMenu(int id, Inventory inv, BlockPos pos) {
		this(id, inv, pos, false);
	}

	public RegulatorMenu(int id, Inventory inv, BlockPos pos, boolean remote) {
		super(ModMenus.REGULATOR, id);
		this.pos = pos;
		this.level = inv.player.level();
		this.remote = remote;
		addDataSlot(setting);
		addDataSlot(output);
		refresh();
	}

	private void refresh() {
		if (level.isClientSide()) {
			return;
		}
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof RegulatorBlock) {
			setting.set(RegulatorBlock.limit(level.getBlockEntity(pos), state));
			output.set(Kinetics.rpm(level, pos));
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

	public int setting() {
		return setting.get();
	}

	public int output() {
		return output.get();
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		BlockState state = level.getBlockState(pos);
		// El botón es directamente el tope en RPM.
		if (level.isClientSide() || id < 0 || id > Kinetics.MAX_RPM || !(state.getBlock() instanceof RegulatorBlock)
				|| level.getBlockEntity(pos) == null) {
			return false;
		}
		level.getBlockEntity(pos).setAttached(Kinetics.LIMIT, id);
		level.getBlockEntity(pos).setChanged();
		KineticNetwork.sync(level, pos);
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!level.isClientSide() && !(level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof RegulatorBlock)) {
			return false;
		}
		if (remote) {
			return player.getMainHandItem().is(ModItems.REGULATOR_REMOTE) || player.getOffhandItem().is(ModItems.REGULATOR_REMOTE);
		}
		return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
	}
}
