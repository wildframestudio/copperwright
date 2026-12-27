package dev.copperworks.item;

import dev.copperworks.CopperWorks;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Pieza de la armadura mecánica. En el inventario, con clic derecho: un panal la encera, un hacha le quita la
 * cera o el óxido. El tanque de aire se pone y se quita en la armadura vacía ({@link dev.copperworks.entity.MechSuit}).
 * El tanque del peto se guarda como sus datos: Tank (si lo lleva) y Air.
 */
public class MechArmorItem extends Item {
	private final EquipmentSlot slot;

	public MechArmorItem(EquipmentSlot slot, Properties properties) {
		super(properties);
		this.slot = slot;
	}

	private static CompoundTag data(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? new CompoundTag() : data.copyTag();
	}

	public static int stage(ItemStack stack) {
		return data(stack).getIntOr("Rust", 0);
	}

	public static boolean waxed(ItemStack stack) {
		return data(stack).getBooleanOr("Waxed", false);
	}

	public static boolean hasTank(ItemStack stack) {
		return data(stack).getBooleanOr("Tank", false);
	}

	public static int air(ItemStack stack) {
		return data(stack).getIntOr("Air", 0);
	}

	public static void setAir(ItemStack stack, int air) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("Air", Math.max(0, air)));
	}

	/** Cambia la fase de óxido y, con ella, el aspecto puesto y en el inventario. */
	public void setStage(ItemStack stack, int stage) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("Rust", stage));
		String suffix = stage == 0 ? "" : "_ox" + stage;
		ResourceKey<EquipmentAsset> asset = ResourceKey.create(EquipmentAssets.ROOT_ID, CopperWorks.id("copper_mech" + suffix));
		stack.set(DataComponents.EQUIPPABLE, Equippable.builder(slot).setEquipSound(SoundEvents.ARMOR_EQUIP_COPPER).setAsset(asset).build());
		String name = switch (slot) {
			case HEAD -> "mech_helmet";
			case CHEST -> "mech_chestplate";
			case LEGS -> "mech_leggings";
			default -> "mech_boots";
		};
		stack.set(DataComponents.ITEM_MODEL, CopperWorks.id(name + suffix));
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot where, ClickAction action, Player player, SlotAccess cursor) {
		// La pieza puesta no se puede sacar de su ranura, pero sí encerar, rascar o cambiarle el tanque.
		if (action != ClickAction.SECONDARY) {
			return false;
		}
		if (other.is(Items.HONEYCOMB) && !waxed(self)) {
			CustomData.update(DataComponents.CUSTOM_DATA, self, tag -> tag.putBoolean("Waxed", true));
			if (!player.hasInfiniteMaterials()) {
				other.shrink(1);
			}
			player.playSound(SoundEvents.HONEYCOMB_WAX_ON, 1f, 1f);
		} else if (other.is(ItemTags.AXES) && (waxed(self) || stage(self) > 0)) {
			if (waxed(self)) {
				CustomData.update(DataComponents.CUSTOM_DATA, self, tag -> tag.putBoolean("Waxed", false));
				player.playSound(SoundEvents.AXE_WAX_OFF, 1f, 1f);
			} else {
				setStage(self, stage(self) - 1);
				player.playSound(SoundEvents.AXE_SCRAPE, 1f, 1f);
			}
		} else {
			return false;
		}
		where.setChanged();
		return true;
	}

	/** Mete en el peto el tanque dado y devuelve el que llevaba (o nada). */
	public static ItemStack swapTank(ItemStack chest, ItemStack tank) {
		ItemStack old = takeTank(chest);
		int air = AirTankItem.air(tank);
		CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> {
			tag.putBoolean("Tank", true);
			tag.putInt("Air", air);
		});
		return old;
	}

	/** Saca el tanque del peto (vacío si no llevaba). */
	public static ItemStack takeTank(ItemStack chest) {
		if (!hasTank(chest)) {
			return ItemStack.EMPTY;
		}
		ItemStack tank = new ItemStack(ModItems.AIR_TANK);
		AirTankItem.setAir(tank, air(chest));
		CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> {
			tag.putBoolean("Tank", false);
			tag.putInt("Air", 0);
		});
		return tank;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return hasTank(stack) || super.isBarVisible(stack);
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return hasTank(stack) ? Math.round(13f * air(stack) / AirTankItem.CAPACITY) : super.getBarWidth(stack);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return hasTank(stack) ? 0x8FD8FF : super.getBarColor(stack);
	}
}
