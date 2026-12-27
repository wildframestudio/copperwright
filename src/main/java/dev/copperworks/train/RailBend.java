package dev.copperworks.train;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * La curva amplia ocupa tres raíles: el de la curva y el recto de cada lado. La curva queda como {@link #WIDE}; los
 * rectos apuntan hacia ella y no se dibujan, porque su trozo va en el modelo de la curva.
 */
public enum RailBend implements StringRepresentable {
	NONE("none", null), NORTH("north", Direction.NORTH), SOUTH("south", Direction.SOUTH), EAST("east", Direction.EAST),
	WEST("west", Direction.WEST), WIDE("wide", null);

	private final String name;
	public final Direction toward;

	RailBend(String name, Direction toward) {
		this.name = name;
		this.toward = toward;
	}

	public static RailBend toward(Direction side) {
		return switch (side) {
			case NORTH -> NORTH;
			case SOUTH -> SOUTH;
			case EAST -> EAST;
			case WEST -> WEST;
			default -> NONE;
		};
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
