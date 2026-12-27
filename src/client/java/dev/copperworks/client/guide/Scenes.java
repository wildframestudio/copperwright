package dev.copperworks.client.guide;

import static dev.copperworks.client.guide.Stage.rad;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.block.ConveyorBlock;
import dev.copperworks.block.RotorBlock.Part;
import dev.copperworks.client.GuideRigs;
import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.entity.ElevatorPlatform;
import dev.copperworks.entity.HarvesterRobot;
import dev.copperworks.entity.MechSuit;
import dev.copperworks.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Todas las escenas de la guía, y desde qué objeto se abre cada una. */
public final class Scenes {
	/** Cuánto está girada la escena de los tubos de objetos, para que las cosas planas de dentro miren de frente. */
	private static final float PIPE_VIEW = 0.4f;
	/** Giro de los ejes de las escenas, en grados por tick. */
	private static final float SPIN = 5f;

	private static final List<Scene> ALL = List.of(
			scene("shaft", "copper_shaft", List.of("copper_shaft", "copper_crank"), -0.35f, 0.55f,
					Scenes::shaftLine, Scenes::shaftCrank, Scenes::shaftEntry),
			scene("water_wheel", "water_wheel", List.of("water_wheel"), -0.45f, 0.45f,
					Scenes::wheelWater, Scenes::wheelPlace, Scenes::wheelShaft),
			scene("large_wheel", "large_water_wheel", List.of("large_water_wheel"), -0.3f, 0.3f,
					Scenes::largePlace, Scenes::largeWater, Scenes::largeShaft),
			scene("windmill", "windmill", List.of("windmill", "windmill_sail"), -0.4f, 0.25f,
					Scenes::millPlace, Scenes::millSails, Scenes::millMore, Scenes::millShaft),
			scene("steam_engine", "steam_engine", List.of("steam_engine", "boiler"), -0.5f, 0.55f,
					Scenes::steamPlace, Scenes::steamBoiler, Scenes::steamWater, Scenes::steamFuel, Scenes::steamTurn),
			scene("air_turbine", "air_turbine", List.of("air_turbine"), 0.65f, 0.55f,
					Scenes::turbinePlace, Scenes::turbineTank, Scenes::turbineShaft),
			scene("redstone_engine", "redstone_engine", List.of("redstone_engine"), 0.65f, 0.55f,
					Scenes::redPlace, Scenes::redDust, Scenes::redLever),
			scene("flywheel", "flywheel", List.of("flywheel"), -0.5f, 0.4f,
					Scenes::flyPlace, Scenes::flyShaft, Scenes::flyCharge),
			scene("gearbox", "copper_gearbox", List.of("copper_elbow", "copper_gearbox", "copper_wrench"), -0.45f, 0.65f,
					Scenes::elbow, Scenes::elbowWrench, Scenes::gearbox),
			scene("regulator", "copper_regulator", List.of("copper_regulator", "regulator_remote", "copper_multiplier"), -0.55f, 0.55f,
					Scenes::regulator, Scenes::remote, Scenes::multiplier),
			scene("press", "copper_press", List.of("copper_press", "copper_plate", "iron_plate", "gold_plate"), -0.5f, 0.45f,
					Scenes::pressPlace, Scenes::pressIngot, Scenes::pressWork, Scenes::pressPlate),
			scene("crusher", "crusher", List.of("crusher", "crushed_copper", "crushed_iron", "crushed_gold"), -0.5f, 0.6f,
					Scenes::crusherPlace, Scenes::crusherFeed, Scenes::crusherOut),
			scene("drill", "copper_drill", List.of("copper_drill"), -0.5f, 0.5f, Scenes::drillPlace, Scenes::drillWork),
			scene("quarry", "copper_quarry", List.of("copper_quarry", "quarry_marker", "quarry_beam"), -0.5f, 0.7f,
					Scenes::quarryMarkers, Scenes::quarryPlace, Scenes::quarryFrame, Scenes::quarryOutput),
			scene("compressor", "compressor", List.of("compressor", "air_tank"), -0.65f, 0.5f,
					Scenes::compressorPlace, Scenes::compressorTank, Scenes::compressorUse),
			scene("blueprint_table", "blueprint_table", List.of("blueprint_table", "blueprint_blank", "blueprint"), -0.3f, 0.65f,
					Scenes::tablePlace, Scenes::tableDraw, Scenes::tableUnlock),
			scene("assembler", "assembler_panel", List.of("assembler_panel", "assembler_arm", "motor"), -0.35f, 0.75f,
					Scenes::asmBelts, Scenes::asmPanel, Scenes::asmArms, Scenes::asmWork),
			scene("conveyor", "copper_conveyor", List.of("copper_conveyor", "copper_arm", "conveyor_legs"), -0.35f, 0.7f,
					Scenes::beltRun, Scenes::beltSlope, Scenes::beltArm),
			scene("splitter", "belt_splitter", List.of("belt_splitter", "belt_merger", "smart_splitter", "belt_filter"), -0.3f, 0.85f,
					Scenes::split, Scenes::merge, Scenes::smart),
			scene("item_pipe", "item_pipe", List.of("item_pipe"), -PIPE_VIEW, 0.55f, Scenes::pipeLine, Scenes::pipeItems, Scenes::pipeOut),
			scene("elevator", "elevator_motor", List.of("elevator_motor", "elevator_rail", "elevator_call"), -0.55f, 0.35f,
					Scenes::liftRails, Scenes::liftMotor, Scenes::liftPlatform, Scenes::liftCall),
			scene("water", "water_pump", List.of("water_pump", "water_pipe", "water_tank", "water_tap"), -0.35f, 0.6f,
					Scenes::pump, Scenes::pipes, Scenes::tap),
			scene("robots", "copper_charger", List.of("copper_charger", "robot_beacon", "robot_core"), -0.4f, 0.55f,
					Scenes::charger, Scenes::beacon, Scenes::robotCreate, Scenes::robotBattery),
			scene("armor", "armor_station",
					List.of("armor_station", "mech_helmet", "mech_chestplate", "mech_leggings", "mech_boots", "jetpack"), -0.4f, 0.35f,
					Scenes::armorPlace, Scenes::armorWear, Scenes::armorFly, Scenes::armorKneel),
			scene("train", "copper_locomotive",
					List.of("copper_rail", "copper_locomotive", "station_core", "cargo_wagon", "passenger_wagon", "tank_wagon",
							"route_sheet"),
					-0.45f, 0.6f, Scenes::rails, Scenes::station, Scenes::loco, Scenes::wagons));

	private static final Map<Item, Scene> BY_ITEM = new HashMap<>();

	@SafeVarargs
	private static Scene scene(String id, String icon, List<String> items, float yaw, float pitch, Consumer<Stage>... steps) {
		return new Scene(id, icon, items, yaw, pitch, List.of(steps));
	}

	/** La escena de ese objeto, o null. Si un objeto sale en varias, manda la primera. */
	static Scene of(Item item) {
		if (BY_ITEM.isEmpty()) {
			for (Scene scene : ALL) {
				for (String id : scene.items()) {
					BY_ITEM.putIfAbsent(BuiltInRegistries.ITEM.getValue(dev.copperworks.CopperWorks.id(id)), scene);
				}
			}
		}
		return BY_ITEM.get(item);
	}

	/** La escena con ese nombre, o null. */
	public static Scene byId(String id) {
		return ALL.stream().filter(scene -> scene.id().equals(id)).findFirst().orElse(null);
	}

	public static List<Scene> all() {
		return ALL;
	}

	// ---------------------------------------------------------------- piezas que se repiten

	/** Altura de la banda de las cintas, donde van los objetos. */
	private static final float BELT = 7f / 16f;

	private static GuideRigs.Painter together(GuideRigs.Painter... painters) {
		return (pose, collector) -> {
			for (GuideRigs.Painter painter : painters) {
				painter.paint(pose, collector);
			}
		};
	}

	/** Algo que gira sobre el eje Z del modelo alrededor de (0.5, 0.5). */
	private static Stage.Local spunZ(float speed) {
		return (m, t) -> m.translate(0.5f, 0.5f, 0f).rotateZ(rad(t * speed)).translate(-0.5f, -0.5f, 0f);
	}

