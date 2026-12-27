package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** El cliente avisa de que este tick la mochila está empujando. */
public record ThrustPayload() implements CustomPacketPayload {
	public static final Type<ThrustPayload> TYPE = new Type<>(CopperWorks.id("thrust"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ThrustPayload> CODEC = StreamCodec.unit(new ThrustPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
