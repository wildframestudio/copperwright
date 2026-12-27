package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ChargerMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.BaseEntityBlock;

public final class ModMenus {
	public static final ExtendedMenuType<ChargerMenu, BlockPos> CHARGER = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("copper_charger"), new ExtendedMenuType<>(ChargerMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.RegulatorMenu, BlockPos> REGULATOR = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("copper_regulator"), new ExtendedMenuType<>(dev.copperworks.block.RegulatorMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.BeaconMenu, BlockPos> ROBOT_BEACON = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("robot_beacon"), new ExtendedMenuType<>(dev.copperworks.block.BeaconMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.HospitalMenu, BlockPos> HOSPITAL = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("robot_hospital"), new ExtendedMenuType<>(dev.copperworks.block.HospitalMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.CompressorMenu, BlockPos> COMPRESSOR = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("compressor"), new ExtendedMenuType<>(dev.copperworks.block.CompressorMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.ArmorStationMenu, BlockPos> ARMOR_STATION = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("armor_station"), new ExtendedMenuType<>(dev.copperworks.block.ArmorStationMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.AssemblerMenu, BlockPos> ASSEMBLER = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("assembler_panel"), new ExtendedMenuType<>(dev.copperworks.block.AssemblerMenu::new, BlockPos.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.BlueprintTableMenu, dev.copperworks.block.BlueprintTableData> BLUEPRINT_TABLE =
			Registry.register(BuiltInRegistries.MENU, CopperWorks.id("blueprint_table"),
					new ExtendedMenuType<>(dev.copperworks.block.BlueprintTableMenu::new, dev.copperworks.block.BlueprintTableData.STREAM_CODEC));

	public static final ExtendedMenuType<dev.copperworks.block.BeltFilterMenu, BlockPos> BELT_FILTER = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("smart_splitter"), new ExtendedMenuType<>(dev.copperworks.block.BeltFilterMenu::new, BlockPos.STREAM_CODEC));

	/** El filtro de cinta en la mano; el dato dice si va en la mano izquierda. */
	public static final ExtendedMenuType<dev.copperworks.block.BeltFilterItemMenu, Boolean> BELT_FILTER_ITEM = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("belt_filter"), new ExtendedMenuType<>(dev.copperworks.block.BeltFilterItemMenu::new,
					net.minecraft.network.codec.ByteBufCodecs.BOOL));

	public static final ExtendedMenuType<dev.copperworks.quarry.QuarryMenu, BlockPos> QUARRY = Registry.register(BuiltInRegistries.MENU,
			CopperWorks.id("copper_quarry"), new ExtendedMenuType<>(dev.copperworks.quarry.QuarryMenu::new, BlockPos.STREAM_CODEC));

	public static void init() {
	}
}