	private static Stage.Local about(float x, float y, float z, char axis, float speed) {
		return (m, t) -> {
			m.translate(x, y, z);
			if (axis == 'x') {
				m.rotateX(rad(t * speed));
			} else if (axis == 'y') {
				m.rotateY(rad(t * speed));
			} else {
				m.rotateZ(rad(t * speed));
			}
			m.translate(-x, -y, -z);
		};
	}

	/** Los tres engranajes de los lados de las máquinas. */
	private static void sideGears(Stage s, int x, int y, int z, Direction facing, float speed) {
		for (int i = 0; i < 3; i++) {
			int side = i;
			s.part("gear" + side, x, y, z, Part.GEAR, facing, (m, t) -> {
				float spin = t * speed;
				m.translate(0.5f, 0.5f, 0.5f);
				if (side == 1) {
					m.rotateY(rad(180f));
					spin = -spin;
				} else if (side == 2) {
					m.rotateY(rad(90f));
				}
				m.rotateX(rad(spin)).translate(-0.5f, -0.5f, -0.5f);
			});
		}
	}

	private static void crank(Stage s, int x, int y, int z, float speed) {
		s.set(x, y, z, "copper_crank", "facing=east");
		s.part("handle", x, y, z, Part.CRANK_HANDLE, Direction.NORTH, (m, t) -> m.translate(0.5f, 0.5f, 0.5f).rotateX(rad(t * speed))
				.rotateY(rad(-90f)).rotateX(rad(-90f)).rotateY(rad(180f)).translate(-0.5f, -0.5f, -0.5f));
	}

	// ---------------------------------------------------------------- ejes y manivela

	private static void shaftLine(Stage s) {
		s.floor(-2, 3, -1, 1);
		for (int x = 0; x <= 2; x++) {
			s.shaft(x, 0, 0, 'x', 0f, 0f, 0f);
		}
	}

	private static void shaftCrank(Stage s) {
		for (int x = 0; x <= 2; x++) {
			s.shaft(x, 0, 0, 'x', SPIN, 0f, 0f);
		}
		crank(s, 3, 0, 0, SPIN);
	}

	private static void shaftEntry(Stage s) {
		press(s, -1, 0, 0, Direction.WEST, SPIN);
		s.shaft(0, 0, 0, 'x', SPIN, 3f, 0f);
	}

	// ---------------------------------------------------------------- ruedas de agua

	/** Un canal de agua de verdad corriendo hacia el este, bajando desde la fuente. */
	private static void channel(Stage s) {
		for (int x = -2; x <= 2; x++) {
			s.stream(x, 0, (8 - (x + 2)) / 9f, (7 - (x + 2)) / 9f, x == -2, x == 2);
			s.set(x, 0, -1, "industrial_bricks").set(x, 0, 1, "industrial_bricks_slab");
		}
		// El fondo cerrado: así el agua solo corre hacia delante.
		s.set(-3, 0, 0, "industrial_bricks");
	}

	private static void wheelWater(Stage s) {
		s.floor(-3, 2, -1, 1);
		channel(s);
	}

	private static void wheelPlace(Stage s) {
		s.set(0, 1, 0, "water_wheel", "axis=z");
		s.part("wheel", 0, 1, 0, Part.WHEEL, Direction.NORTH, about(0.5f, 0.5f, 0.5f, 'z', 2.25f));
	}

	private static void wheelShaft(Stage s) {
		s.shaft(0, 1, 1, 'z', 2.25f, 0f, 0f);
	}

	private static void largeWheel(Stage s, float speed) {
		s.set(0, 3, 0, "large_water_wheel", "axis=z");
		s.part("hub", 0, 3, 0, Part.LARGE_WATER_WHEEL_HUB, Direction.NORTH, spunZ(speed));
		for (int i = 0; i < 8; i++) {
			int n = i;
			s.part("segment" + n, 0, 3, 0, Part.LARGE_WATER_WHEEL_SEGMENT, Direction.NORTH, (m, t) -> m.translate(0.5f, 0.5f, 0.5f)
					.rotateZ(rad(t * speed + 45f * n)).translate(-0.5f, 1f, -0.5f));
		}
		s.include(-2, 1, 0).include(2, 5, 0);
	}

	private static void largePlace(Stage s) {
		s.floor(-3, 2, -1, 1);
		largeWheel(s, 0f);
	}

	private static void largeWater(Stage s) {
		channel(s);
		largeWheel(s, 1.2f);
	}

	private static void largeShaft(Stage s) {
		s.shaft(0, 3, 1, 'z', 1.2f, 0f, 0f);
	}

	// ---------------------------------------------------------------- molino

	/** A qué altura va el eje: las velas más largas barren cuatro bloques hacia abajo. */
	private static final int MILL = 4;

	private static void mill(Stage s, int sails, float speed) {
		s.set(0, MILL, 0, "windmill", "facing=south");
		s.part("rotor", 0, MILL, 0, Part.WINDMILL_ROTOR, Direction.SOUTH, spunZ(-speed));
		for (int i = 0; i < sails; i++) {
			int sail = i;
			s.part("sail" + sail, 0, MILL, 0, Part.WINDMILL_SAIL, Direction.SOUTH, (m, t) -> m.translate(0.5f, 0.5f, -2.75f / 16f)
					.rotateZ(rad(-t * speed + 90f * (sail % 4))).translate(-0.5f, 0.5f + sail / 4, -0.5f));
		}
		int reach = sails == 0 ? 0 : (sails - 1) / 4 + 1;
		s.include(-reach, MILL - reach, 0).include(reach, MILL + reach, 0);
	}

	private static void millPlace(Stage s) {
		s.floor(-2, 2, -1, 1);
		for (int y = 0; y < MILL; y++) {
			s.set(0, y, 0, "riveted_pillar");
		}
		mill(s, 0, 0f);
		// El encuadre final ya cuenta con las velas.
		s.include(-4, 0, 0).include(4, MILL + 4, 0);
	}

	private static void millSails(Stage s) {
		mill(s, 4, 2f);
		s.fly("sail", "windmill_sail", new Vector3f(2.5f, 0.5f, 2f), new Vector3f(0.5f, MILL + 0.5f, 1.2f), 1f, 30f, 0f);
	}

	private static void millMore(Stage s) {
		s.clearShow();
		mill(s, 16, 4f);
	}

	private static void millShaft(Stage s) {
		s.shaft(0, MILL, -1, 'z', 4f, 0f, 0.4f);
	}

	// ---------------------------------------------------------------- vapor

	private static void engine(Stage s, float speed) {
		s.set(0, 0, 0, "steam_engine", "axis=x");
		s.part("a", 0, 0, 0, Part.STEAM_ENGINE_PISTON_A, Direction.WEST,
				(m, t) -> m.translate(0f, 3f / 32f * (1f + Mth.sin(rad(t * speed))), 0f));
		s.part("b", 0, 0, 0, Part.STEAM_ENGINE_PISTON_B, Direction.WEST,
				(m, t) -> m.translate(0f, 3f / 32f * (1f - Mth.sin(rad(t * speed))), 0f));
		s.part("wheel", 0, 0, 0, Part.STEAM_ENGINE_WHEEL, Direction.WEST, spunZ(speed));
	}

	private static void boiler(Stage s, boolean lit) {
		s.set(-1, 0, 0, "boiler", "facing=south,lit=" + lit);
		s.part("needle", -1, 0, 0, Part.BOILER_NEEDLE, Direction.SOUTH, (m, t) -> m.translate(0.5f, 11f / 16f, 0.5f)
				.rotateZ(rad(lit ? 40f + 4f * Mth.sin(t * 0.4f) : -100f)).translate(-0.5f, -11f / 16f, -0.5f));
	}

	private static void steamPlace(Stage s) {
		s.floor(-2, 2, -1, 1);
		engine(s, 0f);
	}

	private static void steamBoiler(Stage s) {
		boiler(s, false);
	}

	private static void steamWater(Stage s) {
		s.set(-1, 0, -1, "water_pipe", "south=true,west=true");
		s.set(-2, 0, -1, "water_tank", "level=8,port_east=true");
	}

