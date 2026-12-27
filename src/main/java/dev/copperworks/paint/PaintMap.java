package dev.copperworks.paint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Las piezas pintadas (o imprimadas) de un chunk: posición y color. Se guarda con el chunk y se envía a quien lo ve. */
public record PaintMap(Map<BlockPos, Integer> values) {
	private record Entry(BlockPos pos, int value) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				Codec.INT.fieldOf("color").forGetter(Entry::value)).apply(i, Entry::new));
	}

	public static final Codec<PaintMap> CODEC = Entry.CODEC.listOf().xmap(list -> {
		Map<BlockPos, Integer> map = new HashMap<>();
		list.forEach(e -> map.put(e.pos(), e.value()));
		return new PaintMap(Map.copyOf(map));
	}, paint -> {
		List<Entry> list = new ArrayList<>();
		paint.values().forEach((pos, value) -> list.add(new Entry(pos, value)));
		return list;
	});

	public static final StreamCodec<RegistryFriendlyByteBuf, PaintMap> STREAM_CODEC = ByteBufCodecs
			.<RegistryFriendlyByteBuf, BlockPos, Integer, Map<BlockPos, Integer>>map(HashMap::new, BlockPos.STREAM_CODEC, ByteBufCodecs.VAR_INT)
			.map(map -> new PaintMap(Map.copyOf(map)), paint -> new HashMap<>(paint.values()));
}
