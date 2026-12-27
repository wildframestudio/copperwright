package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTab {
	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
			CopperWorks.id("main"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.copperworks.main"))
					.icon(() -> new ItemStack(ModBlocks.COPPER_GEARBOX))
					.backgroundTexture(CopperWorks.id("textures/gui/creative_copper.png"))
					.displayItems((params, output) -> {
						output.accept(ModItems.COPPER_MANUAL);
						output.accept(ModBlocks.COPPER_CRANK);
						output.accept(ModBlocks.ELEVATOR_MOTOR);
						output.accept(ModBlocks.ELEVATOR_RAIL);
						output.accept(ModBlocks.ELEVATOR_CALL);
						output.accept(ModBlocks.WATER_WHEEL);
						output.accept(ModBlocks.COPPER_SHAFT);
						output.accept(ModBlocks.COPPER_ELBOW);
						output.accept(ModBlocks.COPPER_GEARBOX);
						output.accept(ModBlocks.COPPER_REGULATOR);
						output.accept(ModBlocks.COPPER_MULTIPLIER);
						output.accept(ModBlocks.FLYWHEEL);
						output.accept(ModBlocks.WINDMILL);
						output.accept(ModItems.WINDMILL_SAIL);
						output.accept(ModBlocks.BOILER);
						output.accept(ModBlocks.STEAM_ENGINE);
						output.accept(ModBlocks.LARGE_WATER_WHEEL);
						output.accept(ModBlocks.AIR_TURBINE);
						output.accept(ModBlocks.REDSTONE_ENGINE);
						output.accept(ModBlocks.COPPER_CHARGER);
						output.accept(ModBlocks.ROBOT_BEACON);
						output.accept(ModBlocks.COMPRESSOR);
						output.accept(ModBlocks.ARMOR_STATION);
						output.accept(ModItems.AIR_TANK);
						ItemStack full = new ItemStack(ModItems.AIR_TANK);
						dev.copperworks.item.AirTankItem.setAir(full, dev.copperworks.item.AirTankItem.CAPACITY);
						output.accept(full);
						output.accept(ModBlocks.CRUSHER);
						output.accept(ModBlocks.COPPER_PRESS);
						output.accept(ModBlocks.COPPER_DRILL);
						output.accept(ModBlocks.COPPER_QUARRY);
						output.accept(ModBlocks.QUARRY_MARKER);
						output.accept(ModItems.QUARRY_BEAM);
						output.accept(ModItems.DIAMOND_BIT);
						output.accept(ModItems.QUARRY_CRUSHER);
						output.accept(ModItems.SILK_BIT);
						output.accept(ModBlocks.ITEM_PIPE);
						output.accept(ModBlocks.COPPER_CONVEYOR);
						output.accept(ModBlocks.CONVEYOR_LEGS);
						output.accept(ModBlocks.BELT_SPLITTER);
						output.accept(ModBlocks.BELT_MERGER);
						output.accept(ModBlocks.SMART_SPLITTER);
						output.accept(ModItems.BELT_FILTER);
						output.accept(ModItems.RUINS_COMPASS);
						output.accept(ModItems.BROKEN_SWORD);
						output.accept(ModBlocks.KNIGHT_PORTAL);
						output.accept(ModItems.KNIGHT_SWORD);
						ModItems.KNIGHT_ESSENCES.forEach(output::accept);
						output.accept(ModItems.KNIGHT_HELMET);
						output.accept(ModItems.KNIGHT_CHESTPLATE);
						output.accept(ModItems.KNIGHT_LEGGINGS);
						output.accept(ModItems.KNIGHT_BOOTS);
						output.accept(ModBlocks.COPPER_ARM);
						output.accept(ModBlocks.WATER_PUMP);
						output.accept(ModBlocks.WATER_PIPE);
						output.accept(ModBlocks.WATER_TANK);
						output.accept(ModBlocks.WATER_TAP);
						output.accept(ModBlocks.BLUEPRINT_TABLE);
						output.accept(ModBlocks.ASSEMBLER_PANEL);
						output.accept(ModBlocks.ASSEMBLER_ARM);
						output.accept(ModItems.BLUEPRINT_BLANK);
						for (String made : new String[] { "motor", "circuit", "robot_core", "jetpack", "copper_shaft", "copper_elbow",
								"copper_gearbox", "copper_conveyor", "water_pipe", "copper_arm" }) {
							output.accept(dev.copperworks.item.BlueprintItem.of(CopperWorks.id(made)));
						}
						output.accept(ModItems.MOTOR);
						output.accept(ModItems.CIRCUIT);
						output.accept(ModItems.ROBOT_CORE);
						output.accept(ModItems.JETPACK);
						output.accept(ModItems.COPPER_PLATE);
						output.accept(ModItems.IRON_PLATE);
						output.accept(ModItems.GOLD_PLATE);
						output.accept(ModItems.CRUSHED_IRON);
						output.accept(ModItems.CRUSHED_COPPER);
						output.accept(ModItems.CRUSHED_GOLD);
						output.accept(ModItems.COPPER_GOGGLES);
						output.accept(ModItems.COPPER_WRENCH);
						output.accept(ModItems.COPPER_LINKER);
						output.accept(ModItems.REGULATOR_REMOTE);
						output.accept(ModItems.PAINT_BRUSH);
						ModItems.PAINT_CANS.values().forEach(output::accept);
						ModItems.UPGRADES.values().forEach(output::accept);
					})
					.build());

	/** Lo del tren, en su propia pestaña. */
	public static final CreativeModeTab TRAINS = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
			CopperWorks.id("trains"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.copperworks.trains"))
					.icon(() -> new ItemStack(ModItems.COPPER_LOCOMOTIVE))
					.backgroundTexture(CopperWorks.id("textures/gui/creative_copper.png"))
					.displayItems((params, output) -> {
						output.accept(ModItems.COPPER_LOCOMOTIVE);
						output.accept(ModItems.CARGO_WAGON);
						output.accept(ModItems.PASSENGER_WAGON);
						output.accept(ModItems.TANK_WAGON);
						output.accept(ModItems.ROUTE_SHEET);
						output.accept(ModBlocks.COPPER_RAIL);
						output.accept(ModBlocks.COPPER_BRAKE_RAIL);
						output.accept(ModBlocks.COPPER_DETECTOR_RAIL);
						output.accept(ModBlocks.COPPER_SWITCH_RAIL);
						output.accept(ModBlocks.TRACK_SIGNAL);
						output.accept(ModBlocks.TRAIN_STATION);
						output.accept(ModBlocks.STATION_FLOOR);
						output.accept(ModBlocks.STATION_COLUMN);
						output.accept(ModBlocks.STATION_ROOF);
						output.accept(ModBlocks.STATION_BENCH);
						output.accept(ModBlocks.STATION_LAMP);
						output.accept(ModBlocks.STATION_SIGNAL);
						output.accept(ModBlocks.STATION_SIGN);
						output.accept(ModBlocks.STATION_CLOCK);
						output.accept(ModBlocks.STATION_LUGGAGE);
						output.accept(ModBlocks.STATION_PLANTER);
					})
					.build());

	private ModCreativeTab() {
	}

	public static void init() {
	}
}