	private static void steamFuel(Stage s) {
		boiler(s, true);
		s.fly("coal", "minecraft:coal", new Vector3f(-2f, 0.6f, 2f), new Vector3f(-0.5f, 0.6f, 1f), 0.8f, 30f, 0f);
	}

	private static void steamTurn(Stage s) {
		s.clearShow();
		engine(s, 6f);
		s.shaft(1, 0, 0, 'x', 6f, 0.4f, 0f);
		s.shaft(2, 0, 0, 'x', 6f, 0f, 0f);
	}

	// ---------------------------------------------------------------- turbina y motor de redstone

	private static void turbine(Stage s, float speed, boolean tank) {
		s.set(0, 0, 0, "air_turbine", "facing=south");
		s.part("fan", 0, 0, 0, Part.AIR_TURBINE_FAN, Direction.SOUTH, spunZ(-speed));
		if (tank) {
			s.part("tank", 0, 0, 0, Part.AIR_TURBINE_TANK, Direction.SOUTH, (m, t) -> {
			});
		}
	}

	private static void turbinePlace(Stage s) {
		s.floor(-1, 1, -2, 1);
		turbine(s, 0f, false);
	}

	private static void turbineTank(Stage s) {
		turbine(s, 14f, true);
	}

	private static void turbineShaft(Stage s) {
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 0.4f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
	}

	private static void redstone(Stage s, float speed, boolean lit) {
		s.set(0, 0, 0, "redstone_engine", "facing=south,lit=" + lit);
		s.part("gear", 0, 0, 0, Part.REDSTONE_ENGINE_GEAR, Direction.SOUTH, spunZ(-speed));
	}

	private static void redPlace(Stage s) {
		s.floor(-1, 1, -2, 1);
		redstone(s, 0f, false);
	}

	private static void redDust(Stage s) {
		redstone(s, 8f, true);
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 0.4f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
		s.fly("dust", "minecraft:redstone", new Vector3f(1.5f, 0.6f, 2f), new Vector3f(0.5f, 0.6f, 1f), 0.8f, 30f, 0f);
	}

	private static void redLever(Stage s) {
		s.clearShow();
		s.set(1, 0, 0, "minecraft:lever", "face=floor,powered=true");
		redstone(s, 0f, false);
		s.shaft(0, 0, -1, 'z', 0f, 0f, 0.4f);
		s.shaft(0, 0, -2, 'z', 0f, 0f, 0f);
	}

	// ---------------------------------------------------------------- volante

	private static void flyPlace(Stage s) {
		s.floor(-1, 1, -1, 1);
		s.set(0, 1, 0, "flywheel", "axis=z");
		s.part("wheel", 0, 1, 0, Part.FLYWHEEL_WHEEL, Direction.NORTH, about(0.5f, 0.5f, 0.5f, 'z', 0f));
		s.include(-1, 0, 0).include(1, 2, 0);
	}

	private static void flyShaft(Stage s) {
		s.part("wheel", 0, 1, 0, Part.FLYWHEEL_WHEEL, Direction.NORTH, about(0.5f, 0.5f, 0.5f, 'z', SPIN));
		s.shaft(0, 1, -1, 'z', SPIN, 0f, 0.4f);
		s.shaft(0, 1, -2, 'z', SPIN, 0f, 0f);
	}

	private static void flyCharge(Stage s) {
		Part[] lights = { Part.FLYWHEEL_LIGHT_1, Part.FLYWHEEL_LIGHT_2, Part.FLYWHEEL_LIGHT_3, Part.FLYWHEEL_LIGHT_4 };
		for (Part light : lights) {
			s.part(light.getSerializedName(), 0, 1, 0, light, Direction.NORTH, (m, t) -> {
			});
		}
	}

	// ---------------------------------------------------------------- codo y caja de engranajes

	private static float dirYaw(Direction dir) {
		return rad(dir == Direction.EAST ? -90f : dir == Direction.SOUTH ? -180f : dir == Direction.WEST ? -270f : 0f);
	}

	private static void elbowArm(Stage s, Part part, Direction dir) {
		float spin = dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? -SPIN : SPIN;
		float yaw = dirYaw(dir);
		s.part(dir.getName(), 0, 0, 0, part, Direction.NORTH,
				(m, t) -> m.translate(0.5f, 0.5f, 0.5f).rotateY(yaw).rotateZ(rad(t * spin)).translate(-0.5f, -0.5f, -0.5f));
	}

	private static void elbow(Stage s) {
		s.floor(-2, 2, -2, 2);
		s.shaft(-2, 0, 0, 'x', SPIN, 0f, 0f);
		s.shaft(-1, 0, 0, 'x', SPIN, 0f, 0f);
		s.set(0, 0, 0, "copper_elbow");
		elbowArm(s, Part.ELBOW_ARM, Direction.WEST);
		s.shaft(0, 0, 1, 'z', SPIN, 0f, 0f);
		s.shaft(0, 0, 2, 'z', SPIN, 0f, 0f);
		elbowArm(s, Part.ELBOW_ARM_B, Direction.SOUTH);
	}

	private static void elbowWrench(Stage s) {
		s.shaft(1, 0, 0, 'x', SPIN, 0f, 0f);
		s.shaft(2, 0, 0, 'x', SPIN, 0f, 0f);
		elbowArm(s, Part.ELBOW_ARM_B, Direction.EAST);
		s.show("wrench", "copper_wrench", 0.5f, 1.6f, 0.5f);
	}

	private static void gearbox(Stage s) {
		s.clearShow();
		s.clear(0, 0, 0);
		s.set(0, 0, 0, "copper_gearbox");
		for (Direction side : new Direction[] { Direction.UP, Direction.NORTH }) {
			s.part(side.getName(), 0, 0, 0, Part.GEAR, Direction.NORTH, (m, t) -> {
				m.translate(0.5f, 0.5f, 0.5f);
				if (side == Direction.UP) {
					m.rotateZ(rad(-90f));
				} else {
					m.rotateY(rad(-90f));
				}
				m.rotateX(rad(t * SPIN)).translate(-0.5f, -0.5f, -0.5f);
			});
		}
	}

	// ---------------------------------------------------------------- regulador y multiplicador

	private static void regulator(Stage s) {
		s.floor(-2, 3, -1, 1);
		s.shaft(-2, 0, 0, 'x', SPIN, 0f, 0f);
		s.shaft(-1, 0, 0, 'x', SPIN, 0f, 0f);
		s.set(0, 0, 0, "copper_regulator", "axis=x");
		for (int i = 0; i < 2; i++) {
			int side = i;
			s.part("needle" + side, 0, 0, 0, Part.REGULATOR_NEEDLE, Direction.NORTH, (m, t) -> m.translate(0.5f, 0.5f, 0.5f)
					.rotateY(rad(-90f)).rotateY(rad(side * 180f)).rotateX(rad(-(30f + 60f * Mth.sin(t * 0.03f))))
					.translate(-0.5f, -0.5f, -0.5f));
		}
		s.shaft(1, 0, 0, 'x', SPIN / 2f, 0f, 0f);
	}

	private static void remote(Stage s) {
		s.show("remote", "regulator_remote", -0.5f, 1.3f, 0.8f);
	}

	private static void multiplier(Stage s) {
		s.clearShow();
		s.set(2, 0, 0, "copper_multiplier", "facing=east");
		s.part("big", 2, 0, 0, Part.MULTIPLIER_GEAR_BIG, Direction.EAST, about(0.5f, 0f, 10f / 16f, 'y', SPIN));
		s.part("small", 2, 0, 0, Part.MULTIPLIER_GEAR_SMALL, Direction.EAST, about(0.5f, 0f, 4f / 16f, 'y', -2f * SPIN));
		s.shaft(3, 0, 0, 'x', SPIN * 2f, 3f, 0f);
	}

	// ---------------------------------------------------------------- prensa, trituradora y taladro

	/** El golpe de la prensa, de 0 (arriba) a 1 (abajo). */
	private static float stroke(float t) {
		float p = (t % 24f) / 24f;
		return p < 0.25f ? p * 4f : p < 0.4f ? 1f : p < 0.6f ? 1f - (p - 0.4f) * 5f : 0f;
	}

