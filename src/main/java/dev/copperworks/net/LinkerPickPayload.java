package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Opción elegida en la rueda del emparejador. */
public record LinkerPickPayload(BlockPos pos, int option) implements CustomPacketPayload {
	public static final Type<LinkerPickPayload> TYPE = new Type<>(CopperWorks.id("linker_pick"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LinkerPickPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, LinkerPickPayload::pos,
			ByteBufCodecs.VAR_INT, LinkerPickPayload::option,
			LinkerPickPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
