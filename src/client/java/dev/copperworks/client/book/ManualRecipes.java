package dev.copperworks.client.book;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Las recetas del mod leídas de su propio jar (el juego solo manda al cliente las que ya ha desbloqueado cada uno). Cada
 * hueco es la lista de cosas que valen, para ir pasándolas si es un grupo.
 */
public final class ManualRecipes {
	/** {@code station} dice con qué se hace; {@code grid} son los huecos de la mesa (o el único de horno o cortapiedras). */
	record Crafting(ItemStack station, List<List<ItemStack>> grid, ItemStack result) {
		boolean isTable() {
			return grid.size() == 9;
		}
	}

	private ManualRecipes() {
	}

	/** La receta con ese nombre, o null si no está. */
	static Crafting crafting(String name) {
		JsonObject json = load("recipe", name);
		if (json == null) {
			return null;
		}
		String type = json.get("type").getAsString();
		ItemStack result = result(json.get("result"));
		return switch (type) {
			case "minecraft:crafting_shaped" -> {
				JsonArray pattern = json.getAsJsonArray("pattern");
				JsonObject key = json.getAsJsonObject("key");
				List<List<ItemStack>> grid = empty();
				for (int row = 0; row < pattern.size(); row++) {
					String line = pattern.get(row).getAsString();
					for (int column = 0; column < line.length(); column++) {
						String symbol = String.valueOf(line.charAt(column));
						if (key.has(symbol)) {
							grid.set(row * 3 + column, choices(key.get(symbol)));
						}
					}
				}
				yield new Crafting(new ItemStack(Items.CRAFTING_TABLE), grid, result);
			}
			case "minecraft:crafting_shapeless" -> {
				List<List<ItemStack>> grid = empty();
				JsonArray ingredients = json.getAsJsonArray("ingredients");
				for (int i = 0; i < ingredients.size(); i++) {
					grid.set(i, choices(ingredients.get(i)));
				}
				yield new Crafting(new ItemStack(Items.CRAFTING_TABLE), grid, result);
			}
			case "minecraft:crafting_transmute" -> {
				List<List<ItemStack>> grid = empty();
				grid.set(0, choices(json.get("input")));
				grid.set(1, choices(json.get("material")));
				yield new Crafting(new ItemStack(Items.CRAFTING_TABLE), grid, result);
			}
			case "minecraft:smelting", "minecraft:blasting" -> new Crafting(
					new ItemStack(type.equals("minecraft:blasting") ? Items.BLAST_FURNACE : Items.FURNACE),
					List.of(choices(json.get("ingredient"))), result);
			case "minecraft:stonecutting" -> new Crafting(new ItemStack(Items.STONECUTTER), List.of(choices(json.get("ingredient"))), result);
			default -> null;
		};
	}

	/** Receta de la ensambladora: ingredientes con su cantidad, resultado y tiempo en ticks. */
	public record Assembly(List<List<ItemStack>> ingredients, ItemStack result, int time) {
	}

	public static Assembly assembly(String result) {
		JsonObject json = load("assembler_recipe", result);
		if (json == null) {
			return null;
		}
		return new Assembly(parts(json.getAsJsonArray("ingredients")), result(json.get("result")),
				json.has("time") ? json.get("time").getAsInt() : 120);
	}

	/** El plano de la mesa: materiales, tinta que cuesta dibujarlo y la máquina que hay que tener antes. */
	public record Design(List<List<ItemStack>> materials, int ink, ItemStack requires) {
	}

	public static Design design(String result) {
		JsonObject json = load("blueprint_design", result);
		return json == null ? null
				: new Design(parts(json.getAsJsonArray("materials")), json.has("ink") ? json.get("ink").getAsInt() : 1,
						new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(json.get("requires").getAsString()))));
	}

	private static List<List<ItemStack>> parts(JsonArray array) {
		List<List<ItemStack>> out = new ArrayList<>();
		for (JsonElement element : array) {
			JsonObject part = element.getAsJsonObject();
			int count = part.has("count") ? part.get("count").getAsInt() : 1;
			out.add(choices(part.get("item")).stream().map(stack -> stack.copyWithCount(count)).toList());
		}
		return out;
	}

	private static List<List<ItemStack>> empty() {
		List<List<ItemStack>> grid = new ArrayList<>(9);
		for (int i = 0; i < 9; i++) {
			grid.add(List.of());
		}
		return grid;
	}

	private static List<ItemStack> choices(JsonElement element) {
		List<ItemStack> out = new ArrayList<>();
		if (element.isJsonArray()) {
			element.getAsJsonArray().forEach(e -> out.addAll(choices(e)));
			return out;
		}
		String id = element.getAsString();
		if (id.startsWith("#")) {
			TagKey<Item> tag = TagKey.create(Registries.ITEM, Identifier.parse(id.substring(1)));
			BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> out.add(new ItemStack(holder.value())));
		} else {
			out.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
		}
		return out;
	}

	private static ItemStack result(JsonElement element) {
		JsonObject object = element.getAsJsonObject();
		String id = object.has("id") ? object.get("id").getAsString() : object.get("item").getAsString();
		int count = object.has("count") ? object.get("count").getAsInt() : 1;
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
	}

	private static JsonObject load(String folder, String name) {
		try (InputStream in = ManualRecipes.class.getResourceAsStream("/data/copperworks/" + folder + "/" + name + ".json")) {
			return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			return null;
		}
	}
}