	private static void press(Stage s, int x, int y, int z, Direction facing, float gearSpeed) {
		s.set(x, y, z, "copper_press", "facing=" + facing.getName() + ",half=lower");
		s.set(x, y + 1, z, "copper_press", "facing=" + facing.getName() + ",half=upper");
		s.part("head", x, y, z, Part.PRESS_HEAD, facing, (m, t) -> {
		});
		sideGears(s, x, y, z, facing, gearSpeed);
	}

	private static void pressPlace(Stage s) {
		s.floor(-1, 1, -2, 1);
		press(s, 0, 0, 0, Direction.SOUTH, SPIN);
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 3f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
	}

	private static void pressIngot(Stage s) {
		s.fly("ingot", "minecraft:copper_ingot", new Vector3f(2f, 0.7f, 2f), new Vector3f(0.5f, 0.75f, 0.9f), 0.8f, 30f, 0f);
	}

	private static void pressWork(Stage s) {
		s.clearShow();
		s.lying("work", "minecraft:copper_ingot", 0.5f, 11.75f / 16f, 0.5f);
		s.part("head", 0, 0, 0, Part.PRESS_HEAD, Direction.SOUTH, (m, t) -> m.translate(0f, -0.5f * stroke(t), 0f));
	}

	private static void pressPlate(Stage s) {
		s.clearShow();
		s.part("head", 0, 0, 0, Part.PRESS_HEAD, Direction.SOUTH, (m, t) -> {
		});
		s.lying("work", "copper_plate", 0.5f, 11.75f / 16f, 0.5f);
		s.show("plate", "copper_plate", 1.6f, 0.8f, 1f);
	}

	private static void crusher(Stage s, float speed) {
		s.set(0, 0, 0, "crusher", "facing=south");
		s.part("a", 0, 0, 0, Part.ROLLER_A, Direction.SOUTH, about(0.5f, 11f / 16f, 5f / 16f, 'x', speed));
		s.part("b", 0, 0, 0, Part.ROLLER_B, Direction.SOUTH, about(0.5f, 11f / 16f, 11f / 16f, 'x', -speed));
	}

	private static void crusherPlace(Stage s) {
		s.floor(-1, 1, -2, 1);
		crusher(s, SPIN);
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 0f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
	}

	private static void crusherFeed(Stage s) {
		s.fly("raw", "minecraft:raw_iron", new Vector3f(0.5f, 2.4f, 0.5f), new Vector3f(0.5f, 0.8f, 0.5f), 0f, 20f, 0f);
	}

	private static void crusherOut(Stage s) {
		s.fly("out", "crushed_iron", new Vector3f(0.5f, 0.5f, 0.9f), new Vector3f(0.8f, 0.2f, 1.9f), 0.5f, 26f, 0.3f);
	}

	private static void drill(Stage s, float speed) {
		s.set(0, 0, 0, "copper_drill", "facing=east");
		s.part("bit", 0, 0, 0, Part.DRILL_BIT, Direction.EAST, about(0.5f, 0.5f, 0.5f, 'z', speed * 3f));
		sideGears(s, 0, 0, 0, Direction.EAST, speed);
	}

	private static void drillPlace(Stage s) {
		s.floor(-2, 1, -1, 1);
		drill(s, 0f);
		s.set(1, 0, 0, "minecraft:stone");
	}

	private static void drillWork(Stage s) {
		drill(s, SPIN);
		s.shaft(-1, 0, 0, 'x', SPIN, 0f, 3f);
		s.shaft(-2, 0, 0, 'x', SPIN, 0f, 0f);
		s.fly("chip", "minecraft:cobblestone", new Vector3f(1.1f, 0.5f, 0.5f), new Vector3f(1.4f, 0f, 1.4f), 0.5f, 18f, 0f);
	}

	// ---------------------------------------------------------------- cantera

	private static void quarryMarkers(Stage s) {
		s.floor(-2, 3, -3, 0);
		s.set(0, 0, 0, "quarry_marker", "lit=true").set(3, 0, 0, "quarry_marker", "lit=true").set(0, 0, -3, "quarry_marker", "lit=true");
	}

	private static void quarryPlace(Stage s) {
		s.set(-1, 0, 0, "copper_quarry", "facing=south");
		s.show("linker", "copper_linker", -0.5f, 1.6f, 0.5f);
	}

	/** El marco de verdad: postes en las esquinas y la viga a dos bloques de altura, con la cantera trabajando. */
	private static void quarryFrame(Stage s) {
		s.clearShow();
		for (int x : new int[] { 0, 3 }) {
			for (int z : new int[] { -3, 0 }) {
				s.set(x, 0, z, "quarry_frame", "up=true,down=true");
				s.set(x, 1, z, "quarry_frame", "up=true,down=true");
			}
		}
		for (int x = 0; x <= 3; x++) {
			for (int z = -3; z <= 0; z++) {
				boolean edgeX = x == 0 || x == 3, edgeZ = z == 0 || z == -3;
				if (edgeX && edgeZ) {
					s.set(x, 2, z, "quarry_frame", "down=true,east=" + (x == 0) + ",west=" + (x == 3) + ",north=" + (z == 0) + ",south=" + (z == -3));
				} else if (edgeZ) {
					s.set(x, 2, z, "quarry_frame", "east=true,west=true");
				} else if (edgeX) {
					s.set(x, 2, z, "quarry_frame", "north=true,south=true");
				}
			}
		}
		// El hoyo que va abriendo.
		for (int x = 1; x <= 2; x++) {
			for (int z = -2; z <= -1; z++) {
				s.hole(x, z);
			}
		}
		s.set(-1, 0, 0, "copper_quarry", "facing=south,lamp=1");
		// El giro entra por un lado.
		s.shaft(-2, 0, 0, 'x', SPIN, 0f, 3f);
		quarryHead(s);
		s.include(-1, 3, -3).include(3, 3, 0);
	}

	/** El puente con la cabeza, la broca y el cañón que lanza lo excavado al embudo. */
	private static void quarryHead(Stage s) {
		List<ItemStack> dug = List.of(Stage.stack("minecraft:raw_copper"), Stage.stack("minecraft:cobblestone"));
		Quaternionf viewer = new Quaternionf().rotateY(0.5f);
		s.rig("quarry", -1, 0, 0, (t, age) -> {
			// Recorre la zona en zigzag mientras la broca sube y baja.
			float hx = 3f - 0.5f * Mth.cos(age * 0.035f);
			float hz = -1f - 0.5f * Mth.cos(age * 0.0175f);
			float hy = -0.45f - 0.4f * Math.abs(Mth.sin(age * 0.09f));
			float[] done = { (age / 32f) % 1f, (age / 32f + 0.5f) % 1f };
			float kick = Math.max(0f, 1f - (age % 16f) / 6f);
			return GuideRigs.quarry(2, -2, 3, -1, hx, hy, hz, age * 6f, kick, dug, done, Direction.NORTH, viewer);
		});
	}

	private static void quarryOutput(Stage s) {
		s.clearShow();
		s.set(-1, 0, -1, "factory_crate");
		quarryHead(s);
	}

	// ---------------------------------------------------------------- compresor

	private static void compressor(Stage s, boolean tank, boolean working) {
		s.set(0, 0, 0, "compressor", "facing=south");
		s.part("piston", 0, 0, 0, Part.COMPRESSOR_PISTON, Direction.SOUTH,
				(m, t) -> m.translate(0f, working ? (1f + Mth.sin(t * 0.35f)) / 16f : 0f, 0f));
		s.part("needle", 0, 0, 0, Part.COMPRESSOR_NEEDLE, Direction.SOUTH, (m, t) -> m.translate(15.5f / 16f, 7.5f / 16f, 10f / 16f)
				.rotateX(rad(working ? -120f + 240f * ((t % 120f) / 120f) : -120f)).translate(-15.5f / 16f, -7.5f / 16f, -10f / 16f));
		if (tank) {
			s.part("tank", 0, 0, 0, Part.COMPRESSOR_TANK, Direction.SOUTH, (m, t) -> m.translate(0f, 3f / 16f, -5.25f / 16f));
		}
	}

