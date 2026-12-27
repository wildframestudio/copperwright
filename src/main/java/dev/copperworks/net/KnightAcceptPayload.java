package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** El jugador acepta el reto del pedestal. */
public record KnightAcceptPayload(BlockPos pedestal) implements CustomPacketPayload {
	public static final Type<KnightAcceptPayload> TYPE = new Type<>(CopperWorks.id("knight_accept"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KnightAcceptPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, KnightAcceptPayload::pedestal, KnightAcceptPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
