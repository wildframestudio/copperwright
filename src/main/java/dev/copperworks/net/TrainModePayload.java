package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** La tecla R sentado en la cabina: cambia entre pilotar y dejar que siga su ruta. */
public record TrainModePayload() implements CustomPacketPayload {
	public static final Type<TrainModePayload> TYPE = new Type<>(CopperWorks.id("train_mode"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TrainModePayload> CODEC = StreamCodec.unit(new TrainModePayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
