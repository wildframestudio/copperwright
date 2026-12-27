package dev.copperworks.link;

/** Lo que se puede elegir en la rueda del emparejador. */
public enum LinkOption {
	BASE("base", LinkOption.BLUE, true),
	DROP("drop", LinkOption.GREEN, true),
	SUPPLY("supply", LinkOption.GREEN, true),
	WORK_ZONE("zone", LinkOption.YELLOW, false),
	CLEAR_BEACON("delete", LinkOption.BLUE, false),
	ADD_BEACON("add", LinkOption.BLUE, true),
	REMOVE_BEACON("remove", LinkOption.BLUE, true),
	CHARGER_ZONE("view", LinkOption.YELLOW, false),
	ARM_SOURCE("source", LinkOption.ORANGE, true),
	ARM_TARGET("target", LinkOption.ORANGE, true),
	ARM_SWAP("swap", LinkOption.ORANGE, false),
	ARM_CLEAR("delete", LinkOption.ORANGE, false),
	REMOTE_LINK("remote", LinkOption.PURPLE, false),
	REMOTE_UNLINK("unlink", LinkOption.PURPLE, false),
	MARKER_JOIN("zone", LinkOption.YELLOW, false),
	QUARRY_ZONE("view", LinkOption.YELLOW, false),
	STATION_VIEW("view", LinkOption.WHITE, false),
	FLOORS("floors", LinkOption.YELLOW, false);

	/** Colores por tipo: robots y bases, cofres, zonas, brazos, mandos y trenes. */
	public static final int BLUE = 0xFF40B0FF, GREEN = 0xFF50E070, YELLOW = 0xFFFFD040, ORANGE = 0xFFFF9030, PURPLE = 0xFFC070FF,
			WHITE = 0xFFF0F0F0, RED = 0xFFF04A30, GREY = 0xFF8A8A8A;

	private final String icon;
	private final int color;
	private final boolean second;

	LinkOption(String icon, int color, boolean second) {
		this.icon = icon;
		this.color = color;
		this.second = second;
	}

	/** Nombre del dibujo en textures/gui/linker/. */
	public String icon() {
		return icon;
	}

	public int color() {
		return color;
	}

	/** ¿Hay que elegir después otra cosa en el mundo? */
	public boolean second() {
		return second;
	}

	public String key() {
		return "linker.copperworks." + name().toLowerCase(java.util.Locale.ROOT);
	}

	public static LinkOption byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : null;
	}
}
