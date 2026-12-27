package dev.copperworks.net;

import dev.copperworks.CopperWorks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Un efecto de la pelea del Caballero o de su espada, para dibujarlo en el cliente. knight es el id del Caballero (da el
 * color según su fase) o uno de los colores fijos; dx, dy, dz llevan a dónde acaba lo que va de un punto a otro.
 */
public record KnightEffectPayload(int knight, int kind, double x, double y, double z, float angle, float size, float dx, float dy, float dz)
		implements CustomPacketPayload {
	/** Colores fijos para lo que no hace el Caballero. */
	public static final int BLUE = -1, GREEN = -2, VIOLET = -3;

	public KnightEffectPayload(int knight, int kind, double x, double y, double z, float angle, float size) {
		this(knight, kind, x, y, z, angle, size, 0f, 0f, 0f);
	}

	/** Onda por el suelo: size es hasta dónde llega. */
	public static final int SHOCKWAVE = 0;
	/** Grietas brillantes en el suelo. */
	public static final int CRACK = 1;
	/** Aviso en el suelo: size es cuántos ticks dura. */
	public static final int WARNING = 2;
	/** Rayo que cae del techo. */
	public static final int STRIKE = 3;
	/** Destello. */
	public static final int BURST = 4;
	/** Impacto al dar al jugador. */
	public static final int HIT = 5;
	/** Media luna de tajo: angle es hacia dónde mira y size la inclinación. */
	public static final int SLASH = 6;
	/** Temblor de cámara: size es la fuerza. */
	public static final int SHAKE = 7;
	/** Columna de luz. */
	public static final int PILLAR = 8;
	/** Arco eléctrico hasta dx, dy, dz. */
	public static final int ARC = 9;
	/** Estela de la embestida hasta dx, dy, dz. */
	public static final int STREAK = 10;
	/** El ritual del pedestal: size es cuántos ticks dura. */
	public static final int INVOKE = 11;
	/** Un jugador suelta el rayo cargado: dx es su id. */
	public static final int DISCHARGE = 12;
	/** Fuego morado en el suelo: size es el radio. */
	public static final int FIRE = 13;
	/** Cúpula de energía que se abre: size es el radio. */
	public static final int NOVA = 14;
	/** Remolino de cintas que sube: size es el radio. */
	public static final int VORTEX = 15;
	/** Solo para quien lo ha matado: sale su gota. size son las victorias que lleva. */
	public static final int VICTORY = 16;

	public static final Type<KnightEffectPayload> TYPE = new Type<>(CopperWorks.id("knight_effect"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KnightEffectPayload> CODEC = StreamCodec.of((buf, p) -> {
		buf.writeVarInt(p.knight);
		buf.writeByte(p.kind);
		buf.writeDouble(p.x);
		buf.writeDouble(p.y);
		buf.writeDouble(p.z);
		buf.writeFloat(p.angle);
		buf.writeFloat(p.size);
		buf.writeFloat(p.dx);
		buf.writeFloat(p.dy);
		buf.writeFloat(p.dz);
	}, buf -> new KnightEffectPayload(buf.readVarInt(), buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(),
			buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
