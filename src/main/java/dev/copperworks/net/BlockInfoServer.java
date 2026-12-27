package dev.copperworks.net;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.ConveyorBlockEntity;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.PressBlock;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.RobotType;
import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.entity.Locomotive;
import dev.copperworks.entity.TrainPart;
import net.minecraft.world.phys.Vec3;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Envía los datos de balizas, bases y brazos a quien los mira con las gafas puestas (para su recuadro)
 * o con la llave en la mano (para marcar lo que está emparejado).
 */
public final class BlockInfoServer {
	public static final int BASE_LINK = 0xFFFF9030;
	public static final int BEACON_LINK = 0xFF40C8FF;
	public static final int DROP_LINK = 0xFF40E060;
	public static final int SUPPLY_LINK = 0xFFF2F2DC;

	private BlockInfoServer() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(BlockInfoPayload.TYPE, BlockInfoPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 5 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!player.getMainHandItem().is(ModItems.COPPER_WRENCH) && !player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COPPER_GOGGLES)) {
					continue;
				}
				if (player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COPPER_GOGGLES)) {
					BlockInfoPayload train = train(player);
					if (train != null) {
						ServerPlayNetworking.send(player, train);
						continue;
					}
				}
				if (!(player.pick(player.blockInteractionRange() + 1.0, 0f, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
					continue;
				}
				BlockInfoPayload info = collect((ServerLevel) player.level(), hit.getBlockPos());
				if (info != null) {
					ServerPlayNetworking.send(player, info);
				}
			}
		});
	}

	/** El tren que el jugador tiene delante, si lo mira antes que a ningún bloque. */
	private static BlockInfoPayload train(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1f).scale(player.entityInteractionRange() + 2.0));
		HitResult block = player.pick(player.entityInteractionRange() + 2.0, 0f, false);
		double nearest = block.getType() == HitResult.Type.BLOCK ? block.getLocation().distanceToSqr(eye) : Double.MAX_VALUE;
		Locomotive found = null;
		for (TrainPart part : player.level().getEntitiesOfClass(TrainPart.class, new AABB(eye, end).inflate(2))) {
			var hit = part.getBoundingBox().clip(eye, end);
			if (part.role() == TrainPart.Role.HULL && part.car() != null && hit.isPresent() && hit.get().distanceToSqr(eye) < nearest) {
				nearest = hit.get().distanceToSqr(eye);
				found = Locomotive.of(part.car());
			}
		}
		if (found == null) {
			return null;
		}
		List<BlockInfoPayload.Row> rows = new ArrayList<>();
		found.describe((label, value) -> add(rows, label, value));
		return new BlockInfoPayload(BlockPos.ZERO, rows, List.of());
	}

	/** En los bloques de varias partes, la que guarda los datos. */
	public static BlockPos root(BlockGetter level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof ChargerBlock) {
			return ChargerBlock.hangarOf(state, pos);
		}
		if (state.getBlock() instanceof dev.copperworks.block.FlywheelBlock) {
			return dev.copperworks.block.FlywheelBlock.centerOf(state, pos);
		}
		if (state.getBlock() instanceof dev.copperworks.block.LargeWheelBlock) {
			return dev.copperworks.block.LargeWheelBlock.centerOf(state, pos);
		}
		boolean upper = state.getBlock() instanceof RobotBeaconBlock && state.getValue(RobotBeaconBlock.HALF) == DoubleBlockHalf.UPPER
				|| state.getBlock() instanceof PressBlock && state.getValue(PressBlock.HALF) == DoubleBlockHalf.UPPER;
		return upper ? pos.below() : pos;
	}

	/** La caja que ocupa el bloque entero, para dibujar sus bordes. */
	public static AABB box(BlockGetter level, BlockPos root) {
		BlockState state = level.getBlockState(root);
		AABB box = new AABB(root);
		if (state.getBlock() instanceof ChargerBlock) {
			for (ChargerBlock.Part part : ChargerBlock.Part.values()) {
				box = box.minmax(new AABB(ChargerBlock.partPos(root, state.getValue(ChargerBlock.FACING), part)));
			}
		} else if (state.getBlock() instanceof dev.copperworks.block.FlywheelBlock) {
			var axis = state.getValue(dev.copperworks.block.FlywheelBlock.AXIS);
			for (int part : new int[] { 0, 8 }) {
				box = box.minmax(new AABB(dev.copperworks.block.FlywheelBlock.partPos(root, axis, part)));
			}
		} else if (state.getBlock() instanceof dev.copperworks.block.LargeWheelBlock) {
			var axis = state.getValue(dev.copperworks.block.LargeWheelBlock.AXIS);
			for (int part : new int[] { 0, dev.copperworks.block.LargeWheelBlock.PARTS - 1 }) {
				box = box.minmax(new AABB(dev.copperworks.block.LargeWheelBlock.partPos(root, axis, part)));
			}
		} else if (state.getBlock() instanceof RobotBeaconBlock || state.getBlock() instanceof PressBlock) {
			box = box.minmax(new AABB(root.above()));
		}
		return box;
	}

	public static boolean isModBlock(BlockState state) {
		return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(CopperWorks.MOD_ID);
	}

	private static Component row(String key) {
		return Component.translatable("goggles.copperworks.row." + key);
	}

	private static Component label(String key) {
		return Component.translatable("goggles.copperworks.info." + key);
	}

	private static Component coords(BlockPos pos) {
		return Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
	}

	private static Component robotName(RobotType type) {
		return type == null ? label("no_robot")
				: Component.translatable("gui.copperworks.beacon." + type.name().toLowerCase(java.util.Locale.ROOT));
	}

	private static Component blockName(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getBlock().getName();
	}

	private static BlockInfoPayload collect(ServerLevel level, BlockPos hit) {
		if (!isModBlock(level.getBlockState(hit))) {
			return null;
		}
		BlockPos pos = root(level, hit);
		List<BlockInfoPayload.Row> rows = new ArrayList<>();
		List<BlockInfoPayload.Link> links = new ArrayList<>();
		var be = level.getBlockEntity(pos);
		if (be instanceof RobotBeaconBlockEntity beacon) {
			beacon(level, beacon, rows, links);
			// La baliza no está en la red de giro, así que su óxido también va aquí.
			BlockState state = level.getBlockState(pos);
			add(rows, row("oxidation"), Component.literal(state.getValue(Oxidation.STAGE) + "/3"));
			add(rows, row("wax"), row(state.getValue(Oxidation.WAXED) ? "yes" : "no"));
		} else if (be instanceof ChargerBlockEntity charger) {
			charger(level, charger, rows, links);
		} else if (be instanceof ArmBlockEntity arm) {
			add(rows, label("source"), blockName(level, arm.getSource()));
			add(rows, label("target"), blockName(level, arm.getTarget()));
		} else if (be instanceof dev.copperworks.block.BeltJunctionBlockEntity junction) {
			junction(level.getBlockState(pos), junction, rows);
		} else if (be instanceof dev.copperworks.quarry.QuarryBlockEntity quarry) {
			quarry(quarry, rows);
		} else {
			return null;
		}
		return new BlockInfoPayload(pos, rows, links);
	}

	/** Modo, avance y, si está parada, por qué. */
	private static void quarry(dev.copperworks.quarry.QuarryBlockEntity quarry, List<BlockInfoPayload.Row> rows) {
		var zone = quarry.zone();
		int layers = quarry.layers();
		add(rows, label("quarry_mode"), Component.translatable(quarry.veins() ? "gui.copperworks.quarry.mode.veins" : "gui.copperworks.quarry.mode.all"));
		add(rows, label("zone"), Component.literal(zone.width() + " x " + zone.depth()));
		add(rows, label("layer"), Component.literal(Math.min(layers, quarry.dug() / (zone.width() * zone.depth()) + 1) + "/" + layers));
		add(rows, label("progress"), Component.literal(100L * quarry.dug() / Math.max(1, quarry.volume()) + "%"));
		add(rows, label("state"), Component.translatable("gui.copperworks.quarry.status." + quarry.statusKey()));
	}

	/** Qué hay a cada lado de un divisor o unificador y, en el inteligente, qué deja pasar. */
	private static void junction(BlockState state, dev.copperworks.block.BeltJunctionBlockEntity junction, List<BlockInfoPayload.Row> rows) {
		var block = (dev.copperworks.block.BeltJunctionBlock) state.getBlock();
		if (block.kind() == dev.copperworks.block.BeltJunctionBlock.Kind.SMART) {
			String[] sides = { "left", "front", "right" };
			for (int i = 0; i < 3; i++) {
				var mode = junction.mode(i);
				add(rows, label(sides[i]), mode == dev.copperworks.block.BeltJunctionBlockEntity.Filter.ITEM ? dev.copperworks.item.BeltFilterItem.describe(junction.filter(i))
						: Component.translatable("gui.copperworks.belt.mode." + mode.name().toLowerCase(java.util.Locale.ROOT)));
			}
		} else if (block.kind() == dev.copperworks.block.BeltJunctionBlock.Kind.SPLITTER) {
			long outputs = block.outputs(state).stream().filter(junction::hasTarget).count();
			add(rows, label("outputs"), Component.literal(outputs + "/3"));
		}
		add(rows, label("inside"), Component.literal(Integer.toString(junction.parcels().size())));
	}

	private static void add(List<BlockInfoPayload.Row> rows, Component label, Component value) {
		rows.add(new BlockInfoPayload.Row(label, value));
	}

	private static void beacon(ServerLevel level, RobotBeaconBlockEntity beacon, List<BlockInfoPayload.Row> rows, List<BlockInfoPayload.Link> links) {
		add(rows, label("robot"), robotName(beacon.type()));
		BlockPos base = beacon.base();
		add(rows, label("base"), base == null ? label("no_base") : coords(base));
		if (base != null) {
			links.add(new BlockInfoPayload.Link(base, BASE_LINK));
		}
		CleanerRobot robot = beacon.robot(level);
		if (robot != null) {
			int activity = robot.displayActivity();
			add(rows, label("state"), Component.translatable("gui.copperworks.charger.activity." + activity));
			add(rows, label("battery"), Component.literal(robot.getBattery() + "/" + robot.maxBattery()));
		}
		if (beacon.type() == RobotType.MECHANIC) {
			int cost = dev.copperworks.entity.MechanicRobot.plateCost(level, beacon);
			add(rows, label("plates"), Component.literal(beacon.plateCount() + " (" + cost + ")"));
			add(rows, label("broken"), Component.literal(Integer.toString(dev.copperworks.entity.MechanicRobot.brokenRobots(level, beacon).size())));
		}
		if (beacon.type() == RobotType.HARVESTER) {
			BlockPos drop = beacon.drop();
			boolean valid = drop != null && (level.getBlockEntity(drop) instanceof Container || level.getBlockEntity(drop) instanceof ConveyorBlockEntity);
			add(rows, label("drop"), valid ? blockName(level, drop) : label("beside_base"));
			if (valid) {
				links.add(new BlockInfoPayload.Link(drop, DROP_LINK));
			}
			BlockPos supply = beacon.supply();
			if (supply != null && level.getBlockEntity(supply) instanceof Container) {
				add(rows, label("supply"), blockName(level, supply));
				links.add(new BlockInfoPayload.Link(supply, SUPPLY_LINK));
			}
		}
	}

	private static void charger(ServerLevel level, ChargerBlockEntity charger, List<BlockInfoPayload.Row> rows, List<BlockInfoPayload.Link> links) {
		int upgrades = 0;
		for (int i = 0; i < charger.getUpgrades().getContainerSize(); i++) {
			upgrades += charger.getUpgrades().getItem(i).isEmpty() ? 0 : 1;
		}
		add(rows, label("upgrades"), Component.literal(upgrades + "/" + ChargerBlockEntity.UPGRADE_SLOTS));
		add(rows, label("beacons"), Component.literal(Integer.toString(charger.beacons().size())));
		int n = 0;
		for (BlockPos at : charger.beacons()) {
			links.add(new BlockInfoPayload.Link(at, BEACON_LINK));
			// Caben unas pocas líneas: el resto se ve por los bordes.
			if (++n <= 4 && level.getBlockEntity(at) instanceof RobotBeaconBlockEntity beacon) {
				add(rows, robotName(beacon.type()), coords(at));
			}
		}
	}
}
