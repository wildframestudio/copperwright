package dev.copperworks.block;

/**
 * Mejoras de la estación de carga: se meten en la terminal, una de cada tipo.
 * Hay más que los seis huecos: las globales afectan a todos sus robots y las propias solo a un tipo.
 */
public enum Upgrade {
	/** Trabajan más lejos de su baliza. */
	RANGE("upgrade_range", null),
	/** Se mueven y trabajan más rápido. */
	SPEED("upgrade_speed", null),
	/** El doble de batería. */
	BATTERY("upgrade_battery", null),
	/** Cada tarea gasta la mitad. */
	AUTONOMY("upgrade_autonomy", null),
	/** Limpia de golpe todas las piezas del mismo tipo conectadas. */
	CHAIN("upgrade_chain", RobotType.CLEANER),
	/** Encera lo que deja limpio, para que no se vuelva a oxidar. */
	WAX("upgrade_wax", RobotType.CLEANER),
	/** Abona los cultivos jóvenes con polvo de hueso. */
	FERTILIZE("upgrade_fertilize", RobotType.HARVESTER),
	/** Cosecha de una vez un cuadrado de 3×3. */
	SICKLE("upgrade_sickle", RobotType.HARVESTER),
	/** Onda eléctrica que empuja a la vez a todos los monstruos cercanos. */
	DISCHARGE("upgrade_discharge", RobotType.GUARDIAN),
	/** Revive en la mitad de tiempo. */
	FAST_REPAIR("upgrade_fast_repair", RobotType.MECHANIC),
	/** Revive gastando la mitad de placas. */
	SAVINGS("upgrade_savings", RobotType.MECHANIC);

	public final String id;
	/** El único tipo de robot al que afecta, o nada si es global. */
	public final RobotType only;

	Upgrade(String id, RobotType only) {
		this.id = id;
		this.only = only;
	}

	public boolean appliesTo(RobotType type) {
		return only == null || only == type;
	}
}
