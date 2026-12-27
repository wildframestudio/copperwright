package dev.copperworks.item;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

/** Bote de pintura de un color; se gasta un uso por pieza pintada. */
public class PaintCanItem extends Item {
	public static final int USES = 16;

	private final DyeColor color;

	public PaintCanItem(DyeColor color, Properties properties) {
		super(properties);
		this.color = color;
	}

	public DyeColor color() {
		return color;
	}
}
