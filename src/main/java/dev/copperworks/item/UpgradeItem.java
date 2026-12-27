package dev.copperworks.item;

import dev.copperworks.block.Upgrade;
import net.minecraft.world.item.Item;

public class UpgradeItem extends Item {
	public final Upgrade upgrade;

	public UpgradeItem(Upgrade upgrade, Properties properties) {
		super(properties);
		this.upgrade = upgrade;
	}
}
