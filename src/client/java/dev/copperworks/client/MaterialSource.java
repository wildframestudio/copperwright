package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Dónde se consigue cada material, para explicarlo en los planos y en la terminal. */
public final class MaterialSource {
	private MaterialSource() {
	}

	public static Component of(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null && data.copyTag().getBooleanOr("AnyOf", false)) {
			return Component.translatable("gui.copperworks.source.any");
		}
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		String where = "vanilla";
		if (id.getNamespace().equals(CopperWorks.MOD_ID)) {
			where = switch (id.getPath()) {
				case "copper_plate", "iron_plate", "gold_plate" -> "press";
				case "crushed_copper", "crushed_iron", "crushed_gold" -> "crusher";
				case "motor", "circuit", "robot_core", "jetpack" -> "assembler";
				default -> "table";
			};
		}
		return Component.translatable("gui.copperworks.source." + where);
	}
}
