package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cambia el nombre de una estación. */
public record RenameStationPayload(BlockPos pos, String name) implements CustomPacketPayload {
	public static final int MAX_NAME = 22;
	public static final Type<RenameStationPayload> TYPE = new Type<>(CopperWorks.id("rename_station"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RenameStationPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, RenameStationPayload::pos,
			ByteBufCodecs.STRING_UTF8, RenameStationPayload::name,
			RenameStationPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
