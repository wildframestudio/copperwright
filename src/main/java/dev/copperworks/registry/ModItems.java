package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class ModItems {
	public static final Item QUARRY_BEAM = register("quarry_beam");
	public static final Item DIAMOND_BIT = registerQuarryUpgrade("upgrade_diamond_bit");
	public static final Item QUARRY_CRUSHER = registerQuarryUpgrade("upgrade_crusher");
	public static final Item SILK_BIT = registerQuarryUpgrade("upgrade_silk_touch");

	private static Item registerQuarryUpgrade(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
						net.minecraft.network.chat.Component.translatable("item.copperworks." + name + ".desc")
								.withStyle(net.minecraft.ChatFormatting.GRAY))))));
	}

	public static final Item CRUSHED_IRON = register("crushed_iron");
	public static final Item CRUSHED_COPPER = register("crushed_copper");
	public static final Item CRUSHED_GOLD = register("crushed_gold");

	public static final Item COPPER_PLATE = register("copper_plate");
	public static final Item IRON_PLATE = register("iron_plate");
	public static final Item GOLD_PLATE = register("gold_plate");
	/** Fases intermedias del lingote bajo la prensa: solo para dibujar, no están en la pestaña creativa. */
	public static final Item COPPER_PRESSED_1 = register("copper_pressed_1");
	public static final Item COPPER_PRESSED_2 = register("copper_pressed_2");
	public static final Item IRON_PRESSED_1 = register("iron_pressed_1");
	public static final Item IRON_PRESSED_2 = register("iron_pressed_2");
	public static final Item GOLD_PRESSED_1 = register("gold_pressed_1");
	public static final Item GOLD_PRESSED_2 = register("gold_pressed_2");
	public static final Item BLUEPRINT_BLANK = register("blueprint_blank");
	public static final Item BLUEPRINT = registerBlueprint();
	public static final Item ROBOT_CORE = register("robot_core");
	public static final Item MOTOR = register("motor");
	public static final Item CIRCUIT = register("circuit");
	public static final Item WINDMILL_SAIL = register("windmill_sail");
	/** Apunta 9 objetos para las salidas del divisor inteligente. */
	public static final Item BELT_FILTER = registerBeltFilter();
	/** Pieza de ensamblaje: todavía no vuela por sí sola. */
	public static final Item JETPACK = register("jetpack");

	/** La llave del portal del Caballero; se gasta al usarla. */
	public static final Item BROKEN_SWORD = register("broken_sword");
	public static final Item RUINS_COMPASS = registerRuinsCompass();
	public static final Item KNIGHT_SWORD = registerKnightSword();
	/** La deja el Caballero al morir: una por pelea, para fabricar su armadura. */
	/** Una por pieza de armadura: I botas, II yelmo, III grebas y IV peto. La primera conserva el nombre de siempre. */
	public static final java.util.List<Item> KNIGHT_ESSENCES = java.util.List.of(registerEssence("knight_essence", "boots"),
			registerEssence("knight_essence_2", "helmet"), registerEssence("knight_essence_3", "leggings"),
			registerEssence("knight_essence_4", "chestplate"));
	public static final Item KNIGHT_HELMET = registerKnightArmor("knight_helmet", net.minecraft.world.item.equipment.ArmorType.HELMET);
	public static final Item KNIGHT_CHESTPLATE = registerKnightArmor("knight_chestplate", net.minecraft.world.item.equipment.ArmorType.CHESTPLATE);
	public static final Item KNIGHT_LEGGINGS = registerKnightArmor("knight_leggings", net.minecraft.world.item.equipment.ArmorType.LEGGINGS);
	public static final Item KNIGHT_BOOTS = registerKnightArmor("knight_boots", net.minecraft.world.item.equipment.ArmorType.BOOTS);

	private static Item registerRuinsCompass() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("ruins_compass"));
		var use = net.minecraft.network.chat.Component.translatable("item.copperworks.ruins_compass.desc")
				.withStyle(style -> style.withItalic(false).withColor(net.minecraft.ChatFormatting.GRAY));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.RuinsCompassItem(new Item.Properties().setId(key).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.LORE,
						new net.minecraft.world.item.component.ItemLore(java.util.List.of(use)))));
	}

	private static Item registerEssence(String name, String piece) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		var use = net.minecraft.network.chat.Component.translatable("item.copperworks.knight_essence." + piece)
				.withStyle(style -> style.withItalic(false).withColor(net.minecraft.ChatFormatting.GRAY));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).fireResistant()
				.rarity(net.minecraft.world.item.Rarity.EPIC)
				.component(net.minecraft.core.component.DataComponents.LORE,
						new net.minecraft.world.item.component.ItemLore(java.util.List.of(use)))));
	}

	/** Protege algo más que la de netherita. */
	private static Item registerKnightArmor(String name, net.minecraft.world.item.equipment.ArmorType type) {
		var material = new net.minecraft.world.item.equipment.ArmorMaterial(45,
				java.util.Map.of(net.minecraft.world.item.equipment.ArmorType.HELMET, 3, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 8,
						net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 6, net.minecraft.world.item.equipment.ArmorType.BOOTS, 3),
				15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE, 4f, 0.1f, net.minecraft.tags.ItemTags.REPAIRS_NETHERITE_ARMOR,
				ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, CopperWorks.id("knight")));
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.KnightArmorItem(new Item.Properties().setId(key)
				.humanoidArmor(material, type).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
	}

	private static Item registerKnightSword() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("knight_sword"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.KnightSwordItem(new Item.Properties().setId(key)
				.sword(net.minecraft.world.item.ToolMaterial.DIAMOND, 5f, -2.4f).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
	}

	private static Item registerBeltFilter() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("belt_filter"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.BeltFilterItem(new Item.Properties().setId(key).stacksTo(1)));
	}

	private static Item registerBlueprint() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("blueprint"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.BlueprintItem(new Item.Properties().setId(key).stacksTo(1)));
	}

	public static final Item COPPER_LOCOMOTIVE = registerTrain("copper_locomotive", dev.copperworks.item.LocomotiveItem::new, 1);
	public static final Item CARGO_WAGON = registerTrain("cargo_wagon", dev.copperworks.item.WagonItem::new, 16);
	public static final Item PASSENGER_WAGON = registerTrain("passenger_wagon",
			properties -> new dev.copperworks.item.WagonItem(properties, dev.copperworks.train.Wagon.Kind.PASSENGER), 16);
	public static final Item TANK_WAGON = registerTrain("tank_wagon",
			properties -> new dev.copperworks.item.WagonItem(properties, dev.copperworks.train.Wagon.Kind.TANK), 16);
	public static final Item ROUTE_SHEET = registerTrain("route_sheet", dev.copperworks.item.RouteSheetItem::new, 1);

	private static Item registerTrain(String name, java.util.function.Function<Item.Properties, Item> factory, int stack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(stack)));
	}

	public static final Item COPPER_GOGGLES = registerGoggles();
	public static final Item COPPER_WRENCH = registerWrench();
	public static final Item REGULATOR_REMOTE = registerRemote();
	public static final Item COPPER_LINKER = registerLinker();
	public static final Item PAINT_BRUSH = registerBrush();
	public static final java.util.Map<net.minecraft.world.item.DyeColor, Item> PAINT_CANS = registerCans();

	/** Se repara con lana en el yunque. */
	private static Item registerBrush() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("paint_brush"));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).durability(128)
				.repairable(net.minecraft.tags.ItemTags.WOOL)));
	}

	private static java.util.Map<net.minecraft.world.item.DyeColor, Item> registerCans() {
		var cans = new java.util.EnumMap<net.minecraft.world.item.DyeColor, Item>(net.minecraft.world.item.DyeColor.class);
		for (var color : net.minecraft.world.item.DyeColor.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("paint_can_" + color.getName()));
			cans.put(color, Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.PaintCanItem(color,
					new Item.Properties().setId(key).durability(dev.copperworks.item.PaintCanItem.USES))));
		}
		return cans;
	}

	public static final Item COPPER_MANUAL = registerManual();
	public static final Item AIR_TANK = registerTank();
	public static final Item MECH_HELMET = registerArmor("mech_helmet", net.minecraft.world.item.equipment.ArmorType.HELMET);
	public static final Item MECH_CHESTPLATE = registerArmor("mech_chestplate", net.minecraft.world.item.equipment.ArmorType.CHESTPLATE);
	public static final Item MECH_LEGGINGS = registerArmor("mech_leggings", net.minecraft.world.item.equipment.ArmorType.LEGGINGS);
	public static final Item MECH_BOOTS = registerArmor("mech_boots", net.minecraft.world.item.equipment.ArmorType.BOOTS);

	public static final java.util.Map<dev.copperworks.block.Upgrade, Item> UPGRADES = registerUpgrades();

	private static java.util.Map<dev.copperworks.block.Upgrade, Item> registerUpgrades() {
		java.util.Map<dev.copperworks.block.Upgrade, Item> map = new java.util.EnumMap<>(dev.copperworks.block.Upgrade.class);
		for (dev.copperworks.block.Upgrade u : dev.copperworks.block.Upgrade.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(u.id));
			Item.Properties props = new Item.Properties().setId(key).stacksTo(1)
					.component(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
							net.minecraft.network.chat.Component.translatable("item.copperworks." + u.id + ".desc")
									.withStyle(net.minecraft.ChatFormatting.GRAY),
							// A quién afecta.
							net.minecraft.network.chat.Component.translatable("tooltip.copperworks.upgrade." + (u.only == null ? "global" : u.only.name().toLowerCase(java.util.Locale.ROOT)))
									.withStyle(u.only == null ? net.minecraft.ChatFormatting.GOLD
											: u.only == dev.copperworks.block.RobotType.CLEANER ? net.minecraft.ChatFormatting.AQUA
											: u.only == dev.copperworks.block.RobotType.GUARDIAN ? net.minecraft.ChatFormatting.RED
											: u.only == dev.copperworks.block.RobotType.MECHANIC ? net.minecraft.ChatFormatting.LIGHT_PURPLE : net.minecraft.ChatFormatting.GREEN))));
			map.put(u, Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.UpgradeItem(u, props)));
		}
		return map;
	}

	private ModItems() {
	}

	private static Item registerManual() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("copper_manual"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.book.ManualItem(new Item.Properties().setId(key).stacksTo(1)));
	}

	private static Item register(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}

	/** Gafas: se llevan en la cabeza (sin capa de armadura: el juego dibuja el modelo del objeto). */
	private static Item registerGoggles() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("copper_goggles"));
		Item.Properties props = new Item.Properties().setId(key).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
						net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD)
								.setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_COPPER).build());
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(props));
	}

	/** Llave inglesa: sirve para cambiar la forma de los codos. */
	private static Item registerWrench() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("copper_wrench"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.WrenchItem(new Item.Properties().setId(key).stacksTo(1)));
	}

	private static Item registerLinker() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("copper_linker"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.LinkerItem(new Item.Properties().setId(key).stacksTo(1)
				.component(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
						net.minecraft.network.chat.Component.translatable("item.copperworks.copper_linker.desc")
								.withStyle(net.minecraft.ChatFormatting.GRAY))))));
	}

	private static Item registerRemote() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("regulator_remote"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.RegulatorRemoteItem(new Item.Properties().setId(key).stacksTo(1)));
	}


	private static Item registerTank() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id("air_tank"));
		return Registry.register(BuiltInRegistries.ITEM, key, new dev.copperworks.item.AirTankItem(new Item.Properties().setId(key).stacksTo(1)));
	}

	/** Armadura mecánica de cobre: protege como la de hierro. */
	private static Item registerArmor(String name, net.minecraft.world.item.equipment.ArmorType type) {
		var material = new net.minecraft.world.item.equipment.ArmorMaterial(15,
				java.util.Map.of(net.minecraft.world.item.equipment.ArmorType.HELMET, 2, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 6,
						net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 5, net.minecraft.world.item.equipment.ArmorType.BOOTS, 2),
				9, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_COPPER, 0f, 0f, net.minecraft.tags.ItemTags.REPAIRS_COPPER_ARMOR,
				ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, CopperWorks.id("copper_mech")));
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key,
				new dev.copperworks.item.MechArmorItem(type.getSlot(), new Item.Properties().setId(key).humanoidArmor(material, type)
						// El conjunto es inseparable: ninguna pieza se gasta por su cuenta.
						.component(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE)));
	}

	public static void init() {
	}
}
