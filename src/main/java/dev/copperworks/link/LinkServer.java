package dev.copperworks.link;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.ElevatorGuideBlock;
import dev.copperworks.block.ElevatorMotorBlock;
import dev.copperworks.block.ElevatorMotorBlockEntity;
import dev.copperworks.block.RegulatorBlock;
import dev.copperworks.block.RegulatorBlockEntity;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.RobotType;
import dev.copperworks.block.TrainStationBlockEntity;
import dev.copperworks.block.Upgrade;
import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.item.LinkerItem;
import dev.copperworks.item.RegulatorRemoteItem;
import dev.copperworks.net.LinkerLinksPayload;
import dev.copperworks.net.LinkerMenuPayload;
import dev.copperworks.net.LinkerPickPayload;
import dev.copperworks.net.LinkerShowPayload;
import dev.copperworks.quarry.QuarryBlockEntity;
import dev.copperworks.quarry.QuarryMarkerBlock;
import dev.copperworks.quarry.QuarryMarkerBlockEntity;
import dev.copperworks.registry.ModItems;
import dev.copperworks.train.StationNetwork;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** El emparejador en el servidor: qué opciones salen, qué se hace al elegirlas y qué rayos ve quien lo lleva. */
public final class LinkServer {
	/** Hasta dónde se mandan los rayos de alrededor. */
	private static final int SIGHT = 48;

