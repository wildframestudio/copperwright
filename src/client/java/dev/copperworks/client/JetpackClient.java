package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;

import dev.copperworks.item.MechArmorItem;
import dev.copperworks.net.ThrustPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Mantener el salto en el aire con aire en la mochila: empuja hacia arriba (el movimiento lo lleva el cliente).
 * Además lleva, para cada jugador con la armadura, cuánto está volando y cuánto han girado sus engranajes.
 */
public final class JetpackClient {
	private static final float TO_RAD = (float) Math.PI / 180f;
	private static int airborne;
	private static final Map<Integer, Motion> MOTIONS = new HashMap<>();

	/** Lo que anima a un jugador con armadura. */
	static final class Motion {
		private int airborne;
		float flight;
		float walk;
		final Map<String, Float> spins = new HashMap<>();
		private boolean seen;
	}

	private JetpackClient() {
	}

	static Motion motion(int entityId) {
		return MOTIONS.get(entityId);
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			MOTIONS.clear();
			return;
		}
		if (client.isPaused()) {
			return;
		}
		thrust(client, player);
		MOTIONS.values().forEach(motion -> motion.seen = false);
		for (Player other : client.level.players()) {
			animate(client, other);
		}
		MOTIONS.values().removeIf(motion -> !motion.seen);
	}

	private static void thrust(Minecraft client, LocalPlayer player) {
		if (player.onGround() || player.isInWater() || player.onClimbable()) {
			airborne = 0;
			return;
		}
		airborne++;
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		// Los primeros ticks son el salto normal.
		if (airborne < 6 || !client.options.keyJump.isDown() || player.getAbilities().flying || player.isFallFlying()
				|| !(chest.getItem() instanceof MechArmorItem) || MechArmorItem.air(chest) <= 0) {
			return;
		}
		Vec3 v = player.getDeltaMovement();
		player.setDeltaMovement(v.x, Math.min(v.y + 0.13, 0.35), v.z);
		ClientPlayNetworking.send(new ThrustPayload());
	}

	private static void animate(Minecraft client, Player player) {
		boolean wearing = false;
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			wearing |= player.getItemBySlot(slot).getItem() instanceof MechArmorItem;
		}
		if (!wearing) {
			return;
		}
		Motion motion = MOTIONS.computeIfAbsent(player.getId(), id -> new Motion());
		motion.seen = true;
		boolean inAir = !player.onGround() && !player.isInWater() && !player.onClimbable() && !player.isPassenger()
				&& !player.isFallFlying() && !player.getAbilities().flying;
		motion.airborne = inAir ? motion.airborne + 1 : 0;
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		boolean flying = motion.airborne >= 6 && chest.getItem() instanceof MechArmorItem && MechArmorItem.air(chest) > 0
				&& (player != client.player || client.options.keyJump.isDown());
		motion.flight = Math.clamp(motion.flight + (flying ? 0.2f : -0.15f), 0f, 1f);
		double dx = player.getX() - player.xo;
		double dz = player.getZ() - player.zo;
		motion.walk += ((dx * dx + dz * dz > 0.002 && player.onGround() ? 1f : 0f) - motion.walk) * 0.3f;
		String mode = motion.flight > 0.5f ? "fly" : motion.walk > 0.5f ? "walk" : "idle";
		MechAnimations.spins(mode).forEach((bone, spin) -> motion.spins.merge(bone, spin.degreesPerSecond() / 20f, (a, b) -> (a + b) % 360f));
		if (flying) {
			flames(player);
		}
	}

	/** Chorro bajo cada propulsor. */
	private static void flames(Player player) {
		float yaw = player.yBodyRot * TO_RAD;
		double forwardX = -Math.sin(yaw);
		double forwardZ = Math.cos(yaw);
		for (int side = -1; side <= 1; side += 2) {
			double x = player.getX() - forwardX * 0.41 - forwardZ * 0.29 * side;
			double z = player.getZ() - forwardZ * 0.41 + forwardX * 0.29 * side;
			double y = player.getY() + 0.36;
			player.level().addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, -0.12, 0);
			player.level().addParticle(ParticleTypes.CLOUD, x, y - 0.15, z, 0, -0.18, 0);
		}
	}

	/** Brazos abiertos y piernas atrás mientras vuela. */
	public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
		if (!(state instanceof AvatarRenderState avatar)) {
			return;
		}
		Motion motion = MOTIONS.get(avatar.id);
		if (motion == null || motion.flight <= 0f) {
			return;
		}
		float f = motion.flight;
		float sway = (float) Math.sin(state.ageInTicks * 0.6f);
		blend(model.rightArm, f, 10f, 0f, 18f + 2f * sway);
		blend(model.leftArm, f, 10f, 0f, -18f - 2f * sway);
		blend(model.rightLeg, f, 14f + 3f * sway, 0f, 4f);
		blend(model.leftLeg, f, 10f - 3f * sway, 0f, -4f);
		model.head.xRot += 5f * TO_RAD * f;
	}

	private static void blend(net.minecraft.client.model.geom.ModelPart part, float amount, float x, float y, float z) {
		part.xRot += (x * TO_RAD - part.xRot) * amount;
		part.yRot += (y * TO_RAD - part.yRot) * amount;
		part.zRot += (z * TO_RAD - part.zRot) * amount;
	}
}
