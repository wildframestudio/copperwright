package dev.copperworks.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Tanque de aire comprimido: se llena en el compresor y la barra dice cuánto le queda. */
public class AirTankItem extends Item {
	/** Unidades de aire: una por tick de vuelo, o sea, 30 segundos. */
	public static final int CAPACITY = 600;

	public AirTankItem(Properties properties) {
		super(properties);
	}

	public static int air(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? 0 : data.copyTag().getIntOr("Air", 0);
	}

	public static void setAir(ItemStack stack, int air) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("Air", Math.max(0, Math.min(CAPACITY, air))));
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13f * air(stack) / CAPACITY);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0x8FD8FF;
	}
}
