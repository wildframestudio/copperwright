package dev.copperworks.net;

import java.util.List;
import java.util.Optional;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** «Ver» en la rueda: cajas que se enseñan un momento, o el círculo de trabajo de una base o baliza. */
public record LinkerShowPayload(int color, List<Box> boxes, Optional<BlockPos> range) implements CustomPacketPayload {
	public record Box(BlockPos from, BlockPos to) {
		static final StreamCodec<RegistryFriendlyByteBuf, Box> CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC, Box::from,
				BlockPos.STREAM_CODEC, Box::to,
				Box::new);
	}

	public static final Type<LinkerShowPayload> TYPE = new Type<>(CopperWorks.id("linker_show"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LinkerShowPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.INT, LinkerShowPayload::color,
			Box.CODEC.apply(ByteBufCodecs.list()), LinkerShowPayload::boxes,
			ByteBufCodecs.optional(BlockPos.STREAM_CODEC), LinkerShowPayload::range,
			LinkerShowPayload::new);

	public static LinkerShowPayload range(BlockPos pos) {
		return new LinkerShowPayload(0, List.of(), Optional.of(pos));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
