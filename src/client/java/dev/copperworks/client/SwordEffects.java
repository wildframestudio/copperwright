package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.item.KnightSwordItem;
import dev.copperworks.net.KnightEffectPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Lo que se ve alrededor de quien lleva la espada del Caballero: la media luna de cada tajo y, mientras carga el rayo,
 * el círculo de runas, los arcos que se juntan en la hoja y el orbe de energía.
 */
final class SwordEffects {
	/** Por dónde iba el brazo de cada jugador, para saber cuándo empieza un golpe. */
	private static final Map<UUID, Integer> SWINGS = new HashMap<>();
	private static boolean flip;

	private SwordEffects() {
	}

	private static int color(Player player, boolean main) {
		var stack = main ? player.getMainHandItem() : player.getUseItem();
		return KnightSwordItem.oxidation(stack) >= 2 ? KnightEffectPayload.GREEN : KnightEffectPayload.BLUE;
	}

	/**
	 * Las chispas sobre la cabeza de quien carga. En primera persona no salen las propias: quedan pegadas a la cámara y lo
	 * tapan todo.
	 */
	private static void sparks(Minecraft mc, Player player) {
		int used = player.getTicksUsingItem();
		if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof KnightSwordItem) || used < KnightSwordItem.CHARGE / 2
				|| KnightSwordItem.cold(player)
				|| player == mc.player && mc.options.getCameraType().isFirstPerson()) {
			return;
		}
		var random = player.getRandom();
		for (int i = used < KnightSwordItem.CHARGE ? 1 : 5; i > 0; i--) {
			mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, player.getX() + random.nextGaussian() * 0.2,
					player.getY() + 2.4 + random.nextGaussian() * 0.4, player.getZ() + random.nextGaussian() * 0.2, random.nextGaussian() * 0.1,
					random.nextGaussian() * 0.1, random.nextGaussian() * 0.1);
		}
	}

	static void tick(Minecraft mc) {
		if (mc.level == null) {
			SWINGS.clear();
			SwordCharge.clear();
			return;
		}
		for (Player player : mc.level.players()) {
			sparks(mc, player);
			SwordCharge.tick(mc, player);
			int time = player.swinging ? Math.max(0, player.swingTime) : -1;
			Integer last = SWINGS.put(player.getUUID(), time);
			boolean digging = player == mc.player && mc.gameMode != null && mc.gameMode.isDestroying();
			if (time < 0 || last != null && last >= 0 && time >= last || digging
					|| !(player.getMainHandItem().getItem() instanceof KnightSwordItem)) {
				continue;
			}
			flip = !flip;
			Vec3 look = player.getLookAngle();
			// En primera persona, más pequeña y baja para que no tape.
			boolean own = player == mc.player && mc.options.getCameraType().isFirstPerson();
			Vec3 at = player.getEyePosition().add(look.scale(1.7)).add(0, own ? -0.65 : -0.45, 0);
			KnightEffects.add(color(player, true), KnightEffectPayload.SLASH, at, player.getYRot(), flip ? 28f : -22f,
					new Vec3(own ? 0.4 : 0.55, 0, 0));
		}
	}

	static void render(Minecraft mc, Vec3 origin, float partialTick, PoseStack pose, SubmitNodeCollector collector, Quaternionf camera) {
		for (Player player : mc.level.players()) {
			if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof KnightSwordItem) || KnightSwordItem.cold(player)) {
				continue;
			}
			// Un toque corto es la embestida: las runas solo salen si mantiene.
			float used = player.getTicksUsingItem() + partialTick;
			if (used < 5f) {
				continue;
			}
			float charge = Mth.clamp((used - 5f) / (KnightSwordItem.CHARGE - 5f), 0f, 1f);
			boolean full = used >= KnightSwordItem.CHARGE;
			int stage = KnightSwordItem.stage((int) used);
			int phase = SwordCharge.phase(stage);
			Vec3 feet = player.getPosition(partialTick);
			boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
			Vec3 look = player.getViewVector(partialTick);
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
			Vec3 tip = firstPerson ? player.getEyePosition(partialTick).add(look.scale(1.5)).add(right.scale(0.55)).add(0, 0.28, 0)
					: feet.add(right.scale(0.4)).add(look.x * 0.5, 2.55, look.z * 0.5);
			pose.pushPose();
			pose.translate(feet.x - origin.x, feet.y - origin.y, feet.z - origin.z);
			SwordCharge.ring(pose, collector, used, stage, charge);
			if (stage < 2) {
				collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> rising(at, out, used, charge, full, phase));
			}
			SwordCharge.circle(pose, collector, camera, used, stage, tip.subtract(feet).toVector3f(), firstPerson);
			pose.popPose();
			pose.pushPose();
			pose.translate(tip.x - origin.x, tip.y - origin.y, tip.z - origin.z);
			// El orbe crece con cada fase; en primera persona, poco para que no tape.
			float scale = firstPerson ? 0.45f + 0.07f * Math.max(0, stage - 1) : 1f + 0.4f * Math.max(0, stage - 1);
			collector.submitCustomGeometry(pose, RenderTypes.lightning(),
					(at, out) -> gather(at, out, camera, used, charge, full, phase, scale));
			if (stage == 3) {
				SwordCharge.tipFire(pose, collector, camera, used, scale);
			}
			pose.popPose();
		}
	}

	/** Sobre el círculo de la fase 1: los chorros que suben y, cargada del todo, la onda. */
	private static void rising(PoseStack.Pose at, VertexConsumer out, float age, float charge, boolean full, int phase) {
		float[] color = KnightEffects.energy(phase);
		float radius = 0.6f + 1.3f * charge;
		for (int i = 0; i < 10; i++) {
			float u = (age * 0.07f + i * 0.137f) % 1f;
			float a = i * 2.4f + age * 0.03f;
			float x = Mth.cos(a) * radius * 0.9f, z = Mth.sin(a) * radius * 0.9f;
			KnightEffects.segment(at, out, new Vector3f(x, u * 2.2f, z), new Vector3f(x, u * 2.2f + 0.35f * charge, z), 0.012f, color,
					charge * (1f - u));
		}
		if (full) {
			float u = (age * 0.11f) % 1f;
			KnightEffects.band(at, out, radius + u * 0.8f, radius + u * 0.8f + 0.08f, 0.04f, 0.04f, KnightEffects.WHITE, 1f - u, color, 0f);
			KnightEffects.band(at, out, radius, radius * 0.93f, 0f, 1.1f, color, 0.35f, color, 0f);
		}
	}

	/** En la punta de la hoja: arcos que llegan de alrededor y un orbe que crece. */
	private static void gather(PoseStack.Pose at, VertexConsumer out, Quaternionf camera, float age, float charge, boolean full, int phase,
			float scale) {
		float[] color = KnightEffects.energy(phase);
		Random random = new Random((long) (age / 2f) * 31L);
		int arcs = 2 + (int) (charge * 4f);
		for (int i = 0; i < arcs; i++) {
			Vector3f from = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize()
					.mul((0.7f + random.nextFloat() * 1.1f) * scale);
			KnightEffects.arc(at, out, from, new Vector3f(), 0.35f + 0.65f * charge, phase, random.nextInt());
		}
		Vector3f right = camera.transform(new Vector3f(1f, 0f, 0f)), up = camera.transform(new Vector3f(0f, 1f, 0f));
		float core = (0.05f + 0.13f * charge + (full ? 0.03f * Mth.sin(age * 1.7f) : 0f)) * scale;
		star(at, out, right, up, core, KnightEffects.WHITE, 0.95f);
		star(at, out, right, up, core * 2.4f, color, 0.4f);
		if (full) {
			// Cuatro destellos en cruz: ya se puede soltar.
			for (int i = 0; i < 4; i++) {
				float a = Mth.HALF_PI * i + age * 0.05f;
				Vector3f along = new Vector3f(right).mul(Mth.cos(a)).add(new Vector3f(up).mul(Mth.sin(a)));
				Vector3f side = new Vector3f(right).mul(-Mth.sin(a)).add(new Vector3f(up).mul(Mth.cos(a))).mul(core * 0.35f);
				KnightEffects.quad(at, out, new Vector3f(side), new Vector3f(side).negate(), new Vector3f(along).mul(core * 7f),
						new Vector3f(along).mul(core * 7f), KnightEffects.WHITE, 0.9f, color, 0f);
			}
		}
	}

	private static void star(PoseStack.Pose at, VertexConsumer out, Vector3f right, Vector3f up, float size, float[] color, float alpha) {
		Vector3f r = new Vector3f(right).mul(size), u = new Vector3f(up).mul(size);
		KnightEffects.quad(at, out, new Vector3f(r), new Vector3f(u), new Vector3f(r).negate(), new Vector3f(u).negate(), color, alpha, color,
				alpha);
	}
}
