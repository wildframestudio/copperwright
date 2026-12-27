package dev.copperworks.net;

import java.util.List;

import dev.copperworks.CopperWorks;
import dev.copperworks.train.RouteSheet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Guarda las paradas en la hoja que se tiene en la mano. */
public record SaveRoutePayload(boolean mainHand, List<RouteSheet.Stop> stops) implements CustomPacketPayload {
	public static final Type<SaveRoutePayload> TYPE = new Type<>(CopperWorks.id("save_route"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SaveRoutePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SaveRoutePayload::mainHand,
			RouteSheet.Stop.STREAM_CODEC.apply(ByteBufCodecs.list(RouteSheet.MAX_STOPS)), SaveRoutePayload::stops,
			SaveRoutePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
