package dev.copperworks.client.link;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ArmItem;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.item.LinkerItem;
import dev.copperworks.link.LinkOption;
import dev.copperworks.link.Linking;
import dev.copperworks.net.BlockInfoServer;
import dev.copperworks.net.LinkerLinksPayload;
import dev.copperworks.net.LinkerShowPayload;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que se ve con el emparejador en la mano: contorno de lo que se puede emparejar, rayos 3D entre lo que ya lo
 * está (el del bloque que se mira, más fuerte) y, mientras se elige el otro extremo, un rayo hasta la mira con lo que
 * sirve en verde y lo que está lejos en rojo.
 */
public final class LinkerOverlay {
	private static final Identifier WHITE = CopperWorks.id("textures/misc/light_ray.png");

	/** Caja que se enseña un momento tras elegir «ver». */
	private record Show(AABB box, int color, long until) {
	}

	private static List<LinkerLinksPayload.Line> lines = List.of();
	private static List<BlockPos> things = List.of();
	private static long linesAt;
	private static final List<Show> SHOWS = new ArrayList<>();

	private LinkerOverlay() {
	}

	public static void init() {
		LinkerItem.clientKnows = pos -> lines.stream().anyMatch(line -> line.from().equals(pos) || line.to().equals(pos));
	}

	public static void receive(LinkerLinksPayload payload) {
		lines = payload.lines();
		things = payload.things();
		linesAt = System.currentTimeMillis();
	}

	public static void receive(LinkerShowPayload payload) {
		long until = System.currentTimeMillis() + 6000;
		for (var box : payload.boxes()) {
			SHOWS.add(new Show(AABB.encapsulatingFullBlocks(box.from(), box.to()), payload.color(), until));
		}
	}

	static boolean holding(Minecraft mc) {
		return mc.player != null && mc.level != null && mc.player.getMainHandItem().getItem() instanceof LinkerItem;
	}

	/** El bloque que se mira, ya en su raíz, o null. */
	static BlockPos aimed(Minecraft mc) {
		if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		return Linking.root(mc.level, hit.getBlockPos());
	}

	private static boolean fresh() {
		return System.currentTimeMillis() - linesAt < 1500;
	}

	private static Vec3 centre(Minecraft mc, BlockPos pos) {
		return BlockInfoServer.box(mc.level, pos).getCenter();
	}

	// ------------------------------------------------------------ contornos (por tick)

	public static void tick(Minecraft mc) {
		SHOWS.removeIf(show -> show.until() < System.currentTimeMillis() || mc.level == null);
		if (!holding(mc)) {
			if (mc.level == null) {
				lines = List.of();
				things = List.of();
			}
			return;
		}
		try (var collection = mc.collectPerTickGizmos()) {
			for (Show show : SHOWS) {
				Gizmos.cuboid(show.box().inflate(0.02), GizmoStyle.stroke(show.color(), 3f)).setAlwaysOnTop();
			}
			Linking.Pending pending = Linking.pending(mc.player.getMainHandItem(), mc.level);
			BlockPos aimed = aimed(mc);
			if (pending != null) {
				candidates(mc, pending);
				reach(pending);
			} else if (fresh()) {
				for (BlockPos pos : things) {
					if (!pos.equals(aimed)) {
						Gizmos.cuboid(BlockInfoServer.box(mc.level, pos).inflate(0.01), GizmoStyle.stroke(0x60F0A060, 1.5f));
					}
				}
			}
			if (aimed != null && (Linking.configurable(mc.level, aimed) || LinkerItem.clientKnows.test(aimed))) {
				Gizmos.cuboid(BlockInfoServer.box(mc.level, aimed).inflate(0.015), GizmoStyle.stroke(0xFFFFD060, 3f)).setAlwaysOnTop();
			}
		}
	}