	private static void compressorPlace(Stage s) {
		s.floor(-1, 1, -2, 1);
		compressor(s, false, false);
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 3f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
		s.set(0, 1, 0, "water_pipe", "down=true,west=true");
		s.set(-1, 1, 0, "water_pipe", "east=true,west=true");
	}

	private static void compressorTank(Stage s) {
		compressor(s, true, true);
	}

	private static void compressorUse(Stage s) {
		s.show("tank", "air_tank", 1.6f, 0.7f, 1f);
	}

	// ---------------------------------------------------------------- mesa de planos y ensambladora

	private static void tablePlace(Stage s) {
		s.floor(-2, 2, -1, 1);
		s.set(-1, 0, 0, "blueprint_table", "facing=south,part=left");
		s.set(0, 0, 0, "blueprint_table", "facing=south,part=center");
		s.set(1, 0, 0, "blueprint_table", "facing=south,part=right");
		s.rig("board", 0, 0, 0, (t, age) -> GuideRigs.blueprintTable(Direction.SOUTH, false, 0f));
	}

	private static void tableDraw(Stage s) {
		s.rig("board", 0, 0, 0, (t, age) -> GuideRigs.blueprintTable(Direction.SOUTH, true, age / 20f));
		s.fly("blank", "blueprint_blank", new Vector3f(-1.5f, 1.6f, 1.6f), new Vector3f(0.5f, 1.1f, 0.5f), 0.6f, 30f, 0f);
	}

	private static void tableUnlock(Stage s) {
		s.clearShow();
		s.show("plan", "blueprint", 0.5f, 1.6f, 0.5f);
		s.show("part", "motor", 1.8f, 1.2f, 0.8f);
	}

	private static void asmBelts(Stage s) {
		s.floor(-1, 2, -2, 1);
		for (int x = -1; x <= 1; x++) {
			belt(s, x, 0, 0, "facing=east");
		}
	}

	private static void asmPanel(Stage s) {
		s.set(-1, 0, 1, "assembler_panel", "facing=south");
		s.set(1, 0, 1, "assembler_chest", "facing=south");
	}

