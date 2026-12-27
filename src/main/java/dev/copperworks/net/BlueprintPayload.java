package dev.copperworks.net;

import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Abre un plano en el cliente: las recetas solo las conoce el servidor, así que manda lo que pide, lo que sale y lo que
 * tarda (a potencia 1, en ticks).
 */
public record BlueprintPayload(List<ItemStack> need, ItemStack result, int time) implements CustomPacketPayload {
	public static final Type<BlueprintPayload> TYPE = new Type<>(CopperWorks.id("blueprint"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintPayload> CODEC = StreamCodec.composite(
			ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), BlueprintPayload::need,
			ItemStack.STREAM_CODEC, BlueprintPayload::result,
			ByteBufCodecs.VAR_INT, BlueprintPayload::time,
			BlueprintPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
