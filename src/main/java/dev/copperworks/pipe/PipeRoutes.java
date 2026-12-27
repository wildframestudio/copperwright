package dev.copperworks.pipe;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ConveyorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Hacia dónde tira un objeto: al destino más cercano de la red en el que quepa. */
public final class PipeRoutes {
	/** Tope de tuberías que se recorren. */
	private static final int LIMIT = 256;

	private PipeRoutes() {
	}

	/**
	 * Por qué lado hay que salir de la tubería {@code start}, o null si no hay dónde dejarlo.
	 *
	 * @param from el lado por el que ha entrado, para no devolverlo a quien lo manda
	 */
	public static Direction next(ServerLevel level, BlockPos start, ItemStack stack, Direction from) {
		Map<BlockPos, Direction> first = new HashMap<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		open.add(start);
		first.put(start, null);
		while (!open.isEmpty()) {
			BlockPos pos = open.poll();
			BlockState state = level.getBlockState(pos);
			Direction drop = null;
			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);
				if (pos.equals(start) && side == from || !level.isLoaded(next)) {
					continue;
				}
				Direction step = first.get(pos) == null ? side : first.get(pos);
				BlockState neighbor = level.getBlockState(next);
				if (neighbor.getBlock() instanceof ItemPipeBlock) {
					if (first.size() < LIMIT && !first.containsKey(next)) {
						first.put(next, step);
						open.add(next);
					}
					continue;
				}
				if (side == Direction.DOWN && neighbor.getBlock() instanceof ConveyorBlock) {
					return step;
				}
				// Una tolva que mira a la tubería mete cosas: no se las devolvemos.
				if (neighbor.getBlock() instanceof HopperBlock && neighbor.getValue(HopperBlock.FACING) == side.getOpposite()) {
					continue;
				}
				Container container = ArmBlockEntity.containerAt(level, next);
				if (container != null) {
					if (fits(container, stack, side.getOpposite())) {
						return step;
					}
				} else if (side == Direction.DOWN && state.getValue(ItemPipeBlock.DOWN) == ItemPipeBlock.Bottom.OUTLET) {
					drop = step;
				}
			}
			// La salida al aire solo si en esta misma tubería no hay nada mejor.
			if (drop != null) {
				return drop;
			}
		}
		return null;
	}

	/** Si en ese contenedor cabe al menos uno de esos objetos entrando por esa cara. */
	private static boolean fits(Container container, ItemStack stack, Direction face) {
		WorldlyContainer sided = container instanceof WorldlyContainer worldly ? worldly : null;
		int[] slots = sided != null ? sided.getSlotsForFace(face) : null;
		int count = slots != null ? slots.length : container.getContainerSize();
		for (int i = 0; i < count; i++) {
			int slot = slots != null ? slots[i] : i;
			if (!container.canPlaceItem(slot, stack) || sided != null && !sided.canPlaceItemThroughFace(slot, stack, face)) {
				continue;
			}
			ItemStack there = container.getItem(slot);
			if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack)
					&& there.getCount() < container.getMaxStackSize(there)) {
				return true;
			}
		}
		return false;
	}
}
