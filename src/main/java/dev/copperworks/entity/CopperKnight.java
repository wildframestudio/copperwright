package dev.copperworks.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.copperworks.CopperWorks;
import dev.copperworks.arena.KnightArena;
import dev.copperworks.net.KnightEffectPayload;
import dev.copperworks.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.state.BlockState;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.registry.ModItems;
import dev.copperworks.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * El Caballero de Cobre, el jefe de la sala del trono. Espera sentado, se levanta mientras el jugador se acerca, alza
 * la espada y pelea en tres fases: brillante, oxidado y sobrecargado.
 */
public class CopperKnight extends Monster {
	/** Lo que está haciendo: cuánto dura y en qué momento pega, en ticks de su animación. */
	public enum Action {
		SEATED(0, 0), RISING(0, 0), INTRO(40, 24), WALK(0, 0),
		/** Barrido de espada delante de él. */
		SLASH(24, 12),
		/** Toma impulso y carga en línea recta, corrigiendo hasta el último momento. */
		LUNGE(36, 14),
		/** Clava la espada: onda por el suelo que se salta. */
		SLAM(34, 18),
		/** Alza la espada, le cae un rayo y lanza descargas. */
		ELECTRIC(64, 16),
		/** Gira con la espada extendida, atrae al jugador y lo persigue. */
		WHIRL(64, 12),
		/** Espadas fantasma que caen desde el aire. */
		PHANTOM(56, 14),
		/** Se cubre con la espada: de frente no se le hace daño. */
		BLOCK(26, 0),
		/** El golpe que devuelve al bloquear. */
		COUNTER(18, 8),
		/** Cambio a la fase oxidada. */
		OXIDIZE(50, 25),
		/** El revés que encadena tras el tajo. */
		BACKSLASH(16, 6),
		/** Salta encima del jugador y cae con la espada. */
		LEAP(24, 12),
		/** Desaparece en un destello y reaparece a la espalda. */
		FLASH(10, 5),
		/** Antes de la última fase hinca la rodilla y al levantarse estalla: son los segundos para curarse. */
		KNEEL(80, 72);

		public final int length, impact;

		Action(int length, int impact) {
			this.length = length;
			this.impact = impact;
		}
	}

