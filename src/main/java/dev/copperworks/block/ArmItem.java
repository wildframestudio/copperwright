package dev.copperworks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;

/** Objeto del brazo mecánico. De dónde coge y dónde deja se elige con el emparejador, ya colocado. */
public class ArmItem extends BlockItem {
	/** Alcance máximo (en bloques) desde el brazo, en cada eje. */
	public static final int RANGE = 3;

	public ArmItem(net.minecraft.world.level.block.Block block, Properties properties) {
		super(block, properties);
	}

	/** Solo vale un contenedor (cofre, tolva, máquina con inventario), una cinta o una vía (para los vagones que paren). */
	public static boolean valid(Level level, BlockPos pos) {
		return level.getBlockState(pos).getBlock() instanceof ConveyorBlock
				|| net.minecraft.world.level.block.BaseRailBlock.isRail(level.getBlockState(pos))
				|| ArmBlockEntity.containerAt(level, pos) != null;
	}

	public static boolean inRange(BlockPos arm, BlockPos target) {
		int dx = target.getX() - arm.getX();
		int dy = target.getY() - arm.getY();
		int dz = target.getZ() - arm.getZ();
		return Math.abs(dx) <= RANGE && Math.abs(dy) <= RANGE && Math.abs(dz) <= RANGE && (dx != 0 || dz != 0);
	}
}
