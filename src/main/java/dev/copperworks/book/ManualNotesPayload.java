package dev.copperworks.book;

import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Las notas del manual, para guardarlas con el jugador. El tope de páginas y de letras lo pone el códec. */
public record ManualNotesPayload(List<String> pages) implements CustomPacketPayload {
	public static final int PAGES = 20, PAGE_LENGTH = 700;
	public static final Type<ManualNotesPayload> TYPE = new Type<>(CopperWorks.id("manual_notes"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ManualNotesPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(PAGE_LENGTH).apply(ByteBufCodecs.list(PAGES)), ManualNotesPayload::pages,
			ManualNotesPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
