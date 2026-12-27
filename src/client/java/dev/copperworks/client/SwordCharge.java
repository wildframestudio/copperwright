package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.CopperWorks;
import dev.copperworks.item.KnightSwordItem;
import dev.copperworks.net.KnightEffectPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Lo que distingue a las fases 2 (verde) y 3 (violeta, con fuego) de la carga de la espada: el salto al cambiar de fase,
 * los círculos de cada una, las llamas moradas, y la cúpula y el remolino de la descarga. Los círculos, las llamas y las
 * chispas verdes son dibujos hechos en Blockbench.
 */
final class SwordCharge {
	private static final Identifier[] RINGS = { CopperWorks.id("textures/entity/knight_charge_ring_p1.png"),
			CopperWorks.id("textures/entity/knight_charge_ring_p2.png"), CopperWorks.id("textures/entity/knight_charge_ring_p3.png") };
	/** 8 fotogramas apilados de 16x24, uno por tick. */
	private static final Identifier FLAME = CopperWorks.id("textures/entity/knight_charge_flame.png");
	/** 4 fotogramas apilados: la chispa va de grande a nada. */
	private static final Identifier SPARK = CopperWorks.id("textures/entity/knight_charge_spark_p2.png");
	/** Lo que gira el círculo de cada fase, en radianes por tick. */
	private static final float[] SPIN = { 0.01f, 0.025f, 0.045f };
	/** La fase en la que iba cada jugador, para saber cuándo sube. */
	private static final Map<UUID, Integer> STAGES = new HashMap<>();
	private static final float[] PURPLE = { 0.38f, 0f, 0.8f };
	private static final float[] LILAC = { 0.78f, 0.45f, 1f };

	private SwordCharge() {
	}

	/** El número de color (0 azul, 1 verde, 2 violeta) de una fase de carga. */
	static int phase(int stage) {
		return stage >= 3 ? 2 : stage == 2 ? 1 : 0;
	}

	static void clear() {
		STAGES.clear();
	}

	/** Cada tick: el estallido al entrar en las fases 2 y 3, y las partículas de alrededor. */
	static void tick(Minecraft mc, Player player) {
		int stage = player.isUsingItem() && player.getUseItem().getItem() instanceof KnightSwordItem && !KnightSwordItem.cold(player)
				? KnightSwordItem.stage(player.getTicksUsingItem()) : 0;
		Integer before = STAGES.put(player.getUUID(), stage);
		if (stage < 2) {
			return;
		}
		boolean own = player == mc.player;
		boolean firstPerson = own && mc.options.getCameraType().isFirstPerson();
		int color = stage == 3 ? KnightEffectPayload.VIOLET : KnightEffectPayload.GREEN;
		Vec3 feet = player.position();
		if (before == null || before < stage) {
			KnightEffects.add(color, KnightEffectPayload.SHOCKWAVE, feet, 0f, stage == 3 ? 9f : 6f, Vec3.ZERO);
			KnightEffects.add(color, KnightEffectPayload.VORTEX, feet, 0f, stage == 3 ? 2.6f : 2f, Vec3.ZERO);
			if (!firstPerson) {
				KnightEffects.add(color, KnightEffectPayload.BURST, feet.add(0, 1.2, 0), 0f, stage == 3 ? 2f : 1.4f, Vec3.ZERO);
			}
			if (own) {
				KnightEffects.quake(stage == 3 ? 2.2f : 1.2f);
			}
		}
		if (stage == 3 && own) {
			KnightEffects.quake(0.25f);
		}
		var random = player.getRandom();
		for (int i = 0; i < (stage == 3 ? 6 : 3); i++) {
			float a = random.nextFloat() * Mth.TWO_PI;
			double r = 1.8 + random.nextDouble() * (stage == 3 ? 1.8 : 0.9);
			mc.level.addParticle(stage == 3 ? i % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.REVERSE_PORTAL : ParticleTypes.ELECTRIC_SPARK,
					feet.x + Mth.cos(a) * r, feet.y + 0.1 + random.nextDouble() * 0.4, feet.z + Mth.sin(a) * r, 0, 0.12, 0);
		}
	}