	/** En qué tick de la presentación aparece la espada en su mano. */
	public static final int SUMMON_TICK = 12;
	/** Ticks que dura la muerte: cae de rodillas, se desmonta y deja la espada. */
	public static final int DEATH_TICKS = 100;
	/** Hasta cuántas victorias de su rival le hacen más fuerte. */
	public static final int MAX_VETERANCY = 5;
	private static final double HEALTH = 440;
	/** A esta distancia empieza a levantarse y a esta ya está en pie. */
	private static final double RISE_FROM = 22, RISE_TO = 11;
	private static final int SCRAPE_TICKS = 200;
	/** En la última fase aguanta algo más. */
	private static final AttributeModifier FINAL_HEALTH = new AttributeModifier(CopperWorks.id("knight_final_health"), 0.15,
			AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	private static final AttributeModifier OXIDE_ARMOR = new AttributeModifier(CopperWorks.id("knight_oxide_armor"), 5.0,
			AttributeModifier.Operation.ADD_VALUE);
	/** Sus golpes hacen daño en cualquier dificultad, también en pacífico. */
	public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, CopperWorks.id("knight_blade"));

	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> RISE = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> SCRAPED = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.BOOLEAN);
	/** A qué velocidad hace lo que está haciendo, y si va corriendo. */
	private static final EntityDataAccessor<Float> TEMPO = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.BOOLEAN);
	/** Cambia cada vez que empieza algo, aunque sea lo mismo de antes. */
	private static final EntityDataAccessor<Integer> STARTS = SynchedEntityData.defineId(CopperKnight.class, EntityDataSerializers.INT);

	private int actionTicks;
	/** Por dónde va la animación (ticks a velocidad normal) y por dónde iba en el tick anterior. */
	private float progress, progressBefore = -1f;
	private int cooldown = 20;
	/** Golpes que aún va a encadenar. */
	private int combo;
	private Action last = Action.WALK;
	private int scrapedTicks;
	/** Las veces que ya le ha vencido el jugador al que se enfrenta. */
	private int veterancy;
	/** Ticks que le quedan acordándose de que le han pegado: entonces se cubre. */
	private int threatened;
	/** Donde se sienta y hacia dónde mira desde el trono. */
	private Vec3 throne;
	/** El último sitio en el que estuvo de pie sin meterse en nada. */
	private Vec3 lastGood;
	private float throneYaw;
	private Vec3 lungeDirection = Vec3.ZERO;
	private Vec3 leapFrom = Vec3.ZERO, leapTo = Vec3.ZERO;
	private final List<Player> alreadyHit = new ArrayList<>();
	/** Donde va a caer la siguiente descarga, y cuántas ha marcado y soltado ya. */
	private Vec3 strike;
	private int strikes, struck;
	/** Cómo se mueve el jugador, para adelantarse. */
	private Vec3 targetWas, targetSpeed = Vec3.ZERO;

	// Solo en el cliente, para dibujarlo.
	private int actionStart;
	private Action shown = Action.SEATED, before = Action.SEATED;
	private float beforeTicks;
	private float shownTempo = 1f;
	/** En el cliente: lo levantado que se dibuja, para que no vaya a saltos. */
	private float shownRise = -1f, shownRiseBefore;
	/** Por dónde ha pasado en los últimos ticks, para las estelas. */
	private final Vec3[] trail = new Vec3[10];

	public CopperKnight(EntityType<? extends CopperKnight> type, Level level) {
		super(type, level);
		xpReward = 300;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, 5.0)
				.add(Attributes.ARMOR_TOUGHNESS, 3.0).add(Attributes.ATTACK_DAMAGE, 8.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, Action.SEATED.ordinal());
		builder.define(PHASE, 0);
		builder.define(RISE, 0f);
		builder.define(SCRAPED, false);
		builder.define(TEMPO, 1f);
		builder.define(RUNNING, false);
		builder.define(STARTS, 0);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (STARTS.equals(key) && level() != null && level().isClientSide()) {
			before = shown;
			beforeTicks = (tickCount - actionStart) * shownTempo;
			shown = action();
			shownTempo = entityData.get(TEMPO);
			actionStart = tickCount;
		}
	}

	@Override
	protected void registerGoals() {
		// Todo lo que hace va en customServerAiStep.
	}

	public Action action() {
		return Action.values()[Math.floorMod(entityData.get(ACTION), Action.values().length)];
	}

	/** 0 brillante, 1 oxidado, 2 sobrecarga. */
	public int phase() {
		return entityData.get(PHASE);
	}

	/** Cuánto se ha levantado del trono, de 0 a 1. */
	public float rise() {
		return entityData.get(RISE);
	}

	public boolean isScraped() {
		return entityData.get(SCRAPED);
	}

	public boolean isRunning() {
		return entityData.get(RUNNING);
	}

	/** Por dónde va la animación de lo que hace, en ticks a velocidad normal (en el cliente). */
	public float actionAge(float partialTick) {
		return (tickCount - actionStart + partialTick) * shownTempo;
	}

	/** Lo que hacía antes (en el cliente) y por dónde iba al dejarlo. */
	public Action actionBefore() {
		return before;
	}

	public float actionBeforeTicks() {
		return beforeTicks;
	}

	/** Cuánto lleva desde que empezó lo de ahora, en ticks reales (en el cliente). */
	public float actionReal(float partialTick) {
		return tickCount - actionStart + partialTick;
	}

	/** Dónde estaba hace tantos ticks (en el cliente), o null. */
	public Vec3 trail(int ticksAgo) {
		return ticksAgo < trail.length ? trail[Math.floorMod(tickCount - ticksAgo, trail.length)] : null;
	}

	/** Cuánto se ha levantado, suavizado para dibujarlo (en el cliente). */
	public float shownRise(float partialTick) {
		return shownRise < 0f ? rise() : shownRiseBefore + (shownRise - shownRiseBefore) * partialTick;
	}

	public void sitAt(Vec3 where, float yaw) {
		throne = where;
		throneYaw = yaw;
		snapTo(where.x, where.y, where.z, yaw, 0f);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	/** Cada victoria del rival le da un 15 % más de vida, un 8 % más de daño y algo más de prisa. */
	public void setVeterancy(int wins) {
		veterancy = Math.clamp(wins, 0, MAX_VETERANCY);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * (1 + 0.15 * veterancy));
		setHealth(getMaxHealth());
	}

	public int veterancy() {
		return veterancy;
	}

	/** Lo que de verdad quita un golpe suyo. */
	float power(float damage) {
		return damage * 1.12f * (1 + 0.08f * veterancy);
	}

	/** La primera fase va a un ritmo que se puede leer; las siguientes aprietan. */
	private float tempo(Action action) {
		return switch (action) {
			case SEATED, RISING, INTRO, WALK, OXIDIZE, KNEEL -> 1f;
			case LEAP -> (phase() == 0 ? 0.75f : phase() == 1 ? 0.85f : 0.95f) * (1 + 0.03f * veterancy);
			default -> (phase() == 0 ? 0.95f : phase() == 1 ? 1.05f : 1.2f) * (1 + 0.03f * veterancy);
		};
	}

	private void start(Action action) {
		entityData.set(ACTION, action.ordinal());
		entityData.set(TEMPO, tempo(action));
		entityData.set(STARTS, entityData.get(STARTS) + 1);
		if (action != Action.WALK) {
			setRunning(false);
		}
		actionTicks = 0;
		progress = 0f;
		progressBefore = -1f;
		strike = null;
		strikes = 0;
		struck = 0;
		alreadyHit.clear();
		getNavigation().stop();
		getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
		setZza(0f);
		setSpeed(0f);
	}

	private void setRunning(boolean running) {
		entityData.set(RUNNING, running);
	}

	/** En este tick la animación pasa por ese momento. */
	private boolean reached(float at) {
		return progressBefore < at && progress >= at;
	}

	// --- Pensar ---

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (throne == null) {
			sitAt(position(), getYRot());
		}
		if (scrapedTicks > 0 && --scrapedTicks == 0) {
			setScraped(false);
		}
		if (threatened > 0) {
			threatened--;
		}
		Player target = closestPlayer(level);
		if (target != null) {
			Vec3 now = target.position();
			targetSpeed = targetWas == null || targetWas.distanceToSqr(now) > 4 ? Vec3.ZERO
					: targetSpeed.scale(0.5).add(now.subtract(targetWas).scale(0.5));
			targetWas = now;
		}
		Action action = action();
		progressBefore = actionTicks == 0 ? -1f : progress;
		progress = actionTicks * entityData.get(TEMPO);
		actionTicks++;
		switch (action) {
			case SEATED, RISING -> rising(level, target);
			case INTRO -> intro(level);
			case WALK -> walk(level, target);
			case SLASH -> slash(level, target);
			case BACKSLASH -> backslash(level, target);
			case LEAP -> leap(level, target);
			case FLASH -> flash(level, target);
			case LUNGE -> lunge(level, target);
			case SLAM -> slam(level, target);
			case ELECTRIC -> electric(level, target);
			case WHIRL -> whirl(level, target);
			case PHANTOM -> phantom(level, target);
			case BLOCK -> turnToward(target, 30f);
			case COUNTER -> counter(level, target);
			case OXIDIZE -> transform(level, action);
			case KNEEL -> kneel(level);
		}
		if (tickCount % 5 == 0) {
			keepInside(level);
		}
		if (action() == action && action.length > 0 && !chain(level, target, action) && progress >= action.length - 1) {
			// Entre tanda y tanda se toma un respiro: es el momento de pegarle.
			cooldown = action == Action.KNEEL ? 0 : action == Action.OXIDIZE ? 20 : phase() == 0 ? 34 : phase() == 1 ? 25 : 18;
			if (action == Action.BLOCK) {
				cooldown = 6;
			}
			cooldown = Math.round(cooldown * (1 - 0.06f * veterancy));
			start(Action.WALK);
		}
	}

	/** Encadena el siguiente golpe de la tanda sin esperar a que el anterior termine de recogerse. */
	private boolean chain(ServerLevel level, Player target, Action action) {
		if (target == null) {
			return false;
		}
		if (action == Action.INTRO) {
			return false;
		}
		float cancel = switch (action) {
			case SLASH, BACKSLASH, COUNTER -> action.impact + 4;
			case LEAP -> action.impact + 6;
			case LUNGE -> action.impact + 12;
			case FLASH -> action.length - 1;
			default -> Float.MAX_VALUE;
		};
		if (!reached(cancel)) {
			return false;
		}
		double distance = flatDistance(target);
		Action next;
		if (action == Action.FLASH) {
			next = Action.SLASH;
		} else if (combo <= 0 || distance > 14) {
			return false;
		} else if (distance > 5.5) {
			next = random.nextBoolean() ? Action.LEAP : Action.LUNGE;
		} else {
			next = switch (action) {
				case SLASH -> Action.BACKSLASH;
				case BACKSLASH -> random.nextBoolean() ? Action.LEAP : phase() > 0 ? Action.SLAM : Action.SLASH;
				case LEAP, LUNGE -> random.nextBoolean() ? Action.SLASH : Action.BACKSLASH;
				default -> Action.SLASH;
			};
		}
		combo--;
		last = next;
		face(target);
		start(next);
		return true;
	}

	private Player closestPlayer(ServerLevel level) {
		Player best = null;
		double bestDistance = 48 * 48;
		for (ServerPlayer player : level.players()) {
			double d = player.distanceToSqr(this);
			if (player.isAlive() && !player.isSpectator() && !player.isCreative() && d < bestDistance) {
				best = player;
				bestDistance = d;
			}
		}
		return best;
	}

	private double flatDistance(Entity other) {
		return Math.hypot(other.getX() - getX(), other.getZ() - getZ());
	}

	/** Sentado: cuanto más cerca está el jugador, más se levanta. Lo que se ha levantado no lo vuelve a bajar. */
	private void rising(ServerLevel level, Player target) {
		setDeltaMovement(Vec3.ZERO);
		setYRot(throneYaw);
		yBodyRot = throneYaw;
		if (target == null) {
			return;
		}
		getLookControl().setLookAt(target, 10f, 30f);
		float wanted = (float) Math.clamp((RISE_FROM - Math.sqrt(target.distanceToSqr(this))) / (RISE_FROM - RISE_TO), 0, 1);
		float rise = rise();
		if (wanted <= rise) {
			return;
		}
		if (action() == Action.SEATED) {
			start(Action.RISING);
			sound(level, ModSounds.KNIGHT_STEP, 2f, 0.5f);
		}
		// Se incorpora despacio aunque el jugador corra.
		rise = Math.min(wanted, rise + 0.015f);
		entityData.set(RISE, rise);
		if (rise >= 1f) {
			start(Action.INTRO);
		}
	}

	private void intro(ServerLevel level) {
		// En el trono no la tiene: la invoca en la mano al ponerse de pie.
		if (reached(SUMMON_TICK)) {
			Vec3 hand = position().add(forward().yRot((float) Math.toRadians(-70)).scale(1.3)).add(0, 1.6, 0);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hand.x, hand.y, hand.z, 40, 0.15, 0.7, 0.15, 0.06);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, 30, 0.2, 0.8, 0.2, 0.4);
			effect(level, KnightEffectPayload.BURST, hand, 0f, 1.2f);
			sound(level, ModSounds.KNIGHT_SUMMON, 3f, 1f);
		}
		if (reached(Action.INTRO.impact)) {
			sound(level, ModSounds.KNIGHT_ROAR, 4f, 1f);
			effect(level, KnightEffectPayload.SHOCKWAVE, position(), 0f, 9f);
			effect(level, KnightEffectPayload.PILLAR, position(), 0f, 0.8f);
			effect(level, KnightEffectPayload.SHAKE, position(), 0f, 1f);
			ring(level, ParticleTypes.ELECTRIC_SPARK, 2.0, 40, 0.2);
			combo = 0;
			cooldown = 24;
		}
	}

	private void walk(ServerLevel level, Player target) {
		if (target == null) {
			getNavigation().stop();
			setRunning(false);
			return;
		}
		double distance = flatDistance(target);
		boolean running = distance > (isRunning() ? 4.0 : 6.5);
		setRunning(running);
		double speed = running ? phase() == 0 ? 1.6 : phase() == 1 ? 1.8 : 2.05 : phase() == 2 ? 1.25 : 1.05;
		getLookControl().setLookAt(target, 30f, 30f);
		if (distance < 2.3) {
			// No se mete encima: un paso atrás para tener sitio para la espada.
			getNavigation().stop();
			turnToward(target, 25f);
			Vec3 back = forward().scale(-0.18);
			setDeltaMovement(back.x, getDeltaMovement().y, back.z);
		} else if (distance > 3.4) {
			// Si le ve, va derecho a por él; solo busca camino cuando hay algo en medio (así no da vueltas en los escalones).
			if (hasLineOfSight(target) && Math.abs(target.getY() - getY()) < 4) {
				getNavigation().stop();
				getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);
				turnToward(target, 25f);
			} else {
				getNavigation().moveTo(target, speed);
			}
		} else {
			getNavigation().stop();
			turnToward(target, 25f);
		}
		if (--cooldown > 0) {
			return;
		}
		Action next = choose(target, distance);
		if (next != null) {
			last = next;
			combo = phase() == 0 ? random.nextInt(3) == 0 ? 1 : 0 : phase() == 1 ? random.nextInt(2) : 1 + random.nextInt(2);
			face(target);
			start(next);
		} else {
			cooldown = 4;
		}
	}

	/** El siguiente ataque según la fase y la distancia, sin repetir el último. */
	private Action choose(Player target, double distance) {
		List<Action> options = new ArrayList<>();
		if (target.getY() - getY() > 2.5) {
			// Subido a algo no se libra.
			options.add(phase() == 0 ? Action.LEAP : Action.PHANTOM);
			options.add(phase() == 0 ? Action.LEAP : Action.ELECTRIC);
			return options.get(random.nextInt(options.size()));
		}
		if (distance <= 5) {
			add(options, Action.SLASH, 5);
			if (threatened > 0) {
				add(options, Action.BLOCK, 1);
			}
			if (phase() >= 1) {
				add(options, Action.SLAM, 2);
				add(options, Action.WHIRL, 1);
				add(options, Action.FLASH, 1);
			}
		} else if (distance <= 13) {
			add(options, Action.LUNGE, 3);
			add(options, Action.LEAP, 3);
			if (phase() >= 1) {
				add(options, Action.FLASH, 2);
				add(options, Action.ELECTRIC, 1);
			}
			if (phase() >= 2) {
				add(options, Action.PHANTOM, 1);
				add(options, Action.WHIRL, 1);
			}
		} else {
			// Lejos sigue corriendo un poco antes de saltar encima.
			if (random.nextInt(3) > 0) {
				return null;
			}
			add(options, Action.LUNGE, 2);
			add(options, Action.LEAP, 1);
			add(options, Action.FLASH, 2);
			if (phase() >= 1) {
				add(options, Action.PHANTOM, 2);
				add(options, Action.ELECTRIC, 2);
			}
		}
		options.removeIf(a -> a == last && a != Action.SLASH);
		return options.isEmpty() ? null : options.get(random.nextInt(options.size()));
	}

	private static void add(List<Action> options, Action action, int weight) {
		for (int i = 0; i < weight; i++) {
			options.add(action);
		}
	}

	private float yawTo(Vec3 where) {
		return (float) Math.toDegrees(Math.atan2(where.z - getZ(), where.x - getX())) - 90f;
	}

	private void face(Player target) {
		if (target != null) {
			turn(yawTo(target.position()));
		}
	}

	private void turnToward(Player target, float degrees) {
		if (target != null) {
			turn(Mth.approachDegrees(getYRot(), yawTo(target.position()), degrees));
		}
	}

	private void turn(float yaw) {
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	private Vec3 forward() {
		return Vec3.directionFromRotation(0f, yBodyRot);
	}

	private DamageSource blade() {
		return damageSources().source(DAMAGE, this);
	}

	/** Golpea a los jugadores que tenga delante, dentro de ese arco; a cada uno una vez por golpe. */
	private void sweep(ServerLevel level, double reach, double arc, float damage, double push) {
		Vec3 forward = forward();
		for (ServerPlayer player : level.players()) {
			Vec3 to = new Vec3(player.getX() - getX(), 0, player.getZ() - getZ());
			if (!alreadyHit.contains(player) && to.length() <= reach && player.getY() - getY() < 4 && player.getY() - getY() > -3
					&& (to.length() < 1.6 || to.normalize().dot(forward) >= Math.cos(Math.toRadians(arc / 2)))
					&& hit(level, player, damage, push)) {
				alreadyHit.add(player);
			}
		}
	}

	private boolean hit(ServerLevel level, Player player, float damage, double push) {
		if (!player.isAlive() || player.isCreative() || player.isSpectator() || !player.hurtServer(level, blade(), power(damage))) {
			return false;
		}
		player.knockback(push, getX() - player.getX(), getZ() - player.getZ());
		player.hurtMarked = true;
		Vec3 at = player.position().add(0, player.getBbHeight() * 0.6, 0);
		effect(level, KnightEffectPayload.HIT, at, 0f, damage > 11f ? 1.5f : 1f);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.25, 0.3, 0.25, 0.5);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.2, 0.3, 0.2, 0.6);
		level.playSound(null, at.x, at.y, at.z, ModSounds.KNIGHT_IMPACT, SoundSource.HOSTILE, 1.6f, 0.9f + random.nextFloat() * 0.2f);
		return true;
	}

	/** El escudo no aguanta sus golpes fuertes: queda inutilizado un momento. */
	private void breakGuard(Player player) {
		ItemStack used = player.getUseItem();
		if (player.isBlocking() && !used.isEmpty()) {
			player.getCooldowns().addCooldown(used, 40);
			player.stopUsingItem();
			level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1f, 1f);
		}
	}

	/** Un golpe de espada: gira hacia el jugador mientras lo prepara, da un paso y barre. */
	private void swing(ServerLevel level, Player target, Action action, float tilt, float damage, double push) {
		int impact = action.impact;
		if (progress < impact - 2) {
			turnToward(target, 22f);
		}
		if (reached(Math.max(0, impact - 6))) {
			sound(level, ModSounds.KNIGHT_SLASH, 2.5f, 0.9f + random.nextFloat() * 0.2f);
		}
		if (progress >= impact - 5 && progress < impact && target != null && flatDistance(target) > 3.4) {
			Vec3 step = forward().scale(phase() == 2 ? 0.75 : 0.55);
			setDeltaMovement(step.x, getDeltaMovement().y, step.z);
		}
		if (reached(impact)) {
			effect(level, KnightEffectPayload.SLASH, position().add(forward().scale(1.8)).add(0, 1.7, 0), yBodyRot, tilt);
			effect(level, KnightEffectPayload.SHAKE, position(), 0f, 0.35f);
		}
		if (progress >= impact && progress < impact + 3) {
			sweep(level, 4.4, 140, damage, push);
		}
	}

	private void slash(ServerLevel level, Player target) {
		swing(level, target, Action.SLASH, 25f, 8f, 0.8);
	}

	private void backslash(ServerLevel level, Player target) {
		swing(level, target, Action.BACKSLASH, -15f, 7f, 1.0);
	}

	private void counter(ServerLevel level, Player target) {
		swing(level, target, Action.COUNTER, 60f, 9f, 1.3);
	}

	/** Se agacha, salta en arco hasta donde está (o va a estar) el jugador y cae con la espada. */
	private void leap(ServerLevel level, Player target) {
		int launch = 4, impact = Action.LEAP.impact;
		if (progress < launch) {
			turnToward(target, 40f);
			return;
		}
		if (reached(launch)) {
			leapFrom = position();
			Vec3 to = target == null ? position().add(forward().scale(5)) : target.position().add(targetSpeed.x * 6, 0, targetSpeed.z * 6);
			Vec3 step = to.subtract(leapFrom);
			double flat = Math.hypot(step.x, step.z);
			// Cae justo delante, no encima, y no más lejos de doce bloques.
			double go = Math.min(12, Math.max(0, flat - 2.8));
			leapTo = flat < 0.1 ? leapFrom : new Vec3(leapFrom.x + step.x / flat * go, to.y, leapFrom.z + step.z / flat * go);
			sound(level, ModSounds.KNIGHT_LUNGE, 2.5f, 0.8f);
			effect(level, KnightEffectPayload.SHOCKWAVE, position(), 0f, 3f);
		}
		if (progress < impact) {
			// La parábola, punto a punto.
			float u = Math.min(1f, (progress + entityData.get(TEMPO) - launch) / (impact - launch));
			Vec3 next = leapFrom.lerp(leapTo, u).add(0, 3.2 * 4 * u * (1 - u), 0);
			Vec3 move = next.subtract(position());
			setDeltaMovement(move.x, move.y + 0.08, move.z);
			resetFallDistance();
		}
		if (reached(impact)) {
			setDeltaMovement(Vec3.ZERO);
			land(level, 3.4, 10f);
		}
	}

	/** El golpe contra el suelo: daña alrededor, abre grietas y hace temblar la sala. */
	private void land(ServerLevel level, double reach, float damage) {
		Vec3 at = position().add(forward().scale(2.0));
		sound(level, ModSounds.KNIGHT_SLAM, 4f, 1f);
		effect(level, KnightEffectPayload.SHOCKWAVE, at, 0f, (float) reach + 2f);
		effect(level, KnightEffectPayload.CRACK, at, random.nextFloat() * 360f, 3.5f);
		effect(level, KnightEffectPayload.BURST, at.add(0, 0.4, 0), 0f, 1.4f);
		effect(level, KnightEffectPayload.SHAKE, at, 0f, 1.5f);
		BlockState under = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
		if (!under.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y + 0.2, at.z, 60, 1.2, 0.2, 1.2, 0.3);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, 0.8, 0.2, 0.8, 0);
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceTo(at) <= reach && !alreadyHit.contains(player)) {
				breakGuard(player);
				if (hit(level, player, damage, 1.4)) {
					alreadyHit.add(player);
					player.setDeltaMovement(player.getDeltaMovement().add(0, 0.55, 0));
					player.hurtMarked = true;
				}
			}
		}
	}

	/** Se deshace en un destello y aparece detrás del jugador ya atacando. */
	private void flash(ServerLevel level, Player target) {
		if (reached(0)) {
			sound(level, ModSounds.KNIGHT_FLASH, 3f, 1f);
			effect(level, KnightEffectPayload.BURST, position().add(0, 1.7, 0), 0f, 1.6f);
		}
		if (reached(Action.FLASH.impact) && target != null) {
			Vec3 look = Vec3.directionFromRotation(0f, target.getYRot());
			Vec3 behind = null;
			// A la espalda; si no cabe, a un lado o delante, y si no, más cerca. Si no hay hueco, no se mueve.
			find: for (double far : new double[] { 2.8, 2.0 }) {
				for (float side : new float[] { 180f, 135f, -135f, 90f, -90f, 0f }) {
					behind = landing(level, target, target.position().add(look.yRot((float) Math.toRadians(side)).scale(far)));
					if (behind != null) {
						break find;
					}
				}
			}
			if (behind != null) {
				level.sendParticles(phase() == 2 ? ModParticles.KNIGHT_SMOKE : ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.5, getZ(), 30, 0.3, 1.0,
						0.3, 0.05);
				teleportTo(behind.x, behind.y, behind.z);
				face(target);
				effect(level, KnightEffectPayload.BURST, behind.add(0, 1.7, 0), 0f, 1.6f);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, behind.x, behind.y + 1.5, behind.z, 40, 0.3, 1.0, 0.3, 0.5);
			}
		}
	}

	/**
	 * Dónde aparecería, ya apoyado en el suelo (alfombra y escalones incluidos), o null si ahí no puede: tiene que ser
	 * dentro de la sala, con hueco a su alrededor y sin un muro entre él y el jugador.
	 */
	private Vec3 landing(ServerLevel level, Player target, Vec3 near) {
		var floor = level.clip(new ClipContext(near.add(0, 1.2, 0), near.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (floor.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		Vec3 spot = new Vec3(near.x, floor.getLocation().y + 0.01, near.z);
		AABB there = getBoundingBox().move(spot.subtract(position()));
		return KnightArena.inside(level, spot, 1.2) && level.noCollision(this, there.inflate(0.4, 0, 0.4))
				&& !blocked(level, target.getEyePosition(), spot.add(0, 1.6, 0)) ? spot : null;
	}

	private boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK;
	}

	/**
	 * Por si de algún modo acaba dentro de un muro o fuera de la sala (un empujón, un salto, un destello): vuelve al
	 * último sitio bueno.
	 */
	private void keepInside(ServerLevel level) {
		Action action = action();
		if (action == Action.SEATED || action == Action.RISING || action == Action.INTRO) {
			return;
		}
		if (KnightArena.inside(level, position(), 0) && level.noCollision(this, getBoundingBox().deflate(0.2))) {
			if (onGround()) {
				lastGood = position();
			}
			return;
		}
		Vec3 back = lastGood != null ? lastGood : level.dimension().equals(KnightArena.DIMENSION) ? KnightArena.middle(position()) : null;
		if (back == null) {
			return;
		}
		teleportTo(back.x, back.y, back.z);
		setDeltaMovement(Vec3.ZERO);
		effect(level, KnightEffectPayload.BURST, back.add(0, 1.7, 0), 0f, 1.6f);
	}

	private void lunge(ServerLevel level, Player target) {
		int impact = Action.LUNGE.impact;
		if (progress < impact - 6) {
			// Mientras toma impulso apunta al jugador; al final ya no corrige y se puede esquivar.
			if (target != null) {
				Vec3 ahead = target.position().add(targetSpeed.x * 2, 0, targetSpeed.z * 2);
				turn(Mth.approachDegrees(getYRot(), yawTo(ahead), 18f));
			}
			lungeDirection = forward();
			Vec3 tip = position().add(lungeDirection.scale(2));
			level.sendParticles(ParticleTypes.CRIT, tip.x, tip.y + 1.3, tip.z, 6, 0.3, 0.3, 0.3, 0.3);
		} else if (progress >= impact && progress < impact + 9) {
			if (reached(impact)) {
				sound(level, ModSounds.KNIGHT_LUNGE, 3f, 1f);
				effect(level, KnightEffectPayload.SHOCKWAVE, position(), 0f, 4f);
				effect(level, KnightEffectPayload.SHAKE, position(), 0f, 0.6f);
			}
			setDeltaMovement(lungeDirection.x * 1.3, getDeltaMovement().y, lungeDirection.z * 1.3);
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 6, 0.4, 0.1, 0.4, 0.01);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.5, getZ(), 10, 0.4, 0.8, 0.4, 0.3);
			// Al llegar a la altura del jugador frena delante, no lo atraviesa de lado a lado.
			if (target != null && flatDistance(target) < 2.2) {
				setDeltaMovement(lungeDirection.x * 0.3, getDeltaMovement().y, lungeDirection.z * 0.3);
			}
			AABB front = getBoundingBox().inflate(1.1).move(lungeDirection.scale(1.5));
			for (ServerPlayer player : level.players()) {
				if (!alreadyHit.contains(player) && player.getBoundingBox().intersects(front)) {
					breakGuard(player);
					if (hit(level, player, 10f, 1.4)) {
						alreadyHit.add(player);
					}
				}
			}
		} else if (progress >= impact + 9) {
			setDeltaMovement(getDeltaMovement().multiply(0.3, 1, 0.3));
		}
	}

	private void slam(ServerLevel level, Player target) {
		int impact = Action.SLAM.impact;
		if (progress < impact - 4) {
			turnToward(target, 15f);
		}
		if (reached(impact)) {
			land(level, 3.2, 9f);
			sound(level, ModSounds.KNIGHT_SLASH, 3f, 0.6f);
		}
		// La onda se abre por el suelo (dos en la última fase): a quien pille pisando, le da. Saltando se libra.
		int waves = phase() >= 2 ? 2 : 1;
		for (int wave = 0; wave < waves; wave++) {
			float since = progress - impact - wave * 9;
			if (since < 0 || since >= 14) {
				continue;
			}
			double radius = 2.0 + since * 0.75;
			if (wave == 1 && reached(impact + 9)) {
				sound(level, ModSounds.KNIGHT_SLAM, 3f, 1.3f);
				effect(level, KnightEffectPayload.SHOCKWAVE, position(), 0f, 12f);
				effect(level, KnightEffectPayload.SHAKE, position(), 0f, 0.8f);
				alreadyHit.clear();
			}
			ring(level, ParticleTypes.ELECTRIC_SPARK, radius, (int) (radius * 4), 0.2);
			for (ServerPlayer player : level.players()) {
				double d = Math.hypot(player.getX() - getX(), player.getZ() - getZ());
				double dy = player.getY() - getY();
				if (!alreadyHit.contains(player) && Math.abs(d - radius) < 1.0 && player.onGround() && dy < 0.6 && dy > -4
						&& hit(level, player, 6f, 0.7)) {
					alreadyHit.add(player);
					player.setDeltaMovement(player.getDeltaMovement().add(0, 0.5, 0));
					player.hurtMarked = true;
				}
			}
		}
	}

	private void ring(ServerLevel level, net.minecraft.core.particles.ParticleOptions particle, double radius, int count, double height) {
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count;
			level.sendParticles(particle, getX() + Math.cos(a) * radius, getY() + height, getZ() + Math.sin(a) * radius, 1, 0.05, 0.02, 0.05, 0);
		}
	}

	/** Un rayo que solo se ve y suena. */
	private void bolt(ServerLevel level, Vec3 at) {
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(at.x, at.y, at.z);
			bolt.setVisualOnly(true);
			level.addFreshEntity(bolt);
		}
	}

	private Vec3 swordTip() {
		return position().add(0, 4.6, 0);
	}

	private void arc(ServerLevel level, Vec3 from, Vec3 to) {
		int steps = (int) Math.ceil(from.distanceTo(to) * 2.5);
		for (int i = 0; i <= steps; i++) {
			Vec3 p = from.lerp(to, i / (double) Math.max(1, steps));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.12, 0.12, 0.12, 0.02);
		}
	}

	private void electric(ServerLevel level, Player target) {
		int impact = Action.ELECTRIC.impact;
		if (progress < impact) {
			turnToward(target, 20f);
		}
		if (reached(impact)) {
			bolt(level, position());
			sound(level, ModSounds.KNIGHT_THUNDER, 4f, 0.9f);
			effect(level, KnightEffectPayload.STRIKE, swordTip(), 0f, 1.2f);
			effect(level, KnightEffectPayload.SHOCKWAVE, position(), 0f, 5f);
			effect(level, KnightEffectPayload.SHAKE, position(), 0f, 1f);
		}
		if (progress > impact) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, swordTip().x, swordTip().y, swordTip().z, 8, 0.2, 0.6, 0.2, 0.3);
		}
		// Varias descargas seguidas: el suelo avisa donde va a estar el jugador y luego cae el rayo.
		int bolts = phase() >= 2 ? 5 : 3;
		float every = phase() >= 2 ? 9f : 13f;
		float warning = 12f;
		float since = progress - impact - 3;
		if (strikes > struck && since >= (strikes - 1) * every + Math.min(warning, every - 1)) {
			struck = strikes;
			arc(level, swordTip(), strike.add(0, 0.5, 0));
			bolt(level, strike);
			effect(level, KnightEffectPayload.STRIKE, strike, 0f, 1f);
			effect(level, KnightEffectPayload.CRACK, strike, random.nextFloat() * 360f, 1.6f);
			effect(level, KnightEffectPayload.SHAKE, strike, 0f, 0.7f);
			level.playSound(null, strike.x, strike.y, strike.z, ModSounds.KNIGHT_THUNDER, SoundSource.HOSTILE, 3f, 1.1f + random.nextFloat() * 0.2f);
			for (ServerPlayer player : level.players()) {
				if (player.position().distanceTo(strike) < 2.0 && !player.isCreative() && player.hurtServer(level, blade(), power(7f))) {
					player.setRemainingFireTicks(0);
				}
			}
			alreadyHit.clear();
			jumpThroughCopper(level, strike);
		}
		if (strikes < bolts && since >= strikes * every && target != null) {
			strikes++;
			float ahead = Math.min(warning, every - 1) / entityData.get(TEMPO) * 0.35f;
			strike = target.position().add(targetSpeed.x * ahead, 0, targetSpeed.z * ahead);
			effect(level, KnightEffectPayload.WARNING, strike, 0f, Math.min(warning, every - 1) / entityData.get(TEMPO));
		}
	}

	/** La descarga salta a los bloques de cobre cercanos y quema a quien esté pegado a ellos. */
	private void jumpThroughCopper(ServerLevel level, Vec3 from) {
		List<BlockPos> copper = new ArrayList<>();
		BlockPos centre = BlockPos.containing(from);
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-5, -2, -5), centre.offset(5, 3, 5))) {
			if (level.getBlockState(pos).getBlock().getDescriptionId().contains("copper")) {
				copper.add(pos.immutable());
			}
		}
		for (int i = 0; i < 3 && !copper.isEmpty(); i++) {
			BlockPos pos = copper.remove(random.nextInt(copper.size()));
			Vec3 top = Vec3.atBottomCenterOf(pos.above());
			arc(level, from.add(0, 0.5, 0), top);
			for (ServerPlayer player : level.players()) {
				if (player.position().distanceTo(top) < 1.2 && !alreadyHit.contains(player)
						&& player.hurtServer(level, blade(), power(3f))) {
					alreadyHit.add(player);
				}
			}
		}
	}

	private void whirl(ServerLevel level, Player target) {
		int start = Action.WHIRL.impact;
		if (progress < start || progress > Action.WHIRL.length - 10) {
			return;
		}
		// Persigue girando.
		if (target != null && flatDistance(target) > 2) {
			Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize().scale(phase() >= 2 ? 0.18 : 0.12);
			setDeltaMovement(to.x, getDeltaMovement().y, to.z);
		}
		if (progress % 8 < progressBefore % 8 || reached(start)) {
			sound(level, ModSounds.KNIGHT_SLASH, 2.5f, 1.1f);
			alreadyHit.clear();
		}
		double a = progress * 0.8;
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(a) * 2.8, getY() + 1.3, getZ() + Math.sin(a) * 2.8, 1, 0, 0, 0, 0);
		ring(level, ParticleTypes.CLOUD, 3.8 - (progress % 8) * 0.3, 10, 0.3);
		for (ServerPlayer player : level.players()) {
			if (player.isCreative() || player.isSpectator()) {
				continue;
			}
			Vec3 to = position().subtract(player.position());
			double d = Math.hypot(to.x, to.z);
			if (d < 4.4 && Math.abs(to.y) < 4 && !alreadyHit.contains(player) && hit(level, player, 5f, 0.6)) {
				alreadyHit.add(player);
			} else if (d < 13 && d >= 4.4) {
				player.setDeltaMovement(player.getDeltaMovement().add(to.x / d * 0.05, 0, to.z / d * 0.05));
				player.hurtMarked = true;
			}
		}
	}

	private void phantom(ServerLevel level, Player target) {
		turnToward(target, 30f);
		int impact = Action.PHANTOM.impact;
		if (reached(impact)) {
			sound(level, ModSounds.KNIGHT_SUMMON, 3f, 1.3f);
		}
		float since = progress - impact;
		int every = phase() >= 2 ? 6 : 8;
		if (target == null || since < 0 || since > 33 || (int) (since / every) == (int) (Math.max(-1f, progressBefore - impact) / every) && !reached(impact)) {
			return;
		}
		PhantomSword sword = ModEntities.PHANTOM_SWORD.create(level, EntitySpawnReason.TRIGGERED);
		if (sword != null) {
			// Una sobre su cabeza, otra donde va a estar y las demás alrededor.
			int n = (int) (since / every);
			double spread = n % 3 == 2 ? 3.0 : 0;
			double ahead = n % 3 == 1 ? PhantomSword.HOVER + 7 : 0;
			sword.snapTo(target.getX() + targetSpeed.x * ahead + (random.nextDouble() * 2 - 1) * spread, target.getY() + 7,
					target.getZ() + targetSpeed.z * ahead + (random.nextDouble() * 2 - 1) * spread);
			sword.setOwner(this);
			sword.setPurple(phase() == 2);
			level.addFreshEntity(sword);
			effect(level, KnightEffectPayload.BURST, sword.position().add(0, 0.5, 0), 0f, 0.6f);
			effect(level, KnightEffectPayload.WARNING, new Vec3(sword.getX(), target.getY(), sword.getZ()), 0f, PhantomSword.HOVER + 6);
		}
	}

	private void transform(ServerLevel level, Action action) {
		if (actionTicks % 3 == 0) {
			level.sendParticles(ParticleTypes.SCRAPE, getX(), getY() + 1.8, getZ(), 18, 0.6, 1.2, 0.6, 0.6);
		}
		if (reached(1)) {
			sound(level, ModSounds.KNIGHT_CHARGE, 4f, 0.8f);
			effect(level, KnightEffectPayload.WARNING, position(), 0f, action.impact);
		}
		if (reached(action.impact)) {
			entityData.set(PHASE, 1);
			getAttribute(Attributes.ARMOR).addOrReplacePermanentModifier(OXIDE_ARMOR);
			burst(level, 0.9f);
		}
	}

	/** El estallido con el que cambia de fase: aparta a quien esté cerca. */
	private void burst(ServerLevel level, float pitch) {
		sound(level, ModSounds.KNIGHT_ROAR, 5f, pitch);
		sound(level, ModSounds.KNIGHT_SLAM, 4f, 0.7f);
		effect(level, KnightEffectPayload.PILLAR, position(), 0f, 1f);
		effect(level, KnightEffectPayload.SHOCKWAVE, position(), 0f, 14f);
		effect(level, KnightEffectPayload.CRACK, position(), random.nextFloat() * 360f, 5f);
		effect(level, KnightEffectPayload.SHAKE, position(), 0f, 2f);
		for (ServerPlayer player : level.players()) {
			if (player.distanceTo(this) < 7 && !player.isCreative() && !player.isSpectator()) {
				player.knockback(2.2, getX() - player.getX(), getZ() - player.getZ());
				player.hurtMarked = true;
			}
		}
		ring(level, ParticleTypes.GUST, 2.5, 8, 1.0);
		combo = 1;
	}

	/** Rodilla en tierra: parece vencido, pero recupera toda la vida, se vuelve a levantar y empieza la última fase. */
	private void kneel(ServerLevel level) {
		setDeltaMovement(0, getDeltaMovement().y, 0);
		if (reached(1)) {
			// Sus espadas en el aire se apagan: nada estorba mientras el jugador se cura.
			level.getEntitiesOfClass(PhantomSword.class, getBoundingBox().inflate(48)).forEach(Entity::discard);
			sound(level, ModSounds.KNIGHT_DEATH, 2f, 1.3f);
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(this) < 64 * 64) {
					player.sendOverlayMessage(Component.translatable("message.copperworks.knight.kneel"));
				}
			}
		}
		if (reached(26)) {
			sound(level, ModSounds.KNIGHT_SLAM, 3f, 0.7f);
			effect(level, KnightEffectPayload.CRACK, position(), random.nextFloat() * 360f, 3f);
			effect(level, KnightEffectPayload.SHAKE, position(), 0f, 1f);
		}
		if (reached(38)) {
			sound(level, ModSounds.KNIGHT_HURT, 1.5f, 0.55f);
		}
		if (reached(44)) {
			// Avisa del estallido, para que no pille de sorpresa.
			sound(level, ModSounds.KNIGHT_CHARGE, 4f, 0.8f);
			effect(level, KnightEffectPayload.WARNING, position(), 0f, Action.KNEEL.impact - 44);
		}
		// La vida vuelve a llenarse, y se le ve subir en la barra.
		if (progress >= 30 && phase() < 2) {
			float low = getMaxHealth() * 0.33f;
			float filled = Math.min(1f, (progress - 30) / 36f);
			setHealth(Math.max(getHealth(), low + (getMaxHealth() - low) * filled));
			level.sendParticles(ModParticles.KNIGHT_SMOKE, getX(), getY() + 0.3, getZ(), 3, 0.7, 0.2, 0.7, 0.01);
		}
		if (reached(Action.KNEEL.impact)) {
			entityData.set(PHASE, 2);
			getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(FINAL_HEALTH);
			setHealth(getMaxHealth());
			setScraped(false);
			scrapedTicks = 0;
			getAttribute(Attributes.ARMOR).removeModifier(OXIDE_ARMOR);
			burst(level, 1.15f);
		}
	}

	private void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, volume, pitch);
	}

	/** Un efecto que dibuja el cliente (ondas, grietas, destellos, temblor). */
	private void effect(ServerLevel level, int kind, Vec3 at, float angle, float size) {
		KnightEffectPayload payload = new KnightEffectPayload(getId(), kind, at.x, at.y, at.z, angle, size);
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(this) < 64 * 64) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide()) {
			// El dato llega cada pocos ticks: se sigue al mismo paso que sube en el servidor.
			shownRiseBefore = shownRise < 0f ? rise() : shownRise;
			shownRise = shownRise < 0f ? rise() : Math.min(rise(), shownRise + 0.015f);
			trail[Math.floorMod(tickCount, trail.length)] = position();
		}
		// El aura: azul mientras está en pie; en la última fase, morada y dejando un rastro de humo.
		if (level().isClientSide() && isAlive() && rise() > 0f) {
			boolean last = phase() == 2;
			if (tickCount % 2 == 0) {
				level().addParticle(new net.minecraft.core.particles.DustParticleOptions(last ? 0x9B3BFF : 0x2F6BFF, 1.1f), getRandomX(0.7),
						getY() + random.nextDouble() * 2.6, getRandomZ(0.7), 0, 0.02, 0);
				if (last) {
					level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.9), getY() + random.nextDouble() * 3, getRandomZ(0.9), 0, 0.3, 0);
				}
			}
			if (last) {
				smokeTrail();
			}
		}
	}

	/** El humo morado que va dejando: repartido por todo lo que ha recorrido en este tick, para que no quede a saltos. */
	private void smokeTrail() {
		double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo;
		double moved = Math.sqrt(dx * dx + dy * dy + dz * dz);
		// Quieto solo suelta alguna voluta.
		int count = moved < 0.05 ? tickCount % 3 == 0 ? 1 : 0 : 4 + (int) Math.min(8, moved * 8);
		for (int i = 0; i < count; i++) {
			double back = random.nextDouble();
			level().addParticle(ModParticles.KNIGHT_SMOKE, getX() - dx * back + (random.nextDouble() - 0.5) * 0.9,
					getY() - dy * back + 0.2 + random.nextDouble() * 2.0, getZ() - dz * back + (random.nextDouble() - 0.5) * 0.9,
					(random.nextDouble() - 0.5) * 0.02, 0.01 + random.nextDouble() * 0.02, (random.nextDouble() - 0.5) * 0.02);
		}
	}

	/** Las pisadas de metal, pesadas. */
	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(ModSounds.KNIGHT_STEP, isRunning() ? 1.4f : 0.8f, 0.85f + random.nextFloat() * 0.2f);
	}

	// --- Recibir golpes ---

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		Action action = action();
		if (action == Action.SEATED || action == Action.RISING || action == Action.INTRO || action == Action.OXIDIZE
				|| action == Action.KNEEL || action == Action.FLASH) {
			return false;
		}
		// Ni rayos ni fuego: son suyos.
		if (source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		Entity from = source.getDirectEntity();
		boolean front = false;
		if (from != null) {
			Vec3 to = new Vec3(from.getX() - getX(), 0, from.getZ() - getZ()).normalize();
			front = to.dot(forward()) > 0.3;
		}
		if (action == Action.BLOCK && front) {
			sound(level, ModSounds.KNIGHT_BLOCK, 2f, 1f);
			effect(level, KnightEffectPayload.BURST, position().add(forward().scale(1.2)).add(0, 1.9, 0), 0f, 0.8f);
			level.sendParticles(ParticleTypes.CRIT, getX() + forward().x, getY() + 1.8, getZ() + forward().z, 10, 0.3, 0.3, 0.3, 0.2);
			if (from instanceof LivingEntity && from.distanceTo(this) < 5.5) {
				combo = Math.max(combo, 2);
				start(Action.COUNTER);
			}
			return false;
		}
		// El núcleo al descubierto es su punto débil.
		if (phase() == 2 && front) {
			amount *= 1.5f;
		}
		if (!super.hurtServer(level, source, amount)) {
			return false;
		}
		threatened = 60;
		// No se salta fases: al cruzar cada umbral se queda ahí y cambia.
		float threshold = phase() == 0 ? getMaxHealth() * 0.66f : phase() == 1 ? getMaxHealth() * 0.33f : 0f;
		if (threshold > 0 && getHealth() <= threshold) {
			setHealth(threshold);
			start(phase() == 0 ? Action.OXIDIZE : Action.KNEEL);
		}
		return true;
	}

	/** En la fase oxidada se le puede rascar el óxido con un hacha y pierde la armadura un rato. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (phase() != 1 || isScraped() || !stack.is(ItemTags.AXES) || action() == Action.OXIDIZE || action() == Action.KNEEL) {
			return super.mobInteract(player, hand);
		}
		if (level() instanceof ServerLevel level) {
			scrape(level);
			stack.hurtAndBreak(4, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		return InteractionResult.SUCCESS;
	}

	public void scrape(ServerLevel level) {
		setScraped(true);
		scrapedTicks = SCRAPE_TICKS;
		sound(level, SoundEvents.AXE_SCRAPE, 2f, 1f);
		level.sendParticles(ParticleTypes.SCRAPE, getX(), getY() + 1.8, getZ(), 40, 0.6, 1.0, 0.6, 1.0);
	}

	private void setScraped(boolean scraped) {
		entityData.set(SCRAPED, scraped);
		if (scraped) {
			getAttribute(Attributes.ARMOR).removeModifier(OXIDE_ARMOR);
		} else if (phase() == 1) {
			getAttribute(Attributes.ARMOR).addOrReplacePermanentModifier(OXIDE_ARMOR);
		}
	}

	// --- Morir ---

	@Override
	public void die(DamageSource source) {
		// Un golpe enorme (una maza desde muy alto) no le salta las fases: hurtServer le deja en el umbral.
		if (phase() < 2 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return;
		}
		super.die(source);
		if (level() instanceof ServerLevel level) {
			sound(level, ModSounds.KNIGHT_DEATH, 4f, 1f);
			effect(level, KnightEffectPayload.PILLAR, position(), 0f, 1f);
			effect(level, KnightEffectPayload.SHAKE, position(), 0f, 1.2f);
		}
	}

	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (deathTime % 10 == 0 && deathTime < 80) {
			sound(level, ModSounds.KNIGHT_HURT, 2f, 0.6f);
			effect(level, KnightEffectPayload.BURST, position().add(random.nextGaussian() * 0.5, 1.0 + random.nextDouble() * 1.6, random.nextGaussian() * 0.5), 0f, 0.7f);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WAXED_COPPER_BLOCK.defaultBlockState()), getX(), getY() + 1.8,
					getZ(), 30, 0.5, 0.8, 0.5, 0.1);
		}
		if (deathTime >= DEATH_TICKS && !isRemoved()) {
			// La espada queda clavada donde cayó: flota quieta hasta que la recoja.
			var sword = new net.minecraft.world.entity.item.ItemEntity(level, getX(), getY() + 0.4, getZ(), new ItemStack(ModItems.KNIGHT_SWORD), 0,
					0.1, 0);
			sword.setUnlimitedLifetime();
			sword.setGlowingTag(true);
			level.addFreshEntity(sword);
			// Y su esencia, a un paso: la que toque según las victorias seguidas. Cada pieza de la armadura pide la suya.
			var essence = new net.minecraft.world.entity.item.ItemEntity(level, getX() + 1.2, getY() + 0.4, getZ(), new ItemStack(essence()), 0,
					0.1, 0);
			essence.setUnlimitedLifetime();
			essence.setGlowingTag(true);
			level.addFreshEntity(essence);
			level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
			sound(level, SoundEvents.BEACON_DEACTIVATE, 2f, 0.7f);
			dev.copperworks.arena.KnightArena.victory(this);
			remove(Entity.RemovalReason.KILLED);
		}
	}

	private net.minecraft.world.item.Item essence() {
		int last = ModItems.KNIGHT_ESSENCES.size() - 1;
		return ModItems.KNIGHT_ESSENCES.get(Math.min(dev.copperworks.arena.KnightArena.streak(this), last));
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.KNIGHT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.KNIGHT_HURT;
	}

	// --- Permanencia y guardado ---

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassengers) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	/** El de la sala del trono no se guarda: cada combate trae el suyo, y así nunca se juntan dos. */
	@Override
	public boolean shouldBeSaved() {
		return !level().dimension().equals(dev.copperworks.arena.KnightArena.DIMENSION) && super.shouldBeSaved();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("KnightPhase", phase());
		output.putInt("Veterancy", veterancy);
		output.putFloat("Rise", rise());
		if (throne != null) {
			output.store("Throne", Vec3.CODEC, throne);
			output.putFloat("ThroneYaw", throneYaw);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(PHASE, input.getIntOr("KnightPhase", 0));
		veterancy = input.getIntOr("Veterancy", 0);
		entityData.set(RISE, input.getFloatOr("Rise", 0f));
		throne = input.read("Throne", Vec3.CODEC).orElse(null);
		throneYaw = input.getFloatOr("ThroneYaw", 0f);
		if (rise() >= 1f) {
			entityData.set(ACTION, Action.WALK.ordinal());
		}
	}
}
