package dev.copperworks.net;

import java.util.List;

import dev.copperworks.CopperWorks;
import dev.copperworks.train.RouteSheet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Abre la hoja de ruta con las estaciones que hay y las paradas apuntadas. */
public record OpenRoutePayload(boolean mainHand, List<String> stations, List<RouteSheet.Stop> stops) implements CustomPacketPayload {
	public static final Type<OpenRoutePayload> TYPE = new Type<>(CopperWorks.id("open_route"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenRoutePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, OpenRoutePayload::mainHand,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenRoutePayload::stations,
			RouteSheet.Stop.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenRoutePayload::stops,
			OpenRoutePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
