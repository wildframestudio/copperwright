package dev.copperworks.net;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Los datos de la baliza, base o brazo que mira un jugador con las gafas o la llave.
 *
 * @param pos la base del bloque mirado (en los de varios bloques, la parte que manda)
 * @param rows líneas del recuadro
 * @param links bloques emparejados con este, para marcar sus bordes
 */
public record BlockInfoPayload(BlockPos pos, List<Row> rows, List<Link> links) implements CustomPacketPayload {
	public record Row(Component label, Component value) {
	}

	public record Link(BlockPos pos, int color) {
	}

	public static final Type<BlockInfoPayload> TYPE = new Type<>(CopperWorks.id("block_info"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BlockInfoPayload> CODEC = CustomPacketPayload.codec(BlockInfoPayload::write, BlockInfoPayload::read);

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBlockPos(pos);
		buf.writeVarInt(rows.size());
		for (Row row : rows) {
			ComponentSerialization.STREAM_CODEC.encode(buf, row.label());
			ComponentSerialization.STREAM_CODEC.encode(buf, row.value());
		}
		buf.writeVarInt(links.size());
		for (Link link : links) {
			buf.writeBlockPos(link.pos());
			buf.writeInt(link.color());
		}
	}

	private static BlockInfoPayload read(RegistryFriendlyByteBuf buf) {
		BlockPos pos = buf.readBlockPos();
		List<Row> rows = new ArrayList<>();
		for (int i = buf.readVarInt(); i > 0; i--) {
			rows.add(new Row(ComponentSerialization.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf)));
		}
		List<Link> links = new ArrayList<>();
		for (int i = buf.readVarInt(); i > 0; i--) {
			links.add(new Link(buf.readBlockPos(), buf.readInt()));
		}
		return new BlockInfoPayload(pos, rows, links);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
