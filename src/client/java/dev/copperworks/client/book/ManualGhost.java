package dev.copperworks.client.book;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.copperworks.CopperWorks;
import dev.copperworks.block.ElevatorGuideBlock;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.client.guide.SceneModel;
import dev.copperworks.client.guide.ScenePip;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * El "ver en el mundo": deja un holograma de la construcción donde se está mirando. Lo que falta se ve en transparente y
 * lo que está mal puesto, en rojo; cuando ya está todo, se quita solo. Se puede mover, girar y quitar (GhostScreen).
 */
final class ManualGhost {
	private static final Identifier WHITE = CopperWorks.id("textures/misc/light_ray.png");
	private static final Map<BlockPos, BlockState> BLOCKS = new LinkedHashMap<>();
	/** De qué celda de la escena sale cada bloque del holograma. */
	private static final Map<BlockPos, BlockPos> FROM = new HashMap<>();
	/** Cómo se ve montada cada celda de la escena. */
	private static Map<BlockPos, List<ScenePip.Drawable>> standing = Map.of();
	private static net.minecraft.world.level.Level world;
	/** La escena puesta, dónde está su centro en el mundo y cómo está girada. */
	private static SceneModel shown;
	private static BlockPos base;
	private static Rotation rotation;
	private static Vec3i centre;

	private ManualGhost() {
	}

	static boolean active() {
		return !BLOCKS.isEmpty();
	}

	static void clear() {
		BLOCKS.clear();
		FROM.clear();
		standing = Map.of();
		shown = null;
	}

	static void move(Direction towards) {
		if (active()) {
			base = base.relative(towards);
			build();
		}
	}

	/** Un cuarto de vuelta, sin moverse del sitio. */
	static void turn() {
		if (active()) {
			rotation = rotation.getRotated(Rotation.CLOCKWISE_90);
			build();
		}
	}

	/** Lo trae a donde se está mirando. */
	static void bring() {
		if (active()) {
			start(shown, false);
		}
	}

	static void start(SceneModel model) {
		start(model, true);
	}

