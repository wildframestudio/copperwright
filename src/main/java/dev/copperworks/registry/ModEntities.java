package dev.copperworks.registry;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.CleanerRobot;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	private static final ResourceKey<EntityType<?>> CLEANER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("cleaner_robot"));
	public static final EntityType<CleanerRobot> CLEANER_ROBOT = Registry.register(BuiltInRegistries.ENTITY_TYPE, CLEANER_KEY,
			EntityType.Builder.of(CleanerRobot::new, MobCategory.MISC).sized(0.75f, 0.9f).clientTrackingRange(8).build(CLEANER_KEY));

	private static final ResourceKey<EntityType<?>> HARVESTER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("harvester_robot"));
	public static final EntityType<dev.copperworks.entity.HarvesterRobot> HARVESTER_ROBOT = Registry.register(BuiltInRegistries.ENTITY_TYPE, HARVESTER_KEY,
			EntityType.Builder.<dev.copperworks.entity.HarvesterRobot>of(dev.copperworks.entity.HarvesterRobot::new, MobCategory.MISC)
					.sized(0.7f, 0.85f).clientTrackingRange(8).build(HARVESTER_KEY));

	private static final ResourceKey<EntityType<?>> MECHANIC_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("mechanic_robot"));
	public static final EntityType<dev.copperworks.entity.MechanicRobot> MECHANIC_ROBOT = Registry.register(BuiltInRegistries.ENTITY_TYPE, MECHANIC_KEY,
			EntityType.Builder.<dev.copperworks.entity.MechanicRobot>of(dev.copperworks.entity.MechanicRobot::new, MobCategory.MISC)
					.sized(0.75f, 1.2f).clientTrackingRange(10).build(MECHANIC_KEY));

	private static final ResourceKey<EntityType<?>> GUARDIAN_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("guardian_robot"));
	public static final EntityType<dev.copperworks.entity.GuardianRobot> GUARDIAN_ROBOT = Registry.register(BuiltInRegistries.ENTITY_TYPE, GUARDIAN_KEY,
			EntityType.Builder.<dev.copperworks.entity.GuardianRobot>of(dev.copperworks.entity.GuardianRobot::new, MobCategory.MISC)
					.sized(0.9f, 1.55f).clientTrackingRange(8).build(GUARDIAN_KEY));

	private static final ResourceKey<EntityType<?>> SUIT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("mech_suit"));
	public static final EntityType<dev.copperworks.entity.MechSuit> MECH_SUIT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SUIT_KEY,
			EntityType.Builder.<dev.copperworks.entity.MechSuit>of(dev.copperworks.entity.MechSuit::new, MobCategory.MISC)
					.sized(0.7f, 1.975f).clientTrackingRange(10).build(SUIT_KEY));

	private static final ResourceKey<EntityType<?>> PLATFORM_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("elevator_platform"));
	/** No manda su posición: cliente y servidor la calculan igual a partir del destino y la velocidad. */
	public static final EntityType<dev.copperworks.entity.ElevatorPlatform> ELEVATOR_PLATFORM = Registry.register(BuiltInRegistries.ENTITY_TYPE, PLATFORM_KEY,
			EntityType.Builder.<dev.copperworks.entity.ElevatorPlatform>of(dev.copperworks.entity.ElevatorPlatform::new, MobCategory.MISC)
					.sized(3f, dev.copperworks.entity.ElevatorPlatform.THICKNESS).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE)
					.fireImmune().noLootTable().noSummon().build(PLATFORM_KEY));

	private static final ResourceKey<EntityType<?>> PANEL_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("elevator_panel"));
	/** El poste con la caja de botones de la plataforma; cada lado la coloca sobre ella. */
	public static final EntityType<dev.copperworks.entity.ElevatorPanel> ELEVATOR_PANEL = Registry.register(BuiltInRegistries.ENTITY_TYPE, PANEL_KEY,
			EntityType.Builder.<dev.copperworks.entity.ElevatorPanel>of(dev.copperworks.entity.ElevatorPanel::new, MobCategory.MISC)
					.sized(0.5f, dev.copperworks.entity.ElevatorPanel.HEIGHT).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE)
					.fireImmune().noLootTable().noSummon().build(PANEL_KEY));

	private static final ResourceKey<EntityType<?>> KNIGHT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("copper_knight"));
	public static final EntityType<dev.copperworks.entity.CopperKnight> COPPER_KNIGHT = Registry.register(BuiltInRegistries.ENTITY_TYPE, KNIGHT_KEY,
			EntityType.Builder.<dev.copperworks.entity.CopperKnight>of(dev.copperworks.entity.CopperKnight::new, MobCategory.MONSTER)
					.sized(1.2f, 3.3f).eyeHeight(3.0f).fireImmune().clientTrackingRange(12).updateInterval(1).build(KNIGHT_KEY));

	private static final ResourceKey<EntityType<?>> PHANTOM_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("phantom_sword"));
	public static final EntityType<dev.copperworks.entity.PhantomSword> PHANTOM_SWORD = Registry.register(BuiltInRegistries.ENTITY_TYPE, PHANTOM_KEY,
			EntityType.Builder.<dev.copperworks.entity.PhantomSword>of(dev.copperworks.entity.PhantomSword::new, MobCategory.MISC)
					.sized(0.6f, 2f).clientTrackingRange(8).updateInterval(1).noSave().noLootTable().build(PHANTOM_KEY));

	private static final ResourceKey<EntityType<?>> STUCK_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("stuck_sword"));
	/** La espada rota clavada en el pedestal, a la espera de que se acepte el reto. */
	public static final EntityType<dev.copperworks.entity.StuckSword> STUCK_SWORD = Registry.register(BuiltInRegistries.ENTITY_TYPE, STUCK_KEY,
			EntityType.Builder.<dev.copperworks.entity.StuckSword>of(dev.copperworks.entity.StuckSword::new, MobCategory.MISC)
					.sized(0.7f, 1.8f).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE).fireImmune().noLootTable().noSummon().build(STUCK_KEY));

	private ModEntities() {
	}

	private static final ResourceKey<EntityType<?>> LOCO_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("train_locomotive"));
	public static final EntityType<dev.copperworks.entity.Locomotive> TRAIN_LOCO = Registry.register(BuiltInRegistries.ENTITY_TYPE, LOCO_KEY,
			EntityType.Builder.<dev.copperworks.entity.Locomotive>of(dev.copperworks.entity.Locomotive::new, MobCategory.MISC)
					.sized(2.5f, 2.5f).clientTrackingRange(10).updateInterval(20).fireImmune().noLootTable().noSummon().build(LOCO_KEY));

	/** Los vagones los crea la locomotora: no se guardan. */
	private static final ResourceKey<EntityType<?>> WAGON_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("train_wagon"));
	public static final EntityType<dev.copperworks.entity.TrainCar> TRAIN_WAGON = Registry.register(BuiltInRegistries.ENTITY_TYPE, WAGON_KEY,
			EntityType.Builder.<dev.copperworks.entity.TrainCar>of(dev.copperworks.entity.TrainCar::new, MobCategory.MISC)
					.sized(2.5f, 2.5f).clientTrackingRange(10).updateInterval(20).fireImmune().noLootTable().noSummon().noSave().build(WAGON_KEY));

	private static final ResourceKey<EntityType<?>> TRAIN_PART_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("train_part"));
	public static final EntityType<dev.copperworks.entity.TrainPart> TRAIN_PART = Registry.register(BuiltInRegistries.ENTITY_TYPE, TRAIN_PART_KEY,
			EntityType.Builder.<dev.copperworks.entity.TrainPart>of(dev.copperworks.entity.TrainPart::new, MobCategory.MISC)
					.sized(1f, 1f).clientTrackingRange(10).updateInterval(20).fireImmune().noLootTable().noSummon().build(TRAIN_PART_KEY));

	private static final ResourceKey<EntityType<?>> STATION_SEAT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CopperWorks.id("station_seat"));
	public static final EntityType<dev.copperworks.entity.StationSeat> STATION_SEAT = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			STATION_SEAT_KEY, EntityType.Builder.<dev.copperworks.entity.StationSeat>of(dev.copperworks.entity.StationSeat::new, MobCategory.MISC)
					.sized(0.01f, 0.01f).clientTrackingRange(8).fireImmune().noLootTable().noSummon().build(STATION_SEAT_KEY));

	/** Mantiene cargado el mundo alrededor de un tren en ruta; caduca solo si el tren deja de renovarlo. */
	/** La cantera mantiene cargado donde trabaja. */
	public static final net.minecraft.server.level.TicketType QUARRY_TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE,
			CopperWorks.id("quarry"), new net.minecraft.server.level.TicketType(60L, net.minecraft.server.level.TicketType.FLAG_PERSIST
					| net.minecraft.server.level.TicketType.FLAG_LOADING | net.minecraft.server.level.TicketType.FLAG_SIMULATION
					| net.minecraft.server.level.TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

	public static final net.minecraft.server.level.TicketType TRAIN_TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE,
			CopperWorks.id("train"), new net.minecraft.server.level.TicketType(60L, net.minecraft.server.level.TicketType.FLAG_PERSIST
					| net.minecraft.server.level.TicketType.FLAG_LOADING | net.minecraft.server.level.TicketType.FLAG_SIMULATION
					| net.minecraft.server.level.TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

	public static void init() {
		FabricDefaultAttributeRegistry.register(CLEANER_ROBOT, CleanerRobot.createAttributes());
		FabricDefaultAttributeRegistry.register(HARVESTER_ROBOT, dev.copperworks.entity.HarvesterRobot.createAttributes());
		FabricDefaultAttributeRegistry.register(GUARDIAN_ROBOT, dev.copperworks.entity.GuardianRobot.createAttributes());
		FabricDefaultAttributeRegistry.register(MECHANIC_ROBOT, dev.copperworks.entity.MechanicRobot.createAttributes());
		FabricDefaultAttributeRegistry.register(COPPER_KNIGHT, dev.copperworks.entity.CopperKnight.createAttributes());
		FabricDefaultAttributeRegistry.register(MECH_SUIT, net.minecraft.world.entity.decoration.ArmorStand.createAttributes());
	}
}
