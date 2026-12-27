package dev.copperworks.block.station;

import net.minecraft.util.StringRepresentable;

/** El tramo de una pieza que se apila. */
public enum StationStack implements StringRepresentable {
	SINGLE, LOW, MID, HIGH;

	@Override
	public String getSerializedName() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
