package dev.copperworks.mixin;

import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.item.MechArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Al morir, la armadura mecánica puesta no se cae suelta: se queda de pie donde has muerto. */
@Mixin(Inventory.class)
public class InventoryMixin {
	@Shadow
	@Final
	public Player player;

	@Unique
	private final ItemStack[] copperworks$worn = new ItemStack[4];

	@Inject(method = "dropAll", at = @At("HEAD"))
	private void copperworks$hold(CallbackInfo info) {
		java.util.Arrays.fill(copperworks$worn, null);
		// En el vacío no habría dónde ir a buscarla: en ese caso se conserva puesta.
		if (player instanceof net.minecraft.server.level.ServerPlayer server && player.getY() >= player.level().getMinY()) {
			dev.copperworks.entity.MechSuit.leave(server);
			return;
		}
		for (int i = 0; i < 4; i++) {
			EquipmentSlot slot = ArmorStationBlockEntity.SLOTS[i];
			ItemStack stack = player.getItemBySlot(slot);
			copperworks$worn[i] = null;
			if (stack.getItem() instanceof MechArmorItem) {
				copperworks$worn[i] = stack;
				player.setItemSlot(slot, ItemStack.EMPTY);
			}
		}
	}

	@Inject(method = "dropAll", at = @At("RETURN"))
	private void copperworks$giveBack(CallbackInfo info) {
		for (int i = 0; i < 4; i++) {
			if (copperworks$worn[i] != null) {
				player.setItemSlot(ArmorStationBlockEntity.SLOTS[i], copperworks$worn[i]);
				copperworks$worn[i] = null;
			}
		}
	}
}
