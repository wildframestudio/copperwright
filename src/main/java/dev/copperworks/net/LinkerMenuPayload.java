package dev.copperworks.net;

import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Abre la rueda del emparejador sobre un bloque. */
public record LinkerMenuPayload(BlockPos pos, Component title, List<Component> notes, List<Entry> entries) implements CustomPacketPayload {
	public record Entry(int option, boolean enabled, Component detail) {
		static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Entry::option,
				ByteBufCodecs.BOOL, Entry::enabled,
				ComponentSerialization.STREAM_CODEC, Entry::detail,
				Entry::new);
	}

	public static final Type<LinkerMenuPayload> TYPE = new Type<>(CopperWorks.id("linker_menu"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LinkerMenuPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, LinkerMenuPayload::pos,
			ComponentSerialization.STREAM_CODEC, LinkerMenuPayload::title,
			ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()), LinkerMenuPayload::notes,
			Entry.CODEC.apply(ByteBufCodecs.list()), LinkerMenuPayload::entries,
			LinkerMenuPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
