package dev.copperworks.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.CopperWorks;
import dev.copperworks.entity.CopperKnight;
import dev.copperworks.item.KnightSwordItem;
import dev.copperworks.net.KnightEffectPayload;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Los efectos del Caballero y de su espada: ondas, grietas, avisos, rayos, destellos, tajos y el temblor de la cámara. */
public final class KnightEffects {
	private static final Identifier SLASH = CopperWorks.id("textures/entity/knight_slash.png");
	private static final Identifier IMPACT = CopperWorks.id("textures/entity/knight_impact.png");
	private static final Identifier CRACK = CopperWorks.id("textures/entity/knight_crack.png");

	/** Un efecto en marcha: born es el tick del mundo en que empezó. */
	record Effect(int knight, int kind, Vec3 pos, float angle, float size, Vec3 reach, long born, int seed) {
		float life() {
			return switch (kind) {
				case KnightEffectPayload.SHOCKWAVE -> 16f;
				case KnightEffectPayload.CRACK -> 90f;
				case KnightEffectPayload.WARNING -> size;
				case KnightEffectPayload.STRIKE -> 10f;
				case KnightEffectPayload.BURST -> 10f;
				case KnightEffectPayload.HIT -> 8f;
				case KnightEffectPayload.SLASH -> 8f;
				case KnightEffectPayload.PILLAR -> 34f;
				case KnightEffectPayload.ARC -> 8f;
				case KnightEffectPayload.STREAK -> 11f;
				case KnightEffectPayload.INVOKE -> size;
				case KnightEffectPayload.FIRE -> KnightSwordItem.FIRE_TICKS;
				case KnightEffectPayload.NOVA -> 14f;
				case KnightEffectPayload.VORTEX -> 26f;
				default -> 0f;
			};
		}
	}

	private static final List<Effect> EFFECTS = new ArrayList<>();
	private static final Random SEEDS = new Random();
	private static float shake;
	private static long shakeTick;

	private KnightEffects() {
	}

	public static void receive(KnightEffectPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		Vec3 pos = new Vec3(payload.x(), payload.y(), payload.z());
		if (payload.kind() == KnightEffectPayload.SHAKE) {
			// Más fuerte cuanto más cerca.
			double distance = mc.player == null ? 0 : mc.player.position().distanceTo(pos);
			shake = Math.max(shake, payload.size() * (float) Math.clamp(1.3 - distance / 30.0, 0.15, 1.0));
			return;
		}
		if (payload.kind() == KnightEffectPayload.VICTORY) {
			KnightDrop.won((int) payload.size());
			return;
		}
		if (payload.kind() == KnightEffectPayload.DISCHARGE) {
			PlayerMoves.play((int) payload.dx(), "descarga");
			return;
		}
		add(payload.knight(), payload.kind(), pos, payload.angle(), payload.size(), new Vec3(payload.dx(), payload.dy(), payload.dz()));
	}

