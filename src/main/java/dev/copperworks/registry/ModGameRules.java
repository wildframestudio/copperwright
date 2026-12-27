package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;

public final class ModGameRules {
	/** Si la cantera mantiene cargada la zona mientras trabaja. */
	public static final GameRule<Boolean> QUARRY_LOADS_CHUNKS = GameRuleBuilder.forBoolean(true)
			.buildAndRegister(CopperWorks.id("quarry_loads_chunks"));
	/** Si se regala el manual del mod la primera vez que alguien entra. */
	public static final GameRule<Boolean> GIVE_MANUAL = GameRuleBuilder.forBoolean(true)
			.buildAndRegister(CopperWorks.id("give_manual"));

	private ModGameRules() {
	}

	public static void init() {
	}
}
