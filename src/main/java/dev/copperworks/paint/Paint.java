package dev.copperworks.paint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmorStationBlock;
import dev.copperworks.block.BlueprintTableBlock;
import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ElevatorGuideBlock;
import dev.copperworks.block.ElevatorMotorBlock;
import dev.copperworks.block.ElevatorMotorBlockEntity;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.PressBlock;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.registry.ModBlocks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Pintura de las máquinas. La cera es la imprimación: solo se pinta lo encerado. El color no va en el estado del
 * bloque (serían 17 veces más estados) sino en un dato del chunk, así que cualquier máquina nueva se puede pintar
 * añadiéndola a {@link #paintable()} y generando su máscara con tools/paint_masks.py.
 */
public final class Paint {
	/** Imprimada sin color: la "cera" de las máquinas que no tienen la propiedad de encerado (no se oxidan). */
	public static final int PRIMED = 16;
	public static final int NONE = -1;

	public static final AttachmentType<PaintMap> TYPE = AttachmentRegistry.create(CopperWorks.id("paint"), builder -> builder
			.persistent(PaintMap.CODEC)
			.syncWith(PaintMap.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private static Set<Block> paintable;

	private Paint() {
	}

	/** Registra el dato del chunk al arrancar. */
	public static void init() {
		PaintActions.init();
	}

	/** Las máquinas. Fuera quedan los bloques decorativos, los trenes y lo que solo es una pieza que gira. */
	public static Set<Block> paintable() {
		if (paintable == null) {
			paintable = Set.of(ModBlocks.COPPER_SHAFT, ModBlocks.COPPER_ELBOW, ModBlocks.COPPER_GEARBOX, ModBlocks.COPPER_CRANK,
					ModBlocks.COPPER_CHARGER, ModBlocks.CRUSHER, ModBlocks.COPPER_PRESS, ModBlocks.COPPER_DRILL,
					ModBlocks.COPPER_CONVEYOR, ModBlocks.BELT_SPLITTER, ModBlocks.BELT_MERGER, ModBlocks.SMART_SPLITTER,
					ModBlocks.COPPER_ARM, ModBlocks.WATER_PIPE, ModBlocks.WATER_TANK, ModBlocks.WATER_PUMP, ModBlocks.WATER_TAP,
					ModBlocks.COPPER_REGULATOR, ModBlocks.COPPER_MULTIPLIER, ModBlocks.FLYWHEEL, ModBlocks.COMPRESSOR, ModBlocks.ARMOR_STATION, ModBlocks.ROBOT_BEACON,
					ModBlocks.ASSEMBLER_ARM, ModBlocks.ASSEMBLER_PANEL, ModBlocks.ASSEMBLER_CHEST, ModBlocks.ELEVATOR_MOTOR,
					ModBlocks.ELEVATOR_RAIL, ModBlocks.ELEVATOR_CALL, ModBlocks.BLUEPRINT_TABLE, ModBlocks.ITEM_PIPE,
					ModBlocks.COPPER_QUARRY, ModBlocks.QUARRY_FRAME,
					ModBlocks.WATER_WHEEL, ModBlocks.WINDMILL, ModBlocks.BOILER, ModBlocks.STEAM_ENGINE, ModBlocks.LARGE_WATER_WHEEL,
					ModBlocks.AIR_TURBINE, ModBlocks.REDSTONE_ENGINE);
		}
		return paintable;
	}

	/** El color de la pintura; el negro, algo aclarado para que se vean los detalles. */
	public static int rgb(DyeColor color) {
		return color == DyeColor.BLACK ? 0x2C2C32 : color.getTextureDiffuseColor() & 0xFFFFFF;
	}

	public static boolean isPaintable(BlockState state) {
		return paintable().contains(state.getBlock());
	}

	/** El valor guardado: {@link #NONE}, {@link #PRIMED} o el id de un color. */
	public static int raw(Level level, BlockPos pos) {
		PaintMap map = level.getChunkAt(pos).getAttached(TYPE);
		return map == null ? NONE : map.values().getOrDefault(pos, NONE);
	}

	public static DyeColor color(Level level, BlockPos pos) {
		int value = raw(level, pos);
		return value >= 0 && value < PRIMED ? DyeColor.byId(value) : null;
	}

	/** ¿Tiene la cera puesta? */
	public static boolean primed(Level level, BlockPos pos, BlockState state) {
		return state.hasProperty(Oxidation.WAXED) ? state.getValue(Oxidation.WAXED) : raw(level, pos) != NONE;
	}

	public static void set(Level level, BlockPos pos, int value) {
		LevelChunk chunk = level.getChunkAt(pos);
		PaintMap old = chunk.getAttached(TYPE);
		int current = old == null ? NONE : old.values().getOrDefault(pos, NONE);
		if (current == value) {
			return;
		}
		Map<BlockPos, Integer> map = old == null ? new HashMap<>() : new HashMap<>(old.values());
		if (value == NONE) {
			map.remove(pos);
		} else {
			map.put(pos.immutable(), value);
		}
		chunk.setAttached(TYPE, map.isEmpty() ? null : new PaintMap(Map.copyOf(map)));
	}

	/** Todos los bloques de la máquina que ocupa esa posición; el primero es el que manda. */
	public static List<BlockPos> parts(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		Block block = state.getBlock();
		List<BlockPos> parts = new ArrayList<>();
		if (block instanceof ElevatorMotorBlock || block instanceof ElevatorGuideBlock) {
			// El ascensor es una sola máquina: manda el motor y con él van sus raíles y botones.
			ElevatorMotorBlockEntity motor = block instanceof ElevatorGuideBlock ? ElevatorMotorBlockEntity.motorOf(level, pos)
					: level.getBlockEntity(pos) instanceof ElevatorMotorBlockEntity found ? found : null;
			if (motor == null) {
				parts.add(pos);
			} else {
				parts.add(motor.getBlockPos());
				parts.addAll(motor.column());
			}
			return parts;
		}
		if (block instanceof ChargerBlock) {
			BlockPos hangar = ChargerBlock.hangarOf(state, pos);
			for (ChargerBlock.Part part : ChargerBlock.Part.values()) {
				parts.add(ChargerBlock.partPos(hangar, state.getValue(ChargerBlock.FACING), part));
			}
		} else if (block instanceof dev.copperworks.block.FlywheelBlock) {
			// La rueda entera; manda el centro.
			BlockPos center = dev.copperworks.block.FlywheelBlock.centerOf(state, pos);
			var axis = state.getValue(dev.copperworks.block.FlywheelBlock.AXIS);
			parts.add(center);
			for (int part = 0; part < 9; part++) {
				if (part != dev.copperworks.block.FlywheelBlock.CENTER) {
					parts.add(dev.copperworks.block.FlywheelBlock.partPos(center, axis, part));
				}
			}
		} else if (block instanceof dev.copperworks.block.LargeWheelBlock) {
			BlockPos center = dev.copperworks.block.LargeWheelBlock.centerOf(state, pos);
			var axis = state.getValue(dev.copperworks.block.LargeWheelBlock.AXIS);
			parts.add(center);
			for (int part = 0; part < dev.copperworks.block.LargeWheelBlock.PARTS; part++) {
				if (part != dev.copperworks.block.LargeWheelBlock.CENTER) {
					parts.add(dev.copperworks.block.LargeWheelBlock.partPos(center, axis, part));
				}
			}
		} else if (block instanceof BlueprintTableBlock) {
			var facing = state.getValue(BlueprintTableBlock.FACING);
			BlockPos center = BlueprintTableBlock.centerOf(state, pos);
			parts.add(center);
			parts.add(BlueprintTableBlock.partPos(center, facing, BlueprintTableBlock.Part.LEFT));
			parts.add(BlueprintTableBlock.partPos(center, facing, BlueprintTableBlock.Part.RIGHT));
		} else if (block instanceof PressBlock || block instanceof RobotBeaconBlock || block instanceof ArmorStationBlock) {
			var half = block instanceof PressBlock ? PressBlock.HALF : block instanceof RobotBeaconBlock ? RobotBeaconBlock.HALF : ArmorStationBlock.HALF;
			BlockPos lower = state.getValue(half) == DoubleBlockHalf.UPPER ? pos.below() : pos;
			parts.add(lower);
			parts.add(lower.above());
		} else {
			parts.add(pos);
		}
		parts.removeIf(part -> !level.getBlockState(part).is(block));
		return parts;
	}
}
