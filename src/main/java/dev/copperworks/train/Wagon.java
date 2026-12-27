package dev.copperworks.train;

import net.minecraft.world.SimpleContainer;

/** Lo que lleva un vagón: huecos (carga), asientos (pasajeros) o un depósito de agua o de aire (cisterna). */
public final class Wagon {
	public enum Kind {
		CARGO, PASSENGER, TANK
	}

	/** Cubos de agua y aire comprimido que caben en una cisterna: una de las dos cosas a la vez. */
	public static final int WATER_CAPACITY = 64;
	public static final int AIR_CAPACITY = 4800;

	private final Kind kind;
	private final SimpleContainer items;
	public int water;
	public int air;

	public Wagon(Kind kind, SimpleContainer items) {
		this.kind = kind;
		this.items = items;
	}

	public Kind kind() {
		return kind;
	}

	public SimpleContainer items() {
		return items;
	}

	public boolean tankEmpty() {
		return water == 0 && air == 0;
	}

	public boolean tankFull() {
		return water >= WATER_CAPACITY || air >= AIR_CAPACITY;
	}
}