	private static void asmArms(Stage s) {
		s.set(0, 0, -1, "assembler_arm", "facing=south");
		s.set(0, 0, 1, "assembler_arm", "facing=north");
		// Se despliegan y se forma el pórtico, como al montarla en el juego.
		asmRig(s, 0, -1, Direction.SOUTH, true);
		asmRig(s, 0, 1, Direction.NORTH, false);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 3f);
		s.rig("gantry", 0, 0, 0, (t, age) -> GuideRigs.gantry(Direction.EAST, age / 20f, false, ItemStack.EMPTY, 0f, 0f));
		s.include(0, 1, 0);
	}

	private static void asmRig(Stage s, int x, int z, Direction facing, boolean welder) {
		s.rig("arm", x, 0, z, (t, age) -> age < 24f ? GuideRigs.assemblerArm(facing, welder, "desplegar", age / 20f, ItemStack.EMPTY)
				: GuideRigs.assemblerArm(facing, welder, "reposo", (age - 24f) / 20f, ItemStack.EMPTY));
	}

	/** Un motor de principio a fin: la pinza coge las piezas, el soldador las une y se va haciendo por capas. */
	private static void asmWork(Stage s) {
		s.show("plan", "blueprint", -0.5f, 1.4f, 1.5f);
		ItemStack plate = Stage.stack("copper_plate"), motor = Stage.stack("motor");
		float cycle = 54f, build = 3f * cycle;
		s.rig("arm", 0, 0, -1, (t, age) -> {
			float part = age % (build + cycle);
			return part < build ? GuideRigs.assemblerArm(Direction.SOUTH, true, "soldar", (part % cycle) / cycle * 2.7f, ItemStack.EMPTY)
					: GuideRigs.assemblerArm(Direction.SOUTH, true, "reposo", part / 20f, ItemStack.EMPTY);
		});
		s.rig("arm", 0, 0, 1, (t, age) -> {
			float part = age % (build + cycle);
			return part < build ? GuideRigs.assemblerArm(Direction.NORTH, false, "coger_colocar", (part % cycle) / cycle * 2.6f, plate)
					: GuideRigs.assemblerArm(Direction.NORTH, false, "reposo", part / 20f, ItemStack.EMPTY);
		});
		s.rig("gantry", 0, 0, 0, (t, age) -> {
			float part = age % (build + cycle);
			if (part < build) {
				// Mientras monta, la pieza cuelga del imán y se va haciendo por capas.
				return GuideRigs.gantry(Direction.EAST, 10f, true, motor, (float) Math.ceil(part / build * 16f) / 16f, 20f);
			}
			// Terminada, baja a la cinta y se va.
			return together(GuideRigs.gantry(Direction.EAST, 10f, false, ItemStack.EMPTY, 0f, 0f),
					Stage.lying("motor", 0.5f + 1.4f * (part - build) / cycle, BELT, 0.5f));
		});
		s.ride("plate", "copper_plate", cycle, 0f, false, new Vector3f(-0.9f, BELT, 0.5f), new Vector3f(0.3f, BELT, 0.5f));
	}

	// ---------------------------------------------------------------- cintas

	/** Una cinta con sus rodillos girando. */
	private static void belt(Stage s, int x, int y, int z, String props) {
		s.set(x, y, z, "copper_conveyor", props);
		BlockState state = Stage.state("copper_conveyor", props);
		Direction facing = state.getValue(ConveyorBlock.FACING);
		float[][] rollers = state.getValue(ConveyorBlock.SLOPE) == ConveyorBlock.Slope.FLAT ? new float[][] { { 3f, 5.8f }, { 3f, 10.2f } }
				: new float[][] { { 15f, 2.34f }, { 9.34f, 8f } };
		for (int i = 0; i < rollers.length; i++) {
			float ry = rollers[i][0] / 16f, rz = rollers[i][1] / 16f;
			s.part("roller" + i, x, y, z, Part.BELT_ROLLER, facing,
					(m, t) -> m.translate(0.5f, ry, rz).rotateX(rad(-t * 12f)).translate(-0.5f, -0.5f, -0.5f));
		}
	}

	private static void beltRun(Stage s) {
		s.floor(-3, 3, -2, 1);
		belt(s, -2, 0, 0, "facing=east,lead=true");
		belt(s, -1, 0, 0, "facing=east");
		belt(s, 0, 0, 0, "facing=east");
		s.shaft(-2, 0, 1, 'z', SPIN, 3f, 0f);
		Vector3f from = new Vector3f(-1.9f, BELT, 0.5f), to = new Vector3f(0.9f, BELT, 0.5f);
		s.ride("a", "minecraft:iron_ingot", 50f, 0f, false, from, to);
		s.ride("b", "minecraft:apple", 50f, 0.5f, false, from, to);
	}

	private static void beltSlope(Stage s) {
		s.clearShow();
		belt(s, 1, 0, 0, "facing=east,slope=up");
		belt(s, 2, 1, 0, "facing=east");
		s.ride("a", "minecraft:iron_ingot", 70f, 0f, false, new Vector3f(-1.9f, BELT, 0.5f), new Vector3f(1f, BELT, 0.5f),
				new Vector3f(2f, BELT + 1f, 0.5f), new Vector3f(2.9f, BELT + 1f, 0.5f));
		s.fly("b", "minecraft:apple", new Vector3f(2.9f, BELT + 1f, 0.5f), new Vector3f(3.8f, 0.2f, 0.5f), 0.9f, 30f, 0f);
	}

	private static void beltArm(Stage s) {
		s.clearShow();
		s.set(-1, 0, -1, "copper_arm", "facing=south");
		s.shaft(-1, 0, -2, 'z', SPIN, 0f, 3f);
		s.set(-2, 0, -1, "factory_crate");
		ItemStack ingot = Stage.stack("minecraft:iron_ingot");
		// Coge del cajón y deja en la cinta: {dx, dy, dz, altura de apoyo} desde el brazo.
		float[] crate = { -1f, 0f, 0f, 16f }, band = { 0f, 0f, 1f, ConveyorBlock.HEIGHT };
		s.rig("arm", -1, 0, -1, (t, age) -> {
			float p = age % 70f;
			return GuideRigs.conveyorArm(crate, band, Math.min(p, 60f), p >= 8f && p < 40f ? ingot : ItemStack.EMPTY);
		});
		s.show("linker", "copper_linker", -0.5f, 2f, -0.5f);
		s.ride("item", "minecraft:iron_ingot", 70f, -40f / 70f, true, new Vector3f(-0.5f, BELT, 0.5f), new Vector3f(0.9f, BELT, 0.5f));
	}

	/** La flecha del divisor o el engranaje del unificador, encima de la máquina. */
	private static void vane(Stage s, Part part, Stage.Local turn) {
		s.part("top", 0, 0, 0, part, Direction.EAST, (m, t) -> {
			m.translate(0.5f, 0f, 0.5f);
			turn.apply(m, t);
			m.translate(-0.5f, 0f, -0.5f);
		});
	}

	/** Hacia dónde apunta la flecha: cambia de salida en cada tramo del ciclo, con un golpecito. */
	private static float pointing(float t, float period, float... angles) {
		float leg = period / angles.length;
		int i = (int) ((t % period) / leg);
		float from = angles[(i + angles.length - 1) % angles.length];
		float k = Math.min(1f, (t % leg) / 4f);
		return rad(from + (angles[i] - from) * k);
	}

	private static void split(Stage s) {
		s.floor(-2, 2, -2, 2);
		belt(s, -2, 0, 0, "facing=east,lead=true");
		belt(s, -1, 0, 0, "facing=east");
		s.shaft(-2, 0, 1, 'z', SPIN, 3f, 0f);
		s.set(0, 0, 0, "belt_splitter", "facing=east");
		belt(s, 1, 0, 0, "facing=east");
		belt(s, 0, 0, -1, "facing=north");
		belt(s, 0, 0, 1, "facing=south");
		vane(s, Part.SPLITTER_VANE, (m, t) -> m.rotateY(pointing(t, 30f, 0f, -90f, 90f)));
		Vector3f middle = new Vector3f(0.5f, BELT, 0.5f);
		s.ride("in", "minecraft:iron_ingot", 30f, 0f, false, new Vector3f(-1.9f, BELT, 0.5f), middle);
		s.ride("east", "minecraft:iron_ingot", 30f, 0f, false, middle, new Vector3f(1.9f, BELT, 0.5f));
		s.ride("south", "minecraft:iron_ingot", 30f, -0.33f, false, middle, new Vector3f(0.5f, BELT, 1.9f));
		s.ride("north", "minecraft:iron_ingot", 30f, -0.66f, false, middle, new Vector3f(0.5f, BELT, -0.9f));
	}

	private static void merge(Stage s) {
		s.clearShow();
		s.clear(0, 0, 0);
		s.set(0, 0, 0, "belt_merger", "facing=east");
		belt(s, 0, 0, -1, "facing=south");
		belt(s, 0, 0, 1, "facing=north");
		vane(s, Part.MERGER_GEAR, (m, t) -> m.rotateY(rad(-t * 6f)));
		Vector3f middle = new Vector3f(0.5f, BELT, 0.5f);
		s.ride("west", "minecraft:iron_ingot", 30f, 0f, false, new Vector3f(-1.9f, BELT, 0.5f), middle);
		s.ride("north", "minecraft:apple", 30f, 0.33f, false, new Vector3f(0.5f, BELT, -0.9f), middle);
		s.ride("south", "minecraft:bread", 30f, 0.66f, false, new Vector3f(0.5f, BELT, 1.9f), middle);
		s.ride("out", "minecraft:iron_ingot", 15f, 0f, false, middle, new Vector3f(1.9f, BELT, 0.5f));
	}

	private static void smart(Stage s) {
		s.clearShow();
		s.clear(0, 0, 0);
		s.set(0, 0, 0, "smart_splitter", "facing=east");
		belt(s, 0, 0, -1, "facing=north");
		belt(s, 0, 0, 1, "facing=south");
		vane(s, Part.SMART_VANE, (m, t) -> m.rotateY(pointing(t, 30f, 90f, -90f)));
		s.show("filter", "belt_filter", 0.5f, 1.7f, 0.5f);
		Vector3f middle = new Vector3f(0.5f, BELT, 0.5f);
		s.ride("iron", "minecraft:iron_ingot", 30f, 0f, false, middle, new Vector3f(0.5f, BELT, -0.9f));
		s.ride("apple", "minecraft:apple", 30f, -0.5f, false, middle, new Vector3f(0.5f, BELT, 1.9f));
	}

	// ---------------------------------------------------------------- tubos de objetos

	private static void pipeLine(Stage s) {
		s.floor(-2, 2, -1, 1);
		s.set(-2, 0, 0, "factory_crate");
		s.set(-1, 0, 0, "item_pipe", "west=plug,east=pipe");
		s.set(0, 0, 0, "item_pipe", "west=pipe,east=pipe");
		s.set(1, 0, 0, "item_pipe", "west=pipe,east=plug");
		s.set(2, 0, 0, "factory_crate");
	}

	private static void pipeItems(Stage s) {
		Vector3f from = new Vector3f(-1f, 0.5f, 0.5f), to = new Vector3f(2f, 0.5f, 0.5f);
		s.flow("a", "minecraft:gold_ingot", 50f, 0f, PIPE_VIEW, 1, from, to);
		s.flow("b", "minecraft:diamond", 50f, 0.5f, PIPE_VIEW, 1, from, to);
	}

	/** La boca de salida mira hacia abajo: la tubería sube, pasa por encima de la cinta y suelta ahí las cosas. */
	private static void pipeOut(Stage s) {
		s.clearShow();
		s.clear(2, 0, 0);
		s.clear(1, 0, 0);
		belt(s, 1, 0, 0, "facing=east,lead=true");
		belt(s, 2, 0, 0, "facing=east");
		s.shaft(1, 0, 1, 'z', SPIN, 3f, 0f);
		s.set(0, 0, 0, "item_pipe", "west=pipe,up=pipe");
		s.set(0, 1, 0, "item_pipe", "down=pipe,east=pipe");
		s.set(1, 1, 0, "item_pipe", "west=pipe,down=outlet");
		Vector3f[] path = { new Vector3f(-1f, 0.5f, 0.5f), new Vector3f(0.5f, 0.5f, 0.5f), new Vector3f(0.5f, 1.5f, 0.5f),
				new Vector3f(1.5f, 1.5f, 0.5f), new Vector3f(1.5f, BELT, 0.5f), new Vector3f(2.9f, BELT, 0.5f) };
		s.flow("a", "minecraft:gold_ingot", 90f, 0f, PIPE_VIEW, 4, path);
		s.flow("b", "minecraft:diamond", 90f, 0.5f, PIPE_VIEW, 4, path);
	}

	// ---------------------------------------------------------------- ascensor

	private static void liftRails(Stage s) {
		s.floor(-1, 1, -1, 3);
		for (int y = 0; y <= 3; y++) {
			s.set(0, y, 0, "elevator_rail", "facing=south");
		}
	}

	private static void liftMotor(Stage s) {
		s.set(0, 4, 0, "elevator_motor", "facing=south");
		liftWheels(s, 0f);
		s.shaft(0, 4, -1, 'z', SPIN, 0f, 3f);
		s.shaft(0, 4, -2, 'z', SPIN, 0f, 0f);
	}

	/** El tambor y la polea del motor, girados lo que toca con la plataforma a esa altura. */
	private static void liftWheels(Stage s, float height) {
		s.part("drum", 0, 4, 0, Part.ELEVATOR_DRUM, Direction.SOUTH, (m, t) -> m.translate(0f, 0.5f, 0.5f)
				.rotateX(rad(-height * 305.6f)).translate(0f, -0.5f, -0.5f));
		s.part("sheave", 0, 4, 0, Part.ELEVATOR_SHEAVE, Direction.SOUTH, (m, t) -> m.translate(0f, 5f / 16f, -1f / 16f)
				.rotateX(rad(-height * 366.7f)).translate(0f, -5f / 16f, 1f / 16f));
	}

	/** Dónde va la plataforma (de abajo, en bloques) y hacia dónde se mueve: 1 sube, 2 baja, 0 parada. */
	private record Lift(float y, int move) {
	}

	/** Va y viene entre las paradas, esperando un segundo en cada una. */
	private static Lift lift(float age, float... stops) {
		float wait = 20f, speed = 0.04f;
		float total = 0f;
		int n = stops.length;
		for (int i = 0; i < 2 * (n - 1); i++) {
			total += wait + Math.abs(stops[leg(i + 1, n)] - stops[leg(i, n)]) / speed;
		}
		float t = age % total;
		for (int i = 0; i < 2 * (n - 1); i++) {
			float from = stops[leg(i, n)], to = stops[leg(i + 1, n)];
			if (t < wait) {
				return new Lift(from, 0);
			}
			t -= wait;
			float travel = Math.abs(to - from) / speed;
			if (t < travel) {
				return new Lift(Mth.lerp(t / travel, from, to), to > from ? 1 : 2);
			}
			t -= travel;
		}
		return new Lift(stops[0], 0);
	}

	/** El índice de la parada i-ésima de un viaje de ida y vuelta por n paradas. */
	private static int leg(int i, int n) {
		int k = i % (2 * (n - 1));
		return k < n ? k : 2 * (n - 1) - k;
	}

	/** La plataforma de verdad colgando del motor, con su panel y su cadena. */
	private static void platform(Stage s, boolean call, float... stops) {
		ElevatorPlatform platform = Stage.spawn(ModEntities.ELEVATOR_PLATFORM);
		platform.attach(new BlockPos(0, 4, 0), Direction.SOUTH, 0.5, 0, 2.5);
		GuideRigs.Painter off = Stage.painter("elevator_call", "facing=south,lit=false");
		GuideRigs.Painter on = Stage.painter("elevator_call", "facing=south,lit=true");
		s.entity("platform", -1f, 0f, 1f, (t, age) -> {
			Lift at = lift(age, stops);
			Stage.place(platform, 0.5, at.y(), 2.5, 0f);
			platform.preview(at.move());
			GuideRigs.Painter drawn = GuideRigs.entity(platform);
			if (!call) {
				return drawn;
			}
			// El botón se enciende cuando la plataforma está en su piso.
			GuideRigs.Painter button = Math.abs(at.y() - 0.75f) < 0.05f ? on : off;
			return together(drawn, Stage.shifted(0f, 2f, 0f, button));
		});
		s.include(1f, 3f, 3f);
		// El tambor y la polea siguen a la plataforma.
		for (Part part : new Part[] { Part.ELEVATOR_DRUM, Part.ELEVATOR_SHEAVE }) {
			boolean drum = part == Part.ELEVATOR_DRUM;
			s.partByAge(drum ? "drum" : "sheave", 0, 4, 0, part, Direction.SOUTH, (m, age) -> {
				float turn = rad(-lift(age, stops).y() * (drum ? 305.6f : 366.7f));
				float y = drum ? 0.5f : 5f / 16f, z = drum ? 0.5f : -1f / 16f;
				m.translate(0f, y, z).rotateX(turn).translate(0f, -y, -z);
			});
		}
	}

	private static void liftPlatform(Stage s) {
		platform(s, false, 0f, 2.75f);
	}

	private static void liftCall(Stage s) {
		s.clear(0, 2, 0);
		// El botón va en el sitio de un tramo de raíl (se dibuja con la plataforma, que lo enciende).
		s.blocks.put(new BlockPos(0, 2, 0), Stage.state("elevator_call", "facing=south"));
		platform(s, true, 0f, 0.75f, 2.75f);
		s.show("button", "elevator_call", -0.9f, 2.3f, 0.6f);
	}

	// ---------------------------------------------------------------- agua

	private static void pumpParts(Stage s) {
		s.set(-2, 0, 0, "water_pump", "facing=south");
		s.part("rotor", -2, 0, 0, Part.PUMP_ROTOR, Direction.NORTH, about(0.5f, 0.5f, 0.5f, 'y', SPIN * 2f));
		s.part("intake", -2, 0, 0, Part.PUMP_INTAKE, Direction.NORTH, (m, t) -> {
		});
		s.part("port", -2, 0, 0, Part.PUMP_PORT, Direction.NORTH, (m, t) -> {
		});
	}

	private static void pump(Stage s) {
		s.floor(-3, 2, -1, 1);
		for (int x = -3; x <= -1; x++) {
			for (int z = -1; z <= 1; z++) {
				s.pool(x, -1, z, z == -1, z == 1, x == -3, false);
			}
		}
		pumpParts(s);
		s.shaft(-3, 0, 0, 'x', SPIN, 0f, 3f);
	}

	/** El agua sale por arriba de la bomba; el tanque va a esa altura, sobre un pilar. */
	private static void pipes(Stage s) {
		s.set(-2, 1, 0, "water_pipe", "down=true,east=true");
		s.set(-1, 1, 0, "water_pipe", "west=true,east=true");
		s.set(0, 0, 0, "riveted_pillar");
		s.set(0, 1, 0, "water_tank", "level=6,port_west=true,port_east=true");
	}

	private static void tap(Stage s) {
		s.set(0, 1, 0, "water_tank", "level=8,port_west=true,port_east=true");
		s.set(1, 1, 0, "water_tap", "facing=west");
		s.partByAge("valve", 1, 1, 0, Part.TAP_VALVE, Direction.WEST, (m, age) -> m.translate(0.5f, 0f, 0.5f)
				.rotateY(rad(90f * Math.min(1f, age / 12f))).translate(-0.5f, 0f, -0.5f));
		s.partByAge("stream", 1, 1, 0, Part.TAP_STREAM, Direction.WEST, (m, age) -> m.translate(0f, 0.75f / 16f, 0f)
				.scale(1f, Math.max(0.001f, Math.min(1f, (age - 8f) / 10f)), 1f).translate(0f, -0.75f / 16f, 0f));
	}

	// ---------------------------------------------------------------- robots y armadura

	private static void charger(Stage s) {
		s.floor(-2, 3, -2, 2);
		s.set(0, 0, 0, "copper_charger", "facing=south,part=hangar,power=2");
		// El radar del tejado, girando.
		s.part("radar", 0, 0, 0, Part.RADAR_ON, Direction.SOUTH, (m, t) -> m.translate(27.6f / 16f, 16.8f / 16f, 12.4f / 16f)
				.rotateY(rad(-t * 2.25f)).rotateX(rad(6f * Mth.sin(t * 0.04f))).translate(-27.6f / 16f, -16.8f / 16f, -12.4f / 16f));
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 0f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
		s.include(-1, 1, 0);
	}

	private static void beacon(Stage s) {
		s.set(2, 0, 0, "robot_beacon", "lamp=1");
		s.part("radar", 2, 0, 0, Part.BEACON_HEAD, Direction.NORTH, about(0.5f, 0f, 0.5f, 'y', 6f));
		s.show("linker", "copper_linker", 1.5f, 2.2f, 0.8f);
		s.include(2, 1, 0);
	}

	private static void robotCreate(Stage s) {
		s.clearShow();
		CleanerRobot cleaner = Stage.spawn(ModEntities.CLEANER_ROBOT);
		s.entity("cleaner", 2f, 0f, 1.5f, (t, age) -> {
			cleaner.tickCount = (int) age;
			Stage.place(cleaner, 2.5, 0, 1.7, -20f);
			return GuideRigs.entity(cleaner);
		});
		HarvesterRobot harvester = Stage.spawn(ModEntities.HARVESTER_ROBOT);
		s.entity("harvester", 3f, 1f, 0f, (t, age) -> {
			harvester.tickCount = (int) age;
			Stage.place(harvester, 3.4, 0.4 + 0.15 * Math.sin(age * 0.12), 0.2, 20f);
			return GuideRigs.entity(harvester);
		});
		s.show("core", "robot_core", 2.5f, 2.6f, 0.5f);
	}

	/** El de limpieza va de la baliza a la estación, entra de frente, se da la vuelta y se sienta a cargar. */
	private static void robotBattery(Stage s) {
		s.clearShow();
		CleanerRobot cleaner = Stage.spawn(ModEntities.CLEANER_ROBOT);
		float parkX = 0.406f, parkZ = 0.413f;
		s.entity("cleaner", 0f, 0f, 1.5f, (t, age) -> {
			float a = age % 200f;
			float walk = Math.min(1f, a / 45f), in = Mth.clamp((a - 50f) / 30f, 0f, 1f), turn = Mth.clamp((a - 80f) / 12f, 0f, 1f);
			float x = a < 50f ? Mth.lerp(walk, 2.5f, parkX) : parkX;
			float z = a < 50f ? 1.7f : Mth.lerp(in, 1.7f, parkZ);
			float yaw = a < 50f ? 90f : a < 80f ? 180f : Mth.lerp(turn, 180f, 0f);
			cleaner.tickCount = (int) age;
			cleaner.preview(a >= 92f ? 4 : 0);
			Stage.place(cleaner, x, a >= 50f ? 0.044 * in : 0, z, yaw);
			return GuideRigs.entity(cleaner);
		});
	}

	private static final String[] MECH = { "mech_helmet", "mech_chestplate", "mech_leggings", "mech_boots" };

	/** Las piezas del traje, en el orden de la estación: casco, pechera, grebas y botas. */
	private static ItemStack[] suit() {
		ItemStack[] pieces = new ItemStack[MECH.length];
		for (int i = 0; i < MECH.length; i++) {
			pieces[i] = Stage.stack(MECH[i]);
		}
		return pieces;
	}

	private static <E extends LivingEntity> E dress(E body) {
		ItemStack[] pieces = suit();
		for (int i = 0; i < pieces.length; i++) {
			body.setItemSlot(ArmorStationBlockEntity.SLOTS[i], pieces[i]);
		}
		return body;
	}

	private static void armorPlace(Stage s) {
		s.floor(-2, 3, -1, 2);
		s.set(0, 0, 0, "armor_station", "facing=south");
		s.rig("arms", 0, 0, 0, (t, age) -> GuideRigs.armorStation(Direction.SOUTH, "idle", age / 20f));
		s.shaft(0, 0, -1, 'z', SPIN, 0f, 3f);
		s.shaft(0, 0, -2, 'z', SPIN, 0f, 0f);
		s.include(0, 1, 0);
	}

	/** La estación tiene el traje en su maniquí; al pulsar, los brazos te lo ponen. */
	private static void armorWear(Stage s) {
		ItemStack[] stored = suit();
		s.rig("arms", 0, 0, 0, (t, age) -> {
			float a = age % 120f;
			boolean equipping = a >= 40f && a < 80f;
			return GuideRigs.armorStation(Direction.SOUTH, equipping ? "equip" : "idle", equipping ? (a - 40f) / 20f : age / 20f,
					a < 60f ? stored : new ItemStack[0]);
		});
		// Quien se la pone, a su lado.
		Mannequin bare = Stage.spawn(EntityType.MANNEQUIN);
		Mannequin worn = dress(Stage.spawn(EntityType.MANNEQUIN));
		s.entity("wearer", 2f, 0f, 1f, (t, age) -> {
			Mannequin who = age % 120f < 60f ? bare : worn;
			Stage.place(who, 2.5, 0, 1.1, 20f);
			return GuideRigs.entity(who);
		});
	}

	private static void armorFly(Stage s) {
		s.rig("arms", 0, 0, 0, (t, age) -> GuideRigs.armorStation(Direction.SOUTH, "idle", age / 20f));
		Mannequin worn = dress(Stage.spawn(EntityType.MANNEQUIN));
		s.entity("wearer", 2f, 2f, 1f, (t, age) -> {
			Stage.place(worn, 2.5, 0.6 + 0.4 * Math.sin(age * 0.07), 1.1, 20f);
			return GuideRigs.entity(worn);
		});
		s.show("tank", "air_tank", 3.4f, 1.4f, 1.6f);
	}

	/** Sin nadie dentro se queda de rodillas. */
	private static void armorKneel(Stage s) {
		s.clearShow();
		s.remove("entity wearer");
		MechSuit left = dress(Stage.spawn(ModEntities.MECH_SUIT));
		s.entity("left", -2f, 0f, 1f, (t, age) -> {
			Stage.place(left, -1.2, 0, 1.3, -15f);
			return GuideRigs.entity(left);
		});
	}

	// ---------------------------------------------------------------- trenes

	/** Lo que va y viene el tren de la escena, y lo que giran sus ruedas al hacerlo. */
	private static float shuttle(float t) {
		return 0.6f * Mth.sin(t * 0.035f);
	}

	/** Una pieza del tren: {@code local} la coloca en los ejes del coche (su morro mira a -Z). */
	private static void car(Stage s, String key, float x, Part part, Stage.Local local) {
		s.part("car-" + key, 0, 0, 0, part, Direction.NORTH, (m, t) -> {
			m.translate(x + shuttle(t), 0.12f, 0.5f).rotateY(rad(-90f));
			local.apply(m, t);
		});
	}

	private static Stage.Local body(float z) {
		return (m, t) -> m.translate(-0.5f, 1f, z);
	}

	private static void wheels(Stage s, String key, float x, Part part, float radius, float... axles) {
		int n = 0;
		for (float axle : axles) {
			for (int side = -1; side <= 1; side += 2) {
				float wx = side * 20f / 16f, turned = side > 0 ? Mth.HALF_PI : 0f;
				car(s, key + n++, x, part, (m, t) -> m.translate(wx, radius / 16f, axle / 16f)
						.rotateX(-shuttle(t) / (radius / 16f) + turned).translate(-0.5f, -0.5f, -0.5f));
			}
		}
	}

	private static void locomotive(Stage s, float x) {
		car(s, "front", x, Part.LOCO_FRONT, body(-2f));
		car(s, "rear", x, Part.LOCO_REAR, body(1f));
		wheels(s, "small", x, Part.WHEEL_SMALL, 5f, -34f);
		wheels(s, "drive", x, Part.WHEEL_DRIVE, 10f, -14f, 8f, 30f);
		for (int side = -1; side <= 1; side += 2) {
			float rx = side * 22.5f / 16f, turned = side > 0 ? Mth.HALF_PI : 0f;
			car(s, "rod" + side, x, Part.LOCO_ROD, (m, t) -> {
				float turn = -shuttle(t) / (10f / 16f) + turned;
				m.translate(rx, 10f / 16f - Mth.sin(turn) * 6f / 16f, 8f / 16f + Mth.cos(turn) * 6f / 16f).translate(-0.5f, -0.5f, -0.5f);
			});
		}
		s.include(x - 3f, 2f, 0f).include(x + 2f, 2f, 0f);
	}

	private static void cargoWagon(Stage s, float x) {
		car(s, "wagonfront", x, Part.WAGON_FRONT, body(-1.75f));
		car(s, "wagonrear", x, Part.WAGON_REAR, body(0.75f));
		wheels(s, "wagonwheel", x, Part.WHEEL_MID, 6f, -29f, -15f, 15f, 29f);
	}

	private static void rails(Stage s) {
		s.floor(-6, 5, -3, 1);
		for (int x = -6; x <= 5; x++) {
			s.set(x, 0, 0, "copper_rail", "shape=east_west");
		}
	}

	private static void station(Stage s) {
		for (int x = -2; x <= 2; x++) {
			s.set(x, 0, -3, "station_floor");
		}
		s.set(0, 0, -2, "station_core");
		s.set(2, 0, -2, "factory_crate");
		s.set(-2, 0, -2, "station_floor").set(-1, 0, -2, "station_floor").set(1, 0, -2, "station_floor");
		s.set(-2, 1, -3, "station_column", "part=single").set(1, 1, -3, "station_bench");
	}

	private static void loco(Stage s) {
		locomotive(s, 2f);
		s.show("air", "air_tank", 2.5f, 3.4f, 0.5f);
	}

	private static void wagons(Stage s) {
		s.clearShow();
		locomotive(s, 2f);
		cargoWagon(s, -3.75f);
		car(s, "coupler", -1.125f, Part.COUPLER, (m, t) -> m.translate(0f, 14f / 16f, 0f).translate(-0.5f, -0.5f, -0.5f));
		s.show("route", "route_sheet", 2f, 3.4f, 0.5f);
	}
}
