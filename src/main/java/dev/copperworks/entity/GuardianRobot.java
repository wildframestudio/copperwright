package dev.copperworks.entity;

import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.RobotType;
import dev.copperworks.block.Upgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Robot guardián: vigila la zona de su baliza y las de los robots de trabajo de su misma base. Golpea con el
 * martillo a los monstruos que entren o que peguen a un robot, y cubre al que vuelve malherido. Nunca ataca a
 * jugadores, animales ni aldeanos.
 */
public class GuardianRobot extends CleanerRobot {

	private static final EntityDataAccessor<Boolean> COVERING = SynchedEntityData.defineId(GuardianRobot.class, EntityDataSerializers.BOOLEAN);

	/** Está peleando o cubriendo: la visera se ve roja en vez de verde. */
	private static final EntityDataAccessor<Boolean> FIGHTING = SynchedEntityData.defineId(GuardianRobot.class, EntityDataSerializers.BOOLEAN);

	private static final byte EVENT_ATTACK = 102;
	private static final byte EVENT_DISCHARGE = 103;

	/** Duración del golpe y momento del impacto, en ticks (a juego con la animación). */
	public static final int ATTACK_DURATION = 12;
	private static final int ATTACK_IMPACT = 6;
	/** La descarga: despega, carga rayos en el martillo, cae y suelta la onda. Todo a juego con la animación. */
	public static final int DISCHARGE_DURATION = 48;
	private static final int DISCHARGE_WAVE = 36;
	private static final int[] BOLTS = { 14, 19, 24, 29 };
	/** Cabeza del martillo en cada rayo y al golpear, en píxeles del modelo (x a su derecha, y arriba, z atrás). */
	private static final double[][] HAMMER_UP = { { 5.6, 41.23, 0.81 }, { 5.21, 41.43, 0.94 }, { 4.83, 41.82, 1.06 }, { 4.45, 42.07, 1.19 } };
	private static final double[] HAMMER_DOWN = { 8.12, 0.0, -10.25 };
	private static final int DISCHARGE_COST = 6;
	private static final double DISCHARGE_RADIUS = 5.0;
	/** Lo que tarda la onda en abrirse. */
	public static final float WAVE_SECONDS = 0.7f;
	/** Andando de ronda gasta una carga por minuto; quieto, nada. */
	private static final int PATROL_COST_TICKS = 1200;

	private LivingEntity threat;
	private CleanerRobot ward;
	private boolean engaged;
	private int attackTicks;
	private int attackCooldown;
	private int dischargeTicks;
	private int dischargeCooldown;
	/** Ticks desde que soltó la onda, para las chispas que avanzan por el suelo. */
	private int ripple = -1;
	private int walkedTicks;
	/** Monstruos a los que no consigue llegar: se dejan un rato. */
	private final Map<LivingEntity, Long> unreachable = new WeakHashMap<>();
	/** Solo en el cliente, para animar. */
	private int attackStart = -1000;
	private int dischargeStart = -1000;

	public GuardianRobot(EntityType<? extends GuardianRobot> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return CleanerRobot.createAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.ARMOR, 10.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(COVERING, false);
		builder.define(FIGHTING, false);
	}

	@Override
	protected int baseBattery() {
		return 60;
	}

	@Override
	public boolean hasPriority() {
		return true;
	}

	/** Con el doble de batería, carga al doble para no pasarse la noche en la base. */
	@Override
	protected int chargeRate() {
		return 2;
	}

	@Override
	protected BlockPos findWork(BlockPos centre) {
		return null;
	}

	@Override
	protected boolean isWork(BlockPos pos) {
		return false;
	}

	/** Entre rondas va a cargar en cuanto le falta algo; con robots trabajando, solo si le falta bastante. */
	@Override
	protected boolean needsCharge() {
		if (getStage() >= 2 || getHealth() < getMaxHealth() * 0.75f) {
			return true;
		}
		return getBattery() < (workersOut() ? maxBattery() / 2 : maxBattery() * 3 / 4);
	}

	@Override
	protected boolean urgent() {
		return threat != null;
	}

