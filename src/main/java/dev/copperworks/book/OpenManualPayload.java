package dev.copperworks.book;

import dev.copperworks.CopperWorks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** El servidor pide abrir el manual: con qué óxido en las tapas y si es el de un atril. */
public record OpenManualPayload(int oxidation, boolean lectern) implements CustomPacketPayload {
	public static final Type<OpenManualPayload> TYPE = new Type<>(CopperWorks.id("open_manual"));
	public static final StreamCodec<ByteBuf, OpenManualPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, OpenManualPayload::oxidation,
			ByteBufCodecs.BOOL, OpenManualPayload::lectern,
			OpenManualPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
