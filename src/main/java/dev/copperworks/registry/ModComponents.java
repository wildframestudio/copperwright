package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class ModComponents {
	/** Lo que fabrica un plano (el objeto resultado). */
	public static final DataComponentType<Identifier> BLUEPRINT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			CopperWorks.id("blueprint"), DataComponentType.<Identifier>builder()
					.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC.cast()).build());

	/** Fase de óxido de la espada del Caballero (1 a 3) y si está encerada. */
	public static final DataComponentType<Integer> OXIDATION = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			CopperWorks.id("oxidation"), DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(0, 3))
					.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT.cast()).build());
	public static final DataComponentType<Boolean> WAXED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			CopperWorks.id("waxed"), DataComponentType.<Boolean>builder().persistent(com.mojang.serialization.Codec.BOOL)
					.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL.cast()).build());

	private ModComponents() {
	}

	public static void init() {
	}
}
