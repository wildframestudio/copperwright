package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Abre en el cliente el aviso del reto de ese pedestal, con las veces que ya ha vencido quien lo pulsa. */
public record KnightChallengePayload(BlockPos pedestal, int wins) implements CustomPacketPayload {
	public static final Type<KnightChallengePayload> TYPE = new Type<>(CopperWorks.id("knight_challenge"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KnightChallengePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, KnightChallengePayload::pedestal,
			net.minecraft.network.codec.ByteBufCodecs.VAR_INT, KnightChallengePayload::wins, KnightChallengePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
