package dev.copperworks.kinetic;

import com.mojang.serialization.Codec;
import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Velocidad (RPM) de cada pieza y lo que significa para las máquinas. La velocidad no va en el estado del bloque
 * (serían 201 veces más estados) sino en un dato de su entidad de bloque, que se envía a los clientes. El estado
 * solo guarda si gira despacio, normal o deprisa (la propiedad "power", de 0 a 3).
 */
public final class Kinetics {
	public static final int MAX_RPM = 200;
	/** Velocidad a la que las máquinas trabajan a su ritmo normal (×1). */
	public static final int REFERENCE_RPM = 32;
	/** Grados que gira en pantalla cada tick por cada RPM (vueltas reales por minuto). */
	public static final float DEGREES_PER_TICK_PER_RPM = 0.3f;

	public static final AttachmentType<Integer> RPM = AttachmentRegistry.create(CopperWorks.id("rpm"), builder -> builder
			.persistent(Codec.INT)
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** El tope de RPM elegido en un regulador. */
	public static final AttachmentType<Integer> LIMIT = AttachmentRegistry.create(CopperWorks.id("rpm_limit"), builder -> builder
			.persistent(Codec.INT)
			.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/** Desfase (en grados) de cada pieza, para que el ángulo no dé un salto cuando cambia la velocidad. */
	public static final AttachmentType<Float> PHASE = AttachmentRegistry.create(CopperWorks.id("spin_phase"), builder -> builder
			.persistent(Codec.FLOAT)
			.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.all()));

	private Kinetics() {
	}

	/** Registra el dato al arrancar. */
	public static void init() {
	}

	public static int rpm(BlockEntity be) {
		return be == null ? 0 : be.getAttachedOrElse(RPM, 0);
	}

	public static int rpm(BlockGetter level, BlockPos pos) {
		return level == null ? 0 : rpm(level.getBlockEntity(pos));
	}

	/**
	 * Ritmo de trabajo de una máquina: crece como la raíz de la velocidad, para que los saltos se noten menos.
	 * ×1 a 32 RPM, ×1,4 a 64, ×2 a 128 y ×2,5 a 200.
	 */
	public static float pace(int rpm) {
		return rpm <= 0 ? 0f : (float) Math.sqrt(rpm / (double) REFERENCE_RPM);
	}

	public static float pace(BlockEntity be) {
		return pace(rpm(be));
	}

	/** La marcha que se guarda en el estado del bloque: 0 parada, 1 despacio, 2 normal y 3 deprisa. */
	public static int gear(int rpm) {
		if (rpm <= 0) {
			return 0;
		}
		return rpm < 48 ? 1 : rpm < 128 ? 2 : 3;
	}
}