	/** No se ata a su baliza: tiene que poder ir a las de los demás. */
	@Override
	protected boolean keepsHome() {
		return false;
	}

	@Override
	protected Goal idleGoal() {
		return new PatrolGoal();
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// Por delante de la carga: un ataque no espera.
		goalSelector.addGoal(-1, new GuardGoal());
	}

	public boolean isEngaged() {
		return engaged;
	}

	public boolean isFighting() {
		return entityData.get(FIGHTING);
	}

	public boolean isCovering() {
		return entityData.get(COVERING);
	}

	@Override
	public int displayActivity() {
		int activity = super.displayActivity();
		if (activity == 4 || activity == 3 || activity == 2) {
			return activity;
		}
		return engaged ? isCovering() ? 7 : 6 : !getNavigation().isDone() ? 5 : 0;
	}

	/** Verde de guardia, amarillo peleando, cargando o con poca batería, rojo roto. Peleando da redstone. */
	@Override
	protected void updateLamp() {
		if (beacon == null) {
			return;
		}
		BlockState state = level().getBlockState(beacon);
		if (!(state.getBlock() instanceof RobotBeaconBlock)) {
			return;
		}
		boolean alarm = engaged && !isBroken();
		int lamp = isBroken() ? 2 : alarm || getDock() != 0 || getBattery() * 4 <= maxBattery() ? 0 : 1;
		if (state.getValue(RobotBeaconBlock.LAMP) != lamp || state.getValue(RobotBeaconBlock.ALARM) != alarm) {
			level().setBlock(beacon, state.setValue(RobotBeaconBlock.LAMP, lamp).setValue(RobotBeaconBlock.ALARM, alarm), 3);
		}
	}

	@Override
	protected void onBreak() {
		engaged = false;
		threat = null;
		ward = null;
		attackTicks = 0;
		dischargeTicks = 0;
		entityData.set(COVERING, false);
		entityData.set(FIGHTING, false);
	}

	/** El limpiador le quita una etapa de óxido. */
	public void scrapeOxide() {
		if (getStage() > 0) {
			setOxidation(getStage() - 1, isWaxed());
			applySpeed();
		}
	}

	// ------------------------------------------------------------ vigilancia

	/** Las balizas que vigila: la suya y las de los robots de trabajo de su base. */
	private List<BlockPos> posts() {
		List<BlockPos> posts = new ArrayList<>();
		posts.add(beacon);
		if (base != null && level().isLoaded(base) && level().getBlockEntity(base) instanceof ChargerBlockEntity station) {
			for (BlockPos other : station.beacons()) {
				if (!other.equals(beacon) && level().isLoaded(other) && level().getBlockEntity(other) instanceof RobotBeaconBlockEntity post
						&& post.type() != null && post.type() != RobotType.GUARDIAN) {
					posts.add(other);
				}
			}
		}
		return posts;
	}

	private static boolean inZone(Vec3 where, BlockPos post, double radius) {
		double dx = where.x - post.getX() - 0.5;
		double dz = where.z - post.getZ() - 0.5;
		return dx * dx + dz * dz <= radius * radius && Math.abs(where.y - post.getY()) <= 5.0;
	}

	private AABB around(BlockPos post) {
		return new AABB(post).inflate(radius(), 5.0, radius());
	}

	/** Los robots (no guardianes) que cuida: los de su base y cualquiera que ande por su zona. */
	private List<CleanerRobot> protectedRobots(List<BlockPos> posts) {
		List<CleanerRobot> robots = new ArrayList<>();
		for (BlockPos post : posts) {
			for (CleanerRobot robot : level().getEntitiesOfClass(CleanerRobot.class, around(post), r -> !(r instanceof GuardianRobot))) {
				if (!robots.contains(robot)) {
					robots.add(robot);
				}
			}
		}
		return robots;
	}

	private boolean workersOut() {
		return beacon != null && protectedRobots(posts()).stream().anyMatch(r -> r.getDock() == 0 && !r.isBroken());
	}

