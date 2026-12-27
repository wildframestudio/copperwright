package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.CrusherBlockEntity;
import dev.copperworks.block.DrillBlockEntity;
import dev.copperworks.block.PressBlockEntity;
import dev.copperworks.block.ShaftBlockEntity;
import dev.copperworks.block.WaterWheelBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	public static final BlockEntityType<dev.copperworks.pipe.ItemPipeBlockEntity> ITEM_PIPE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("item_pipe"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.pipe.ItemPipeBlockEntity::new, ModBlocks.ITEM_PIPE).build());

	public static final BlockEntityType<dev.copperworks.quarry.QuarryBlockEntity> QUARRY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_quarry"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.quarry.QuarryBlockEntity::new, ModBlocks.COPPER_QUARRY).build());

	public static final BlockEntityType<dev.copperworks.quarry.QuarryMarkerBlockEntity> QUARRY_MARKER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("quarry_marker"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.quarry.QuarryMarkerBlockEntity::new, ModBlocks.QUARRY_MARKER).build());

	public static final BlockEntityType<dev.copperworks.block.BlueprintTableBlockEntity> BLUEPRINT_TABLE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("blueprint_table"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.BlueprintTableBlockEntity::new, ModBlocks.BLUEPRINT_TABLE).build());

	public static final BlockEntityType<dev.copperworks.block.KnightThroneBlockEntity> KNIGHT_THRONE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("knight_throne"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.KnightThroneBlockEntity::new, ModBlocks.KNIGHT_THRONE).build());

	public static final BlockEntityType<dev.copperworks.block.TrainStationBlockEntity> TRAIN_STATION = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("train_station"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.TrainStationBlockEntity::new, ModBlocks.TRAIN_STATION).build());

	public static final BlockEntityType<dev.copperworks.block.TrackSignalBlockEntity> TRACK_SIGNAL = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("track_signal"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.TrackSignalBlockEntity::new, ModBlocks.TRACK_SIGNAL).build());

	public static final BlockEntityType<dev.copperworks.block.station.StationSignBlockEntity> STATION_SIGN = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("station_sign"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.station.StationSignBlockEntity::new, ModBlocks.STATION_SIGN).build());

	public static final BlockEntityType<dev.copperworks.block.station.StationClockBlockEntity> STATION_CLOCK = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("station_clock"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.station.StationClockBlockEntity::new, ModBlocks.STATION_CLOCK).build());

	public static final BlockEntityType<dev.copperworks.block.station.StationLuggageBlockEntity> STATION_LUGGAGE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("station_luggage"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.station.StationLuggageBlockEntity::new, ModBlocks.STATION_LUGGAGE).build());

	public static final BlockEntityType<dev.copperworks.block.station.StationPlanterBlockEntity> STATION_PLANTER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("station_planter"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.station.StationPlanterBlockEntity::new, ModBlocks.STATION_PLANTER).build());

	public static final BlockEntityType<CrusherBlockEntity> CRUSHER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("crusher"),
			FabricBlockEntityTypeBuilder.create(CrusherBlockEntity::new, ModBlocks.CRUSHER).build());

	public static final BlockEntityType<dev.copperworks.block.ElevatorMotorBlockEntity> ELEVATOR_MOTOR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("elevator_motor"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.ElevatorMotorBlockEntity::new, ModBlocks.ELEVATOR_MOTOR).build());

	public static final BlockEntityType<dev.copperworks.block.CrankBlockEntity> CRANK = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_crank"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.CrankBlockEntity::new, ModBlocks.COPPER_CRANK).build());

	public static final BlockEntityType<WaterWheelBlockEntity> WATER_WHEEL = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("water_wheel"),
			FabricBlockEntityTypeBuilder.create(WaterWheelBlockEntity::new, ModBlocks.WATER_WHEEL).build());

	public static final BlockEntityType<dev.copperworks.block.GearboxBlockEntity> GEARBOX = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_gearbox"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.GearboxBlockEntity::new, ModBlocks.COPPER_GEARBOX).build());

	public static final BlockEntityType<dev.copperworks.block.MultiplierBlockEntity> MULTIPLIER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_multiplier"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.MultiplierBlockEntity::new, ModBlocks.COPPER_MULTIPLIER).build());

	public static final BlockEntityType<dev.copperworks.block.WindmillBlockEntity> WINDMILL = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("windmill"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.WindmillBlockEntity::new, ModBlocks.WINDMILL).build());
	public static final BlockEntityType<dev.copperworks.block.BoilerBlockEntity> BOILER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("boiler"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.BoilerBlockEntity::new, ModBlocks.BOILER).build());
	public static final BlockEntityType<dev.copperworks.block.SteamEngineBlockEntity> STEAM_ENGINE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("steam_engine"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.SteamEngineBlockEntity::new, ModBlocks.STEAM_ENGINE).build());
	public static final BlockEntityType<dev.copperworks.block.LargeWheelBlockEntity> LARGE_WATER_WHEEL = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("large_water_wheel"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.LargeWheelBlockEntity::new, ModBlocks.LARGE_WATER_WHEEL).build());
	public static final BlockEntityType<dev.copperworks.block.AirTurbineBlockEntity> AIR_TURBINE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("air_turbine"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.AirTurbineBlockEntity::new, ModBlocks.AIR_TURBINE).build());
	public static final BlockEntityType<dev.copperworks.block.RedstoneEngineBlockEntity> REDSTONE_ENGINE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("redstone_engine"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.RedstoneEngineBlockEntity::new, ModBlocks.REDSTONE_ENGINE).build());
	public static final BlockEntityType<dev.copperworks.block.FlywheelBlockEntity> FLYWHEEL = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("flywheel"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.FlywheelBlockEntity::new, ModBlocks.FLYWHEEL).build());

	public static final BlockEntityType<dev.copperworks.block.WaterTankBlockEntity> WATER_TANK = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("water_tank"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.WaterTankBlockEntity::new, ModBlocks.WATER_TANK).build());

	public static final BlockEntityType<dev.copperworks.block.WaterPumpBlockEntity> WATER_PUMP = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("water_pump"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.WaterPumpBlockEntity::new, ModBlocks.WATER_PUMP).build());

	public static final BlockEntityType<dev.copperworks.block.WaterTapBlockEntity> WATER_TAP = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("water_tap"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.WaterTapBlockEntity::new, ModBlocks.WATER_TAP).build());

	public static final BlockEntityType<dev.copperworks.block.RegulatorBlockEntity> REGULATOR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_regulator"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.RegulatorBlockEntity::new, ModBlocks.COPPER_REGULATOR).build());

	public static final BlockEntityType<dev.copperworks.block.RobotBeaconBlockEntity> ROBOT_BEACON = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("robot_beacon"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.RobotBeaconBlockEntity::new, ModBlocks.ROBOT_BEACON).build());

	public static final BlockEntityType<dev.copperworks.block.CompressorBlockEntity> COMPRESSOR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("compressor"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.CompressorBlockEntity::new, ModBlocks.COMPRESSOR).build());

	public static final BlockEntityType<dev.copperworks.block.ArmorStationBlockEntity> ARMOR_STATION = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("armor_station"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.ArmorStationBlockEntity::new, ModBlocks.ARMOR_STATION).build());

	public static final BlockEntityType<dev.copperworks.block.AssemblerPanelBlockEntity> ASSEMBLER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("assembler_panel"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.AssemblerPanelBlockEntity::new, ModBlocks.ASSEMBLER_PANEL).build());

	public static final BlockEntityType<dev.copperworks.block.AssemblerArmBlockEntity> ASSEMBLER_ARM = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("assembler_arm"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.AssemblerArmBlockEntity::new, ModBlocks.ASSEMBLER_ARM).build());

	public static final BlockEntityType<ShaftBlockEntity> SHAFT = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_shaft"),
			FabricBlockEntityTypeBuilder.create(ShaftBlockEntity::new, ModBlocks.COPPER_SHAFT).build());

	public static final BlockEntityType<PressBlockEntity> PRESS = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_press"),
			FabricBlockEntityTypeBuilder.create(PressBlockEntity::new, ModBlocks.COPPER_PRESS).build());

	public static final BlockEntityType<DrillBlockEntity> DRILL = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_drill"),
			FabricBlockEntityTypeBuilder.create(DrillBlockEntity::new, ModBlocks.COPPER_DRILL).build());

	public static final BlockEntityType<dev.copperworks.block.ChargerBlockEntity> CHARGER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_charger"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.ChargerBlockEntity::new, ModBlocks.COPPER_CHARGER).build());

	public static final BlockEntityType<ArmBlockEntity> ARM = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_arm"),
			FabricBlockEntityTypeBuilder.create(ArmBlockEntity::new, ModBlocks.COPPER_ARM).build());

	public static final BlockEntityType<dev.copperworks.block.ConveyorBlockEntity> CONVEYOR = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_conveyor"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.ConveyorBlockEntity::new, ModBlocks.COPPER_CONVEYOR).build());

	public static final BlockEntityType<dev.copperworks.block.BeltJunctionBlockEntity> BELT_JUNCTION = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("belt_junction"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.BeltJunctionBlockEntity::new,
					ModBlocks.BELT_SPLITTER, ModBlocks.BELT_MERGER, ModBlocks.SMART_SPLITTER).build());

	public static final BlockEntityType<dev.copperworks.block.ElbowBlockEntity> ELBOW = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("copper_elbow"),
			FabricBlockEntityTypeBuilder.create(dev.copperworks.block.ElbowBlockEntity::new, ModBlocks.COPPER_ELBOW).build());

	private ModBlockEntities() {
	}

	public static void init() {
	}
}
