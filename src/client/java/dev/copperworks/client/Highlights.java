package dev.copperworks.client;

import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.ElbowBlock;
import dev.copperworks.net.BlockInfoServer;
import dev.copperworks.pipe.ItemPipeBlock;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.water.WaterConnectable;
import dev.copperworks.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Contornos de ayuda: de dónde coge y dónde deja el brazo, y qué punta del codo cambiará la llave. */
public final class Highlights {
	private static final int SOURCE = 0xFF40E060;
	private static final int TARGET = 0xFFFF9030;
	private static final int ADD = 0xFF40E060;
	private static final int REMOVE = 0xFFF04A26;

	private static final int RANGE = 0xFF40C8FF;

	private Highlights() {
	}

	public static void tick(Minecraft client) {
		if (client.player == null || client.level == null || client.options.hideGui) {
			return;
		}
		ItemStack held = client.player.getMainHandItem();
		boolean wrench = held.is(ModItems.COPPER_WRENCH);
		boolean linker = held.getItem() instanceof dev.copperworks.item.LinkerItem;
		// Al guardar la llave (o el emparejador) se quitan el rango y la flecha.
		if (!wrench && !linker) {
			SHOWN.clear();
		} else if (!SHOWN.isEmpty()) {
			try (var collection = client.collectPerTickGizmos()) {
				stationRanges(client);
			}
		}
		connectionHints(client, held);
		if (!wrench) {
			return;
		}
		try (var collection = client.collectPerTickGizmos()) {
			wrenchBorders(client);
			if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
				return;
			}
			BlockPos pos = hit.getBlockPos();
			BlockState state = client.level.getBlockState(pos);
			if (client.level.getBlockEntity(pos) instanceof ArmBlockEntity arm) {
				outline(arm.getSource(), SOURCE);
				outline(arm.getTarget(), TARGET);
			} else if (state.getBlock() instanceof ElbowBlock) {
				Direction side = ElbowBlock.aimedSide(pos, hit);
				int color = ElbowBlock.hasArm(state, side) ? REMOVE : ADD;
				Gizmos.cuboid(armBox(pos, side), GizmoStyle.stroke(color, 3f)).setAlwaysOnTop();
			}
		}
	}

	private static final int AIMED = 0xFFFFD060;

	/** Con la llave: borde del bloque del mod que se mira y de lo que tiene emparejado. */
	private static void wrenchBorders(Minecraft client) {
		if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
				|| !BlockInfoServer.isModBlock(client.level.getBlockState(hit.getBlockPos()))) {
			return;
		}
		border(client, BlockInfoServer.root(client.level, hit.getBlockPos()), AIMED);
		var info = AimedInfo.get(client);
		if (info == null) {
			return;
		}
		Vec3 from = BlockInfoServer.box(client.level, info.pos()).getCenter();
		for (var link : info.links()) {
			border(client, link.pos(), link.color());
			Gizmos.line(from, BlockInfoServer.box(client.level, link.pos()).getCenter(), link.color(), 2f).setAlwaysOnTop();
		}
	}

	private static void border(Minecraft client, BlockPos pos, int color) {
		Gizmos.cuboid(BlockInfoServer.box(client.level, pos).inflate(0.01), GizmoStyle.stroke(color, 3f)).setAlwaysOnTop();
	}

	private static final int SHAFT_IN = 0xFFFFB030;
	private static final int PIPE_IN = 0xFF40C8FF;
	private static final int ITEMS_OUT = 0xFF40E060;

	/** Qué se lleva en la mano: cada cosa tiene sus propias entradas. */
	private enum Hint {
		SHAFT(SHAFT_IN), WATER(PIPE_IN), ITEMS(ITEMS_OUT);

		private final int color;

		Hint(int color) {
			this.color = color;
		}
	}

	/** Con un eje o una tubería en la mano, marca por dónde se conecta el bloque al que apuntas. */
	private static void connectionHints(Minecraft client, ItemStack held) {
		boolean shaft = held.is(ModBlocks.COPPER_SHAFT.asItem()) || held.is(ModBlocks.COPPER_ELBOW.asItem())
				|| held.is(ModBlocks.COPPER_GEARBOX.asItem()) || held.is(ModBlocks.COPPER_CRANK.asItem());
		Hint hint = shaft ? Hint.SHAFT : held.is(ModBlocks.WATER_PIPE.asItem()) ? Hint.WATER
				: held.is(ModBlocks.ITEM_PIPE.asItem()) ? Hint.ITEMS : null;
		if (hint == null || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return;
		}
		BlockPos pos = hit.getBlockPos();
		try (var collection = client.collectPerTickGizmos()) {
			// En los bloques altos se apunta a la parte de arriba, que no conecta: se mira la de abajo.
			if (!marks(client, pos, hint)) {
				marks(client, pos.below(), hint);
			}
		}
	}

	private static boolean marks(Minecraft client, BlockPos pos, Hint hint) {
		BlockState state = client.level.getBlockState(pos);
		boolean any = false;
		for (Direction side : Direction.values()) {
			boolean connects = switch (hint) {
				case SHAFT -> state.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(state, side);
				case WATER -> state.getBlock() instanceof WaterConnectable water && water.acceptsPipe(state, side);
				case ITEMS -> itemSide(client, pos, side);
			};
			if (!connects) {
				continue;
			}
			any = true;
			Vec3 dir = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
			Vec3 centre = Vec3.atCenterOf(pos).add(dir.scale(0.52));
			double wide = 0.2, thin = 0.03;
			AABB plate = new AABB(centre, centre).inflate(dir.x == 0 ? wide : thin, dir.y == 0 ? wide : thin, dir.z == 0 ? wide : thin);
			Gizmos.cuboid(plate, GizmoStyle.stroke(hint.color, 3f)).setAlwaysOnTop();
		}
		return any;
	}

	/** Solo las caras en las que de verdad cabe (o ya hay) una tubería de objetos; la de la cantera, aunque esté tapada. */
	private static boolean itemSide(Minecraft client, BlockPos pos, Direction side) {
		BlockState outside = client.level.getBlockState(pos.relative(side));
		return !(client.level.getBlockState(pos).getBlock() instanceof ItemPipeBlock)
				&& (outside.canBeReplaced() || outside.getBlock() instanceof ItemPipeBlock
						|| client.level.getBlockState(pos).getBlock() instanceof dev.copperworks.quarry.QuarryBlock)
				&& ItemPipeBlock.accepts(client.level, pos, side);
	}

	/** Estaciones cuyo rango se ha pedido ver (clic derecho con la llave). */
	private static final Set<BlockPos> SHOWN = new HashSet<>();
	private static ClientLevel shownIn;

	static void toggle(BlockPos hangar) {
		Minecraft client = Minecraft.getInstance();
		forgetOtherWorld(client);
		if (!SHOWN.remove(hangar)) {
			SHOWN.add(hangar.immutable());
		}
	}

	static boolean isShown(BlockPos hangar) {
		return shownIn == Minecraft.getInstance().level && SHOWN.contains(hangar);
	}

	private static void forgetOtherWorld(Minecraft client) {
		if (shownIn != client.level) {
			SHOWN.clear();
			shownIn = client.level;
		}
	}

	/** Zona en la que trabaja el robot: un círculo en el suelo y otro a su altura máxima. */
	private static void stationRanges(Minecraft client) {
		forgetOtherWorld(client);
		for (var it = SHOWN.iterator(); it.hasNext();) {
			BlockPos pos = it.next();
			if (!client.level.isLoaded(pos)) {
				continue;
			}
			if (client.level.getBlockEntity(pos) instanceof ChargerBlockEntity charger) {
				// La base enseña la zona de cada una de sus balizas.
				for (BlockPos beacon : charger.beacons()) {
					if (!hospital(client, beacon)) {
						rangeRings(beacon, charger.radius());
					}
				}
			} else if (client.level.getBlockEntity(pos) instanceof dev.copperworks.block.RobotBeaconBlockEntity) {
				// El mecánico va a por cualquiera de la base: su baliza no dibuja zona.
				if (!hospital(client, pos)) {
					rangeRings(pos, radiusAt(client, pos));
				}
			} else {
				it.remove();
			}
		}
	}

	private static boolean hospital(Minecraft client, BlockPos beacon) {
		var state = client.level.getBlockState(beacon);
		return state.hasProperty(dev.copperworks.block.RobotBeaconBlock.HOSPITAL) && state.getValue(dev.copperworks.block.RobotBeaconBlock.HOSPITAL);
	}

	/** Radio de una baliza: el de la base cargada que la tenga apuntada. */
	private static int radiusAt(Minecraft client, BlockPos beacon) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		int reach = dev.copperworks.block.RobotBeaconBlockEntity.PAIR_RANGE;
		int px = beacon.getX() >> 4, pz = beacon.getZ() >> 4;
		for (int x = px - 2; x <= px + 2; x++) {
			for (int z = pz - 2; z <= pz + 2; z++) {
				var chunk = client.level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) {
					continue;
				}
				for (var entity : chunk.getBlockEntities().values()) {
					if (entity instanceof ChargerBlockEntity charger && charger.beacons().contains(beacon)) {
						return charger.radius();
					}
				}
			}
		}
		return dev.copperworks.entity.CleanerRobot.RADIUS;
	}

	private static void rangeRings(BlockPos pos, int radius) {
		// Las mismas cuentas que usa el robot para buscar óxido.
		float reach = radius - 1;
		int height = radius / 2;
		Vec3 floor = Vec3.atBottomCenterOf(pos).add(0, 0.05, 0);
		float top = (float) Math.sqrt(reach * reach - height * height);
		Gizmos.circle(floor, reach + 0.5f, GizmoStyle.stroke(RANGE, 3f)).setAlwaysOnTop();
		Gizmos.circle(floor.add(0, height, 0), top + 0.5f, GizmoStyle.stroke(RANGE, 1.5f)).setAlwaysOnTop();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			Vec3 out = new Vec3(side.getStepX(), 0, side.getStepZ());
			Gizmos.line(floor.add(out.scale(reach + 0.5)), floor.add(out.scale(top + 0.5)).add(0, height, 0), RANGE, 1.5f).setAlwaysOnTop();
		}
	}

	private static void outline(BlockPos pos, int color) {
		if (pos != null) {
			Gizmos.cuboid(pos, 0.01f, GizmoStyle.stroke(color, 3f)).setAlwaysOnTop();
		}
	}

	/** La punta del codo de ese lado: del núcleo hasta la cara del bloque. */
	private static AABB armBox(BlockPos pos, Direction side) {
		Vec3 centre = Vec3.atCenterOf(pos);
		Vec3 dir = new Vec3(side.getStepX(), side.getStepY(), side.getStepZ());
		Vec3 from = centre.add(dir.scale(0.25));
		Vec3 to = centre.add(dir.scale(0.5));
		double w = 0.22;
		return new AABB(from, to).inflate(dir.x == 0 ? w : 0, dir.y == 0 ? w : 0, dir.z == 0 ? w : 0);
	}
}
