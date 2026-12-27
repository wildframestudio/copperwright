package dev.copperworks.item;

import java.util.function.Predicate;

import dev.copperworks.link.LinkServer;
import dev.copperworks.link.Linking;
import dev.copperworks.registry.ModComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * El emparejador: la única forma de emparejar. Clic en lo que se configura, opción en la rueda y clic en el otro
 * extremo; clic al aire, cancela. Se oxida como el cobre (solo cambia de aspecto) y se encera con un panal.
 */
public class LinkerItem extends Item {
	/** Solo en el cliente: si ese bloque es un extremo de algún rayo de los que ve. */
	public static Predicate<BlockPos> clientKnows = pos -> false;
	private static final int OXIDIZE_CHANCE = 36000;

	public LinkerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || Linking.pending(stack) == null) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			LinkServer.cancel(server, stack);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		int stage = stack.getOrDefault(ModComponents.OXIDATION, 0);
		if (!stack.getOrDefault(ModComponents.WAXED, false) && stage < 3 && level.getRandom().nextInt(OXIDIZE_CHANCE) == 0) {
			stack.set(ModComponents.OXIDATION, stage + 1);
		}
	}
}
