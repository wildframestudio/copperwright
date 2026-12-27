package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** El jugador pide quitarse la armadura mecánica y dejarla donde está. */
public record UnequipPayload() implements CustomPacketPayload {
	public static final Type<UnequipPayload> TYPE = new Type<>(CopperWorks.id("unequip"));
	public static final StreamCodec<RegistryFriendlyByteBuf, UnequipPayload> CODEC = StreamCodec.unit(new UnequipPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
