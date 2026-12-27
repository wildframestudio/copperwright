package dev.copperworks.item;

import java.util.function.Consumer;

import dev.copperworks.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Pieza de la armadura del Caballero de Cobre. Con las cuatro puestas y su espada en la mano se pueden usar sus poderes
 * ({@link KnightPowers}). Se oxida como el cobre (los poderes tardan más en recargar) y se encera con un panal.
 */
public class KnightArmorItem extends Item {
	/** Una fase de óxido cada hora de media. */
	private static final int OXIDIZE_CHANCE = 72000;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	public KnightArmorItem(Properties properties) {
		super(properties);
	}

	/** ¿Lleva las cuatro piezas? */
	public static boolean wearing(LivingEntity entity) {
		for (EquipmentSlot slot : SLOTS) {
			if (!(entity.getItemBySlot(slot).getItem() instanceof KnightArmorItem)) {
				return false;
			}
		}
		return true;
	}

	/** El óxido medio de las cuatro piezas, de 0 a 3. */
	public static float rust(LivingEntity entity) {
		float total = 0;
		for (EquipmentSlot slot : SLOTS) {
			total += stage(entity.getItemBySlot(slot));
		}
		return total / SLOTS.length;
	}

	public static int stage(ItemStack stack) {
		return stack.getOrDefault(ModComponents.OXIDATION, 0);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		if (!stack.getOrDefault(ModComponents.WAXED, false) && stage(stack) < 3 && level.getRandom().nextInt(OXIDIZE_CHANCE) == 0) {
			stack.set(ModComponents.OXIDATION, stage(stack) + 1);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("item.copperworks.knight_armor.powers").withStyle(ChatFormatting.AQUA));
		if (stage(stack) > 0) {
			lines.accept(Component.translatable("item.copperworks.knight_sword.oxidation." + stage(stack)).withStyle(ChatFormatting.DARK_GREEN));
		}
		if (stack.getOrDefault(ModComponents.WAXED, false)) {
			lines.accept(Component.translatable("item.copperworks.knight_sword.waxed").withStyle(ChatFormatting.GRAY));
		}
	}
}