	/** Uno que nace en este cliente. */
	static void add(int knight, int kind, Vec3 pos, float angle, float size, Vec3 reach) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			EFFECTS.add(new Effect(knight, kind, pos, angle, size, reach, mc.level.getGameTime(), SEEDS.nextInt()));
		}
	}

	/** Temblor de cámara que nace en este cliente. */
	static void quake(float strength) {
		shake = Math.max(shake, strength);
	}

	/** El color de quien lo hace: el Caballero según su fase, o uno de los fijos. */
	private static int phaseOf(Minecraft mc, int knight) {
		if (knight < 0) {
			return -knight - 1;
		}
		return mc.level.getEntity(knight) instanceof CopperKnight boss ? boss.phase() : 0;
	}

	/** Cada tick del cliente: se apagan el temblor y los efectos acabados. */
	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			EFFECTS.clear();
			shake = 0f;
			return;
		}
		shakeTick++;
		shake = shake < 0.05f ? 0f : shake * 0.78f;
		long now = mc.level.getGameTime();
		EFFECTS.removeIf(e -> now - e.born() > e.life() + 1 || now < e.born());
	}

	/** Cuánto hay que torcer la cámara ahora mismo, en grados (guiñada y cabeceo). */
	public static float[] shake(float partialTick) {
		if (shake <= 0f) {
			return null;
		}
		float t = shakeTick + partialTick;
		return new float[] { shake * 1.6f * Mth.sin(t * 2.9f), shake * 2.2f * Mth.sin(t * 3.7f + 1.3f) };
	}

	/** Dibuja todo lo que hay en marcha; va con el mundo, no con ninguna criatura. */
	public static void render(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		var view = context.levelState().cameraRenderState;
		Vec3 origin = view.pos;
		Quaternionf camera = view.orientation;
		float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		PoseStack pose = context.poseStack();
		SubmitNodeCollector collector = context.submitNodeCollector();
		SwordEffects.render(mc, origin, partialTick, pose, collector, camera);
		float now = (float) (mc.level.getGameTime() % 1000000L) + partialTick;
		for (Effect effect : EFFECTS) {
			float age = now - (effect.born() % 1000000L);
			float life = effect.life();
			if (age < 0f || age >= life) {
				continue;
			}
			float t = age / life;
			int phase = phaseOf(mc, effect.knight());
			pose.pushPose();
			pose.translate(effect.pos().x - origin.x, effect.pos().y - origin.y, effect.pos().z - origin.z);
			switch (effect.kind()) {
				case KnightEffectPayload.SHOCKWAVE -> collector.submitCustomGeometry(pose, RenderTypes.lightning(),
						(at, out) -> shockwave(at, out, t, effect.size(), phase, effect.seed()));
				case KnightEffectPayload.CRACK -> crack(pose, collector, effect, age);
				case KnightEffectPayload.WARNING -> collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> warning(at, out, t, age, phase));
				case KnightEffectPayload.STRIKE -> collector.submitCustomGeometry(pose, RenderTypes.lightning(),
						(at, out) -> strike(at, out, t, effect.size(), phase, effect.seed() + (int) (age / 2)));
				case KnightEffectPayload.BURST -> collector.submitCustomGeometry(pose, RenderTypes.lightning(),
						(at, out) -> burst(at, out, camera, t, effect.size(), phase, effect.seed()));
				case KnightEffectPayload.HIT -> hit(pose, collector, camera, effect, t);
				case KnightEffectPayload.SLASH -> slash(pose, collector, effect, t, phase);
				case KnightEffectPayload.PILLAR -> collector.submitCustomGeometry(pose, RenderTypes.lightning(),
						(at, out) -> pillar(at, out, t, effect.size(), phase));
				case KnightEffectPayload.ARC -> collector.submitCustomGeometry(pose, RenderTypes.lightning(),
						(at, out) -> arc(at, out, new Vector3f(), effect.reach().toVector3f(), 1f - t, phase, effect.seed() + (int) (age / 2)));
				case KnightEffectPayload.STREAK -> collector.submitCustomGeometry(pose, RenderTypes.lightning(),
						(at, out) -> streak(at, out, effect.reach().toVector3f(), t, phase, effect.seed()));
				case KnightEffectPayload.INVOKE -> InvokeEffect.submit(effect, age, pose, collector);
				case KnightEffectPayload.FIRE -> SwordCharge.fire(pose, collector, camera, age, life, effect.size());
				case KnightEffectPayload.NOVA -> {
					if (phase == 2) {
						solid(pose, collector, (at, out) -> SwordCharge.nova(at, out, t, effect.size(), phase));
					} else {
						collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> SwordCharge.nova(at, out, t, effect.size(), phase));
					}
				}
				case KnightEffectPayload.VORTEX -> {
					if (phase == 2) {
						solid(pose, collector, (at, out) -> SwordCharge.vortex(at, out, t, effect.size(), phase));
					} else {
						collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> SwordCharge.vortex(at, out, t, effect.size(), phase));
					}
				}
				default -> {
				}
			}
			pose.popPose();
		}
	}

	/** El color de la energía según la fase: azul, verde y violeta. */
	static float[] energy(int phase) {
		return switch (phase) {
			case 1 -> new float[] { 0.2f, 0.95f, 0.65f };
			case 2 -> new float[] { 0.65f, 0.3f, 1f };
			default -> new float[] { 0.2f, 0.6f, 1f };
		};
	}

	/** Un arco eléctrico quebrado entre dos puntos, con alguna rama. */
	static void arc(PoseStack.Pose at, VertexConsumer out, Vector3f from, Vector3f to, float fade, int phase, int seed) {
		float[] color = energy(phase);
		Random random = new Random(seed);
		float length = from.distance(to);
		int pieces = Math.max(3, (int) (length * 2.5f));
		float jitter = Math.min(0.55f, length * 0.12f);
		Vector3f last = new Vector3f(from);
		for (int i = 1; i <= pieces; i++) {
			Vector3f next = new Vector3f(from).lerp(to, i / (float) pieces);
			if (i < pieces) {
				next.add((random.nextFloat() - 0.5f) * jitter, (random.nextFloat() - 0.5f) * jitter, (random.nextFloat() - 0.5f) * jitter);
			}
			segment(at, out, last, next, 0.018f, WHITE, fade);
			segment(at, out, last, next, 0.07f * fade, color, fade * 0.6f);
			if (random.nextInt(4) == 0) {
				segment(at, out, next, new Vector3f(next).add((random.nextFloat() - 0.5f) * 0.9f, (random.nextFloat() - 0.5f) * 0.9f,
						(random.nextFloat() - 0.5f) * 0.9f), 0.012f, color, fade * 0.8f);
			}
			last = next;
		}
	}

	/** La estela que deja la embestida: una cortina de energía que se apaga desde atrás, con líneas de velocidad. */
	private static void streak(PoseStack.Pose at, VertexConsumer out, Vector3f to, float t, int phase, int seed) {
		float[] color = energy(phase);
		float fade = 1f - t;
		float half = 0.75f * fade;
		quad(at, out, new Vector3f(0f, 0f, 0f), new Vector3f(to), new Vector3f(to).add(0f, half, 0f), new Vector3f(0f, half * 0.6f, 0f), WHITE,
				fade * 0.55f, color, 0f);
		quad(at, out, new Vector3f(0f, 0f, 0f), new Vector3f(to), new Vector3f(to).add(0f, -half, 0f), new Vector3f(0f, -half * 0.6f, 0f), WHITE,
				fade * 0.55f, color, 0f);
		Random random = new Random(seed);
		for (int i = 0; i < 6; i++) {
			float dx = (random.nextFloat() - 0.5f) * 1.4f, dy = (random.nextFloat() - 0.5f) * 1.6f, dz = (random.nextFloat() - 0.5f) * 1.4f;
			float start = random.nextFloat() * 0.4f, end = start + 0.4f + random.nextFloat() * 0.5f;
			segment(at, out, new Vector3f(to).mul(start).add(dx, dy, dz), new Vector3f(to).mul(end).add(dx, dy, dz), 0.015f, color, fade);
		}
	}

	private static void vertex(PoseStack.Pose at, VertexConsumer out, float x, float y, float z, float[] color, float alpha) {
		out.addVertex(at, x, y, z).setColor(color[0], color[1], color[2], Mth.clamp(alpha, 0f, 1f));
		if (solid) {
			out.setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(at, 0f, 1f, 0f);
		}
	}

	/** Un blanco liso de Minecraft, para pintar de color opaco. */
	private static final Identifier FLAT = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
	private static boolean solid;

	/**
	 * Como el brillo de siempre, pero tapando lo de detrás en vez de sumarle luz: así el morado sigue siendo morado sobre la
	 * hierba a pleno sol (sumando luz se quedaba blanco).
	 */
	static void solid(PoseStack pose, SubmitNodeCollector collector, java.util.function.BiConsumer<PoseStack.Pose, VertexConsumer> draw) {
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(FLAT), (at, out) -> {
			solid = true;
			try {
				draw.accept(at, out);
			} finally {
				solid = false;
			}
		});
	}

	/** Cuatro esquinas, visibles por las dos caras. */
	static void quad(PoseStack.Pose at, VertexConsumer out, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float[] ab, float alphaAb, float[] cd,
			float alphaCd) {
		vertex(at, out, a.x, a.y, a.z, ab, alphaAb);
		vertex(at, out, b.x, b.y, b.z, ab, alphaAb);
		vertex(at, out, c.x, c.y, c.z, cd, alphaCd);
		vertex(at, out, d.x, d.y, d.z, cd, alphaCd);
		vertex(at, out, d.x, d.y, d.z, cd, alphaCd);
		vertex(at, out, c.x, c.y, c.z, cd, alphaCd);
		vertex(at, out, b.x, b.y, b.z, ab, alphaAb);
		vertex(at, out, a.x, a.y, a.z, ab, alphaAb);
	}

	static final float[] WHITE = { 0.95f, 1f, 1f };

	static void band(PoseStack.Pose at, VertexConsumer out, float inner, float outer, float low, float high, float[] in, float alphaIn,
			float[] ou, float alphaOut) {
		int sides = 40;
		inner = Math.max(0f, inner);
		for (int i = 0; i < sides; i++) {
			float a = Mth.TWO_PI * i / sides, b = Mth.TWO_PI * (i + 1) / sides;
			quad(at, out, new Vector3f(Mth.cos(a) * inner, low, Mth.sin(a) * inner), new Vector3f(Mth.cos(b) * inner, low, Mth.sin(b) * inner),
					new Vector3f(Mth.cos(b) * outer, high, Mth.sin(b) * outer), new Vector3f(Mth.cos(a) * outer, high, Mth.sin(a) * outer), in, alphaIn,
					ou, alphaOut);
		}
	}

	private static void shockwave(PoseStack.Pose at, VertexConsumer out, float t, float size, int phase, int seed) {
		float[] color = energy(phase);
		float open = 1f - (1f - t) * (1f - t) * (1f - t);
		float fade = 1f - t * t;
		float front = 0.5f + size * open;
		band(at, out, front - 1.6f, front, 0.05f, 0.05f, color, 0f, color, fade * 0.8f);
		band(at, out, front, front + 0.25f, 0.05f, 0.05f, WHITE, fade, color, 0f);
		// Pared de energía en el frente y un segundo anillo más lento.
		band(at, out, front, front + 0.1f, 0.05f, 0.1f + 1.6f * fade, color, fade * 0.7f, color, 0f);
		float second = front * 0.6f;
		band(at, out, second - 0.5f, second, 0.08f, 0.08f, color, 0f, WHITE, fade * 0.5f);
		// Esquirlas que salen disparadas.
		Random random = new Random(seed);
		for (int i = 0; i < 18; i++) {
			float a = random.nextFloat() * Mth.TWO_PI;
			float speed = 0.6f + random.nextFloat() * 0.7f;
			float r = front * speed, length = 0.9f * fade, height = (float) Math.sin(t * Math.PI) * (0.4f + random.nextFloat() * 1.6f);
			float cx = Mth.cos(a), cz = Mth.sin(a);
			quad(at, out, new Vector3f(cx * r - cz * 0.05f, height, cz * r + cx * 0.05f), new Vector3f(cx * r + cz * 0.05f, height, cz * r - cx * 0.05f),
					new Vector3f(cx * (r + length), height + 0.3f * fade, cz * (r + length)),
					new Vector3f(cx * (r + length), height + 0.3f * fade, cz * (r + length)), color, 0f, WHITE, fade);
		}
	}

	private static void crack(PoseStack pose, SubmitNodeCollector collector, Effect effect, float age) {
		float alpha = Mth.clamp((effect.life() - age) / 30f, 0f, 1f);
		float half = effect.size() / 2f * Math.min(1f, 0.6f + age * 0.2f);
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(effect.angle()));
		// Cada grieta un pelín más alta que la anterior, para que no parpadeen entre sí.
		float y = 0.012f + (effect.seed() & 15) * 0.0006f;
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(CRACK), (at, out) -> {
			textured(at, out, -half, y, -half, 0f, 0f, alpha);
			textured(at, out, -half, y, half, 0f, 1f, alpha);
			textured(at, out, half, y, half, 1f, 1f, alpha);
			textured(at, out, half, y, -half, 1f, 0f, alpha);
		});
	}

	static void textured(PoseStack.Pose at, VertexConsumer out, float x, float y, float z, float u, float v, float alpha) {
		out.addVertex(at, x, y, z).setColor(1f, 1f, 1f, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(at, 0f, 1f, 0f);
	}

	private static void warning(PoseStack.Pose at, VertexConsumer out, float t, float age, int phase) {
		float[] color = energy(phase);
		float pulse = 0.55f + 0.45f * Mth.sin(age * 1.6f);
		band(at, out, 1.75f, 1.95f, 0.04f, 0.04f, WHITE, pulse, color, pulse);
		// Se va llenando: cuando llega al borde, cae.
		band(at, out, 0f, 1.75f * t, 0.035f, 0.035f, color, 0.12f, color, 0.45f);
		for (int i = 0; i < 4; i++) {
			float a = age * 0.25f + Mth.HALF_PI * i;
			float r = 2.6f - 0.7f * t;
			quad(at, out, new Vector3f(Mth.cos(a - 0.12f) * r, 0.05f, Mth.sin(a - 0.12f) * r), new Vector3f(Mth.cos(a + 0.12f) * r, 0.05f, Mth.sin(a + 0.12f) * r),
					new Vector3f(Mth.cos(a) * (r - 0.55f), 0.05f, Mth.sin(a) * (r - 0.55f)), new Vector3f(Mth.cos(a) * (r - 0.55f), 0.05f, Mth.sin(a) * (r - 0.55f)),
					color, pulse, WHITE, 1f);
		}
	}

	static void segment(PoseStack.Pose at, VertexConsumer out, Vector3f a, Vector3f b, float width, float[] color, float alpha) {
		quad(at, out, new Vector3f(a.x - width, a.y, a.z), new Vector3f(a.x + width, a.y, a.z), new Vector3f(b.x + width, b.y, b.z),
				new Vector3f(b.x - width, b.y, b.z), color, alpha, color, alpha);
		quad(at, out, new Vector3f(a.x, a.y, a.z - width), new Vector3f(a.x, a.y, a.z + width), new Vector3f(b.x, b.y, b.z + width),
				new Vector3f(b.x, b.y, b.z - width), color, alpha, color, alpha);
	}

	private static void strike(PoseStack.Pose at, VertexConsumer out, float t, float size, int phase, int seed) {
		float[] color = energy(phase);
		float fade = 1f - t;
		Random random = new Random(seed);
		Vector3f last = new Vector3f(0f, 0f, 0f);
		for (int i = 1; i <= 11; i++) {
			Vector3f next = new Vector3f((random.nextFloat() - 0.5f) * 1.2f, i * 1.15f, (random.nextFloat() - 0.5f) * 1.2f);
			segment(at, out, last, next, 0.05f * size, WHITE, fade);
			segment(at, out, last, next, 0.22f * size * fade, color, fade * 0.55f);
			if (random.nextInt(3) == 0) {
				Vector3f branch = new Vector3f(next).add((random.nextFloat() - 0.5f) * 3f, -random.nextFloat() * 1.5f, (random.nextFloat() - 0.5f) * 3f);
				segment(at, out, next, branch, 0.03f * size, color, fade * 0.9f);
			}
			last = next;
		}
		band(at, out, 0f, (0.6f + 2.2f * t) * size, 0.06f, 0.06f, WHITE, fade * 0.8f, color, 0f);
		band(at, out, 0.35f * size, 0.5f * size, 0f, 2.5f * fade, color, fade * 0.6f, color, 0f);
	}

	private static void burst(PoseStack.Pose at, VertexConsumer out, Quaternionf camera, float t, float size, int phase, int seed) {
		float[] color = energy(phase);
		float fade = 1f - t;
		float open = 1f - fade * fade * fade;
		Vector3f right = camera.transform(new Vector3f(1f, 0f, 0f)), up = camera.transform(new Vector3f(0f, 1f, 0f));
		Random random = new Random(seed);
		for (int i = 0; i < 12; i++) {
			float a = Mth.TWO_PI * i / 12 + random.nextFloat() * 0.4f;
			float length = (0.8f + random.nextFloat() * 1.6f) * size;
			Vector3f along = new Vector3f(right).mul(Mth.cos(a)).add(new Vector3f(up).mul(Mth.sin(a)));
			Vector3f side = new Vector3f(right).mul(-Mth.sin(a)).add(new Vector3f(up).mul(Mth.cos(a))).mul(0.09f * size * fade);
			Vector3f from = new Vector3f(along).mul(length * open * 0.35f), to = new Vector3f(along).mul(length * (0.35f + open * 0.8f));
			quad(at, out, new Vector3f(from).add(side), new Vector3f(from).sub(side), to, to, WHITE, fade, color, 0f);
		}
		float core = 0.45f * size * fade;
		Vector3f r = new Vector3f(right).mul(core), u = new Vector3f(up).mul(core);
		quad(at, out, new Vector3f(r), new Vector3f(u), new Vector3f(r).negate(), new Vector3f(u).negate(), WHITE, fade, WHITE, fade);
	}

	private static void hit(PoseStack pose, SubmitNodeCollector collector, Quaternionf camera, Effect effect, float t) {
		int frame = Math.min(4, (int) (t * 5));
		float half = 0.95f * effect.size();
		pose.mulPose(camera);
		float v0 = frame / 5f, v1 = (frame + 1) / 5f;
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(IMPACT), (at, out) -> {
			textured(at, out, -half, -half, 0.05f, 0f, v1, 1f);
			textured(at, out, half, -half, 0.05f, 1f, v1, 1f);
			textured(at, out, half, half, 0.05f, 1f, v0, 1f);
			textured(at, out, -half, half, 0.05f, 0f, v0, 1f);
		});
	}

	/** La media luna del tajo, tumbada delante de él y algo ladeada. */
	private static void slash(PoseStack pose, SubmitNodeCollector collector, Effect effect, float t, int phase) {
		int frame = Math.min(3, (int) (t * 4));
		// Las del jugador llevan en reach.x su escala; las del Caballero van a tamaño completo.
		boolean small = effect.reach().x > 0;
		float half = (2.4f + t * 0.9f) * (small ? (float) effect.reach().x : 1f);
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-effect.angle()));
		// Volcada hacia quien la mira, para que se vea la media luna y no un filo.
		pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(small ? -24f : 38f));
		pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(effect.size()));
		float v0 = frame / 4f, v1 = (frame + 1) / 4f;
		float red = phase == 2 ? 0.85f : 1f, green = phase == 2 ? 0.6f : 1f;
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(SLASH), (at, out) -> {
			for (int side = 0; side < 2; side++) {
				float[][] corners = { { -half, half, 0f, v0 }, { half, half, 1f, v0 }, { half, -half, 1f, v1 }, { -half, -half, 0f, v1 } };
				for (int k = 0; k < 4; k++) {
					float[] c = corners[side == 0 ? k : 3 - k];
					out.addVertex(at, c[0], 0f, c[1]).setColor(red, green, 1f, 1f - t * 0.5f).setUv(c[2], c[3]).setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(0xF000F0).setNormal(at, 0f, 1f, 0f);
				}
			}
		});
	}

	private static void pillar(PoseStack.Pose at, VertexConsumer out, float t, float size, int phase) {
		float[] color = energy(phase);
		float fade = t < 0.15f ? t / 0.15f : 1f - (t - 0.15f) / 0.85f;
		float radius = (1.7f - t) * size;
		band(at, out, radius, radius * 0.75f, 0f, 14f, color, fade * 0.65f, color, 0f);
		band(at, out, radius * 0.45f, radius * 0.25f, 0f, 16f, WHITE, fade * 0.8f, color, 0f);
		for (int i = 0; i < 3; i++) {
			float u = (t * 2.5f + i / 3f) % 1f;
			float r = radius * 1.25f;
			band(at, out, r, r + 0.1f, u * 6f, u * 6f + 0.15f, WHITE, fade * (1f - u), color, fade * (1f - u) * 0.5f);
		}
		band(at, out, 0f, radius * 2.4f, 0.05f, 0.05f, WHITE, fade * 0.7f, color, 0f);
	}
}
