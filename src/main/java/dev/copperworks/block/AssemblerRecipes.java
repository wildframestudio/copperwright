package dev.copperworks.block;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Recetas de la ensambladora, en data/&lt;mod&gt;/assembler_recipe/*.json. Cada resultado tiene una sola receta: el plano
 * solo apunta al objeto que se quiere fabricar.
 */
public final class AssemblerRecipes {
	/** Cuántos ingredientes distintos caben en el panel. */
	public static final int MAX_INGREDIENTS = 6;

	/** Un ingrediente: un objeto ("minecraft:redstone") o una etiqueta ("#minecraft:planks"). */
	public record Part(String item, int count) {
		static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("item").forGetter(Part::item),
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Part::count)).apply(i, Part::new));

		private TagKey<Item> tag() {
			return item.startsWith("#") ? TagKey.create(Registries.ITEM, Identifier.parse(item.substring(1))) : null;
		}

		public boolean matches(ItemStack stack) {
			TagKey<Item> tag = tag();
			return tag != null ? stack.is(tag) : BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(Identifier.parse(item));
		}

		/** Para dibujarlo en el panel. */
		public ItemStack icon() {
			TagKey<Item> tag = tag();
			if (tag == null) {
				return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)), count);
			}
			for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
				ItemStack icon = new ItemStack(holder.value(), count);
				// Para que el panel y el plano digan que vale cualquiera del grupo.
				CustomData.update(DataComponents.CUSTOM_DATA, icon, data -> data.putBoolean("AnyOf", true));
				return icon;
			}
			return ItemStack.EMPTY;
		}
	}

	public record Output(Item item, int count) {
		static final Codec<Output> CODEC = RecordCodecBuilder.create(i -> i.group(
				BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(Output::item),
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Output::count)).apply(i, Output::new));
	}

	/** {@code time} es lo que tarda a potencia 1, en ticks. */
	public record Recipe(List<Part> ingredients, Output result, int time) {
		static final Codec<Recipe> CODEC = RecordCodecBuilder.create(i -> i.group(
				Part.CODEC.listOf(1, MAX_INGREDIENTS).fieldOf("ingredients").forGetter(Recipe::ingredients),
				Output.CODEC.fieldOf("result").forGetter(Recipe::result),
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("time", 120).forGetter(Recipe::time)).apply(i, Recipe::new));

		public ItemStack output() {
			return new ItemStack(result.item(), result.count());
		}
	}

	private static Map<Identifier, Recipe> byResult = Map.of();

	private AssemblerRecipes() {
	}

	public static Recipe forResult(Identifier result) {
		return result == null ? null : byResult.get(result);
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(CopperWorks.id("assembler_recipe"),
				new SimpleJsonResourceReloadListener<Recipe>(Recipe.CODEC, FileToIdConverter.json("assembler_recipe")) {
					@Override
					protected void apply(Map<Identifier, Recipe> found, ResourceManager manager, ProfilerFiller profiler) {
						Map<Identifier, Recipe> map = new HashMap<>();
						found.values().forEach(r -> map.put(BuiltInRegistries.ITEM.getKey(r.result().item()), r));
						byResult = map;
					}
				});
	}
}