	private static void start(SceneModel model, boolean announce) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) {
			return;
		}
		BLOCKS.clear();
		world = client.level;
		Direction ahead = client.player.getDirection();
		BlockPos anchor = client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
				? hit.getBlockPos().relative(hit.getDirection())
				: client.player.blockPosition().relative(ahead, 3);
		// El frente de la escena (su sur) queda mirando hacia quien la pone.
		rotation = switch (ahead.getOpposite()) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		for (BlockPos pos : model.blocks().keySet()) {
			minX = Math.min(minX, pos.getX());
			maxX = Math.max(maxX, pos.getX());
			minZ = Math.min(minZ, pos.getZ());
			maxZ = Math.max(maxZ, pos.getZ());
		}
		if (model.blocks().isEmpty()) {
			return;
		}
		centre = new Vec3i((minX + maxX) / 2, 0, (minZ + maxZ) / 2);
		standing = model.standing();
		// Se deja entera por delante del sitio señalado.
		base = anchor.relative(ahead, (ahead.getAxis() == Direction.Axis.Z ? maxZ - minZ : maxX - minX) / 2);
		shown = model;
		build();
		if (announce) {
			client.player.sendSystemMessage(Component.translatable("manual.copperworks.ghost.start", ManualClient.keyName()));
		}
	}

	private static void build() {
		BLOCKS.clear();
		FROM.clear();
		shown.blocks().forEach((pos, state) -> {
			// Lo que no se puede fabricar (el marco de la cantera, el cofre de la ensambladora) sale solo al montar el resto.
			// Del agua que corre no se pide nada: sale sola al echar el cubo en la fuente, y echando cubos en cada casilla se
			// quedaría quieta.
			boolean source = state.is(Blocks.WATER) && state.getFluidState().isSource();
			if (!state.isAir() && (source || state.getBlock().asItem() != Items.AIR)) {
				BlockPos at = base.offset(pos.subtract(centre).rotate(rotation));
				BLOCKS.put(at, turned(state, rotation));
				FROM.put(at, pos);
			}
		});
	}

	/**
	 * El estado girado. Muchos bloques del mod no saben girarse solos (se quedarían con las conexiones y el eje mirando a
	 * donde estaban), así que se giran sus propiedades una a una.
	 */
	static BlockState turned(BlockState state, Rotation rotation) {
		if (rotation == Rotation.NONE) {
			return state;
		}
		BlockState out = state;
		for (Property<?> property : state.getProperties()) {
			Object value = state.getValue(property);
			Direction side = side(property.getName());
			if (side != null) {
				// Lo que había en ese lado (north, port_north...) pasa al lado girado.
				Property<?> other = state.getBlock().getStateDefinition()
						.getProperty(property.getName().replace(side.getName(), rotation.rotate(side).getName()));
				if (other != null) {
					out = with(out, other, value);
				}
			} else if (value instanceof Direction direction) {
				out = with(out, property, rotation.rotate(direction));
			} else if (value instanceof Direction.Axis axis && axis.isHorizontal() && rotation != Rotation.CLOCKWISE_180) {
				out = with(out, property, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
			} else if (value instanceof RailShape) {
				out = with(out, property, state.rotate(rotation).getValue(property));
			}
		}
		return out;
	}

	private static Direction side(String property) {
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			if (property.equals(direction.getName()) || property.equals("port_" + direction.getName())) {
				return direction;
			}
		}
		return null;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, Object value) {
		T typed = property.getValueClass().cast(value);
		return property.getPossibleValues().contains(typed) ? state.setValue(property, typed) : state;
	}

	/** Si lo puesto es lo que pide el holograma: el bloque y, en las máquinas, hacia dónde mira. */
	private static boolean matches(BlockState actual, BlockState expected) {
		if (actual.getBlock() != expected.getBlock()) {
			return false;
		}
		Block block = expected.getBlock();
		if (!(block instanceof KineticBlock || block instanceof ElevatorGuideBlock)) {
			return true;
		}
		for (Property<?> property : expected.getProperties()) {
			Object value = expected.getValue(property);
			if ((value instanceof Direction || value instanceof Direction.Axis) && !value.equals(actual.getValue(property))) {
				return false;
			}
		}
		return true;
	}

	static void tick(Minecraft client) {
		if (BLOCKS.isEmpty() || client.level == null || client.player == null) {
			if (client.level == null) {
				BLOCKS.clear();
			}
			return;
		}
		if (client.level != world) {
			BLOCKS.clear();
			return;
		}
		if (client.player.tickCount % 10 == 0
				&& BLOCKS.entrySet().stream().allMatch(e -> matches(client.level.getBlockState(e.getKey()), e.getValue()))) {
			BLOCKS.clear();
			client.player.sendOverlayMessage(Component.translatable("manual.copperworks.ghost.done"));
		}
	}

	static void render(LevelRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (BLOCKS.isEmpty() || client.level == null || client.level != world) {
			return;
		}
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack pose = context.poseStack();
		float pulse = 0.65f + 0.12f * (float) Math.sin(System.currentTimeMillis() / 300.0);
		GhostCollector ghost = new GhostCollector(context.submitNodeCollector(), (int) (pulse * 255f) << 24 | 0xD8F0FF);
		BLOCKS.forEach((pos, expected) -> {
			BlockState actual = client.level.getBlockState(pos);
			if (matches(actual, expected) || pos.distToCenterSqr(camera) > 64 * 64) {
				return;
			}
			boolean wrong = !actual.canBeReplaced();
			pose.pushPose();
			pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
			if (wrong) {
				// Mal puesto, en rojo. Donde va el agua hay que hacer sitio: en azul.
				box(context, pose, expected.is(Blocks.WATER) ? 0x805BB8FF : 0x70F04A30);
			} else {
				draw(client, context, ghost, pose, FROM.get(pos), expected);
			}
			pose.popPose();
		});
	}

	/** Una celda que falta, con la pose puesta en su esquina: igual que en la maqueta de la guía y girada como el holograma. */
	private static void draw(Minecraft client, LevelRenderContext context, GhostCollector ghost, PoseStack pose, BlockPos from,
			BlockState expected) {
		List<ScenePip.Drawable> parts = standing.get(from);
		if (parts == null) {
			List<BakedQuad> quads = quads(client, expected);
			if (quads.isEmpty()) {
				box(context, pose, 0x505BB8FF);
			} else {
				ghost.quads(pose, quads, null);
			}
			return;
		}
		pose.translate(0.5f, 0.5f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(switch (rotation) {
			case CLOCKWISE_90 -> -90f;
			case CLOCKWISE_180 -> 180f;
			case COUNTERCLOCKWISE_90 -> 90f;
			default -> 0f;
		}));
		// Un pelín más grande que el bloque, para que no parpadee donde toca con lo ya puesto.
		pose.scale(1.002f, 1.002f, 1.002f);
		pose.translate(-from.getX() - 0.5f, -from.getY() - 0.5f, -from.getZ() - 0.5f);
		for (ScenePip.Drawable part : parts) {
			pose.pushPose();
			pose.mulPose(part.transform());
			part.painter().paint(pose, ghost);
			pose.popPose();
		}
	}

	private static List<BakedQuad> quads(Minecraft client, BlockState state) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		client.getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(42L), parts);
		return GhostCollector.quadsOf(parts);
	}

	private static void box(LevelRenderContext context, PoseStack pose, int colour) {
		context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(WHITE),
				(at, out) -> box(at, out, -0.01f, 1.01f, colour));
	}

	private static void box(PoseStack.Pose at, VertexConsumer out, float a, float b, int colour) {
		float[][][] faces = {
				{ { a, a, b }, { a, a, a }, { b, a, a }, { b, a, b } }, { { a, b, a }, { a, b, b }, { b, b, b }, { b, b, a } },
				{ { b, b, a }, { b, a, a }, { a, a, a }, { a, b, a } }, { { a, b, b }, { a, a, b }, { b, a, b }, { b, b, b } },
				{ { a, b, a }, { a, a, a }, { a, a, b }, { a, b, b } }, { { b, b, b }, { b, a, b }, { b, a, a }, { b, b, a } } };
		Vector3f up = new Vector3f(0f, 1f, 0f);
		for (float[][] face : faces) {
			for (float[] p : face) {
				vertex(out, at, p[0], p[1], p[2], 0f, 0f, colour, up);
			}
		}
	}

	private static void vertex(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, float u, float v, int colour,
			Vector3f normal) {
		out.addVertex(at, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(at, normal.x, normal.y, normal.z);
	}
}
