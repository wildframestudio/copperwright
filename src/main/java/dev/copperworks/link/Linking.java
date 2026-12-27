package dev.copperworks.link;

import java.util.List;

import dev.copperworks.block.ArmBlock;
import dev.copperworks.block.ArmItem;
import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.ConveyorBlockEntity;
import dev.copperworks.block.ElevatorGuideBlock;
import dev.copperworks.block.ElevatorMotorBlock;
import dev.copperworks.block.RegulatorBlock;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.TrainStationBlock;
import dev.copperworks.net.BlockInfoServer;
import dev.copperworks.quarry.QuarryBlock;
import dev.copperworks.quarry.QuarryMarkerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Las reglas del emparejador que usan por igual el servidor y el dibujo del jugador. */
public final class Linking {
	/** Cómo queda el segundo extremo que se está mirando. */
	public enum Check {
		OK, TOO_FAR, WRONG
	}

	/** Lo que se ha empezado a emparejar: qué opción y desde dónde. */
	public record Pending(LinkOption option, BlockPos from, String dimension) {
	}

	private Linking() {
	}

	/** En los bloques de varias partes, la que guarda los datos. */
	public static BlockPos root(Level level, BlockPos pos) {
		return BlockInfoServer.root(level, pos);
	}

	/** ¿Tiene rueda propia? */
	public static boolean configurable(Level level, BlockPos pos) {
		Block block = level.getBlockState(pos).getBlock();
		return block instanceof RobotBeaconBlock || block instanceof ChargerBlock || block instanceof ArmBlock || block instanceof RegulatorBlock
				|| block instanceof QuarryMarkerBlock || block instanceof QuarryBlock || block instanceof TrainStationBlock
				|| block instanceof ElevatorMotorBlock || block instanceof ElevatorGuideBlock;
	}

	public static boolean isContainer(Level level, BlockPos pos) {
		var entity = level.getBlockEntity(pos);
		return entity instanceof Container && !(entity instanceof RobotBeaconBlockEntity) || entity instanceof ConveyorBlockEntity;
	}

	/** ¿Sirve {@code to} como segundo extremo de lo que se empezó en {@code from}? */
	public static Check check(Level level, LinkOption option, BlockPos from, BlockPos to) {
		BlockPos end = root(level, to);
		return switch (option) {
			case BASE -> level.getBlockState(end).getBlock() instanceof ChargerBlock ? near(from, end) : Check.WRONG;
			case DROP -> isContainer(level, end) ? near(from, end) : Check.WRONG;
			case SUPPLY -> isContainer(level, end) && level.getBlockEntity(end) instanceof Container ? near(from, end) : Check.WRONG;
			case ADD_BEACON -> level.getBlockState(end).getBlock() instanceof RobotBeaconBlock ? near(end, from) : Check.WRONG;
			case REMOVE_BEACON -> level.getBlockEntity(from) instanceof ChargerBlockEntity charger && charger.beacons().contains(end) ? Check.OK : Check.WRONG;
			case ARM_SOURCE, ARM_TARGET -> !ArmItem.valid(level, end) || end.equals(from) ? Check.WRONG
					: ArmItem.inRange(from, end) ? Check.OK : Check.TOO_FAR;
			default -> Check.WRONG;
		};
	}

	private static Check near(BlockPos beacon, BlockPos other) {
		return RobotBeaconBlockEntity.inRange(beacon, other) ? Check.OK : Check.TOO_FAR;
	}

	public static Pending pending(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		var tag = data.copyTag();
		LinkOption option = LinkOption.byId(tag.getIntOr("Pick", -1));
		var from = tag.getIntArray("From").filter(a -> a.length == 3).orElse(null);
		return option == null || from == null ? null : new Pending(option, new BlockPos(from[0], from[1], from[2]), tag.getStringOr("Dim", ""));
	}

	/** Lo pendiente, solo si es de este mundo. */
	public static Pending pending(ItemStack stack, Level level) {
		Pending pending = pending(stack);
		return pending != null && pending.dimension().equals(level.dimension().identifier().toString()) ? pending : null;
	}

	static void remember(ItemStack stack, Level level, LinkOption option, BlockPos from) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			tag.putInt("Pick", option.ordinal());
			tag.putIntArray("From", new int[] { from.getX(), from.getY(), from.getZ() });
			tag.putString("Dim", level.dimension().identifier().toString());
		});
		// El cristal de la varita se tiñe del color de lo que se empareja.
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(option.color() & 0xFFFFFF)));
	}

	static void forget(ItemStack stack) {
		stack.remove(DataComponents.CUSTOM_DATA);
		stack.remove(DataComponents.CUSTOM_MODEL_DATA);
	}
}
