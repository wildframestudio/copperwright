package dev.copperworks.block;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import dev.copperworks.registry.ModItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Recetas del triturador. De momento están en código; más adelante se pueden pasar a JSON.
 * Cada receta da una cantidad fija y, con cierta probabilidad, una unidad extra.
 */
public final class CrusherRecipes {
	public record Result(Supplier<Item> item, int count, float bonusChance) {
		public ItemStack roll(RandomSource random) {
			int total = count + (random.nextFloat() < bonusChance ? 1 : 0);
			return new ItemStack(item.get(), total);
		}
	}

	private static final Map<Item, Result> RECIPES = new LinkedHashMap<>();

	private CrusherRecipes() {
	}

	public static void init() {
		// Minerales en bruto: 1 triturado + 50% de uno extra. Se funden igual que el bruto.
		add(Items.RAW_IRON, () -> ModItems.CRUSHED_IRON, 1, 0.5f);
		add(Items.RAW_COPPER, () -> ModItems.CRUSHED_COPPER, 1, 0.5f);
		add(Items.RAW_GOLD, () -> ModItems.CRUSHED_GOLD, 1, 0.5f);
		// Bloques de mena (con toque de seda): 2 triturados + 50% de uno extra.
		add(Items.IRON_ORE, () -> ModItems.CRUSHED_IRON, 2, 0.5f);
		add(Items.DEEPSLATE_IRON_ORE, () -> ModItems.CRUSHED_IRON, 2, 0.5f);
		add(Items.COPPER_ORE, () -> ModItems.CRUSHED_COPPER, 2, 0.5f);
		add(Items.DEEPSLATE_COPPER_ORE, () -> ModItems.CRUSHED_COPPER, 2, 0.5f);
		add(Items.GOLD_ORE, () -> ModItems.CRUSHED_GOLD, 2, 0.5f);
		add(Items.DEEPSLATE_GOLD_ORE, () -> ModItems.CRUSHED_GOLD, 2, 0.5f);
		// Carbón, lapislázuli, redstone y diamante salen ya sin fundir, con algo más que picando a mano.
		add(Items.COAL_ORE, () -> Items.COAL, 2, 0.5f);
		add(Items.DEEPSLATE_COAL_ORE, () -> Items.COAL, 2, 0.5f);
		add(Items.LAPIS_ORE, () -> Items.LAPIS_LAZULI, 8, 0.5f);
		add(Items.DEEPSLATE_LAPIS_ORE, () -> Items.LAPIS_LAZULI, 8, 0.5f);
		add(Items.REDSTONE_ORE, () -> Items.REDSTONE, 6, 0.5f);
		add(Items.DEEPSLATE_REDSTONE_ORE, () -> Items.REDSTONE, 6, 0.5f);
		add(Items.DIAMOND_ORE, () -> Items.DIAMOND, 1, 0.5f);
		add(Items.DEEPSLATE_DIAMOND_ORE, () -> Items.DIAMOND, 1, 0.5f);
		// Piedra: cadena clásica de molienda.
		add(Items.COBBLESTONE, () -> Items.GRAVEL, 1, 0f);
		add(Items.GRAVEL, () -> Items.SAND, 1, 0.1f);
		add(Items.BONE, () -> Items.BONE_MEAL, 4, 0.5f);
	}

	private static void add(Item input, Supplier<Item> output, int count, float bonus) {
		RECIPES.put(input, new Result(output, count, bonus));
	}

	public static Result get(ItemStack stack) {
		return stack.isEmpty() ? null : RECIPES.get(stack.getItem());
	}

	/** Todas, para enseñarlas en el manual. */
	public static Map<Item, Result> all() {
		return java.util.Collections.unmodifiableMap(RECIPES);
	}

	public static boolean hasRecipe(ItemStack stack) {
		return get(stack) != null;
	}
}
