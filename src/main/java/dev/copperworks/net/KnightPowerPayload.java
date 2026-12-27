package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** El jugador pulsa la tecla de uno de los poderes de la armadura del Caballero. */
public record KnightPowerPayload(int power) implements CustomPacketPayload {
	public static final Type<KnightPowerPayload> TYPE = new Type<>(CopperWorks.id("knight_power"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KnightPowerPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, KnightPowerPayload::power, KnightPowerPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
