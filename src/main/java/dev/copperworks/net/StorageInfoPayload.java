package dev.copperworks.net;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Lo que guarda el bloque que mira un jugador con las gafas: el servidor lo envía unas veces por segundo,
 * porque el cliente no conoce el contenido de los cofres.
 *
 * @param types hasta 5 tipos distintos (cantidad 1 en cada pila), con su cantidad total en {@code counts}
 * @param moreTypes cuántos tipos más hay que no caben en la lista
 */
public record StorageInfoPayload(BlockPos pos, int totalItems, int usedSlots, int totalSlots, List<ItemStack> types, List<Integer> counts,
		int moreTypes) implements CustomPacketPayload {
	public static final Type<StorageInfoPayload> TYPE = new Type<>(CopperWorks.id("storage_info"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StorageInfoPayload> CODEC = CustomPacketPayload.codec(StorageInfoPayload::write, StorageInfoPayload::read);

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
		buf.writeVarInt(totalItems);
		buf.writeVarInt(usedSlots);
		buf.writeVarInt(totalSlots);
		buf.writeVarInt(moreTypes);
		buf.writeVarInt(types.size());
		for (int i = 0; i < types.size(); i++) {
			ItemStack.STREAM_CODEC.encode(buf, types.get(i));
			buf.writeVarInt(counts.get(i));
		}
	}

	private static StorageInfoPayload read(RegistryFriendlyByteBuf buf) {
		BlockPos pos = buf.readBlockPos();
		int total = buf.readVarInt();
		int used = buf.readVarInt();
		int slots = buf.readVarInt();
		int more = buf.readVarInt();
		int n = buf.readVarInt();
		List<ItemStack> types = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			types.add(ItemStack.STREAM_CODEC.decode(buf));
			counts.add(buf.readVarInt());
		}
		return new StorageInfoPayload(pos, total, used, slots, types, counts, more);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
