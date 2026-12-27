package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import dev.copperworks.item.MechArmorItem;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** La parte del servidor de la armadura mecánica: gasta aire, oxida las piezas y da el bono del conjunto. */
public final class Jetpack {
	private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Cada segundo puesta, una posibilidad entre tantas de subir una fase de óxido (unos 20 minutos). */
	private static final int RUST_CHANCE = 1200;

	private Jetpack() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ThrustPayload.TYPE, ThrustPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ThrustPayload.TYPE, (payload, context) -> thrust(context.player()));
		PayloadTypeRegistry.serverboundPlay().register(UnequipPayload.TYPE, UnequipPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(UnequipPayload.TYPE, (payload, context) -> unequip(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				wear(player);
			}
		});
	}

	private static void unequip(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || player.isPassenger()) {
			return;
		}
		if (!player.onGround() && !player.isInWater()) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.copperworks.suit.ground"));
			return;
		}
		dev.copperworks.entity.MechSuit.eject(player);
	}

	private static void thrust(ServerPlayer player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof MechArmorItem) || MechArmorItem.air(chest) <= 0 || player.onGround() || player.isSpectator()) {
			return;
		}
		player.resetFallDistance();
		dev.copperworks.guide.Guide.award(player, "jetpack");
		if (!player.hasInfiniteMaterials()) {
			// Oxidada gasta más: cada fase añade un cuarto.
			int extra = player.getRandom().nextInt(4) < MechArmorItem.stage(chest) ? 1 : 0;
			MechArmorItem.setAir(chest, MechArmorItem.air(chest) - 1 - extra);
		}
		ServerLevel level = (ServerLevel) player.level();
		if (player.tickCount % 6 == 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25f, 1.6f);
		}
	}

	private static void wear(ServerPlayer player) {
		int worn = 0;
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!(stack.getItem() instanceof MechArmorItem armor)) {
				continue;
			}
			worn++;
			if (!player.hasInfiniteMaterials() && !MechArmorItem.waxed(stack) && MechArmorItem.stage(stack) < 3
					&& player.getRandom().nextInt(RUST_CHANCE) == 0) {
				armor.setStage(stack, MechArmorItem.stage(stack) + 1);
			}
		}
		// Con el conjunto completo, la mitad de daño por caída.
		AttributeInstance fall = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
		if (fall == null) {
			return;
		}
		if (worn == ARMOR.length) {
			fall.addOrUpdateTransientModifier(new AttributeModifier(CopperWorks.id("mech_set"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			fall.removeModifier(CopperWorks.id("mech_set"));
		}
	}
}
