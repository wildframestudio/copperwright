package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Abre el panel de una estación. */
public record OpenStationPayload(BlockPos pos, String name, Component arrival) implements CustomPacketPayload {
	public static final Type<OpenStationPayload> TYPE = new Type<>(CopperWorks.id("open_station"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenStationPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, OpenStationPayload::pos,
			ByteBufCodecs.STRING_UTF8, OpenStationPayload::name,
			ComponentSerialization.STREAM_CODEC, OpenStationPayload::arrival,
			OpenStationPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
