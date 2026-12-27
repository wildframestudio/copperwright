package dev.copperworks.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.PhantomSword;
import dev.copperworks.net.KnightEffectPayload;
import dev.copperworks.net.KnightPowerPayload;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Los siete poderes del Caballero, para quien lleva su armadura completa y su espada. Cada uno solo gasta su recarga. */
public final class KnightPowers {
	public enum Power {
		SLASH(120), LUNGE(160), SLAM(240), ELECTRIC(400), WHIRL(360), PHANTOM(500), GUARD(200);

		/** Recarga con la armadura sin óxido, en ticks. */
		public final int cooldown;

		Power(int cooldown) {
			this.cooldown = cooldown;
		}

		/** El grupo de enfriamiento del juego: así el cliente lo sabe sin más paquetes. */
		public Identifier group() {
			return CopperWorks.id("knight_power_" + ordinal());
		}
	}

	/** Un poder que sigue en marcha. */
	private static final class Active {
		final Power power;
		final UUID player;
		final ServerLevel level;
		final Set<UUID> hit = new HashSet<>();
		Vec3 at;
		int age;
		/** Para el espadazo: cuándo tocó el suelo. */
		int landed = -1;

		Active(Power power, ServerPlayer player) {
			this.power = power;
			this.player = player.getUUID();
			level = player.level();
			at = player.position();
		}
	}

	private static final List<Active> ACTIVE = new ArrayList<>();

	private KnightPowers() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(KnightPowerPayload.TYPE, KnightPowerPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KnightPowerPayload.TYPE, (payload, context) -> {
			if (payload.power() >= 0 && payload.power() < Power.values().length) {
				use(context.player(), Power.values()[payload.power()]);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(KnightPowers::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer player && block(player, source)));
	}

	public static boolean cooling(Player player, Power power) {
		return player.getCooldowns().isOnCooldown(probe(power));
	}

	/** Un objeto de mentira del grupo de ese poder, para preguntar por su recarga. */
	public static ItemStack probe(Power power) {
		ItemStack probe = new ItemStack(ModItems.KNIGHT_SWORD);
		probe.set(DataComponents.USE_COOLDOWN, new UseCooldown(1f, Optional.of(power.group())));
		return probe;
	}

	public static boolean use(ServerPlayer player, Power power) {
		if (!player.isAlive() || player.isSpectator() || !KnightArmorItem.wearing(player)) {
			return false;
		}
		ItemStack sword = player.getMainHandItem();
		if (!(sword.getItem() instanceof KnightSwordItem)) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.power.sword"));
			return false;
		}
		if (cooling(player, power)) {
			return false;
		}
		ServerLevel level = player.level();
		int color = color(player);
		boolean done = switch (power) {
			case SLASH -> slash(level, player, color);
			case LUNGE -> lunge(level, player, color);
			case SLAM -> slam(level, player, color);
			case ELECTRIC -> electric(level, player, color);
			case WHIRL -> whirl(level, player, color);
			case PHANTOM -> phantom(level, player, color);
			case GUARD -> guard(level, player, color);
		};
		if (done) {
			// Oxidada recarga hasta un 30 % más despacio.
			player.getCooldowns().addCooldown(power.group(), Math.round(power.cooldown * (1f + 0.1f * KnightArmorItem.rust(player))));
		}
		return done;
	}

	private static int color(ServerPlayer player) {
		return KnightArmorItem.rust(player) >= 2 ? KnightEffectPayload.GREEN : KnightEffectPayload.BLUE;
	}

	private static Vec3 flat(Player player) {
		return Vec3.directionFromRotation(0f, player.getYRot());
	}

