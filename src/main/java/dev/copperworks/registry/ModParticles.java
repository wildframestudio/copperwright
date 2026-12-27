package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Las partículas propias del mod (dibujos en assets/copperworks/textures/particle). */
public final class ModParticles {
	/** El humo morado que deja el Caballero en su última fase. */
	public static final SimpleParticleType KNIGHT_SMOKE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, CopperWorks.id("knight_smoke"),
			FabricParticleTypes.simple());

	private ModParticles() {
	}

	public static void init() {
		// Cargar la clase ya las registra.
	}
}
