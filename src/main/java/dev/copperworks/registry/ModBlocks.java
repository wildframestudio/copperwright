package dev.copperworks.registry;

import java.util.function.Function;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmBlock;
import dev.copperworks.block.ConveyorBlock;
import dev.copperworks.block.CrusherBlock;
import dev.copperworks.block.DrillBlock;
import dev.copperworks.block.PressBlock;
import dev.copperworks.block.GearBlock;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.block.ShaftBlock;
import dev.copperworks.block.WaterWheelBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
	public static final Block COPPER_SHAFT = register("copper_shaft", ShaftBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block COPPER_ELBOW = register("copper_elbow", dev.copperworks.block.ElbowBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block COPPER_QUARRY = register("copper_quarry", dev.copperworks.quarry.QuarryBlock::new,
			metal().strength(3.5f, 6f).requiresCorrectToolForDrops().noOcclusion()
					.lightLevel(state -> state.getValue(dev.copperworks.quarry.QuarryBlock.LAMP) > 0 ? 7 : 0));
	public static final Block QUARRY_MARKER = register("quarry_marker", dev.copperworks.quarry.QuarryMarkerBlock::new,
			metal().strength(0.5f).noOcclusion().noCollision()
					.lightLevel(state -> state.getValue(dev.copperworks.quarry.QuarryMarkerBlock.LIT) ? 9 : 0));
	/** Las vigas puestas: el objeto que se gasta y se recupera es la viga de cantera. */
	public static final Block QUARRY_FRAME = registerBlockOnly("quarry_frame", dev.copperworks.quarry.QuarryFrameBlock::new,
			metal().strength(2f, 6f).noOcclusion().forceSolidOn());

	public static final Block ITEM_PIPE = register("item_pipe", dev.copperworks.pipe.ItemPipeBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.GLASS).strength(0.6f, 3f).noOcclusion().forceSolidOn()
					.isViewBlocking((state, level, pos) -> false).isSuffocating((state, level, pos) -> false));

	public static final Block COPPER_GEARBOX = register("copper_gearbox", GearBlock::new,
			metal().strength(2.5f, 6f));
	public static final Block COPPER_CHARGER = register("copper_charger", dev.copperworks.block.ChargerBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());
	public static final Block COPPER_CRANK = register("copper_crank", dev.copperworks.block.CrankBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block WATER_WHEEL = register("water_wheel", WaterWheelBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2f).noOcclusion());
	public static final Block CRUSHER = register("crusher", CrusherBlock::new,
			metal().strength(3.5f, 6f).requiresCorrectToolForDrops());

	public static final Block COPPER_PRESS = register("copper_press", PressBlock::new,
			metal().strength(3.5f, 6f).requiresCorrectToolForDrops().noOcclusion());
	public static final Block COPPER_DRILL = register("copper_drill", DrillBlock::new,
			metal().strength(3.5f, 6f).requiresCorrectToolForDrops().noOcclusion());

	public static final Block COPPER_CONVEYOR = register("copper_conveyor", ConveyorBlock::new,
			metal().strength(2f, 6f).noOcclusion());

	public static final Block CONVEYOR_LEGS = register("conveyor_legs", dev.copperworks.block.ConveyorLegsBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());

	public static final Block BELT_SPLITTER = register("belt_splitter",
			properties -> new dev.copperworks.block.BeltJunctionBlock(dev.copperworks.block.BeltJunctionBlock.Kind.SPLITTER, properties),
			metal().strength(2f, 6f).noOcclusion());
	public static final Block BELT_MERGER = register("belt_merger",
			properties -> new dev.copperworks.block.BeltJunctionBlock(dev.copperworks.block.BeltJunctionBlock.Kind.MERGER, properties),
			metal().strength(2f, 6f).noOcclusion());
	public static final Block SMART_SPLITTER = register("smart_splitter",
			properties -> new dev.copperworks.block.BeltJunctionBlock(dev.copperworks.block.BeltJunctionBlock.Kind.SMART, properties),
			metal().strength(2f, 6f).noOcclusion());

	public static final Block COPPER_ARM = register("copper_arm", ArmBlock::new,
			metal().strength(3f, 6f).requiresCorrectToolForDrops().noOcclusion(), dev.copperworks.block.ArmItem::new);

	public static final Block WATER_PIPE = register("water_pipe", dev.copperworks.block.WaterPipeBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block WATER_TANK = register("water_tank", dev.copperworks.block.WaterTankBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());
	public static final Block WATER_PUMP = register("water_pump", dev.copperworks.block.WaterPumpBlock::new,
			metal().strength(2.5f, 6f).noOcclusion(), dev.copperworks.item.FloatingBlockItem::new);
	public static final Block WATER_TAP = register("water_tap", dev.copperworks.block.WaterTapBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());

	public static final Block COPPER_REGULATOR = register("copper_regulator", dev.copperworks.block.RegulatorBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());

	public static final Block COPPER_MULTIPLIER = register("copper_multiplier", dev.copperworks.block.MultiplierBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());

	public static final Block FLYWHEEL = register("flywheel", dev.copperworks.block.FlywheelBlock::new,
			metal().strength(3.5f, 6f).noOcclusion().forceSolidOn().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

	public static final Block WINDMILL = register("windmill", dev.copperworks.block.WindmillBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());
	public static final Block BOILER = register("boiler", dev.copperworks.block.BoilerBlock::new,
			metal().strength(3f, 6f).noOcclusion()
					.lightLevel(state -> state.getValue(dev.copperworks.block.BoilerBlock.LIT) ? 13 : 0));
	public static final Block STEAM_ENGINE = register("steam_engine", dev.copperworks.block.SteamEngineBlock::new,
			metal().strength(3f, 6f).noOcclusion());
	public static final Block LARGE_WATER_WHEEL = register("large_water_wheel", dev.copperworks.block.LargeWheelBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(3f, 6f).noOcclusion().forceSolidOn()
					.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
	public static final Block AIR_TURBINE = register("air_turbine", dev.copperworks.block.AirTurbineBlock::new,
			metal().strength(3f, 6f).noOcclusion());
	public static final Block REDSTONE_ENGINE = register("redstone_engine", dev.copperworks.block.RedstoneEngineBlock::new,
			metal().strength(3f, 6f).noOcclusion()
					.lightLevel(state -> state.getValue(dev.copperworks.block.RedstoneEngineBlock.LIT) ? 7 : 0));

	public static final Block COMPRESSOR = register("compressor", dev.copperworks.block.CompressorBlock::new,
			metal().strength(3f, 6f).noOcclusion(), BlockItem::new);

	public static final Block ARMOR_STATION = register("armor_station", dev.copperworks.block.ArmorStationBlock::new,
			metal().strength(3f, 6f).noOcclusion(), BlockItem::new);

	public static final Block ROBOT_BEACON = register("robot_beacon", dev.copperworks.block.RobotBeaconBlock::new,
			metal().strength(2f, 6f).noOcclusion(), net.minecraft.world.item.BlockItem::new);

	public static final Block ASSEMBLER_ARM = register("assembler_arm", dev.copperworks.block.AssemblerArmBlock::new,
			metal().strength(3f, 6f).noOcclusion());
	public static final Block ASSEMBLER_PANEL = register("assembler_panel", dev.copperworks.block.AssemblerPanelBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());

	public static final Block ELEVATOR_MOTOR = register("elevator_motor", dev.copperworks.block.ElevatorMotorBlock::new,
			metal().strength(2.5f, 6f).noOcclusion());

	public static final Block ELEVATOR_RAIL = register("elevator_rail", dev.copperworks.block.ElevatorGuideBlock::new,
			metal().strength(1.5f, 6f).noOcclusion().forceSolidOn());

	public static final Block ELEVATOR_CALL = register("elevator_call", dev.copperworks.block.ElevatorCallBlock::new,
			metal().strength(1.5f, 6f).noOcclusion().forceSolidOn());

	public static final Block COPPER_RAIL = register("copper_rail", dev.copperworks.block.CopperRailBlock::new,
			metal().strength(0.7f).noCollision());

	public static final Block COPPER_BRAKE_RAIL = register("copper_brake_rail", dev.copperworks.block.CopperBrakeRailBlock::new,
			metal().strength(0.7f).noCollision());

	public static final Block COPPER_DETECTOR_RAIL = register("copper_detector_rail", dev.copperworks.block.CopperDetectorRailBlock::new,
			metal().strength(0.7f).noCollision());

	public static final Block COPPER_SWITCH_RAIL = register("copper_switch_rail", dev.copperworks.block.CopperSwitchRailBlock::new,
			metal().strength(0.7f).noCollision());

	public static final Block TRACK_SIGNAL = register("track_signal", dev.copperworks.block.TrackSignalBlock::new,
			metal().strength(1.5f, 6f).noOcclusion().lightLevel(state -> 5));

	public static final Block TRAIN_STATION = register("station_core", dev.copperworks.block.TrainStationBlock::new,
			metal().strength(2f, 6f));

	public static final Block STATION_FLOOR = register("station_floor", dev.copperworks.block.station.StationFloorBlock::new,
			metal().strength(2f, 6f));
	public static final Block STATION_COLUMN = register("station_column", dev.copperworks.block.station.StationPostBlock::new,
			metal().strength(2f, 6f).noOcclusion());
	public static final Block STATION_ROOF = register("station_roof", dev.copperworks.block.station.StationRoofBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block STATION_BENCH = register("station_bench", dev.copperworks.block.station.StationBenchBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block STATION_LAMP = register("station_lamp", dev.copperworks.block.station.StationLampBlock::new,
			metal().strength(1.5f, 6f).noOcclusion().lightLevel(dev.copperworks.block.station.StationLampBlock::light));
	public static final Block STATION_SIGNAL = register("station_signal", dev.copperworks.block.station.StationSignalBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block STATION_SIGN = register("station_sign", dev.copperworks.block.station.StationSignBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block STATION_CLOCK = register("station_clock", dev.copperworks.block.station.StationClockBlock::new,
			metal().strength(1.5f, 6f).noOcclusion());
	public static final Block STATION_LUGGAGE = register("station_luggage", dev.copperworks.block.station.StationLuggageBlock::new,
			metal().strength(1f, 3f).noOcclusion());
	public static final Block STATION_PLANTER = register("station_planter", dev.copperworks.block.station.StationPlanterBlock::new,
			metal().strength(1f, 3f).noOcclusion());

	public static final Block BLUEPRINT_TABLE = register("blueprint_table", dev.copperworks.block.BlueprintTableBlock::new,
			metal().strength(2f, 6f).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

	/** El portal de las ruinas del Caballero: no se puede romper ni mover. */
	public static final Block KNIGHT_PORTAL = register("knight_portal", dev.copperworks.block.KnightPortalBlock::new,
			metal().strength(-1f, 3600000f).noLootTable().noOcclusion()
					.lightLevel(state -> state.getValue(dev.copperworks.block.KnightPortalBlock.RETURN)
							|| state.getValue(dev.copperworks.block.KnightPortalBlock.ACTIVE) ? 13 : 4)
					.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

	/** El trono del Caballero: lo pone la sala del trono, así que no tiene objeto. */
	public static final Block KNIGHT_THRONE = registerBlockOnly("knight_throne", dev.copperworks.block.KnightThroneBlock::new,
			metal().strength(-1f, 3600000f).noLootTable().noOcclusion().lightLevel(state -> 6)
					.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

	/** El cofre de la ensambladora: lo pone la propia máquina, así que no tiene objeto. */
	public static final Block ASSEMBLER_CHEST = registerBlockOnly("assembler_chest", dev.copperworks.block.AssemblerChestBlock::new,
			metal().strength(2.5f, 6f).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

	/** Solo aporta modelos para las animaciones; no tiene objeto ni se puede colocar. */
	public static final Block ROTOR = registerBlockOnly("rotor", RotorBlock::new,
			BlockBehaviour.Properties.of().noCollision().noOcclusion().instabreak());

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.COPPER);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		return register(name, factory, properties, BlockItem::new);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties, java.util.function.BiFunction<Block, Item.Properties, Item> itemFactory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, CopperWorks.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		Item item = itemFactory.apply(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		return block;
	}

	private static Block registerBlockOnly(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, CopperWorks.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		return Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
	}

	public static void init() {
	}
}
