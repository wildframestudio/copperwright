package dev.copperworks.net;

import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Los emparejamientos de alrededor y lo que se puede emparejar, para dibujarlos. */
public record LinkerLinksPayload(List<Line> lines, List<BlockPos> things) implements CustomPacketPayload {
	public record Line(BlockPos from, BlockPos to, int color, boolean broken) {
		static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, Line::from,
				BlockPos.STREAM_CODEC, Line::to,
				ByteBufCodecs.INT, Line::color,
				ByteBufCodecs.BOOL, Line::broken,
				Line::new);
	}

	public static final Type<LinkerLinksPayload> TYPE = new Type<>(CopperWorks.id("linker_links"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LinkerLinksPayload> CODEC = StreamCodec.composite(
			Line.CODEC.apply(ByteBufCodecs.list()), LinkerLinksPayload::lines,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), LinkerLinksPayload::things,
			LinkerLinksPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