	/** Lo que sirve como otro extremo: verde; si está fuera de alcance, rojo. */
	private static void candidates(Minecraft mc, Linking.Pending pending) {
		int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
		for (int x = px - 3; x <= px + 3; x++) {
			for (int z = pz - 3; z <= pz + 3; z++) {
				var chunk = mc.level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity entity : chunk.getBlockEntities().values()) {
					BlockPos pos = entity.getBlockPos();
					if (pos.equals(pending.from()) || !Linking.root(mc.level, pos).equals(pos) || !pos.closerToCenterThan(mc.player.position(), 40)) {
						continue;
					}
					Linking.Check check = Linking.check(mc.level, pending.option(), pending.from(), pos);
					if (check != Linking.Check.WRONG) {
						int color = check == Linking.Check.OK ? LinkOption.GREEN : LinkOption.RED;
						Gizmos.cuboid(BlockInfoServer.box(mc.level, pos).inflate(0.02), GizmoStyle.stroke(color, 2.5f)).setAlwaysOnTop();
					}
				}
			}
		}
	}

	/** El alcance, como un borde en el suelo (o la caja del brazo). */
	private static void reach(Linking.Pending pending) {
		switch (pending.option()) {
			case BASE, DROP, SUPPLY, ADD_BEACON -> Gizmos.circle(Vec3.atBottomCenterOf(pending.from()).add(0, 0.05, 0),
					RobotBeaconBlockEntity.PAIR_RANGE, GizmoStyle.stroke(pending.option().color(), 2f));
			case ARM_SOURCE, ARM_TARGET -> Gizmos.cuboid(new AABB(pending.from()).inflate(ArmItem.RANGE),
					GizmoStyle.stroke(pending.option().color(), 1.5f));
			default -> {
			}
		}
	}

	// ------------------------------------------------------------ rayos (por fotograma)

	public static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (!holding(mc)) {
			return;
		}
		Vec3 origin = context.levelState().cameraRenderState.pos;
		float time = (mc.level.getGameTime() % 24000L) + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		PoseStack pose = context.poseStack();
		BlockPos aimed = aimed(mc);
		Linking.Pending pending = Linking.pending(mc.player.getMainHandItem(), mc.level);
		pose.pushPose();
		pose.translate(-origin.x, -origin.y, -origin.z);
		context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(WHITE), (at, out) -> {
			if (fresh()) {
				for (var line : lines) {
					boolean strong = aimed != null && (line.from().equals(aimed) || line.to().equals(aimed));
					link(at, out, centre(mc, line.from()), centre(mc, line.to()), line.color(), line.broken(), strong, time);
				}
			}
			if (pending != null) {
				Vec3 from = centre(mc, pending.from());
				int color = pending.option().color();
				Vec3 to;
				if (aimed != null && !aimed.equals(pending.from())) {
					to = centre(mc, aimed);
					Linking.Check check = Linking.check(mc.level, pending.option(), pending.from(), aimed);
					if (check == Linking.Check.OK) {
						color = LinkOption.GREEN;
					} else if (check == Linking.Check.TOO_FAR) {
						color = (int) (time / 4) % 2 == 0 ? LinkOption.RED : 0x60F04A30;
					}
				} else {
					to = mc.player.getEyePosition().add(mc.player.getViewVector(1f).scale(4));
				}
				link(at, out, from, to, color, false, true, time);
			}
		});
		pose.popPose();
	}

	/** Un rayo de {@code a} a {@code b} con un cubito que lo recorre; roto, gris y discontinuo. */
	private static void link(PoseStack.Pose at, VertexConsumer out, Vec3 a, Vec3 b, int color, boolean broken, boolean strong, float time) {
		double length = a.distanceTo(b);
		if (length < 0.05) {
			return;
		}
		Vec3 way = b.subtract(a).scale(1 / length);
		float core = strong ? 1f / 28f : 1f / 44f;
		int alpha = strong ? 0xE0 : 0xA0;
		if (broken) {
			for (double d = 0; d < length; d += 0.6) {
				beam(at, out, a.add(way.scale(d)), a.add(way.scale(Math.min(length, d + 0.3))), core, fade(LinkOption.GREY, alpha));
			}
			return;
		}
		beam(at, out, a, b, core, fade(color, alpha));
		if (strong) {
			beam(at, out, a, b, 3f / 32f, fade(color, (int) (50 + 25 * Math.sin(time * 0.15f))));
		}
		double travel = (time * 0.12) % Math.max(length, 1);
		for (double d = travel; d < length; d += Math.max(length, 3)) {
			Vec3 p = a.add(way.scale(d));
			beam(at, out, p.subtract(way.scale(core * 2.2)), p.add(way.scale(core * 2.2)), core * 2.2f, fade(0xFFFFFFFF, alpha));
		}
	}

	private static int fade(int color, int alpha) {
		int own = color >>> 24;
		return (alpha * own / 255) << 24 | color & 0xFFFFFF;
	}

	/** Un prisma fino (4 caras y las dos tapas) entre dos puntos: el rayo tiene volumen se mire desde donde se mire. */
	private static void beam(PoseStack.Pose at, VertexConsumer out, Vec3 a, Vec3 b, float r, int color) {
		Vec3 way = b.subtract(a).normalize();
		Vec3 side = way.cross(Math.abs(way.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(r);
		Vec3 up = side.cross(way).normalize().scale(r);
		Vec3[] near = { a.add(side).add(up), a.subtract(side).add(up), a.subtract(side).subtract(up), a.add(side).subtract(up) };
		Vec3[] far = { b.add(side).add(up), b.subtract(side).add(up), b.subtract(side).subtract(up), b.add(side).subtract(up) };
		for (int i = 0; i < 4; i++) {
			int next = (i + 1) % 4;
			quad(at, out, color, near[i], near[next], far[next], far[i]);
		}
		quad(at, out, color, near[3], near[2], near[1], near[0]);
		quad(at, out, color, far[0], far[1], far[2], far[3]);
	}

	private static void quad(PoseStack.Pose at, VertexConsumer out, int color, Vec3... corners) {
		for (int i = 0; i < 4; i++) {
			out.addVertex(at, (float) corners[i].x, (float) corners[i].y, (float) corners[i].z).setColor(color)
					.setUv(i == 1 || i == 2 ? 1f : 0f, i >= 2 ? 1f : 0f).setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
		}
	}

	/** ¿Tiene ese brazo algo elegido? (Para el cursor.) */
	static boolean isArm(Minecraft mc, BlockPos pos) {
		return mc.level.getBlockEntity(pos) instanceof ArmBlockEntity;
	}
}