	/** El círculo dibujado de la fase, girando, con su centro girando al revés por encima. La pila está en los pies. */
	static void ring(PoseStack pose, SubmitNodeCollector collector, float used, int stage, float charge) {
		int phase = phase(stage);
		float radius = switch (phase) {
			case 2 -> 3.7f * grow(used, stage);
			case 1 -> 2.9f * grow(used, stage);
			default -> 0.7f + 1.4f * charge;
		};
		float alpha = phase == 0 ? charge : 1f;
		float turn = used * SPIN[phase];
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(RINGS[phase]), (at, out) -> {
			decal(at, out, radius, 0.035f, turn, 0.5f, alpha);
			// El centro (estrella y núcleo) en contra.
			decal(at, out, radius * 0.5f, 0.05f, -turn * 1.6f, 0.25f, alpha);
		});
	}

	/** Cada fase entra creciendo, con un pequeño rebote. */
	private static float grow(float used, int stage) {
		float since = used - (stage == 3 ? KnightSwordItem.CHARGE_3 : KnightSwordItem.CHARGE_2);
		float in = Mth.clamp(since / 7f, 0f, 1f);
		return in + Mth.sin(in * Mth.PI) * 0.18f;
	}

	/**
	 * Un disco tumbado con la parte central del dibujo: reach es hasta dónde llega del centro (0.5 es entero). Va en gajos
	 * para que el recorte sea redondo.
	 */
	private static void decal(PoseStack.Pose at, VertexConsumer out, float radius, float height, float turn, float reach, float alpha) {
		int sides = 32;
		// Las esquinas del dibujo quedan fuera del disco: un poco más de radio y el borde sale entero.
		float over = 1.02f;
		for (int i = 0; i < sides; i++) {
			float a = Mth.TWO_PI * i / sides, b = Mth.TWO_PI * (i + 1) / sides;
			float ax = Mth.cos(a) * over, az = Mth.sin(a) * over, bx = Mth.cos(b) * over, bz = Mth.sin(b) * over;
			float acx = Mth.cos(a + turn) * over, acz = Mth.sin(a + turn) * over, bcx = Mth.cos(b + turn) * over, bcz = Mth.sin(b + turn) * over;
			KnightEffects.textured(at, out, 0f, height, 0f, 0.5f, 0.5f, alpha);
			KnightEffects.textured(at, out, bcx * radius, height, bcz * radius, 0.5f + bx * reach, 0.5f + bz * reach, alpha);
			KnightEffects.textured(at, out, acx * radius, height, acz * radius, 0.5f + ax * reach, 0.5f + az * reach, alpha);
			KnightEffects.textured(at, out, 0f, height, 0f, 0.5f, 0.5f, alpha);
		}
	}

	/** Lo que las fases 2 y 3 levantan sobre el círculo. La pila está en los pies. */
	static void circle(PoseStack pose, SubmitNodeCollector collector, Quaternionf camera, float used, int stage, Vector3f tip,
			boolean firstPerson) {
		if (stage < 2) {
			return;
		}
		float grow = grow(used, stage);
		Vector3f right = side(camera);
		if (stage == 2) {
			collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> second(at, out, used, 2.7f * grow));
			collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(SPARK), (at, out) -> {
				for (int i = 0; i < 26; i++) {
					// Cada chispa nace, se encoge y vuelve a salir en otro sitio.
					float life = used / 9f + i * 0.381f;
					int round = (int) life;
					float u = life - round;
					float a = i * 2.4f + round * 1.9f;
					float r = 2.9f * grow * (0.35f + 0.65f * ((i * 0.618f + round * 0.27f) % 1f));
					spark(at, out, camera, new Vector3f(Mth.cos(a) * r, 0.25f + u * 1.1f + (i % 4) * 0.25f, Mth.sin(a) * r), 0.22f, (int) (u * 4f));
				}
			});
		} else {
			float radius = 3.5f * grow;
			KnightEffects.solid(pose, collector, (at, out) -> third(at, out, used, radius, tip, firstPerson));
			collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(FLAME), (at, out) -> {
				for (int i = 0; i < 24; i++) {
					float a = Mth.TWO_PI * i / 24 + used * 0.012f;
					float high = (0.95f + 0.45f * (i % 3 == 0 ? 1f : 0f)) * grow;
					flame(at, out, right, new Vector3f(Mth.cos(a) * radius, 0.02f, Mth.sin(a) * radius), high, used, i * 3);
				}
			});
		}
	}

	/** Fase 2: muro de energía y arcos que corren por el círculo. */
	private static void second(PoseStack.Pose at, VertexConsumer out, float age, float radius) {
		float[] color = KnightEffects.energy(1);
		KnightEffects.band(at, out, radius, radius * 0.97f, 0f, 1.6f, color, 0.32f, color, 0f);
		Random random = new Random((long) (age / 2f) * 13L);
		for (int i = 0; i < 6; i++) {
			float a = age * 0.03f + Mth.TWO_PI * i / 6;
			Vector3f rim = new Vector3f(Mth.cos(a) * radius, 0.08f, Mth.sin(a) * radius);
			KnightEffects.arc(at, out, rim, new Vector3f(0f, 0.1f, 0f), 0.8f, 1, random.nextInt());
		}
	}

	/** Fase 3: espadas de energía en órbita, pilares de runas y ascuas. */
	private static void third(PoseStack.Pose at, VertexConsumer out, float age, float radius, Vector3f tip, boolean firstPerson) {
		float[] color = KnightEffects.energy(2);
		// Espadas de luz girando a media altura, por fuera para no tapar la vista.
		for (int i = 0; i < 4; i++) {
			float a = age * 0.16f + Mth.HALF_PI * i;
			float bob = 0.75f + 0.15f * Mth.sin(age * 0.2f + i * 1.7f);
			blade(at, out, new Vector3f(Mth.cos(a) * 2.5f, bob, Mth.sin(a) * 2.5f), a + Mth.HALF_PI, color);
		}
		for (int i = 0; i < 6; i++) {
			float a = -age * 0.025f + Mth.TWO_PI * i / 6;
			float x = Mth.cos(a) * radius * 1.04f, z = Mth.sin(a) * radius * 1.04f;
			float low = 1.3f + 0.25f * Mth.sin(age * 0.15f + i);
			KnightEffects.segment(at, out, new Vector3f(x, 0f, z), new Vector3f(x, low + 1.4f, z), 0.03f, color, 0.45f);
			for (int k = 0; k < 3; k++) {
				square(at, out, new Vector3f(x, low + k * 0.42f, z), 0.11f - k * 0.02f, age * 0.12f + k, LILAC);
			}
		}
		for (int i = 0; i < 26; i++) {
			float u = (age * 0.045f + i * 0.0731f) % 1f;
			float a = i * 2.4f + age * 0.02f;
			float r = radius * (0.55f + 0.5f * ((i * 0.37f) % 1f));
			float x = Mth.cos(a) * r, z = Mth.sin(a) * r;
			KnightEffects.segment(at, out, new Vector3f(x, u * 3.4f, z), new Vector3f(x, u * 3.4f + 0.3f, z), 0.014f, color, 1f - u);
		}
		float u = (age * 0.09f) % 1f;
		KnightEffects.band(at, out, radius + u * 1.6f, radius + u * 1.6f + 0.12f, 0.05f, 0.05f, LILAC, 1f - u, color, 0f);
		// De la orilla del círculo saltan rayos a la hoja (en primera persona quedarían delante de la cara).
		if (!firstPerson) {
			Random random = new Random((long) (age / 2f) * 17L);
			for (int i = 0; i < 3; i++) {
				float a = random.nextFloat() * Mth.TWO_PI;
				KnightEffects.arc(at, out, new Vector3f(Mth.cos(a) * radius, 0.1f, Mth.sin(a) * radius), tip, 0.9f, 2, random.nextInt());
			}
		}
	}

	/** El fuego en la punta de la hoja, en la fase 3. La pila está en la punta. */
	static void tipFire(PoseStack pose, SubmitNodeCollector collector, Quaternionf camera, float used, float scale) {
		Vector3f right = side(camera);
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(FLAME), (at, out) -> {
			flame(at, out, right, new Vector3f(0f, -0.15f * scale, 0f), 0.8f * scale, used, 3);
			flame(at, out, right, new Vector3f(right).mul(0.13f * scale), 0.45f * scale, used, 6);
			flame(at, out, right, new Vector3f(right).mul(-0.13f * scale), 0.5f * scale, used, 1);
		});
	}

	// --- La descarga ---

	/** El fuego morado que queda donde cae el rayo de la fase 3. */
	static void fire(PoseStack pose, SubmitNodeCollector collector, Quaternionf camera, float age, float life, float radius) {
		float in = Mth.clamp(age / 5f, 0f, 1f), out = Mth.clamp((life - age) / 18f, 0f, 1f);
		float strength = in * out;
		Vector3f right = side(camera);
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(FLAME), (at, buffer) -> {
			Random random = new Random(41);
			for (int i = 0; i < 40; i++) {
				float a = i < 24 ? Mth.TWO_PI * i / 24 : random.nextFloat() * Mth.TWO_PI;
				float r = i < 24 ? radius : radius * Mth.sqrt(random.nextFloat()) * 0.92f;
				float high = (i < 24 ? 1.3f : 0.6f + random.nextFloat() * 1.1f) * strength;
				flame(at, buffer, right, new Vector3f(Mth.cos(a) * r, 0.02f, Mth.sin(a) * r), high, age, i * 5);
			}
		});
		KnightEffects.solid(pose, collector, (at, buffer) -> {
			float[] color = PURPLE;
			KnightEffects.band(at, buffer, 0f, radius, 0.04f, 0.04f, color, 0.25f * strength, color, 0.55f * strength);
			KnightEffects.band(at, buffer, radius, radius * 1.02f, 0f, 2f * strength, color, 0.3f * strength, color, 0f);
			KnightEffects.band(at, buffer, radius - 0.1f, radius + 0.05f, 0.07f, 0.07f, LILAC, strength, color, strength);
		});
	}

	/** Media esfera de energía que se abre desde el golpe. */
	static void nova(PoseStack.Pose at, VertexConsumer out, float t, float size, int phase) {
		float[] color = KnightEffects.energy(phase);
		float open = 1f - (1f - t) * (1f - t) * (1f - t);
		float fade = 1f - t;
		float radius = 0.4f + size * open;
		int levels = 7;
		for (int k = 0; k < levels; k++) {
			float a = Mth.HALF_PI * k / levels, b = Mth.HALF_PI * (k + 1) / levels;
			KnightEffects.band(at, out, radius * Mth.cos(a), radius * Mth.cos(b), radius * Mth.sin(a), radius * Mth.sin(b), color,
					fade * 0.55f * (1f - (float) k / levels), color, fade * 0.55f * (1f - (float) (k + 1) / levels));
			if (k % 2 == 1) {
				KnightEffects.band(at, out, radius * Mth.cos(a), radius * Mth.cos(a) * 0.985f, radius * Mth.sin(a), radius * Mth.sin(a) + 0.09f,
						KnightEffects.WHITE, fade, color, fade * 0.3f);
			}
		}
	}

	/** Tres cintas que suben girando. */
	static void vortex(PoseStack.Pose at, VertexConsumer out, float t, float size, int phase) {
		float[] color = KnightEffects.energy(phase);
		float fade = t < 0.6f ? 1f : (1f - t) / 0.4f;
		float reach = Math.min(1f, t * 2.2f);
		int pieces = 26;
		for (int ribbon = 0; ribbon < 3; ribbon++) {
			Vector3f last = null;
			for (int i = 0; i <= pieces; i++) {
				float u = i / (float) pieces * reach;
				float a = Mth.TWO_PI * ribbon / 3 + u * 8f + t * 11f;
				float r = size * (0.55f + 0.55f * u);
				Vector3f next = new Vector3f(Mth.cos(a) * r, u * 5.5f, Mth.sin(a) * r);
				if (last != null) {
					float alpha = fade * (1f - u * 0.7f);
					KnightEffects.quad(at, out, new Vector3f(last), new Vector3f(next), new Vector3f(next).add(0f, 0.28f, 0f),
							new Vector3f(last).add(0f, 0.28f, 0f), color, alpha, KnightEffects.WHITE, alpha * 0.2f);
					KnightEffects.segment(at, out, last, next, 0.025f, KnightEffects.WHITE, alpha);
				}
				last = next;
			}
		}
	}

	/** La derecha de la cámara, tumbada: las llamas la usan para quedar de pie y de frente. */
	private static Vector3f side(Quaternionf camera) {
		Vector3f right = camera.transform(new Vector3f(1f, 0f, 0f));
		right.y = 0f;
		return right.lengthSquared() < 1.0e-4f ? new Vector3f(1f, 0f, 0f) : right.normalize();
	}

	/** Un fotograma de la llama, de pie y de frente; height es el alto del fotograma entero. */
	private static void flame(PoseStack.Pose at, VertexConsumer out, Vector3f right, Vector3f base, float height, float age, int seed) {
		if (height <= 0.02f) {
			return;
		}
		int frame = Math.floorMod((int) age + seed, 8);
		float v0 = frame / 8f, v1 = (frame + 1) / 8f;
		float x = right.x * height / 3f, z = right.z * height / 3f;
		KnightEffects.textured(at, out, base.x - x, base.y, base.z - z, 0f, v1, 1f);
		KnightEffects.textured(at, out, base.x + x, base.y, base.z + z, 1f, v1, 1f);
		KnightEffects.textured(at, out, base.x + x, base.y + height, base.z + z, 1f, v0, 1f);
		KnightEffects.textured(at, out, base.x - x, base.y + height, base.z - z, 0f, v0, 1f);
	}

	/** Una chispa verde y dorada, siempre de cara a la cámara. */
	private static void spark(PoseStack.Pose at, VertexConsumer out, Quaternionf camera, Vector3f middle, float half, int frame) {
		Vector3f r = camera.transform(new Vector3f(half, 0f, 0f)), u = camera.transform(new Vector3f(0f, half, 0f));
		float v0 = Math.min(3, frame) / 4f, v1 = v0 + 0.25f;
		KnightEffects.textured(at, out, middle.x - r.x - u.x, middle.y - r.y - u.y, middle.z - r.z - u.z, 0f, v1, 1f);
		KnightEffects.textured(at, out, middle.x + r.x - u.x, middle.y + r.y - u.y, middle.z + r.z - u.z, 1f, v1, 1f);
		KnightEffects.textured(at, out, middle.x + r.x + u.x, middle.y + r.y + u.y, middle.z + r.z + u.z, 1f, v0, 1f);
		KnightEffects.textured(at, out, middle.x - r.x + u.x, middle.y - r.y + u.y, middle.z - r.z + u.z, 0f, v0, 1f);
	}

	// --- Las piezas ---

	/** Una runa cuadrada de pie, que gira sobre sí misma. */
	private static void square(PoseStack.Pose at, VertexConsumer out, Vector3f middle, float size, float turn, float[] color) {
		float x = Mth.cos(turn) * size, z = Mth.sin(turn) * size;
		Vector3f up = new Vector3f(middle).add(0f, size * 1.3f, 0f), down = new Vector3f(middle).add(0f, -size * 1.3f, 0f);
		Vector3f left = new Vector3f(middle).add(-x, 0f, -z), right = new Vector3f(middle).add(x, 0f, z);
		KnightEffects.quad(at, out, up, right, down, left, color, 0.9f, color, 0.5f);
	}

	/** Una espada de luz tumbada en la dirección en la que gira. */
	private static void blade(PoseStack.Pose at, VertexConsumer out, Vector3f middle, float heading, float[] color) {
		Vector3f along = new Vector3f(Mth.cos(heading), 0f, Mth.sin(heading));
		Vector3f up = new Vector3f(0f, 1f, 0f);
		Vector3f point = new Vector3f(along).mul(0.75f).add(middle);
		Vector3f guard = new Vector3f(along).mul(-0.3f).add(middle);
		KnightEffects.quad(at, out, new Vector3f(up).mul(0.11f).add(guard), new Vector3f(up).mul(-0.11f).add(guard), point, point, color, 0.95f,
				KnightEffects.WHITE, 1f);
		KnightEffects.segment(at, out, new Vector3f(up).mul(0.24f).add(guard), new Vector3f(up).mul(-0.24f).add(guard), 0.035f,
				KnightEffects.WHITE, 1f);
		Vector3f handle = new Vector3f(along).mul(-0.55f).add(middle);
		KnightEffects.segment(at, out, guard, handle, 0.035f, color, 1f);
		// La estela.
		Vector3f trail = new Vector3f(along).mul(-1.5f).add(middle);
		KnightEffects.quad(at, out, new Vector3f(up).mul(0.09f).add(guard), new Vector3f(up).mul(-0.09f).add(guard), trail, trail, color, 0.6f,
				color, 0f);
	}
}