	private LinkServer() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(LinkerMenuPayload.TYPE, LinkerMenuPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LinkerLinksPayload.TYPE, LinkerLinksPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LinkerShowPayload.TYPE, LinkerShowPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(LinkerPickPayload.TYPE, LinkerPickPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(LinkerPickPayload.TYPE,
				(payload, context) -> pick(context.player(), payload.pos(), LinkOption.byId(payload.option())));
		// Antes que el bloque: así no se abre el cofre ni el panel de la máquina.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> useBlock(player, level, hand, hit.getBlockPos()));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !(entity instanceof CleanerRobot robot)
					|| !(player.getMainHandItem().getItem() instanceof LinkerItem)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer server) {
				click(server, robot.syncedBeacon());
			}
			return InteractionResult.SUCCESS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.getMainHandItem().getItem() instanceof LinkerItem) {
					ServerPlayNetworking.send(player, links(player));
				}
			}
		});
	}

	private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockPos pos) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !(player.getMainHandItem().getItem() instanceof LinkerItem)) {
			return InteractionResult.PASS;
		}
		BlockPos root = Linking.root(level, pos);
		boolean mine = Linking.pending(player.getMainHandItem(), level) != null || Linking.configurable(level, root);
		if (!mine && !Linking.isContainer(level, root)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			// Un cofre sin nada emparejado se abre como siempre.
			return mine || LinkerItem.clientKnows.test(root) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (!mine && notes((ServerLevel) level, root).isEmpty()) {
			return InteractionResult.PASS;
		}
		click((ServerPlayer) player, root);
		return InteractionResult.SUCCESS;
	}

	/** Un clic con el emparejador en un bloque (o en el robot de una baliza). */
	public static void click(ServerPlayer player, BlockPos clicked) {
		ServerLevel level = player.level();
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof LinkerItem) || !level.isLoaded(clicked)) {
			return;
		}
		BlockPos pos = Linking.root(level, clicked);
		Linking.Pending pending = Linking.pending(stack, level);
		if (pending != null) {
			finish(player, stack, pending, pos);
			return;
		}
		List<LinkerMenuPayload.Entry> entries = entries(player, level, pos);
		List<Component> notes = notes(level, pos);
		if (entries.isEmpty() && notes.isEmpty()) {
			return;
		}
		level.playSound(null, player.blockPosition(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.PLAYERS, 0.5f, 1.6f);
		ServerPlayNetworking.send(player, new LinkerMenuPayload(pos, level.getBlockState(pos).getBlock().getName(), notes, entries));
	}

	private static boolean mayChange(ServerPlayer player, BlockPos pos) {
		return player.mayBuild() && player.level().mayInteract(player, pos);
	}

	/** Se ha elegido una opción en la rueda. */
	public static void pick(ServerPlayer player, BlockPos pos, LinkOption option) {
		ServerLevel level = player.level();
		ItemStack stack = player.getMainHandItem();
		if (option == null || !(stack.getItem() instanceof LinkerItem) || !level.isLoaded(pos)
				|| player.distanceToSqr(Vec3.atCenterOf(pos)) > SIGHT * SIGHT) {
			return;
		}
		if (entries(player, level, pos).stream().noneMatch(entry -> entry.option() == option.ordinal() && entry.enabled())) {
			return;
		}
		boolean view = option == LinkOption.WORK_ZONE || option == LinkOption.CHARGER_ZONE || option == LinkOption.QUARRY_ZONE
				|| option == LinkOption.STATION_VIEW || option == LinkOption.FLOORS;
		if (!view && !mayChange(player, pos)) {
			say(player, "linker.copperworks.not_yours");
			return;
		}
		if (option.second()) {
			Linking.remember(stack, level, option, pos);
			sound(level, player.blockPosition(), SoundEvents.COPPER_HIT, 1.8f);
			return;
		}
		BlockEntity entity = level.getBlockEntity(pos);
		switch (option) {
			case CLEAR_BEACON -> {
				if (entity instanceof RobotBeaconBlockEntity beacon) {
					beacon.unpair();
					beacon.setDrop(null);
					beacon.setSupply(null);
					done(level, pos, option, "linker.copperworks.cleared", player);
				}
			}
			case WORK_ZONE, CHARGER_ZONE -> ServerPlayNetworking.send(player, LinkerShowPayload.range(pos));
			case ARM_SWAP -> {
				if (entity instanceof ArmBlockEntity arm) {
					arm.setLinks(arm.getTarget(), arm.getSource());
					update(level, pos);
					done(level, pos, option, "linker.copperworks.swapped", player);
				}
			}
			case ARM_CLEAR -> {
				if (entity instanceof ArmBlockEntity arm) {
					arm.setLinks(null, null);
					update(level, pos);
					done(level, pos, option, "linker.copperworks.cleared", player);
				}
			}
			case REMOTE_LINK -> {
				ItemStack remote = remote(player, pos, false);
				if (remote != null) {
					RegulatorRemoteItem.link(remote, level, pos);
					done(level, pos, option, "linker.copperworks.remote_done", player);
				}
			}
			case REMOTE_UNLINK -> {
				for (ItemStack remote = remote(player, pos, true); remote != null; remote = remote(player, pos, true)) {
					RegulatorRemoteItem.unlink(remote);
				}
				done(level, pos, option, "linker.copperworks.cleared", player);
			}
			case MARKER_JOIN -> QuarryMarkerBlock.join(level, pos, player);
			case QUARRY_ZONE -> {
				if (entity instanceof QuarryBlockEntity quarry) {
					var zone = quarry.zone();
					show(player, option, List.of(new LinkerShowPayload.Box(new BlockPos(zone.x0(), pos.getY(), zone.z0()),
							new BlockPos(zone.x1(), pos.getY() + 3, zone.z1()))));
				}
			}
			case STATION_VIEW -> {
				List<LinkerShowPayload.Box> boxes = new ArrayList<>();
				for (BlockPos at : StationNetwork.around(level, pos).keySet()) {
					if (level.getBlockEntity(at) instanceof Container || Linking.isContainer(level, at)) {
						boxes.add(new LinkerShowPayload.Box(at, at));
					}
				}
				show(player, option, boxes);
				say(player, "linker.copperworks.station_found", boxes.size());
			}
			case FLOORS -> {
				ElevatorMotorBlockEntity motor = motor(level, pos);
				if (motor != null) {
					List<LinkerShowPayload.Box> boxes = new ArrayList<>();
					for (double top : motor.floors()) {
						AABB area = motor.platformBox(top);
						boxes.add(new LinkerShowPayload.Box(BlockPos.containing(area.minX + 0.01, top, area.minZ + 0.01),
								BlockPos.containing(area.maxX - 0.01, top, area.maxZ - 0.01)));
					}
					show(player, option, boxes);
					say(player, "linker.copperworks.floor_count", boxes.size());
				}
			}
			default -> {
			}
		}
	}

	/** Segundo clic: el otro extremo. */
	private static void finish(ServerPlayer player, ItemStack stack, Linking.Pending pending, BlockPos to) {
		ServerLevel level = player.level();
		BlockPos from = pending.from();
		if (to.equals(from)) {
			cancel(player, stack);
			return;
		}
		if (!level.isLoaded(from) || !Linking.configurable(level, from)) {
			Linking.forget(stack);
			say(player, "linker.copperworks.gone");
			return;
		}
		LinkOption option = pending.option();
		Linking.Check check = Linking.check(level, option, from, to);
		if (check != Linking.Check.OK) {
			say(player, check == Linking.Check.TOO_FAR ? "linker.copperworks.too_far" : option.key() + ".wrong");
			sound(level, player.blockPosition(), SoundEvents.COPPER_HIT, 0.6f);
			return;
		}
		if (!mayChange(player, from) || !mayChange(player, to)) {
			say(player, "linker.copperworks.not_yours");
			return;
		}
		BlockEntity first = level.getBlockEntity(from);
		switch (option) {
			case BASE -> {
				if (first instanceof RobotBeaconBlockEntity beacon) {
					beacon.pair(to);
				}
			}
			case DROP -> {
				if (first instanceof RobotBeaconBlockEntity beacon) {
					beacon.setDrop(to);
				}
			}
			case SUPPLY -> {
				if (first instanceof RobotBeaconBlockEntity beacon) {
					beacon.setSupply(to);
				}
			}
			case ADD_BEACON -> {
				if (level.getBlockEntity(to) instanceof RobotBeaconBlockEntity beacon) {
					beacon.pair(from);
				}
			}
			case REMOVE_BEACON -> {
				if (level.getBlockEntity(to) instanceof RobotBeaconBlockEntity beacon) {
					beacon.unpair();
				} else if (first instanceof ChargerBlockEntity charger) {
					charger.removeBeacon(to);
				}
			}
			case ARM_SOURCE, ARM_TARGET -> {
				if (first instanceof ArmBlockEntity arm) {
					if (option == LinkOption.ARM_SOURCE) {
						arm.setSource(to);
					} else {
						arm.setTarget(to);
					}
					update(level, from);
				}
			}
			default -> {
			}
		}
		Linking.forget(stack);
		sparks(level, from, to, option.color());
		done(level, to, option, "linker.copperworks.done", player);
	}

	/** Clic al aire: deja lo que se estaba eligiendo. */
	public static void cancel(ServerPlayer player, ItemStack stack) {
		if (Linking.pending(stack) != null) {
			Linking.forget(stack);
			say(player, "linker.copperworks.cancelled");
			sound(player.level(), player.blockPosition(), SoundEvents.COPPER_HIT, 0.8f);
		}
	}

	private static void done(ServerLevel level, BlockPos at, LinkOption option, String message, ServerPlayer player) {
		sound(level, at, SoundEvents.COPPER_BULB_TURN_ON, 1.2f);
		sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1f);
		say(player, message);
	}

	private static void sparks(ServerLevel level, BlockPos from, BlockPos to, int color) {
		Vec3 a = Vec3.atCenterOf(from), b = Vec3.atCenterOf(to);
		int steps = (int) Math.ceil(a.distanceTo(b) * 3);
		var dust = new DustParticleOptions(color & 0xFFFFFF, 0.8f);
		for (int i = 0; i <= steps; i++) {
			Vec3 at = a.lerp(b, i / (double) Math.max(1, steps));
			level.sendParticles(dust, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
		}
	}

	private static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8f, pitch);
	}

	private static void say(Player player, String key, Object... args) {
		player.sendOverlayMessage(Component.translatable(key, args));
	}

	private static void update(ServerLevel level, BlockPos pos) {
		level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
	}

	private static void show(ServerPlayer player, LinkOption option, List<LinkerShowPayload.Box> boxes) {
		ServerPlayNetworking.send(player, new LinkerShowPayload(option.color(), boxes, java.util.Optional.empty()));
	}

	// ------------------------------------------------------------ la rueda

	private static LinkerMenuPayload.Entry entry(LinkOption option, boolean enabled, Component detail) {
		return new LinkerMenuPayload.Entry(option.ordinal(), enabled, detail);
	}

	private static Component info(String key, Object... args) {
		return Component.translatable("linker.copperworks.info." + key, args);
	}

	private static Component name(Level level, BlockPos pos) {
		return pos == null ? info("none") : info("at", level.getBlockState(pos).getBlock().getName(), pos.getX(), pos.getY(), pos.getZ());
	}

	public static List<LinkerMenuPayload.Entry> entries(ServerPlayer player, ServerLevel level, BlockPos pos) {
		List<LinkerMenuPayload.Entry> list = new ArrayList<>();
		BlockEntity entity = level.getBlockEntity(pos);
		var block = level.getBlockState(pos).getBlock();
		if (entity instanceof RobotBeaconBlockEntity beacon) {
			RobotType type = beacon.type();
			list.add(entry(LinkOption.BASE, true, name(level, beacon.base())));
			if (type == RobotType.HARVESTER) {
				list.add(entry(LinkOption.DROP, true, beacon.drop() == null ? info("beside_base") : name(level, beacon.drop())));
				boolean meal = beacon.base() != null && level.getBlockEntity(beacon.base()) instanceof ChargerBlockEntity charger
						&& charger.has(Upgrade.FERTILIZE);
				list.add(entry(LinkOption.SUPPLY, true, !meal ? info("needs_fertilize") : name(level, beacon.supply())));
			}
			if (type != null && type != RobotType.MECHANIC) {
				list.add(entry(LinkOption.WORK_ZONE, true, info("show")));
			}
			boolean any = beacon.base() != null || beacon.drop() != null || beacon.supply() != null;
			list.add(entry(LinkOption.CLEAR_BEACON, any, any ? info("clear_beacon") : info("nothing")));
		} else if (entity instanceof ChargerBlockEntity charger) {
			int count = charger.beacons().size();
			list.add(entry(LinkOption.ADD_BEACON, true, info("beacons", count)));
			list.add(entry(LinkOption.REMOVE_BEACON, count > 0, info(count > 0 ? "beacons" : "nothing", count)));
			list.add(entry(LinkOption.CHARGER_ZONE, count > 0, info(count > 0 ? "show" : "nothing")));
		} else if (entity instanceof ArmBlockEntity arm) {
			list.add(entry(LinkOption.ARM_SOURCE, true, level.getBlockState(arm.getSource()).isAir() ? info("none") : name(level, arm.getSource())));
			list.add(entry(LinkOption.ARM_TARGET, true, level.getBlockState(arm.getTarget()).isAir() ? info("none") : name(level, arm.getTarget())));
			list.add(entry(LinkOption.ARM_SWAP, true, info("swap")));
			list.add(entry(LinkOption.ARM_CLEAR, arm.custom(), info(arm.custom() ? "arm_default" : "nothing")));
		} else if (block instanceof RegulatorBlock) {
			boolean free = remote(player, pos, false) != null;
			boolean linked = remote(player, pos, true) != null;
			list.add(entry(LinkOption.REMOTE_LINK, free, info(free ? "remote_ready" : linked ? "remote_already" : "remote_none")));
			list.add(entry(LinkOption.REMOTE_UNLINK, linked, info(linked ? "remote_linked" : "nothing")));
		} else if (entity instanceof QuarryMarkerBlockEntity marker) {
			var zone = marker.zone();
			list.add(entry(LinkOption.MARKER_JOIN, true, zone == null ? info("none") : info("zone", zone.width(), zone.depth())));
		} else if (entity instanceof QuarryBlockEntity quarry) {
			list.add(entry(LinkOption.QUARRY_ZONE, true, info("zone", quarry.zone().width(), quarry.zone().depth())));
		} else if (entity instanceof TrainStationBlockEntity) {
			list.add(entry(LinkOption.STATION_VIEW, true, info("station")));
		} else if (block instanceof ElevatorMotorBlock || block instanceof ElevatorGuideBlock) {
			ElevatorMotorBlockEntity motor = motor(level, pos);
			list.add(entry(LinkOption.FLOORS, motor != null, motor == null ? info("no_motor") : info("floors", motor.floors().size())));
		}
		return list;
	}

	private static ElevatorMotorBlockEntity motor(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof ElevatorMotorBlockEntity found ? found
				: level.getBlockState(pos).getBlock() instanceof ElevatorGuideBlock ? ElevatorMotorBlockEntity.motorOf(level, pos) : null;
	}

	/** Un mando del inventario: enlazado a ese regulador, o uno que aún no lo esté. */
	private static ItemStack remote(ServerPlayer player, BlockPos pos, boolean linkedHere) {
		var inventory = player.getInventory();
		ItemStack other = null;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.is(ModItems.REGULATOR_REMOTE)) {
				continue;
			}
			boolean here = RegulatorRemoteItem.linksTo(stack, player.level(), pos);
			if (here == linkedHere) {
				// Mejor uno sin enlazar que quitarle el enlace a otro.
				if (linkedHere || RegulatorRemoteItem.linked(stack) == null) {
					return stack;
				}
				other = stack;
			}
		}
		return other;
	}

	/** Lo que apunta a un cofre, una cinta o una máquina que solo son el otro extremo. */
	public static List<Component> notes(ServerLevel level, BlockPos pos) {
		List<Component> notes = new ArrayList<>();
		if (!Linking.isContainer(level, pos) || Linking.configurable(level, pos)) {
			return notes;
		}
		for (BlockEntity entity : around(level, pos, RobotBeaconBlockEntity.PAIR_RANGE)) {
			BlockPos at = entity.getBlockPos();
			if (entity instanceof RobotBeaconBlockEntity beacon) {
				if (pos.equals(beacon.drop())) {
					notes.add(info("gets_crop", at.getX(), at.getY(), at.getZ()));
				}
				if (pos.equals(beacon.supply())) {
					notes.add(info("gives_meal", at.getX(), at.getY(), at.getZ()));
				}
			} else if (entity instanceof ArmBlockEntity arm) {
				if (pos.equals(arm.getSource())) {
					notes.add(info("arm_takes", at.getX(), at.getY(), at.getZ()));
				}
				if (pos.equals(arm.getTarget())) {
					notes.add(info("arm_leaves", at.getX(), at.getY(), at.getZ()));
				}
			}
		}
		return notes;
	}

	private static List<BlockEntity> around(ServerLevel level, BlockPos centre, int reach) {
		List<BlockEntity> found = new ArrayList<>();
		for (int x = (centre.getX() - reach) >> 4; x <= (centre.getX() + reach) >> 4; x++) {
			for (int z = (centre.getZ() - reach) >> 4; z <= (centre.getZ() + reach) >> 4; z++) {
				var chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk != null) {
					for (BlockEntity entity : chunk.getBlockEntities().values()) {
						if (entity.getBlockPos().closerThan(centre, reach + 0.5)) {
							found.add(entity);
						}
					}
				}
			}
		}
		return found;
	}

	// ------------------------------------------------------------ los rayos

	private static void line(ServerLevel level, List<LinkerLinksPayload.Line> lines, BlockPos from, BlockPos to, int color, boolean valid) {
		lines.add(new LinkerLinksPayload.Line(from, to, color, !valid && level.isLoaded(to) && level.isLoaded(from)));
	}

	public static LinkerLinksPayload links(ServerPlayer player) {
		ServerLevel level = player.level();
		List<LinkerLinksPayload.Line> lines = new ArrayList<>();
		Set<BlockPos> things = new LinkedHashSet<>();
		for (BlockEntity entity : around(level, player.blockPosition(), SIGHT)) {
			BlockPos pos = entity.getBlockPos();
			if (Linking.configurable(level, pos) && !(level.getBlockState(pos).getBlock() instanceof ElevatorGuideBlock)) {
				things.add(Linking.root(level, pos));
			}
			if (entity instanceof RobotBeaconBlockEntity beacon) {
				BlockPos base = beacon.base();
				if (base != null) {
					line(level, lines, pos, base, LinkOption.BLUE, level.getBlockEntity(base) instanceof ChargerBlockEntity);
				}
				if (beacon.drop() != null) {
					line(level, lines, pos, beacon.drop(), LinkOption.GREEN, Linking.isContainer(level, beacon.drop()));
				}
				if (beacon.supply() != null) {
					line(level, lines, beacon.supply(), pos, LinkOption.GREEN, Linking.isContainer(level, beacon.supply()));
				}
			} else if (entity instanceof ArmBlockEntity arm) {
				BlockPos source = arm.getSource(), target = arm.getTarget();
				if (arm.custom() || !level.getBlockState(source).isAir()) {
					line(level, lines, source, pos, LinkOption.ORANGE, dev.copperworks.block.ArmItem.valid(level, source));
				}
				if (arm.custom() || !level.getBlockState(target).isAir()) {
					line(level, lines, pos, target, LinkOption.ORANGE, dev.copperworks.block.ArmItem.valid(level, target));
				}
			}
		}
		return new LinkerLinksPayload(lines, List.copyOf(things));
	}
}
