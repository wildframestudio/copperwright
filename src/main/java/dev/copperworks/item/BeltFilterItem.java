package dev.copperworks.item;

import dev.copperworks.block.BeltFilterItemMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/**
 * El filtro de cinta: apunta hasta 9 objetos (sin gastarlos). Metido en una salida del divisor inteligente, esa salida
 * deja pasar cualquiera de ellos.
 */
public class BeltFilterItem extends Item {
	public BeltFilterItem(Properties properties) {
		super(properties);
	}

	/** ¿Este objeto pasa por un hueco de filtro que tiene puesto {@code filter} (un filtro o un objeto suelto)? */
	public static boolean matches(ItemStack filter, ItemStack stack) {
		if (filter.getItem() instanceof BeltFilterItem) {
			return filter.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
					.anyMatch(wanted -> ItemStack.isSameItem(wanted, stack));
		}
		return ItemStack.isSameItem(filter, stack);
	}

	/** Lo que pide un hueco de filtro, en corto: el objeto suelto o los primeros del filtro. */
	public static Component describe(ItemStack filter) {
		if (!(filter.getItem() instanceof BeltFilterItem)) {
			return filter.getHoverName();
		}
		var wanted = filter.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
		if (wanted.isEmpty()) {
			return filter.getHoverName();
		}
		var names = Component.empty();
		for (int i = 0; i < Math.min(3, wanted.size()); i++) {
			names.append(i == 0 ? Component.empty() : Component.literal(", ")).append(wanted.get(i).getHoverName());
		}
		return wanted.size() > 3 ? names.append(" +" + (wanted.size() - 3)) : names;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) {
			ItemStack held = player.getItemInHand(hand);
			serverPlayer.openMenu(new ExtendedMenuProvider<Boolean>() {
				@Override
				public Boolean getScreenOpeningData(ServerPlayer opener) {
					return hand == InteractionHand.OFF_HAND;
				}

				@Override
				public Component getDisplayName() {
					return held.getHoverName();
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player opener) {
					return new BeltFilterItemMenu(id, inventory, hand == InteractionHand.OFF_HAND);
				}
			});
		}
		return InteractionResult.SUCCESS;
	}
}