	private static List<LivingEntity> around(ServerLevel level, ServerPlayer player, Vec3 at, double radius, double height) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, height, radius),
				e -> KnightSwordItem.target(player, e));
	}

	private static boolean strike(ServerLevel level, ServerPlayer player, LivingEntity target, float damage, double push, int color) {
		if (!target.hurtServer(level, level.damageSources().playerAttack(player), damage)) {
			return false;
		}
		if (push > 0) {
			target.knockback(push, player.getX() - target.getX(), player.getZ() - target.getZ());
			target.hurtMarked = true;
		}
		KnightSwordItem.strikeMark(level, color, target, 1.4f);
		return true;
	}

	/** Un barrido enorme por delante. */
	private static boolean slash(ServerLevel level, ServerPlayer player, int color) {
		Vec3 forward = flat(player);
		Vec3 at = player.position().add(forward.scale(2)).add(0, 1.1, 0);
		for (float tilt : new float[] { 8f, -6f, 0f }) {
			KnightSwordItem.effect(level, color, KnightEffectPayload.SLASH, at.add(0, tilt / 30.0, 0), player.getYRot(), tilt, 1.3f);
		}
		KnightSwordItem.effect(level, color, KnightEffectPayload.SHOCKWAVE, player.position(), 0f, 8f);
		KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, player.position(), 0f, 0.9f);
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_SLASH, SoundSource.PLAYERS, 2f, 0.85f);
		for (LivingEntity target : around(level, player, player.position(), 5.5, 2.5)) {
			Vec3 to = target.position().subtract(player.position()).multiply(1, 0, 1);
			if (to.length() < 1.5 || to.normalize().dot(forward) > 0.1) {
				strike(level, player, target, 14f, 1.2, color);
			}
		}
		player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		return true;
	}

	/** Una carga larga con la espada por delante. */
	private static boolean lunge(ServerLevel level, ServerPlayer player, int color) {
		Vec3 forward = flat(player);
		player.setDeltaMovement(forward.x * 2.8, 0.3, forward.z * 2.8);
		player.hurtMarked = true;
		KnightSwordItem.effect(level, color, KnightEffectPayload.SHOCKWAVE, player.position(), 0f, 6f);
		KnightSwordItem.effect(level, color, KnightEffectPayload.BURST, player.position().add(0, 1, 0), 0f, 1f);
		KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, player.position(), 0f, 1f);
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_LUNGE, SoundSource.PLAYERS, 2f, 1f);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1f, 0.9f);
		ACTIVE.add(new Active(Power.LUNGE, player));
		return true;
	}

	/** Clava la espada: desde el aire cae a plomo, y del golpe sale una onda que se abre. */
	private static boolean slam(ServerLevel level, ServerPlayer player, int color) {
		if (!player.onGround()) {
			player.setDeltaMovement(player.getDeltaMovement().x * 0.3, -1.6, player.getDeltaMovement().z * 0.3);
			player.hurtMarked = true;
		}
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_CHARGE, SoundSource.PLAYERS, 1.2f, 1.6f);
		ACTIVE.add(new Active(Power.SLAM, player));
		return true;
	}

	/** Alza la espada, le cae un rayo y de ella salen descargas a los enemigos cercanos. */
	private static boolean electric(ServerLevel level, ServerPlayer player, int color) {
		if (around(level, player, player.position(), 18, 8).isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.power.no_target"));
			return false;
		}
		bolt(level, player.position());
		KnightSwordItem.effect(level, color, KnightEffectPayload.STRIKE, player.position().add(0, 2.6, 0), 0f, 1.6f);
		KnightSwordItem.effect(level, color, KnightEffectPayload.SHOCKWAVE, player.position(), 0f, 8f);
		KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, player.position(), 0f, 1.2f);
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_THUNDER, SoundSource.PLAYERS, 3f, 0.9f);
		ACTIVE.add(new Active(Power.ELECTRIC, player));
		return true;
	}

	private static boolean whirl(ServerLevel level, ServerPlayer player, int color) {
		KnightSwordItem.effect(level, color, KnightEffectPayload.VORTEX, player.position(), 0f, 4f);
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_CHARGE, SoundSource.PLAYERS, 2f, 1.3f);
		ACTIVE.add(new Active(Power.WHIRL, player));
		return true;
	}

	private static boolean phantom(ServerLevel level, ServerPlayer player, int color) {
		if (around(level, player, player.position(), 24, 10).isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.power.no_target"));
			return false;
		}
		level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_SUMMON, SoundSource.PLAYERS, 2f, 1.2f);
		KnightSwordItem.effect(level, color, KnightEffectPayload.NOVA, player.position(), 0f, 4f);
		ACTIVE.add(new Active(Power.PHANTOM, player));
		return true;
	}

	/** Se cubre un momento: un golpe de frente no le hace nada y se lo devuelve. */
	private static boolean guard(ServerLevel level, ServerPlayer player, int color) {
		KnightSwordItem.effect(level, color, KnightEffectPayload.NOVA, player.position(), 0f, 2.2f);
		level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.5f, 0.7f);
		level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.8f);
		ACTIVE.add(new Active(Power.GUARD, player));
		return true;
	}

	/** Si está cubierto y el golpe viene de frente, lo para y lo devuelve. */
	private static boolean block(ServerPlayer player, DamageSource source) {
		Vec3 from = source.getSourcePosition();
		if (from == null) {
			return false;
		}
		for (Active active : ACTIVE) {
			if (active.power != Power.GUARD || !active.player.equals(player.getUUID())) {
				continue;
			}
			Vec3 to = from.subtract(player.position()).multiply(1, 0, 1);
			if (to.lengthSqr() > 0.01 && to.normalize().dot(flat(player)) < 0.2) {
				return false;
			}
			ServerLevel level = player.level();
			// Cada atacante se lleva el golpe de vuelta una sola vez por guardia.
			if (source.getEntity() instanceof LivingEntity attacker && attacker != player && KnightSwordItem.target(player, attacker)
					&& active.hit.add(attacker.getUUID())) {
				int color = color(player);
				strike(level, player, attacker, 18f, 1.8, color);
				KnightSwordItem.span(level, color, KnightEffectPayload.ARC, player.position().add(0, 1.2, 0), attacker.position().add(0, 1, 0));
				KnightSwordItem.effect(level, color, KnightEffectPayload.SHOCKWAVE, player.position(), 0f, 5f);
				KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, player.position(), 0f, 0.8f);
			}
			level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.2f, 1.2f);
			return true;
		}
		return false;
	}

	private static void tick(MinecraftServer server) {
		for (Active active : new ArrayList<>(ACTIVE)) {
			ServerPlayer player = server.getPlayerList().getPlayer(active.player);
			if (player == null || !player.isAlive() || player.level() != active.level || !step(active, player)) {
				ACTIVE.remove(active);
			}
			if (player != null) {
				active.at = player.position();
			}
		}
	}

	/** Un tick de un poder en marcha; false cuando termina. */
	private static boolean step(Active active, ServerPlayer player) {
		ServerLevel level = active.level;
		int age = ++active.age;
		int color = color(player);
		Vec3 now = player.position();
		switch (active.power) {
			case LUNGE -> {
				Vec3 moved = now.subtract(active.at);
				if (moved.lengthSqr() > 0.01 && moved.lengthSqr() < 36) {
					KnightSwordItem.span(level, color, KnightEffectPayload.STREAK, active.at.add(0, 1, 0), now.add(0, 1, 0));
				}
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, now.x, now.y + 1, now.z, 10, 0.3, 0.5, 0.3, 0.3);
				for (LivingEntity target : around(level, player, now, 1.8, 1.5)) {
					if (active.hit.add(target.getUUID())) {
						strike(level, player, target, 18f, 1.4, color);
					}
				}
				player.fallDistance = 0;
				if (age < 12) {
					return true;
				}
				KnightSwordItem.effect(level, color, KnightEffectPayload.SHOCKWAVE, now, 0f, 7f);
				KnightSwordItem.effect(level, color, KnightEffectPayload.CRACK, now, player.getYRot(), 3f);
				KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, now, 0f, 1f);
				level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_SLASH, SoundSource.PLAYERS, 1.5f, 0.8f);
				return false;
			}
			case SLAM -> {
				player.fallDistance = 0;
				if (active.landed < 0) {
					if (!player.onGround() && age < 60) {
						return true;
					}
					active.landed = age;
					KnightSwordItem.effect(level, color, KnightEffectPayload.CRACK, now, player.getYRot(), 6f);
					KnightSwordItem.effect(level, color, KnightEffectPayload.SHOCKWAVE, now, 0f, 20f);
					KnightSwordItem.effect(level, color, KnightEffectPayload.PILLAR, now, 0f, 0.8f);
					KnightSwordItem.effect(level, color, KnightEffectPayload.BURST, now.add(0, 0.4, 0), 0f, 2f);
					KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, now, 0f, 2.2f);
					level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_SLAM, SoundSource.PLAYERS, 3f, 0.9f);
					level.sendParticles(ParticleTypes.EXPLOSION, now.x, now.y + 0.5, now.z, 3, 0.8, 0.2, 0.8, 0);
					active.at = now;
				}
				double radius = 1.5 + (age - active.landed) * 0.8;
				for (LivingEntity target : around(level, player, now, radius + 1.2, 2.5)) {
					double d = Math.hypot(target.getX() - now.x, target.getZ() - now.z);
					if (d <= radius + 0.6 && active.hit.add(target.getUUID()) && strike(level, player, target, 16f, 0.6, color)) {
						target.setDeltaMovement(target.getDeltaMovement().add(0, 0.8, 0));
						target.hurtMarked = true;
					}
				}
				return age - active.landed < 12;
			}
			case ELECTRIC -> {
				if (age % 5 != 0) {
					return true;
				}
				LivingEntity target = around(level, player, now, 18, 8).stream().filter(e -> !active.hit.contains(e.getUUID()))
						.min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
				if (target == null) {
					return false;
				}
				active.hit.add(target.getUUID());
				Vec3 spot = target.position();
				KnightSwordItem.span(level, color, KnightEffectPayload.ARC, now.add(0, 2.4, 0), spot.add(0, target.getBbHeight() * 0.6, 0));
				bolt(level, spot);
				KnightSwordItem.effect(level, color, KnightEffectPayload.STRIKE, spot, 0f, 1.4f);
				KnightSwordItem.effect(level, color, KnightEffectPayload.CRACK, spot, level.getRandom().nextFloat() * 360f, 2f);
				KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, spot, 0f, 0.8f);
				level.playSound(null, spot.x, spot.y, spot.z, ModSounds.KNIGHT_THUNDER, SoundSource.PLAYERS, 2f, 1.2f);
				strike(level, player, target, 14f, 0, color);
				return age < 30;
			}
			case WHIRL -> {
				player.fallDistance = 0;
				if (age % 3 == 0) {
					float yaw = player.getYRot() + age * 50f;
					Vec3 side = Vec3.directionFromRotation(0f, yaw);
					KnightSwordItem.effect(level, color, KnightEffectPayload.SLASH, now.add(side.scale(2.2)).add(0, 1.0, 0), yaw, 0f, 0.9f);
				}
				if (age % 8 == 1) {
					level.playSound(null, player.blockPosition(), ModSounds.KNIGHT_SLASH, SoundSource.PLAYERS, 1.2f, 1.15f);
					KnightSwordItem.effect(level, color, KnightEffectPayload.SHAKE, now, 0f, 0.4f);
				}
				for (LivingEntity target : around(level, player, now, 10, 3)) {
					Vec3 to = now.subtract(target.position()).multiply(1, 0, 1);
					double d = to.length();
					if (d <= 5) {
						if (age % 8 == 1) {
							strike(level, player, target, 7f, 0.3, color);
						}
					} else if (d <= 10) {
						target.setDeltaMovement(target.getDeltaMovement().add(to.x / d * 0.08, 0, to.z / d * 0.08));
						target.hurtMarked = true;
					}
				}
				return age < 60;
			}
			case PHANTOM -> {
				if (age % 4 != 1) {
					return true;
				}
				List<LivingEntity> near = around(level, player, now, 24, 10);
				near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
				if (near.isEmpty()) {
					return false;
				}
				LivingEntity target = near.get(age / 4 % near.size());
				PhantomSword sword = ModEntities.PHANTOM_SWORD.create(level, EntitySpawnReason.TRIGGERED);
				if (sword != null) {
					sword.snapTo(target.getX(), target.getY() + 7, target.getZ());
					sword.hunt(player, target);
					level.addFreshEntity(sword);
					KnightSwordItem.effect(level, color, KnightEffectPayload.BURST, sword.position().add(0, 0.5, 0), 0f, 0.6f);
					KnightSwordItem.effect(level, color, KnightEffectPayload.WARNING, target.position(), 0f, 12f);
				}
				return age < 36;
			}
			case GUARD -> {
				if (age % 6 == 0) {
					Vec3 front = now.add(flat(player).scale(1.1));
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y + 1.1, front.z, 10, 0.25, 0.5, 0.25, 0.05);
				}
				return age < 30;
			}
			default -> {
				return false;
			}
		}
	}

	/** Un rayo que solo se ve y suena. */
	private static void bolt(ServerLevel level, Vec3 at) {
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(at.x, at.y, at.z);
			bolt.setVisualOnly(true);
			level.addFreshEntity(bolt);
		}
	}
}
