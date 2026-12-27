package dev.copperworks.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;

/**
 * Los planos que se pueden dibujar en la mesa, en data/&lt;mod&gt;/blueprint_design/*.json: qué fabrican, qué materiales
 * básicos cuestan, los puntos del dibujo y qué hay que haber conseguido antes.
 */
public final class BlueprintDesigns {
	/** Cuántos materiales distintos caben en la mesa. */
	public static final int MAX_MATERIALS = 4;

	public record Design(Item result, Item requires, int ink, int order, List<AssemblerRecipes.Part> materials, List<List<Integer>> points) {
		static final Codec<Design> CODEC = RecordCodecBuilder.create(i -> i.group(
				BuiltInRegistries.ITEM.byNameCodec().fieldOf("result").forGetter(Design::result),
				BuiltInRegistries.ITEM.byNameCodec().fieldOf("requires").forGetter(Design::requires),
				ExtraCodecs.POSITIVE_INT.optionalFieldOf("ink", 1).forGetter(Design::ink),
				Codec.INT.optionalFieldOf("order", 0).forGetter(Design::order),
				AssemblerRecipes.Part.CODEC.listOf(1, MAX_MATERIALS).fieldOf("materials").forGetter(Design::materials),
				Codec.INT.listOf(2, 2).listOf(3, 32).fieldOf("points").forGetter(Design::points)).apply(i, Design::new));

		/** El nombre del resultado: el mismo del archivo, del plano y del logro que lo desbloquea. */
		public Identifier id() {
			return BuiltInRegistries.ITEM.getKey(result);
		}
	}

	private static List<Design> all = List.of();

	private BlueprintDesigns() {
	}

	public static List<Design> all() {
		return all;
	}

	public static void init() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(CopperWorks.id("blueprint_design"),
				new SimpleJsonResourceReloadListener<Design>(Design.CODEC, FileToIdConverter.json("blueprint_design")) {
					@Override
					protected void apply(Map<Identifier, Design> found, ResourceManager manager, ProfilerFiller profiler) {
						List<Design> list = new ArrayList<>(found.values());
						list.sort(Comparator.comparingInt(Design::order));
						all = List.copyOf(list);
					}
				});
	}
}
