package dev.copperworks.item;

import java.util.Map;
import java.util.WeakHashMap;

import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.entity.MechSuit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * La armadura es un conjunto: si a quien la lleva le quitan cualquier pieza, sale entero de ella y queda de pie
 * a su lado. No hay piezas sueltas: ni en el inventario ni tiradas por el suelo.
 */
public final class SuitIntegrity {
	/** Lo que llevaba puesto cada jugador en el tick anterior. */
	private static final Map<ServerPlayer, ItemStack[]> WORN = new WeakHashMap<>();

	private SuitIntegrity() {
	}

	/** Lo llama el mod cuando él mismo quita la armadura (estación, tecla, muerte), para no contarlo. */
	public static void forget(ServerPlayer player) {
		WORN.remove(player);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(SuitIntegrity::check));
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item && item.getItem().getItem() instanceof MechArmorItem) {
				level.getServer().execute(item::discard);
			}
		});
	}

	private static void check(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		ItemStack[] before = WORN.get(player);
		boolean removed = false;
		if (before != null) {
			for (int i = 0; i < 4; i++) {
				removed |= before[i] != null && !(player.getItemBySlot(ArmorStationBlockEntity.SLOTS[i]).getItem() instanceof MechArmorItem);
			}
		}
		if (removed) {
			// Las piezas que faltan vuelven a su sitio para que la armadura salga completa.
			for (int i = 0; i < 4; i++) {
				var slot = ArmorStationBlockEntity.SLOTS[i];
				ItemStack now = player.getItemBySlot(slot);
				if (before[i] != null && !(now.getItem() instanceof MechArmorItem)) {
					if (!now.isEmpty() && !player.getInventory().add(now.copy())) {
						player.drop(now.copy(), false);
					}
					player.setItemSlot(slot, before[i]);
				}
			}
			discardLoose(player);
			MechSuit.eject(player);
			return;
		}
		discardLoose(player);
		ItemStack[] worn = new ItemStack[4];
		boolean any = false;
		for (int i = 0; i < 4; i++) {
			ItemStack stack = player.getItemBySlot(ArmorStationBlockEntity.SLOTS[i]);
			if (stack.getItem() instanceof MechArmorItem) {
				worn[i] = stack.copy();
				any = true;
			}
		}
		if (any) {
			WORN.put(player, worn);
		} else {
			WORN.remove(player);
		}
	}

	private static void discardLoose(ServerPlayer player) {
		boolean changed = false;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getNonEquipmentItems().size(); i++) {
			if (inventory.getNonEquipmentItems().get(i).getItem() instanceof MechArmorItem) {
				inventory.setItem(i, ItemStack.EMPTY);
				changed = true;
			}
		}
		if (player.getOffhandItem().getItem() instanceof MechArmorItem) {
			player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
			changed = true;
		}
		if (player.containerMenu.getCarried().getItem() instanceof MechArmorItem) {
			player.containerMenu.setCarried(ItemStack.EMPTY);
			changed = true;
		}
		if (changed) {
			player.containerMenu.broadcastFullState();
		}
	}
}
