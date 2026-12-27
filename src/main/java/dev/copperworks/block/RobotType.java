package dev.copperworks.block;

import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Robots que se pueden crear en una baliza y lo que cuesta cada uno. */
public enum RobotType {
	CLEANER,
	HARVESTER,
	GUARDIAN,
	MECHANIC;

	public List<ItemStack> cost() {
		return switch (this) {
			case HARVESTER -> List.of(new ItemStack(Items.COPPER_BLOCK, 1), new ItemStack(ModItems.COPPER_PLATE, 2), new ItemStack(Items.REDSTONE, 1), new ItemStack(Items.IRON_HOE, 1));
			case GUARDIAN -> List.of(new ItemStack(Items.COPPER_BLOCK, 1), new ItemStack(ModItems.COPPER_PLATE, 4), new ItemStack(Items.REDSTONE, 1), new ItemStack(Items.IRON_SWORD, 1));
			case CLEANER -> List.of(new ItemStack(Items.COPPER_INGOT, 4), new ItemStack(ModItems.COPPER_PLATE, 2), new ItemStack(Items.REDSTONE, 1));
			case MECHANIC -> List.of(new ItemStack(Items.COPPER_BLOCK, 1), new ItemStack(ModItems.COPPER_PLATE, 4), new ItemStack(Items.REDSTONE, 1), new ItemStack(ModItems.COPPER_WRENCH, 1));
		};
	}

	public EntityType<? extends CleanerRobot> entity() {
		return switch (this) {
			case HARVESTER -> ModEntities.HARVESTER_ROBOT;
			case GUARDIAN -> ModEntities.GUARDIAN_ROBOT;
			case CLEANER -> ModEntities.CLEANER_ROBOT;
			case MECHANIC -> ModEntities.MECHANIC_ROBOT;
		};
	}

	/** En creativo sale gratis. */
	public boolean canPay(Player player) {
		return player.hasInfiniteMaterials()
				|| cost().stream().allMatch(c -> player.getInventory().countItem(c.getItem()) >= c.getCount());
	}

	void pay(Player player) {
		for (ItemStack price : cost()) {
			player.getInventory().clearOrCountMatchingItems(s -> s.is(price.getItem()), price.getCount(), player.inventoryMenu.getCraftSlots());
		}
	}
}
