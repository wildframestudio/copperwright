package dev.copperworks.book;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Lo que el cliente va apuntando del manual, para guardarlo con el jugador. */
public record ManualProgressPayload(ManualProgress progress) implements CustomPacketPayload {
	public static final Type<ManualProgressPayload> TYPE = new Type<>(CopperWorks.id("manual_progress"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ManualProgressPayload> CODEC = StreamCodec.composite(
			ManualProgress.STREAM_CODEC, ManualProgressPayload::progress, ManualProgressPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
