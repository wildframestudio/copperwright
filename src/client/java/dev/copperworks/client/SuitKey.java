package dev.copperworks.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.copperworks.item.MechArmorItem;
import dev.copperworks.net.UnequipPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;

/** Quitarse la armadura mecánica con su tecla (H). */
final class SuitKey {
	private SuitKey() {
	}

	private static boolean wearing(Minecraft client) {
		if (client.player == null) {
			return false;
		}
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			if (client.player.getItemBySlot(slot).getItem() instanceof MechArmorItem) {
				return true;
			}
		}
		return false;
	}

	static void register(KeyMapping.Category category) {
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.copperworks.unequip", InputConstants.KEY_H, category));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) {
				if (wearing(client)) {
					ClientPlayNetworking.send(new UnequipPayload());
				}
			}
		});
	}
}
