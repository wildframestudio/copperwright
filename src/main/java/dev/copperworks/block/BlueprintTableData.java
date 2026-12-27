package dev.copperworks.block;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Lo que la pantalla de la mesa necesita saber al abrirse: los planos y cuáles puede dibujar ya este jugador. */
public record BlueprintTableData(BlockPos pos, List<View> designs) {
	public record View(ItemStack result, ItemStack requires, List<ItemStack> materials, int ink, List<List<Integer>> points, boolean unlocked) {
		static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
				ItemStack.STREAM_CODEC, View::result,
				ItemStack.STREAM_CODEC, View::requires,
				ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), View::materials,
				ByteBufCodecs.VAR_INT, View::ink,
				ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), View::points,
				ByteBufCodecs.BOOL, View::unlocked,
				View::new);
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintTableData> STREAM_CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, BlueprintTableData::pos,
			View.STREAM_CODEC.apply(ByteBufCodecs.list()), BlueprintTableData::designs,
			BlueprintTableData::new);

	/** En creativo se puede dibujar todo; en supervivencia, lo que diga su logro. */
	public static boolean unlocked(ServerPlayer player, BlueprintDesigns.Design design) {
		if (player.hasInfiniteMaterials()) {
			return true;
		}
		AdvancementHolder holder = player.level().getServer().getAdvancements()
				.get(CopperWorks.id("blueprints/" + design.id().getPath()));
		return holder == null || player.getAdvancements().getOrStartProgress(holder).isDone();
	}

	static BlueprintTableData of(BlockPos pos, ServerPlayer player) {
		List<View> views = new ArrayList<>();
		for (BlueprintDesigns.Design design : BlueprintDesigns.all()) {
			views.add(new View(new ItemStack(design.result()), new ItemStack(design.requires()),
					design.materials().stream().map(AssemblerRecipes.Part::icon).toList(), design.ink(), design.points(), unlocked(player, design)));
		}
		return new BlueprintTableData(pos, views);
	}
}