	/** Solo monstruos: jamás jugadores, animales ni aldeanos. */
	private static boolean isMonster(LivingEntity mob) {
		return mob instanceof Mob && mob instanceof Enemy && !(mob instanceof Animal) && mob.isAlive();
	}

	/** Los neutrales (endermen, piglins...) solo cuentan si van a por un robot. */
	private boolean isDanger(LivingEntity mob, List<BlockPos> posts, List<CleanerRobot> robots) {
		if (!isMonster(mob) || unreachable.containsKey(mob)) {
			return false;
		}
		boolean attacking = ((Mob) mob).getTarget() instanceof CleanerRobot || getLastHurtByMob() == mob
				|| robots.stream().anyMatch(r -> r.getLastHurtByMob() == mob);
		if (mob instanceof NeutralMob) {
			return attacking;
		}
		double radius = radius();
		return attacking && distanceToSqr(mob) < 24 * 24 || posts.stream().anyMatch(p -> inZone(mob.position(), p, radius));
	}

	private void lookAround() {
		long now = level().getGameTime();
		unreachable.values().removeIf(until -> until < now);
		List<BlockPos> posts = posts();
		List<CleanerRobot> robots = protectedRobots(posts);
		ward = robots.stream().filter(r -> r.badlyHurt() && !r.isBroken() && r.getDock() == 0)
				.min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		LivingEntity best = null;
		double bestScore = Double.MAX_VALUE;
		List<AABB> areas = new ArrayList<>();
		posts.forEach(p -> areas.add(around(p)));
		areas.add(getBoundingBox().inflate(8.0, 4.0, 8.0));
		// Los arqueros disparan desde fuera de la zona: si apuntan a un robot, también cuentan.
		AABB far = getBoundingBox().inflate(20.0, 8.0, 20.0);
		areas.add(far);
		for (AABB area : areas) {
			for (Mob mob : level().getEntitiesOfClass(Mob.class, area,
					m -> (area != far || m instanceof RangedAttackMob && m.getTarget() instanceof CleanerRobot) && isDanger(m, posts, robots))) {
				// Primero los que van a por un robot; entre iguales, el más cercano.
				double score = distanceToSqr(mob) - (mob.getTarget() instanceof CleanerRobot ? 400 : 0) - (mob == threat ? 9 : 0);
				if (score < bestScore) {
					bestScore = score;
					best = mob;
				}
			}
		}
		threat = best;
		if (ward != null && threat != null) {
			// Se pone de señuelo: los que iban a por el herido van a por él.
			for (Mob mob : level().getEntitiesOfClass(Mob.class, ward.getBoundingBox().inflate(10.0), m -> isMonster(m) && !(m instanceof Creeper))) {
				if (mob.getTarget() == ward) {
					mob.setTarget(this);
				}
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide() || beacon == null || isRemoved() || isBroken()) {
			return;
		}
		spreadRipple((ServerLevel) level());
		if (tickCount % 10 == 0) {
			lookAround();
		}
		if (attackCooldown > 0) {
			attackCooldown--;
		}
		if (dischargeCooldown > 0) {
			dischargeCooldown--;
		}
		// La ronda gasta poco a poco.
		if (!engaged && getDock() == 0 && !getNavigation().isDone() && getBattery() > 0 && ++walkedTicks >= PATROL_COST_TICKS) {
			walkedTicks = 0;
			spendBattery();
		}
		if (tickCount % 10 == 5) {
			updateLamp();
		}
	}

	// ------------------------------------------------------------ escudo

	/** El arquero del que se está cubriendo y lo que aún mantiene el escudo en alto. */
	private Mob archer;
	private int shieldTicks;

	/** Un arquero que le está apuntando (a él o a quien cubre), o que ya ha soltado la flecha. */
	private Mob aimingArcher() {
		for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(20.0, 8.0, 20.0),
				m -> m instanceof RangedAttackMob && isMonster(m) && m.isUsingItem())) {
			if ((mob.getTarget() == this || ward != null && mob.getTarget() == ward) && mob.hasLineOfSight(this)) {
				return mob;
			}
		}
		for (AbstractArrow arrow : level().getEntitiesOfClass(AbstractArrow.class, getBoundingBox().inflate(10.0, 4.0, 10.0))) {
			if (arrow.getOwner() instanceof Mob mob && mob instanceof RangedAttackMob && isMonster(mob)
					&& arrow.getDeltaMovement().lengthSqr() > 0.2 && arrow.getDeltaMovement().dot(position().subtract(arrow.position())) > 0) {
				return mob;
			}
		}
		return null;
	}

	/** Con el escudo en alto, las flechas que le llegan de frente rebotan. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isCovering() && !isBroken() && source.getDirectEntity() instanceof Projectile projectile) {
			Vec3 from = (source.getEntity() != null ? source.getEntity() : projectile).position().subtract(position());
			Vec3 forward = Vec3.directionFromRotation(0f, yBodyRot);
			if (from.x * forward.x + from.z * forward.z > 0) {
				playSound(SoundEvents.SHIELD_BLOCK.value(), 1f, 0.8f + random.nextFloat() * 0.2f);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, projectile.getX(), projectile.getY(), projectile.getZ(), 6, 0.1, 0.1, 0.1, 0.2);
				return false;
			}
		}
		return super.hurtServer(level, source, amount);
	}

	private void face(LivingEntity foe) {
		float yaw = (float) (Math.atan2(foe.getZ() - getZ(), foe.getX() - getX()) * 180 / Math.PI) - 90f;
		setYRot(yaw);
		setYBodyRot(yaw);
		getLookControl().setLookAt(foe, 60f, 60f);
	}

	// ------------------------------------------------------------ pelea

	private double reach(LivingEntity foe) {
		return 0.9 + (getBbWidth() + foe.getBbWidth()) / 2.0;
	}

	private boolean within(LivingEntity foe, double extra) {
		double dx = foe.getX() - getX();
		double dz = foe.getZ() - getZ();
		double reach = reach(foe) + extra;
		return dx * dx + dz * dz <= reach * reach && Math.abs(foe.getY() - getY()) < 2.0;
	}

	/** A los creepers les pega sin darse por aludido, para que no se líen con él y exploten entre las máquinas. */
	private DamageSource blow(LivingEntity foe) {
		return foe instanceof Creeper ? damageSources().generic() : damageSources().mobAttack(this);
	}

	private float weakness() {
		return 1f - 0.15f * getStage();
	}

	/** El martillazo barre lo que tiene delante: el objetivo y los monstruos pegados a él. */
	private void swing(ServerLevel level, LivingEntity foe) {
		Vec3 facing = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
		strike(level, foe);
		for (Mob other : crowd()) {
			Vec3 to = other.position().subtract(position()).multiply(1, 0, 1).normalize();
			if (other != foe && within(other, 0.4) && to.dot(facing) > 0.3) {
				strike(level, other);
			}
		}
	}

	private void strike(ServerLevel level, LivingEntity foe) {
		if (!foe.hurtServer(level, blow(foe), 7f * weakness())) {
			return;
		}
		foe.knockback(0.6 * weakness(), getX() - foe.getX(), getZ() - foe.getZ());
		level.playSound(null, foe.blockPosition(), SoundEvents.COPPER_PLACE, SoundSource.NEUTRAL, 1f, 0.6f);
		level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY() + foe.getBbHeight() * 0.6, foe.getZ(), 8, 0.2, 0.2, 0.2, 0.2);
	}

	private List<Mob> crowd() {
		return level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DISCHARGE_RADIUS, 2.0, DISCHARGE_RADIUS),
				m -> isMonster(m) && !(m instanceof NeutralMob && m.getTarget() == null) && distanceToSqr(m) <= DISCHARGE_RADIUS * DISCHARGE_RADIUS);
	}

	/** La descarga: una onda que daña un poco y aparta a todos los monstruos de alrededor. */
	private void wave(ServerLevel level) {
		for (Mob mob : crowd()) {
			mob.hurtServer(level, blow(mob), 3f * weakness());
			mob.knockback(1.6 * weakness(), getX() - mob.getX(), getZ() - mob.getZ());
		}
		// Al golpear el suelo cae el último, donde pega el martillo.
		bolt(level, onModel(HAMMER_DOWN));
		level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFF9FE8FF), getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, getX(), getY() + 0.4, getZ(), 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.3, getZ(), 60, 0.3, 0.5, 0.3, 0.9);
		level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.9f, 1.4f);
		ripple = 0;
	}

	/** Un punto del modelo (en píxeles) puesto en el mundo según hacia dónde mira. */
	private Vec3 onModel(double[] px) {
		Vec3 forward = Vec3.directionFromRotation(0f, yBodyRot);
		Vec3 right = new Vec3(-forward.z, 0, forward.x);
		return position().add(right.scale(px[0] / 16)).add(forward.scale(-px[2] / 16)).add(0, px[1] / 16, 0);
	}

	/** Un rayo que solo se ve y se oye: no quema ni daña. */
	private static void bolt(ServerLevel level, Vec3 at) {
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt != null) {
			bolt.snapTo(at.x, at.y, at.z);
			bolt.setVisualOnly(true);
			level.addFreshEntity(bolt);
		}
	}

	/** Mientras flota: chispas que se juntan en el martillo y los rayos que le van cayendo. */
	private void charge(ServerLevel level, int elapsed) {
		if (elapsed < 8 || elapsed >= DISCHARGE_WAVE - 2) {
			return;
		}
		int hits = 0;
		for (int tick : BOLTS) {
			if (elapsed >= tick) {
				hits++;
			}
		}
		Vec3 hammer = onModel(HAMMER_UP[Math.max(0, hits - 1)]);
		for (int tick : BOLTS) {
			if (elapsed == tick) {
				bolt(level, hammer);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hammer.x, hammer.y, hammer.z, 25, 0.1, 0.1, 0.1, 0.6);
			}
		}
		// Cada rayo la deja más cargada.
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hammer.x, hammer.y, hammer.z, 3 + hits * 4, 0.2 + hits * 0.05, 0.25, 0.2 + hits * 0.05, 0.08);
		double r = 2.2 - (elapsed % 8) * 0.25;
		for (int i = 0; i < 10; i++) {
			double a = Math.PI * 2 * i / 10 + elapsed * 0.3;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + Math.cos(a) * r, getY() + 0.15, getZ() + Math.sin(a) * r, 1, 0, 0.05, 0, 0);
		}
	}

	/** La onda avanza por el suelo levantando chispas y polvo. */
	private void spreadRipple(ServerLevel level) {
		if (ripple < 0) {
			return;
		}
		ripple++;
		double r = DISCHARGE_RADIUS * ripple / 8.0;
		BlockState floor = level.getBlockState(BlockPos.containing(getX(), getY() - 0.1, getZ()));
		int points = 8 + ripple * 4;
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2 * i / points;
			double x = getX() + Math.cos(a) * r;
			double z = getZ() + Math.sin(a) * r;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, getY() + 0.25, z, 2, 0.08, 0.12, 0.08, 0.15);
			if (i % 2 == 0 && !floor.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), x, getY() + 0.1, z, 3, 0.15, 0.05, 0.15, 0.1);
			}
		}
		if (ripple >= 8) {
			ripple = -1;
		}
	}

	private void drain(int amount) {
		for (int i = 0; i < amount; i++) {
			spendBattery();
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_ATTACK) {
			attackStart = tickCount;
		} else if (id == EVENT_DISCHARGE) {
			dischargeStart = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	/** Segundos desde que empezó el golpe, o -1. */
	public float getAttackTime(float partialTick) {
		return tickCount - attackStart < ATTACK_DURATION ? (tickCount - attackStart + partialTick) / 20f : -1f;
	}

	/** Segundos desde que empezó la descarga, o -1. */
	public float getDischargeTime(float partialTick) {
		return tickCount - dischargeStart < DISCHARGE_DURATION ? (tickCount - dischargeStart + partialTick) / 20f : -1f;
	}

	/** Segundos desde que soltó la onda, o -1. */
	public float getWaveTime(float partialTick) {
		float t = (tickCount - dischargeStart - DISCHARGE_WAVE + partialTick) / 20f;
		return t >= 0f && t < WAVE_SECONDS ? t : -1f;
	}

	private class GuardGoal extends Goal {
		private int fruitless;

		GuardGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (beacon == null || isBroken() || getBattery() <= 0 || threat == null && ward == null) {
				return false;
			}
			// Malherido se retira a la base; dentro y casi sin batería, se queda cargando.
			return !retreating() && !(getDock() != 0 && getBattery() < 6);
		}

		/** Solo se retira si la base está libre y no tiene a nadie encima: si no, se defiende. */
		private boolean retreating() {
			BlockPos station = findStation();
			return badlyHurt() && station != null && level().getGameTime() >= dockRetryAt
					&& level().getBlockState(station).getValue(ChargerBlock.POWER) > 0
					&& (threat == null || distanceToSqr(threat) > 9.0)
					&& !(level().getBlockEntity(station) instanceof ChargerBlockEntity be && be.busyFor(GuardianRobot.this));
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			// Una descarga empezada se termina aunque ya no quede nadie.
			return dischargeTicks > 0 && !isBroken() || canUse();
		}

		@Override
		public void start() {
			engaged = true;
			entityData.set(FIGHTING, true);
			fruitless = 0;
			getNavigation().stop();
			updateLamp();
		}

		@Override
		public void stop() {
			engaged = false;
			entityData.set(FIGHTING, false);
			attackTicks = 0;
			dischargeTicks = 0;
			shieldTicks = 0;
			archer = null;
			entityData.set(COVERING, false);
			endDock();
			getNavigation().stop();
			updateLamp();
		}

		@Override
		public void tick() {
			if (stepOut() || !(level() instanceof ServerLevel level)) {
				return;
			}
			LivingEntity foe = threat != null && threat.isAlive() ? threat : null;
			if (dischargeTicks > 0) {
				getNavigation().stop();
				int elapsed = DISCHARGE_DURATION - --dischargeTicks;
				charge(level, elapsed);
				if (elapsed == DISCHARGE_WAVE) {
					wave(level);
				}
				return;
			}
			if (attackTicks > 0) {
				attackTicks--;
				if (foe != null) {
					getLookControl().setLookAt(foe, 60f, 60f);
					if (attackTicks == ATTACK_DURATION - ATTACK_IMPACT && within(foe, 0.6)) {
						swing(level, foe);
					}
				}
				return;
			}
			if (has(Upgrade.DISCHARGE) && dischargeCooldown == 0 && getBattery() >= DISCHARGE_COST && tickCount % 5 == 0) {
				long close = crowd().stream().filter(m -> distanceToSqr(m) < 16.0).count();
				if (close >= 2) {
					entityData.set(COVERING, false);
					level.broadcastEntityEvent(GuardianRobot.this, EVENT_DISCHARGE);
					playSound(SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.8f);
					dischargeTicks = DISCHARGE_DURATION;
					dischargeCooldown = has(Upgrade.SPEED) ? 450 : 600;
					drain(DISCHARGE_COST);
					return;
				}
			}
			// Solo ante arqueros: escudo en alto mientras apuntan, y avanza hacia ellos sin bajarlo.
			Mob aiming = aimingArcher();
			if (aiming != null) {
				archer = aiming;
				shieldTicks = 15;
			}
			boolean shielding = shieldTicks > 0 && archer != null && archer.isAlive() && !within(archer, 0.0);
			if (shieldTicks > 0) {
				shieldTicks--;
			}
			if (shielding && ward == null) {
				entityData.set(COVERING, true);
				if (within(archer, 1.0) || foe != null && foe != archer && within(foe, 0.6)) {
					getNavigation().stop();
				} else if (getNavigation().isDone() || tickCount % 10 == 0) {
					getNavigation().moveTo(archer, 0.9);
				}
				face(archer);
				// Si tiene a otro al alcance, le pega igual.
				if (!(foe != null && foe != archer && within(foe, 0.0))) {
					return;
				}
			}
			// Cubrir al herido, salvo que ya tenga el monstruo encima.
			boolean covering = ward != null && ward.isAlive() && ward.badlyHurt() && ward.getDock() == 0 && (foe == null || !within(foe, 1.0));
			entityData.set(COVERING, covering);
			if (covering) {
				Vec3 towards = foe != null ? foe.position().subtract(ward.position()) : ward.getDeltaMovement();
				towards = new Vec3(towards.x, 0, towards.z);
				if (towards.lengthSqr() < 1e-4) {
					towards = Vec3.directionFromRotation(0f, ward.getYRot());
				}
				Vec3 spot = ward.position().add(towards.normalize().scale(1.3));
				if (position().distanceToSqr(spot) > 0.5) {
					if (getNavigation().isDone() || tickCount % 8 == 0) {
						getNavigation().moveTo(spot.x, spot.y, spot.z, 1.3);
					}
				} else {
					getNavigation().stop();
				}
				if (foe != null) {
					getLookControl().setLookAt(foe, 60f, 60f);
				}
				return;
			}
			if (foe == null) {
				return;
			}
			getLookControl().setLookAt(foe, 60f, 60f);
			if (within(foe, 0.0) && hasLineOfSight(foe)) {
				getNavigation().stop();
				setYBodyRot((float) (Math.atan2(foe.getZ() - getZ(), foe.getX() - getX()) * 180 / Math.PI) - 90f);
				if (attackCooldown == 0) {
					level.broadcastEntityEvent(GuardianRobot.this, EVENT_ATTACK);
					playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.7f);
					attackTicks = ATTACK_DURATION;
					attackCooldown = (has(Upgrade.SPEED) ? 13 : 20) + 4 * getStage();
					spendBattery();
					fruitless = 0;
				}
				return;
			}
			if (getNavigation().isDone() || tickCount % 10 == 0) {
				getNavigation().moveTo(foe, 1.25);
			}
			// 10 segundos sin llegar a darle (subido a algo, tras un muro): lo deja medio minuto.
			if (++fruitless > 200) {
				unreachable.put(foe, level.getGameTime() + 600);
				threat = null;
				fruitless = 0;
			}
		}
	}

	/** Ronda en círculo alrededor de cada baliza y, al acabar la vuelta, descansa junto a la suya. */
	private class PatrolGoal extends Goal {
		private static final int STEPS = 5;
		private int post;
		private int step;
		private int rest = 40;
		private int timeout;

		PatrolGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (beacon == null || isBroken() || getDock() != 0 || getBattery() <= maxBattery() / 4) {
				return false;
			}
			return --rest <= 0;
		}

		@Override
		public boolean canContinueToUse() {
			return !getNavigation().isDone() && ++timeout < 200;
		}

		@Override
		public void start() {
			timeout = 0;
			List<BlockPos> posts = posts();
			if (post >= posts.size()) {
				// Vuelta completa: a descansar junto a su baliza.
				post = 0;
				Vec3 home = RobotBeaconBlockEntity.spot(level(), beacon);
				getNavigation().moveTo(home.x, home.y, home.z, 0.6);
				rest = workersOut() ? 100 : 500;
				return;
			}
			BlockPos centre = posts.get(post);
			double angle = Math.PI * 2 * step / STEPS;
			BlockPos spot = ground(centre.offset((int) Math.round(Math.cos(angle) * 3.5), 0, (int) Math.round(Math.sin(angle) * 3.5)));
			if (spot != null) {
				getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.6);
			}
			if (++step >= STEPS) {
				step = 0;
				post++;
			}
			rest = 10;
		}

		private BlockPos ground(BlockPos at) {
			for (int dy : new int[]{0, -1, 1, -2, 2}) {
				BlockPos p = at.above(dy);
				if (level().getBlockState(p).getCollisionShape(level(), p).isEmpty()
						&& !level().getBlockState(p.below()).getCollisionShape(level(), p.below()).isEmpty()) {
					return p;
				}
			}
			return null;
		}
	}
}
