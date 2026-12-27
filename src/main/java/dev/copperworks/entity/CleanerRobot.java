package dev.copperworks.entity;

import dev.copperworks.kinetic.Kinetics;
import java.util.HashMap;
import java.util.Map;

import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.Upgrade;
import dev.copperworks.block.Oxidation;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Robot limpiador: quita una etapa de óxido a las piezas de Copperwright en 8 bloques alrededor de su estación de carga.
 * Gasta batería (20 limpiezas) y vuelve a cargarse; él también se oxida y se mueve más lento.
 */
public class CleanerRobot extends PathfinderMob {
	public static final int MAX_BATTERY = 20;
	public static final int RADIUS = 8;
	public static final int MAX_RADIUS = ChargerBlockEntity.RANGE_RADIUS;
	private static final EntityDataAccessor<Integer> BATTERY = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> WAXED = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.INT);
	/** 0 parado, 1 limpiando (para animar el cepillo), 2 cargando. */
	/** Fase del acoplamiento en la estación: 0 fuera, 1 entrando, 2 girando, 3 empieza a cargar, 4 cargando, 5 termina, 6 saliendo. */
	private static final EntityDataAccessor<Integer> DOCK = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ACTIVITY = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.INT);

	/** Para que el cliente sepa de qué estación es cada robot y cuánta batería le cabe. */
	private static final EntityDataAccessor<BlockPos> STATION = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Integer> CAPACITY = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.INT);
	/** Roto: se queda tirado hasta que se repara con la llave inglesa. */
	private static final EntityDataAccessor<Boolean> BROKEN = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<BlockPos> BEACON = SynchedEntityData.defineId(CleanerRobot.class, EntityDataSerializers.BLOCK_POS);
	/** Antes de este momento no vuelve a intentar entrar en el hangar (la entrada estaba tapada). */
	protected long dockRetryAt;

	/** Solo para animar: ticks en el aire y ticks desde el aterrizaje (-1 = sin salto). */
	private int airTicks;
	private int landTicks = -1;
	/** Baliza en la que trabaja y base en la que carga (si tiene). */
	protected BlockPos beacon;
	protected BlockPos base;
	/** Quiere o está cargando: ocupa (o espera) el sitio de la base. */
	protected boolean wantsCharge;
	protected boolean waiting;
	private float chargeProgress;
	/** Piezas que no se han podido alcanzar: se olvidan un rato. */
	protected final Map<BlockPos, Long> ignored = new HashMap<>();

	public CleanerRobot(EntityType<? extends CleanerRobot> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.MAX_HEALTH, 12.0).add(Attributes.MOVEMENT_SPEED, 0.25)
				// Pasa rodando por encima de ejes, tuberías y codos tumbados (hasta 3/4 de bloque) sin saltar.
				.add(Attributes.STEP_HEIGHT, 0.75);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BATTERY, MAX_BATTERY);
		builder.define(STAGE, 0);
		builder.define(WAXED, false);
		builder.define(PAINT, -1);
		builder.define(ACTIVITY, 0);
		builder.define(DOCK, 0);
		builder.define(STATION, BlockPos.ZERO);
		builder.define(CAPACITY, MAX_BATTERY);
		builder.define(BEACON, BlockPos.ZERO);
		builder.define(BROKEN, false);
	}

	public BlockPos syncedStation() {
		return entityData.get(STATION);
	}

	public BlockPos syncedBeacon() {
		return entityData.get(BEACON);
	}

	public void setBeacon(BlockPos pos) {
		beacon = pos.immutable();
		entityData.set(BEACON, beacon);
		setHomeTo(beacon, radius());
	}

	/** Está esperando a que la base quede libre. */
	public boolean isWaiting() {
		return waiting;
	}

	/**
	 * ¿Está usando el sitio de carga de esa base? Dentro, o llegando a la puerta para entrar: quien todavía viene
	 * de lejos (o no consigue llegar) no se lo quita a nadie.
	 */
	public boolean holdsTurn(BlockPos station) {
		// Quien tiene prioridad lo reserva desde que decide ir, para que nadie se le cuele por el camino.
		return station.equals(base) && (getDock() != 0 || wantsCharge && (hasPriority() || !waiting && nearDoor(station)));
	}

	/** ¿Pasa delante de los demás en la estación? El guardián sí. */
	public boolean hasPriority() {
		return false;
	}

	/** Solo para la maqueta de la guía, que no está en ningún mundo: la fase de la carga, para que se vea sentado. */
	public void preview(int dock) {
		entityData.set(DOCK, dock);
	}

	/** Le echan de la estación: se levanta, sale y no vuelve a intentarlo en un rato. */
	public void evict() {
		dockRetryAt = level().getGameTime() + 100;
		int dock = getDock();
		if (dock == 1 || dock == 2) {
			setDock(6);
		} else if (dock == 3 || dock == 4) {
			setDock(5);
		}
	}

	private boolean nearDoor(BlockPos station) {
		BlockState state = level().getBlockState(station);
		if (!(state.getBlock() instanceof ChargerBlock)) {
			return false;
		}
		net.minecraft.core.Direction facing = state.getValue(ChargerBlock.FACING);
		double dx = getX() - (station.getX() + 0.5 + facing.getStepX());
		double dz = getZ() - (station.getZ() + 0.5 + facing.getStepZ());
		return dx * dx + dz * dz < 6.25 && Math.abs(getY() - station.getY()) < 3.0;
	}

	public int syncedCapacity() {
		return entityData.get(CAPACITY);
	}

	/** Mejoras puestas en su estación (solo en el servidor). */
	protected boolean has(Upgrade upgrade) {
		return base != null && level().getBlockEntity(base) instanceof ChargerBlockEntity be && be.has(upgrade);
	}

	public int radius() {
		return has(Upgrade.RANGE) ? MAX_RADIUS : RADIUS;
	}

	public int maxBattery() {
		return has(Upgrade.BATTERY) ? baseBattery() * 2 : baseBattery();
	}

	/** Recién creado: con la batería llena. */
	public void fillBattery() {
		entityData.set(BATTERY, maxBattery());
		entityData.set(CAPACITY, maxBattery());
	}

	// ------------------------------------------------------------ lo que cambia en cada tipo de robot

	protected int baseBattery() {
		return MAX_BATTERY;
	}

	/** Lo rápido que llena la batería en la base. */
	protected int chargeRate() {
		return 1;
	}

	/** La siguiente tarea alrededor de la baliza, o nada. */
	protected BlockPos findWork(BlockPos centre) {
		BlockPos dirty = findDirty(centre);
		if (dirty != null) {
			return dirty;
		}
		// Si no hay piezas sucias, le quita el óxido a un guardián de la zona.
		GuardianRobot rusty = rustyGuardian(new net.minecraft.world.phys.AABB(centre).inflate(radius(), radius() / 2.0, radius()));
		return rusty == null || ignored.containsKey(rusty.blockPosition()) ? null : rusty.blockPosition();
	}

	private GuardianRobot rustyGuardian(net.minecraft.world.phys.AABB area) {
		return level().getEntitiesOfClass(GuardianRobot.class, area, g -> g.getStage() > 0 && !g.isWaxed() && !g.isBroken() && g.getDock() == 0 && !g.isEngaged())
				.stream().findFirst().orElse(null);
	}

	protected boolean isWork(BlockPos pos) {
		return isOxidized(level().getBlockState(pos)) || rustyGuardian(new net.minecraft.world.phys.AABB(pos).inflate(1.0)) != null;
	}

	protected boolean inReach(BlockPos target) {
		return distanceToSqr(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5) <= 9.0;
	}

	protected boolean costsBattery(BlockPos target) {
		return true;
	}

	protected int workTicks() {
		return (30 + 10 * getStage()) / (has(Upgrade.SPEED) ? 2 : 1);
	}

	protected void doWork(BlockPos target) {
		GuardianRobot rusty = isOxidized(level().getBlockState(target)) ? null : rustyGuardian(new net.minecraft.world.phys.AABB(target).inflate(1.0));
		if (rusty != null) {
			rusty.scrapeOxide();
		} else {
			clean(target);
		}
		level().playSound(null, target, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 0.8f, 1.3f);
		// Las mismas motas que suelta el hacha.
		level().levelEvent(null, 3005, target, 0);
	}

	/** Sin tarea y con la base libre, ¿le compensa ir a cargar? */
	protected boolean needsCharge() {
		return getBattery() < maxBattery() || getStage() > 0;
	}

	/** Algo que no puede esperar a que acabe de cargar. */
	protected boolean urgent() {
		return false;
	}

	/** En rojo: le queda poca vida. */
	public boolean badlyHurt() {
		return getHealth() < getMaxHealth() * 0.4f;
	}

	/** Lo que hace cuando no tiene nada que hacer. */
	protected Goal idleGoal() {
		return new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this, 0.6) {
			@Override
			public boolean canUse() {
				// Sin batería no pasea.
				return getBattery() > 0 && super.canUse();
			}
		};
	}

	/** Si se aleja de su baliza, vuelve a ella. */
	protected boolean keepsHome() {
		return true;
	}

	/** Lo que sale en la terminal y en las gafas: 0 parado, 1 trabajando, 2 cargando, 3 esperando, 4 roto, 5 a 7 el guardián, 8 reparando y 9 sin placas. */
	public int displayActivity() {
		return isBroken() ? 4 : isWaiting() ? 3 : getDock() != 0 ? 2 : getActivity();
	}

	/** No le cabe nada más: a la base. */
	protected boolean cargoFull() {
		return false;
	}

	/** Está terminando un gesto: ni busca ni hace otra cosa. */
	protected boolean isBusy() {
		return false;
	}

	/** Anda por el suelo (y por tanto puede quedarse subido a una máquina). */
	protected boolean walks() {
		return true;
	}

	protected void onBreak() {
	}

	/** Ya está dentro del hangar sin haber entrado por la puerta. */
	protected void onParked() {
	}

	protected void setActivity(int activity) {
		entityData.set(ACTIVITY, activity);
	}

	/** Ajusta lo que depende de las mejoras, que se pueden poner o quitar en cualquier momento. */
	private void applyUpgrades() {
		// La "casa" de la que no se aleja es la baliza, salvo mientras va a la base a cargar.
		BlockPos home = base != null && (wantsCharge || getDock() != 0) ? base : beacon;
		setHomeTo(home, radius());
		entityData.set(STATION, base == null ? BlockPos.ZERO : base);
		entityData.set(CAPACITY, maxBattery());
		// Si el agua o un empujón se lo lleva muy lejos, vuelve a su baliza.
		double far = leash();
		if (getDock() == 0 && beacon.distToCenterSqr(position()) > far * far) {
			getNavigation().stop();
			snapTo(RobotBeaconBlockEntity.spot(level(), beacon), getYRot(), 0f);
		}
		if (getBattery() > maxBattery()) {
			entityData.set(BATTERY, maxBattery());
		}
		applySpeed();
		updateLamp();
	}

	/** Lo más lejos que puede estar de su baliza antes de que vuelva de golpe. */
	protected double leash() {
		return RobotBeaconBlockEntity.PAIR_RANGE + MAX_RADIUS + 4;
	}

	/** Qué tipo de robot es. */
	public dev.copperworks.block.RobotType robotType() {
		return this instanceof MechanicRobot ? dev.copperworks.block.RobotType.MECHANIC
				: this instanceof GuardianRobot ? dev.copperworks.block.RobotType.GUARDIAN
				: this instanceof HarvesterRobot ? dev.copperworks.block.RobotType.HARVESTER : dev.copperworks.block.RobotType.CLEANER;
	}

	/** El mecánico que está viniendo a por él, para que no vayan dos, y hasta cuándo vale. */
	private java.util.UUID medic;
	private long medicUntil;
	/** Recién revivido: antes de volver al trabajo pasa por la base a cargar. */
	protected boolean mustCharge;

	/** ¿Puede ocuparse de él ese mecánico? Si sí, se lo apunta un par de segundos. */
	boolean claim(java.util.UUID mechanic) {
		long now = level().getGameTime();
		if (medic != null && !medic.equals(mechanic) && medicUntil > now) {
			return false;
		}
		medic = mechanic;
		medicUntil = now + 40;
		return true;
	}

	/** El mecánico lo pone en pie: con poca vida y poca batería, así que se va a cargar. */
	void revive() {
		entityData.set(BROKEN, false);
		setHealth(getMaxHealth() * 0.5f);
		entityData.set(BATTERY, Math.max(1, maxBattery() / 6));
		mustCharge = true;
		dockRetryAt = 0;
		medic = null;
		playSound(SoundEvents.ANVIL_USE, 0.5f, 1.6f);
		updateLamp();
	}

	public boolean isBroken() {
		return entityData.get(BROKEN);
	}

	/** Segundos desde que se rompió, o -1 si está entero. */
	public float getBrokenTime(float partialTick) {
		return isBroken() ? Math.max(0f, (tickCount - brokenStart + partialTick) / 20f) : -1f;
	}

	/** Segundos de la animación de reparación, o -1 si no se está reparando. */
	public float getReviveTime(float partialTick) {
		float t = (tickCount - reviveStart + partialTick) / 20f;
		return reviveStart > 0 && !isBroken() && t < REVIVE_TICKS / 20f ? t : -1f;
	}

	private static final int REVIVE_TICKS = 24;
	private boolean wasBroken;
	private int brokenStart = -1000;
	private int reviveStart = -1000;
	/** Revisiones seguidas sin batería y sin sitio donde cargar. */

	/** En el cliente y en el servidor: apunta cuándo se rompe y cuándo lo arreglan. */
	private void trackBroken() {
		if (isBroken() == wasBroken) {
			return;
		}
		wasBroken = isBroken();
		if (wasBroken) {
			// Al entrar en el mundo ya roto no repite la caída.
			brokenStart = tickCount <= 2 ? tickCount - 1000 : tickCount;
		} else {
			reviveStart = tickCount;
		}
	}

	private void breakDown() {
		goalSelector.getAvailableGoals().forEach(net.minecraft.world.entity.ai.goal.WrappedGoal::stop);
		getNavigation().stop();
		endDock();
		releaseTurn();
		entityData.set(ACTIVITY, 0);
		entityData.set(BROKEN, true);
		onBreak();
		setHealth(1f);
		playSound(SoundEvents.COPPER_BREAK, 1f, 0.6f);
		updateLamp();
	}

	private void repair() {
		entityData.set(BROKEN, false);
		mustCharge = false;
		setHealth(getMaxHealth());
		entityData.set(BATTERY, Math.max(getBattery(), maxBattery() / 2));
		dockRetryAt = 0;
		playSound(SoundEvents.ANVIL_USE, 0.5f, 1.6f);
		updateLamp();
	}

	/**
	 * Sin batería no se apaga. A cargar va a su paso normal (si no, los monstruos lo alcanzan); solo arrastra los
	 * pies cuando no tiene ninguna base a la que ir.
	 */
	protected double tired() {
		return getBattery() <= 0 && findStation() == null ? 0.65 : 1.0;
	}

	@Override
	protected boolean isImmobile() {
		return isBroken() || getReviveTime(0f) >= 0f || super.isImmobile();
	}

	/**
	 * Los monstruos de alrededor que no tengan otra presa van a por él. Ni creepers (volarían las máquinas)
	 * ni los neutrales. Roto o dentro de la base le dejan en paz.
	 */
	private void drawAggro() {
		boolean fair = !isBroken() && getDock() == 0;
		for (net.minecraft.world.entity.Mob mob : level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, getBoundingBox().inflate(16.0, 8.0, 16.0))) {
			if (!(mob instanceof net.minecraft.world.entity.monster.Enemy) || mob instanceof net.minecraft.world.entity.monster.Creeper
					|| mob instanceof net.minecraft.world.entity.NeutralMob) {
				continue;
			}
			if (!fair && mob.getTarget() == this) {
				mob.setTarget(null);
			} else if (fair && mob.getTarget() == null && mob.hasLineOfSight(this)) {
				mob.setTarget(this);
			}
		}
	}

	protected void updateLamp() {
		BlockState state = level().getBlockState(beacon);
		if (state.getBlock() instanceof RobotBeaconBlock) {
			int lamp = isBroken() ? 2 : !waiting && (getActivity() == 1 || getDock() == 0 && !getNavigation().isDone()) ? 1 : 0;
			if (state.getValue(RobotBeaconBlock.LAMP) != lamp) {
				level().setBlock(beacon, state.setValue(RobotBeaconBlock.LAMP, lamp), 2);
			}
		}
	}

	/** Su baliza ya no está: el robot se va. */
	public void vanish() {
		releaseTurn();
		if (level() instanceof ServerLevel server) {
			server.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, getX(), getY() + 0.4, getZ(), 8, 0.3, 0.3, 0.3, 0.02);
			playSound(SoundEvents.COPPER_BREAK, 1f, 1f);
		}
		discard();
	}

	protected void releaseTurn() {
		if (base != null && level().getBlockEntity(base) instanceof ChargerBlockEntity be) {
			be.release(this);
		}
	}

	/** Camina como cualquier criatura, pero sus rutas rodean las estaciones. */
	@Override
	protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
		return new net.minecraft.world.entity.ai.navigation.GroundPathNavigation(this, level) {
			@Override
			protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxVisitedNodes) {
				nodeEvaluator = new net.minecraft.world.level.pathfinder.WalkNodeEvaluator() {
					@Override
					public net.minecraft.world.level.pathfinder.PathType getPathType(net.minecraft.world.level.pathfinder.PathfindingContext context, int x, int y, int z) {
						// Las estaciones y balizas se rodean, también los ejes y tuberías en vertical (no se trepa por
						// ellos), lo que es alto sin llegar a bloque entero y los sitios donde ya se ha atascado.
						BlockPos here = new BlockPos(x, y, z);
						if (blocksWay(level, here)) {
							return net.minecraft.world.level.pathfinder.PathType.BLOCKED;
						}
						return super.getPathType(context, x, y, z);
					}
				};
				return new net.minecraft.world.level.pathfinder.PathFinder(nodeEvaluator, maxVisitedNodes);
			}
		};
	}

	/** No se puede pasar andando por esa casilla. */
	protected boolean blocksWay(Level level, BlockPos pos) {
		return isObstacle(level, pos) || isObstacle(level, pos.below()) || inTheWay(level, pos);
	}

	/** Ni andando ni volando: algo alto, o un sitio donde ya se ha atascado. */
	protected boolean inTheWay(Level level, BlockPos pos) {
		Long until = avoided.get(pos);
		return until != null && until > level.getGameTime() || isTall(level, pos, 0.75) || isTall(level, pos.below(), 1.0);
	}

	/**
	 * Pieza del mod que sube más de {@code height} en su casilla. Como no son bloques enteros, el juego las daría
	 * por huecos libres y los robots intentarían atravesarlas saltando (las de dos de alto, sin conseguirlo nunca).
	 */
	private static boolean isTall(Level level, BlockPos pos, double height) {
		BlockState state = level.getBlockState(pos);
		if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("copperworks")) {
			return false;
		}
		var shape = state.getCollisionShape(level, pos);
		return !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) > height + 1e-3;
	}

	/** ¿Saltando llegaría a pasar? Hay sitio encima de él y, a esa altura, también por delante. */
	private boolean canHop() {
		net.minecraft.world.phys.Vec3 forward = net.minecraft.world.phys.Vec3.directionFromRotation(0f, getYRot());
		net.minecraft.world.phys.AABB up = getBoundingBox().move(0.0, 1.2, 0.0).deflate(0.02);
		return level().noCollision(this, up) && level().noCollision(this, up.move(forward.x * 0.35, 0.0, forward.z * 0.35));
	}

	/** Casillas donde se ha atascado, y hasta cuándo las rodea. */
	private final Map<BlockPos, Long> avoided = new HashMap<>();
	private net.minecraft.world.phys.Vec3 bumpedAt = net.minecraft.world.phys.Vec3.ZERO;
	private int bumps;

	/** Lleva un rato chocando en el mismo sitio: apunta lo que tiene delante y busca otro camino. */
	private void noteBump(boolean canHop) {
		if (position().subtract(bumpedAt).horizontalDistanceSqr() > 0.5) {
			bumpedAt = position();
			bumps = 0;
			return;
		}
		// Contra algo que no puede saltar se rinde enseguida; saltando se le dan unos cuantos intentos.
		if (++bumps < (canHop ? 40 : 8)) {
			return;
		}
		bumps = 0;
		net.minecraft.world.phys.Vec3 forward = net.minecraft.world.phys.Vec3.directionFromRotation(0f, getYRot());
		double reach = getBbWidth() / 2 + 0.3;
		BlockPos ahead = BlockPos.containing(getX() + forward.x * reach, getY() + 0.1, getZ() + forward.z * reach);
		if (ahead.equals(blockPosition())) {
			ahead = ahead.relative(getDirection());
		}
		long now = level().getGameTime();
		avoided.values().removeIf(until -> until < now);
		avoided.put(ahead, now + 600);
		getNavigation().stop();
		getMoveControl().setWait();
	}

	private boolean nextToStation() {
		return level().getBlockStates(getBoundingBox().inflate(0.3, 0.0, 0.3))
				.anyMatch(s -> s.getBlock() instanceof ChargerBlock || s.getBlock() instanceof RobotBeaconBlock);
	}

	/** Si aun así acaba subido a una estación (un salto, un empujón), baja a su puerta. */
	private void leaveRoof() {
		BlockPos feet = blockPosition();
		BlockState state = level().getBlockState(feet);
		if (!(state.getBlock() instanceof ChargerBlock) || getY() - feet.getY() < 0.3) {
			feet = feet.below();
			state = level().getBlockState(feet);
			if (!(state.getBlock() instanceof ChargerBlock) || getY() - feet.getY() < 0.3) {
				return;
			}
		}
		BlockPos hangar = ChargerBlock.hangarOf(state, feet);
		BlockPos front = hangar.relative(state.getValue(ChargerBlock.FACING));
		getNavigation().stop();
		snapTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, getYRot(), 0f);
	}

	private static final byte EVENT_POKE = 100;
	private static final byte EVENT_ANGRY = 101;
	/** Toques seguidos (menos de segundo y medio entre uno y otro) que le hacen enfadar. */
	private static final int POKES_TO_ANGER = 5;
	public static final int ANGRY_DURATION = 36;

	private int pokes;
	private long lastPoke;
	private int angryTicks;
	/** Solo en el cliente, para animar: cuándo empezó cada reacción. */
	private int pokeStart = -1000;
	private int angryStart = -1000;

	/** Clic derecho con la mano vacía: se encoge como aplastado; si se insiste, se enfada y echa humo. */
	private void poke(Player player) {
		long now = level().getGameTime();
		pokes = now - lastPoke <= 30 ? pokes + 1 : 1;
		lastPoke = now;
		if (angryTicks > 0) {
			// Ya enfadado: la animación va una sola vez por tanda de toques.
			playSound(SoundEvents.COPPER_HIT, 1f, 0.6f);
		} else if (pokes >= POKES_TO_ANGER) {
			level().broadcastEntityEvent(this, EVENT_ANGRY);
			playSound(SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.4f);
			player.sendOverlayMessage(Component.translatable("message.copperworks.robot_angry"));
			angryTicks = ANGRY_DURATION;
			pokes = 0;
		} else {
			level().broadcastEntityEvent(this, EVENT_POKE);
			// Cada toque seguido suena un poco más agudo.
			playSound(SoundEvents.COPPER_HIT, 1f, 1.1f + 0.15f * pokes);
			player.sendOverlayMessage(Component.translatable(base == null ? "message.copperworks.robot_no_station" : "message.copperworks.robot_battery", getBattery(), maxBattery()));
		}
		if (getDock() == 0) {
			getLookControl().setLookAt(player);
		}
	}

	/** Mientras dura el enfado se planta y echa humo por la cabeza. */
	private void tickAnger(ServerLevel server) {
		// Segundos desde que empezó: el humo sale entre 0,1 y 1,3.
		int elapsed = ANGRY_DURATION - angryTicks;
		angryTicks--;
		if (getDock() == 0) {
			getNavigation().stop();
		}
		if (elapsed >= 2 && elapsed <= 26 && elapsed % 3 == 2) {
			server.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, getX(), getY() + 0.9, getZ(), 3, 0.12, 0.05, 0.12, 0.02);
		}
		if (elapsed >= 2 && elapsed <= 26 && elapsed % 12 == 2) {
			server.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0, getZ(), 2, 0.1, 0.05, 0.1, 0.01);
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_POKE) {
			pokeStart = tickCount;
		} else if (id == EVENT_ANGRY) {
			angryStart = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	/** Segundos desde el último toque, o -1 si ya no se anima. */
	public float getPokeTime(float partialTick) {
		float t = (tickCount - pokeStart + partialTick) / 20f;
		return t < 0.7f ? t : -1f;
	}

	/** Segundos que lleva enfadado, o -1 si está tranquilo. */
	public float getAngryTime(float partialTick) {
		return tickCount - angryStart < ANGRY_DURATION ? (tickCount - angryStart + partialTick) / 20f : -1f;
	}

	/** Lo que no se puede pisar ni cruzar: estaciones, balizas y piezas finas que ocupan el bloque de abajo arriba. */
	private static boolean isObstacle(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof ChargerBlock || state.getBlock() instanceof RobotBeaconBlock) {
			return true;
		}
		boolean thin = state.getBlock() instanceof dev.copperworks.block.ShaftBlock || state.getBlock() instanceof dev.copperworks.block.ElbowBlock
				|| state.getBlock() instanceof dev.copperworks.block.WaterPipeBlock;
		if (!thin) {
			return false;
		}
		var shape = state.getCollisionShape(level, pos);
		return !shape.isEmpty() && shape.max(net.minecraft.core.Direction.Axis.Y) > 0.8;
	}

	/** Ticks seguidos sin avanzar subido a una máquina, lo que queda del salto para bajarse e intentos de bajar. */
	private int perchedTicks;
	private int hopTicks;
	private int perchTries;
	private net.minecraft.world.phys.Vec3 perchedAt = net.minecraft.world.phys.Vec3.ZERO;

	private static boolean isMachine(BlockState state) {
		return state.getBlock() instanceof dev.copperworks.kinetic.KineticBlock && !(state.getBlock() instanceof ChargerBlock)
				|| state.getBlock() instanceof dev.copperworks.block.WaterPipeBlock || state.getBlock() instanceof RobotBeaconBlock;
	}

	/**
	 * Si se queda parado encima de una máquina o tubería, se baja al suelo. Primero rodando y, solo si así no
	 * puede, con un saltito corto. Mientras va avanzando por encima no se toca: está cruzando.
	 */
	private void hopOffMachines() {
		BlockPos feet = blockPosition();
		boolean perched = isMachine(level().getBlockState(feet)) && getY() - feet.getY() > 0.3
				|| isMachine(level().getBlockState(feet.below())) && getY() - feet.getY() < 0.9;
		// Si está limpiando desde ahí arriba, se le deja terminar.
		if (!perched || entityData.get(ACTIVITY) == 1) {
			perchedTicks = 0;
			perchTries = 0;
			return;
		}
		if (perchedTicks == 0 || position().subtract(perchedAt).horizontalDistanceSqr() > 0.25) {
			perchedAt = position();
			perchedTicks = 1;
			return;
		}
		if (++perchedTicks < 30) {
			return;
		}
		perchedTicks = 0;
		BlockPos spot = groundNear(feet);
		if (spot == null) {
			return;
		}
		getNavigation().stop();
		double dx = spot.getX() + 0.5 - getX();
		double dz = spot.getZ() + 0.5 - getZ();
		if (perchTries++ == 0) {
			getMoveControl().setWantedPosition(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
		} else {
			// En el aire avanza en total unas 7 veces la velocidad de salida; se limita para que no salga disparado.
			double length = Math.max(1e-3, Math.sqrt(dx * dx + dz * dz));
			double speed = Math.min(0.18, length / 7.0);
			setDeltaMovement(dx / length * speed, 0.4, dz / length * speed);
			needsSync = true;
		}
		hopTicks = 20;
	}

	/** El hueco de suelo libre más cercano, igual de alto o más bajo. */
	private BlockPos groundNear(BlockPos from) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(from.offset(-3, -6, -3), from.offset(3, 0, 3))) {
			BlockPos under = p.below();
			BlockState floor = level().getBlockState(under);
			if (isMachine(floor) || floor.getBlock() instanceof ChargerBlock || !floor.isFaceSturdy(level(), under, net.minecraft.core.Direction.UP)
					|| !level().getBlockState(p).getCollisionShape(level(), p).isEmpty() || !level().getFluidState(p).isEmpty()) {
				continue;
			}
			double dist = distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
			if (dist < bestDist) {
				bestDist = dist;
				best = p.immutable();
			}
		}
		return best;
	}

	/** Ticks queriendo ir a un sitio sin avanzar antes de darse por atascado (12 segundos). */
	private static final int STUCK_AFTER = 240;
	private net.minecraft.world.phys.Vec3 stuckGoal;
	private net.minecraft.world.phys.Vec3 stuckAnchor;
	private double stuckBest;
	private int stuckTicks;

	/**
	 * Se llama cada tick mientras intenta llegar a {@code goal}. Verdadero si lleva un rato sin acercarse ni
	 * moverse del sitio (encajado entre tuberías, encerrado, sin camino...).
	 */
	protected boolean stuck(net.minecraft.world.phys.Vec3 goal) {
		double distance = position().distanceTo(goal);
		if (stuckGoal == null || stuckGoal.distanceToSqr(goal) > 0.25 || distance < stuckBest - 0.5 || position().distanceToSqr(stuckAnchor) > 4.0) {
			if (stuckGoal == null || stuckGoal.distanceToSqr(goal) > 0.25 || distance < stuckBest) {
				stuckBest = distance;
			}
			stuckGoal = goal;
			stuckAnchor = position();
			stuckTicks = 0;
			return false;
		}
		if (++stuckTicks < STUCK_AFTER) {
			return false;
		}
		stuckGoal = null;
		return true;
	}

	/** Se desatasca: aparece en {@code spot}, o junto a su baliza si allí no cabe. */
	protected void unstick(net.minecraft.world.phys.Vec3 spot) {
		net.minecraft.world.phys.Vec3 to = level().noCollision(this, getDimensions(getPose()).makeBoundingBox(spot).deflate(0.01))
				? spot : RobotBeaconBlockEntity.spot(level(), beacon);
		ServerLevel server = (ServerLevel) level();
		server.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, getX(), getY() + 0.4, getZ(), 10, 0.3, 0.3, 0.3, 0.02);
		getNavigation().stop();
		getMoveControl().setWait();
		noPhysics = false;
		snapTo(to.x, to.y, to.z, getYRot(), 0f);
		setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		server.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, to.x, to.y + 0.4, to.z, 10, 0.3, 0.3, 0.3, 0.02);
		playSound(SoundEvents.CHORUS_FRUIT_TELEPORT, 0.6f, 1.4f);
	}

	/** Botón de la base: vuelve a su baliza y olvida lo que estaba haciendo, sin perder su óxido ni su batería. */
	public void resetPosition() {
		goalSelector.getAvailableGoals().forEach(net.minecraft.world.entity.ai.goal.WrappedGoal::stop);
		getNavigation().stop();
		endDock();
		ignored.clear();
		stuckGoal = null;
		dockRetryAt = 0;
		perchedTicks = 0;
		hopTicks = 0;
		snapTo(RobotBeaconBlockEntity.spot(level(), beacon), getYRot(), 0f);
		setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
	}

	/** Para los comandos de limpiar y encerar. */
	public void setOxidation(int stage, boolean waxed) {
		entityData.set(STAGE, stage);
		entityData.set(WAXED, waxed);
		if (!waxed) {
			setPaint(null);
		}
	}

	public int getBattery() {
		return entityData.get(BATTERY);
	}

	/** El color con el que está pintado, o null. */
	public net.minecraft.world.item.DyeColor getPaint() {
		int id = entityData.get(PAINT);
		return id < 0 ? null : net.minecraft.world.item.DyeColor.byId(id);
	}

	public void setPaint(net.minecraft.world.item.DyeColor color) {
		entityData.set(PAINT, color == null ? -1 : color.getId());
	}

	public boolean isWaxed() {
		return entityData.get(WAXED);
	}

	public int getStage() {
		return entityData.get(STAGE);
	}

	/** Segundo de la animación de salto (0 a 0,9) o -1 si no está saltando. */
	public float getJumpTime(float partialTick) {
		if (airTicks >= 3) {
			return Math.min(0.48f, (airTicks + partialTick) / 20f);
		}
		if (landTicks >= 0) {
			return Math.min(0.9f, 0.48f + (landTicks + partialTick) / 20f);
		}
		return -1f;
	}

	public int getDock() {
		return entityData.get(DOCK);
	}

	/** Segundos desde que empezó la fase actual del acoplamiento. */
	public float getDockTime(float partialTick) {
		// El cambio de fase llega del servidor antes de que aiStep lo apunte: hasta entonces acaba de empezar.
		return getDock() != lastDock ? 0f : Math.max(0f, (tickCount - dockStart + partialTick) / 20f);
	}

	private int lastDock;
	private int dockStart;
	private int dockTimer;

	private void setDock(int phase) {
		entityData.set(DOCK, phase);
		dockTimer = 0;
	}

	/** Deja de acoplarse y vuelve a la física normal. */
	protected void endDock() {
		if (getDock() != 0) {
			entityData.set(DOCK, 0);
		}
		noPhysics = false;
		setNoGravity(false);
	}

	private void moveDock(net.minecraft.world.phys.Vec3 to, float yaw, double speed) {
		net.minecraft.world.phys.Vec3 here = position();
		net.minecraft.world.phys.Vec3 delta = new net.minecraft.world.phys.Vec3(to.x - here.x, to.y - here.y, to.z - here.z);
		double len = delta.length();
		net.minecraft.world.phys.Vec3 next = len <= speed ? to : here.add(delta.scale(speed / len));
		snapTo(next.x, next.y, next.z, yaw, 0f);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
	}

	/** Máquina de estados de la carga: va a la puerta, entra, se da la vuelta, carga y sale. */
	private void tickDock(BlockPos st, BlockState sst, WorkGoal goal) {
		net.minecraft.core.Direction facing = sst.getValue(ChargerBlock.FACING);
		net.minecraft.world.phys.Vec3 park = ChargerBlock.parkedPos(st, facing);
		net.minecraft.world.phys.Vec3 front = new net.minecraft.world.phys.Vec3(st.getX() + 0.5 + facing.getStepX(), st.getY(), st.getZ() + 0.5 + facing.getStepZ());
		float inYaw = facing.getOpposite().toYRot();
		float outYaw = facing.toYRot();
		int dock = getDock();
		dockTimer++;
		switch (dock) {
			case 0 -> {
				entityData.set(ACTIVITY, 0);
				if (position().distanceToSqr(park) < 0.1) {
					// Ya está dentro (por ejemplo recién aparecido): se queda cargando.
					getNavigation().stop();
					noPhysics = true;
					setNoGravity(true);
					snapTo(park.x, park.y, park.z, outYaw, 0f);
					onParked();
					setDock(3);
					return;
				}
				if (reachDoor(front, facing)) {
					getNavigation().stop();
					noPhysics = true;
					setNoGravity(true);
					setDock(1);
				}
				// 30 segundos sin llegar a la puerta (tapada o a otra altura): lo deja para dentro de 30.
				if (getDock() == 0 && dockTimer > 600) {
					dockRetryAt = level().getGameTime() + 600;
					getNavigation().stop();
					dockTimer = 0;
					goal.finishCharging();
				}
			}
			case 1 -> {
				moveDock(park, inYaw, has(Upgrade.SPEED) ? 0.1 : 0.06);
				if (position().distanceToSqr(park) < 1e-4) {
					setDock(2);
				}
			}
			case 2 -> {
				float yaw = net.minecraft.util.Mth.approachDegrees(getYRot(), outYaw, 12f);
				snapTo(park.x, park.y, park.z, yaw, 0f);
				setYHeadRot(yaw);
				setYBodyRot(yaw);
				if (Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - outYaw)) < 1f) {
					setDock(3);
				}
			}
			case 3 -> {
				moveDock(park, outYaw, 1.0);
				entityData.set(ACTIVITY, 2);
				if (dockTimer >= 20) {
					setDock(4);
				}
			}
			case 4 -> {
				moveDock(park, outYaw, 1.0);
				float power = Kinetics.pace(level().getBlockEntity(st));
				chargeProgress += power * chargeRate();
				if (chargeProgress >= 40) {
					chargeProgress = 0;
					entityData.set(BATTERY, Math.min(maxBattery(), getBattery() + 1));
				}
				// En la base se le va quitando el óxido: una etapa cada 5 segundos.
				if (getStage() > 0 && power > 0 && dockTimer % 100 == 0) {
					entityData.set(STAGE, getStage() - 1);
					applySpeed();
					playSound(SoundEvents.AXE_SCRAPE, 0.8f, 1.3f);
					level().levelEvent(null, 3005, blockPosition(), 0);
				}
				if (dockTimer % 40 == 0) {
					heal(1f);
				}
				boolean full = getBattery() >= maxBattery() && getStage() == 0 && getHealth() >= getMaxHealth();
				if (getBattery() >= maxBattery() / 2) {
					mustCharge = false;
				}
				boolean noPower = power == 0 && getBattery() > 0;
				boolean dirty = getBattery() >= 10 && dockTimer % 20 == 0 && !badlyHurt() && (urgent() || findWork(beacon) != null);
				if (full || noPower || dirty) {
					setDock(5);
				}
			}
			case 5 -> {
				moveDock(park, outYaw, 1.0);
				if (dockTimer >= 12) {
					setDock(6);
				}
			}
			default -> {
				entityData.set(ACTIVITY, 0);
				moveDock(front, outYaw, has(Upgrade.SPEED) ? 0.1 : 0.06);
				if (position().distanceToSqr(front) < 1e-4) {
					endDock();
					goal.finishCharging();
				}
			}
		}
	}

	/** Va hacia la puerta de la base; verdadero cuando ya puede entrar. */
	protected boolean reachDoor(net.minecraft.world.phys.Vec3 front, net.minecraft.core.Direction facing) {
		double dx = getX() - front.x;
		double dz = getZ() - front.z;
		if (dx * dx + dz * dz < 0.12 && Math.abs(getY() - front.y) < 1.2) {
			return true;
		}
		if (dx * dx + dz * dz < 4.0 && Math.abs(getY() - front.y) < 1.2
				// Solo si está del lado de la puerta: desde detrás iría contra la pared.
				&& dx * facing.getStepX() + dz * facing.getStepZ() > -0.7) {
			// Ya está pegado a la puerta: el pathfinder se da por satisfecho, así que lo guiamos directo.
			getNavigation().stop();
			getMoveControl().setWantedPosition(front.x, front.y, front.z, 0.8);
		} else if (getNavigation().isDone() || tickCount % 60 == 0) {
			getNavigation().moveTo(front.x, front.y, front.z, 1.0);
		}
		return false;
	}

	/** Sitio de espera: dos bloques por delante de la puerta y a un lado. */
	protected void waitBy(BlockPos station, BlockState state) {
		net.minecraft.core.Direction facing = state.getValue(ChargerBlock.FACING);
		BlockPos spot = station.relative(facing, 3).relative(facing.getClockWise(), 1 + Math.floorMod(getId(), 2));
		entityData.set(ACTIVITY, 0);
		if (spot.distToCenterSqr(position()) > 2.0 && (getNavigation().isDone() || tickCount % 60 == 0)) {
			getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
		}
	}

	private boolean isInside(BlockPos hangar) {
		return Math.abs(getX() - hangar.getX() - 0.5) < 0.6 && Math.abs(getZ() - hangar.getZ() - 0.5) < 0.6 && Math.abs(getY() - hangar.getY()) < 1.0;
	}

	private void leaveHangar(BlockPos hangar) {
		BlockState state = level().getBlockState(hangar);
		if (!(state.getBlock() instanceof ChargerBlock)) {
			return;
		}
		net.minecraft.core.Direction facing = state.getValue(ChargerBlock.FACING);
		net.minecraft.world.phys.Vec3 park = ChargerBlock.parkedPos(hangar, facing);
		getNavigation().stop();
		noPhysics = true;
		setNoGravity(true);
		snapTo(park.x, park.y, park.z, facing.toYRot(), 0f);
		setDock(6);
	}

	public int getActivity() {
		return entityData.get(ACTIVITY);
	}

	/** Sale del hangar por la puerta sin esperar a la carga. Verdadero mientras aún está saliendo. */
	protected boolean stepOut() {
		BlockPos hangar = findStation();
		if (hangar == null) {
			return false;
		}
		BlockState state = level().getBlockState(hangar);
		if (!(state.getBlock() instanceof ChargerBlock) || getDock() == 0 && !isInside(hangar)) {
			return false;
		}
		net.minecraft.core.Direction facing = state.getValue(ChargerBlock.FACING);
		net.minecraft.world.phys.Vec3 front = new net.minecraft.world.phys.Vec3(hangar.getX() + 0.5 + facing.getStepX(), hangar.getY(), hangar.getZ() + 0.5 + facing.getStepZ());
		if (getDock() == 0) {
			leaveHangar(hangar);
		}
		moveDock(front, facing.toYRot(), has(Upgrade.SPEED) ? 0.2 : 0.12);
		if (position().distanceToSqr(front) < 1e-4) {
			endDock();
		}
		return true;
	}

	@Override
	protected void registerGoals() {
		// El trabajo manda: si no, la vuelta "a casa" le cortaría el camino hasta una base lejana.
		goalSelector.addGoal(0, new WorkGoal(this));
		goalSelector.addGoal(2, idleGoal());
		goalSelector.addGoal(1, new TiredHomeGoal());
		if (keepsHome()) {
			goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal(this, 0.8));
		}
		goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, Player.class, 6.0f));
	}

	/** Sin batería y sin base a la que ir, vuelve despacio junto a su baliza y espera allí. */
	private class TiredHomeGoal extends net.minecraft.world.entity.ai.goal.Goal {
		TiredHomeGoal() {
			setFlags(java.util.EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return beacon != null && getBattery() <= 0 && getDock() == 0 && !isBroken() && beacon.distToCenterSqr(position()) > 6.0
					&& (findStation() == null || level().getGameTime() < dockRetryAt);
		}

		@Override
		public void start() {
			getNavigation().moveTo(beacon.getX() + 0.5, beacon.getY(), beacon.getZ() + 0.5, 1.0);
		}

		@Override
		public boolean canContinueToUse() {
			return canUse() && !getNavigation().isDone();
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	protected void applySpeed() {
		var attr = getAttribute(Attributes.MOVEMENT_SPEED);
		if (attr != null) {
			attr.setBaseValue(0.25 * (1.0 - 0.2 * getStage()) * (has(Upgrade.SPEED) ? 1.5 : 1.0) * tired());
		}
	}

	// En la base va sin gravedad ni choques: cualquier empujón (una flecha) se lo llevaría volando sin parar.
	@Override
	public void knockback(double strength, double x, double z) {
		if (getDock() == 0 && !isBroken()) {
			super.knockback(strength, x, z);
		}
	}

	@Override
	public boolean isPushable() {
		return getDock() == 0 && !isBroken() && super.isPushable();
	}

	// Roto es chatarra en el suelo: nadie lo mueve y los monstruos lo dejan en paz.
	@Override
	public void push(net.minecraft.world.entity.Entity other) {
		if (!isBroken()) {
			super.push(other);
		}
	}

	@Override
	public void push(double x, double y, double z) {
		if (!isBroken()) {
			super.push(x, y, z);
		}
	}

	@Override
	protected void pushEntities() {
		if (!isBroken()) {
			super.pushEntities();
		}
	}

	@Override
	public boolean isPushedByFluid() {
		return !isBroken() && super.isPushedByFluid();
	}

	@Override
	public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
		return isBroken() || super.ignoreExplosion(explosion);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isBroken() && super.canBeSeenAsEnemy();
	}

	@Override
	public void aiStep() {
		if (!level().isClientSide() && getDock() != 0) {
			setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		}
		super.aiStep();
		if (getDock() != lastDock) {
			lastDock = getDock();
			dockStart = tickCount;
		}
		if (!onGround() && !isInWater()) {
			airTicks++;
			landTicks = -1;
		} else {
			if (airTicks >= 3) {
				landTicks = 0;
			} else if (landTicks >= 0 && ++landTicks > 18) {
				landTicks = -1;
			}
			airTicks = 0;
			if (landTicks >= 0 && landTicks <= 18) {
				landTicks++;
			}
		}
		if (!level().isClientSide() && tickCount % 20 == 0) {
			if (!checkBeacon()) {
				return;
			}
			applyUpgrades();
			drawAggro();
		}
		trackBroken();
		// Las chispas del momento en que se rompe.
		if (level() instanceof ServerLevel sparks && isBroken() && tickCount - brokenStart < 10) {
			sparks.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.6, getZ(), 4, 0.25, 0.2, 0.25, 0.15);
		}
		if (!level().isClientSide() && walks() && onGround() && getDock() == 0 && !isBroken()) {
			leaveRoof();
			hopOffMachines();
		}
		if (!level().isClientSide() && hopTicks > 0) {
			// En pleno salto nada le marca otro camino.
			hopTicks--;
			getNavigation().stop();
		}
		// Si choca contra un bloque mientras camina, salta (sube escalones de un bloque). Contra una estación no, ni
		// contra algo que no pueda superar.
		if (!level().isClientSide() && getDock() == 0 && horizontalCollision && !getNavigation().isDone() && !nextToStation()) {
			boolean canHop = walks() && canHop();
			if (onGround() && canHop) {
				getJumpControl().jump();
			}
			noteBump(canHop);
		}
		if (angryTicks > 0 && !isBroken() && level() instanceof ServerLevel server) {
			tickAnger(server);
		}
		if (level() instanceof ServerLevel server) {
			// Envejece como el cobre: de vez en cuando sube una etapa (la cera lo impide).
			if (!entityData.get(WAXED) && getStage() < 3 && random.nextInt(6000) == 0) {
				entityData.set(STAGE, getStage() + 1);
				applySpeed();
			}
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (isBroken() && stack.is(dev.copperworks.registry.ModItems.COPPER_WRENCH)) {
			if (!level().isClientSide()) {
				repair();
			}
			return InteractionResult.SUCCESS;
		}
		if (isBroken() && stack.isEmpty()) {
			if (!level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.copperworks.robot_broken"));
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(Items.HONEYCOMB) && !entityData.get(WAXED)) {
			entityData.set(WAXED, true);
			playSound(SoundEvents.HONEYCOMB_WAX_ON, 1f, 1f);
			level().levelEvent(3003, blockPosition(), 0);
			if (!player.hasInfiniteMaterials()) {
				stack.shrink(1);
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(ItemTags.AXES) && (entityData.get(WAXED) || getStage() > 0)) {
			if (entityData.get(WAXED)) {
				entityData.set(WAXED, false);
				setPaint(null);
				playSound(SoundEvents.AXE_WAX_OFF, 1f, 1f);
			} else {
				entityData.set(STAGE, getStage() - 1);
				applySpeed();
				playSound(SoundEvents.AXE_SCRAPE, 1f, 1f);
			}
			if (!level().isClientSide()) {
				stack.hurtAndBreak(1, player, hand);
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.isEmpty()) {
			if (!level().isClientSide()) {
				poke(player);
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		// /kill y el vacío lo quitan del todo (la baliza saca otro). El resto de golpes no lo destruyen: lo rompen.
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (isBroken()) {
			return false;
		}
		if (amount >= getHealth()) {
			breakDown();
			return true;
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		// Solo suelta el propio robot (en die).
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Battery", getBattery());
		output.putInt("Stage", getStage());
		output.putBoolean("Waxed", entityData.get(WAXED));
		output.putInt("Paint", entityData.get(PAINT));
		output.putBoolean("Broken", isBroken());
		if (beacon != null) {
			output.store("Beacon", BlockPos.CODEC, beacon);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(BATTERY, in.getIntOr("Battery", MAX_BATTERY));
		entityData.set(STAGE, in.getIntOr("Stage", 0));
		entityData.set(WAXED, in.getBooleanOr("Waxed", false));
		entityData.set(PAINT, in.getIntOr("Paint", -1));
		entityData.set(BROKEN, in.getBooleanOr("Broken", false));
		in.read("Beacon", BlockPos.CODEC).ifPresent(this::setBeacon);
		applySpeed();
		noPhysics = false;
		setNoGravity(false);
	}

	// ------------------------------------------------------------ comportamiento

	private static boolean isOxidized(BlockState state) {
		return state.hasProperty(Oxidation.STAGE) && state.hasProperty(Oxidation.WAXED)
				&& state.getValue(Oxidation.STAGE) > 0 && !state.getValue(Oxidation.WAXED)
				&& net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("copperworks");
	}

	/** Camina hasta un hueco libre al lado de ese bloque (los bloques macizos no se pueden pisar). */
	protected void approach(BlockPos block) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (int dy = 1; dy >= -2; dy--) {
			for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos p = block.relative(side).offset(0, dy, 0);
				if (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty()
						|| !level().getBlockState(p.above()).getCollisionShape(level(), p.above()).isEmpty()
						|| level().getBlockState(p.below()).getCollisionShape(level(), p.below()).isEmpty()) {
					continue;
				}
				double d = p.distSqr(blockPosition());
				if (d < bestDist) {
					bestDist = d;
					best = p;
				}
			}
		}
		if (best != null) {
			getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.0);
		}
	}

	/** La baliza es su razón de ser: sin ella desaparece. De ella sale también cuál es su base. */
	private boolean checkBeacon() {
		if (beacon == null) {
			discard();
			return false;
		}
		if (level().isLoaded(beacon)) {
			if (!(level().getBlockEntity(beacon) instanceof RobotBeaconBlockEntity be)) {
				vanish();
				return false;
			}
			// Lo eliminaron desde la baliza estando él sin cargar.
			if (be.type() == null || be.type().entity() != getType()) {
				vanish();
				return false;
			}
			if (be.base() == null || !be.base().equals(base)) {
				// Si le cambian de base estando dentro del hangar, sale a su baliza.
				if (base != null && (getDock() != 0 || level().isLoaded(base) && findStation() != null && isInside(base))) {
					resetPosition();
				}
				releaseTurn();
				base = be.base();
			}
		}
		return true;
	}

	/** El hangar de su base, si está cargado. */
	protected BlockPos findStation() {
		if (base == null || !level().isLoaded(base)) {
			return null;
		}
		BlockState state = level().getBlockState(base);
		return state.getBlock() instanceof ChargerBlock && state.getValue(ChargerBlock.PART) == ChargerBlock.Part.HANGAR ? base : null;
	}

	private BlockPos findDirty(BlockPos centre) {
		long now = level().getGameTime();
		ignored.values().removeIf(until -> until < now);
		int radius = radius();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-radius, -radius / 2, -radius), centre.offset(radius, radius / 2, radius))) {
			if (ignored.containsKey(p) || p.distSqr(centre) > (radius - 1) * (radius - 1) || !isOxidized(level().getBlockState(p))) {
				continue;
			}
			// La prensa mide dos bloques: se trabaja siempre sobre la mitad de abajo.
			if (level().getBlockState(p).getBlock() instanceof dev.copperworks.block.PressBlock && !p.equals(dev.copperworks.block.PressBlock.lowerOf(level(), p))) {
				continue;
			}
			double d = p.distSqr(blockPosition());
			if (d < bestDist) {
				bestDist = d;
				best = p.immutable();
			}
		}
		return best;
	}

	/** Máximo de piezas que la mejora en cadena limpia de una vez. */
	private static final int CHAIN_LIMIT = 64;
	/** Con la mejora de autonomía solo se gasta una de cada dos limpiezas. */
	private boolean freeClean;

	protected void spendBattery() {
		if (has(Upgrade.AUTONOMY)) {
			freeClean = !freeClean;
			if (freeClean) {
				return;
			}
		}
		entityData.set(BATTERY, Math.max(0, getBattery() - 1));
		if (getBattery() == 0) {
			applySpeed();
		}
	}

	/** Quita una etapa de óxido a la pieza y, con la mejora en cadena, a todas las iguales conectadas. */
	private void clean(BlockPos target) {
		if (!has(Upgrade.CHAIN)) {
			scrape(target);
			return;
		}
		net.minecraft.world.level.block.Block type = level().getBlockState(target).getBlock();
		java.util.Set<BlockPos> seen = new java.util.HashSet<>();
		java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
		seen.add(target);
		queue.add(target);
		int cleaned = 0;
		while (!queue.isEmpty() && cleaned < CHAIN_LIMIT) {
			BlockPos p = queue.poll();
			BlockState state = level().getBlockState(p);
			boolean upperPress = state.getBlock() instanceof dev.copperworks.block.PressBlock && !p.equals(dev.copperworks.block.PressBlock.lowerOf(level(), p));
			if (!upperPress) {
				if (isOxidized(state)) {
					scrape(p);
				}
				cleaned++;
			}
			// Vecinas directas y las de un bloque arriba o abajo en diagonal (cintas en cuesta).
			for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
				BlockPos next = p.relative(side);
				BlockPos[] around = side.getAxis().isVertical() ? new BlockPos[] {next} : new BlockPos[] {next, next.above(), next.below()};
				for (BlockPos n : around) {
					if (level().isLoaded(n) && level().getBlockState(n).getBlock() == type && seen.add(n.immutable())) {
						queue.add(n.immutable());
					}
				}
			}
		}
	}

	private void scrape(BlockPos pos) {
		BlockState state = level().getBlockState(pos);
		int stage = state.getValue(Oxidation.STAGE) - 1;
		BlockState next = state.setValue(Oxidation.STAGE, stage);
		if (stage == 0 && has(Upgrade.WAX)) {
			next = next.setValue(Oxidation.WAXED, true);
		}
		level().setBlock(pos, next, 3);
		if (state.getBlock() instanceof dev.copperworks.block.PressBlock) {
			dev.copperworks.block.PressBlock.syncUpper(level(), pos);
		}
		level().levelEvent(3005, pos, 0);
		if (next.getValue(Oxidation.WAXED)) {
			level().levelEvent(3003, pos, 0);
		}
	}

	protected static class WorkGoal extends Goal {
		private final CleanerRobot robot;
		private BlockPos target;
		private boolean charging;
		private int timeout;
		private int brush;
		private int scanDelay;

		protected WorkGoal(CleanerRobot robot) {
			this.robot = robot;
			setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (--scanDelay > 0) {
				return false;
			}
			scanDelay = 20;
			if (robot.isBusy()) {
				scanDelay = 1;
				return false;
			}
			if (robot.beacon == null) {
				return false;
			}
			BlockPos st = robot.findStation();
			boolean mayDock = st != null && robot.level().getGameTime() >= robot.dockRetryAt;
			if (robot.getBattery() <= 0) {
				if (!mayDock) {
					return false;
				}
				charging = true;
				target = null;
				return true;
			}
			target = robot.findWork(robot.beacon);
			// Sin giro en la base no tiene sentido ir a cargar si aún queda batería.
			boolean powered = mayDock && robot.level().getBlockState(st).getValue(ChargerBlock.POWER) > 0;
			// Malherido (o recién revivido) deja el trabajo y va a la base a repararse.
			if (powered && (robot.badlyHurt() || robot.mustCharge)) {
				target = null;
			}
			charging = powered && target == null && (robot.needsCharge() || robot.badlyHurt() || robot.mustCharge);
			return target != null || charging;
		}

		@Override
		public boolean canContinueToUse() {
			return charging && robot.findStation() != null || target != null || robot.getDock() != 0;
		}

		@Override
		public void start() {
			timeout = 0;
			brush = 0;
			robot.dockTimer = 0;
		}

		@Override
		public void stop() {
			robot.endDock();
			robot.wantsCharge = false;
			robot.waiting = false;
			robot.releaseTurn();
			robot.entityData.set(ACTIVITY, 0);
			robot.getNavigation().stop();
			target = null;
			charging = false;
		}

		void finishCharging() {
			charging = false;
			robot.wantsCharge = false;
			robot.releaseTurn();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			Level level = robot.level();
			if (robot.isBusy() && robot.getDock() == 0) {
				robot.getNavigation().stop();
				return;
			}
			if (charging || robot.getDock() != 0) {
				BlockPos st = robot.findStation();
				if (st == null) {
					return;
				}
				BlockState sst = level.getBlockState(st);
				if (!(sst.getBlock() instanceof ChargerBlock)) {
					return;
				}
				// Le acaban de echar (o de dejar paso a quien tiene prioridad) antes de llegar a entrar.
				if (robot.getDock() == 0 && level.getGameTime() < robot.dockRetryAt) {
					finishCharging();
					return;
				}
				if (!robot.wantsCharge) {
					robot.wantsCharge = true;
					robot.setHomeTo(st, robot.radius());
				}
				// Si el sitio está ocupado, espera a un lado de la puerta hasta que le toque.
				if (robot.getDock() == 0 && level.getBlockEntity(st) instanceof ChargerBlockEntity be) {
					if (be.busyFor(robot)) {
						robot.waiting = true;
						robot.waitBy(st, sst);
						return;
					}
					if (robot.nearDoor(st)) {
						be.claim(robot);
					}
				}
				robot.waiting = false;
				if (robot.getDock() == 0) {
					// Atascado de camino a cargar: aparece delante de la puerta.
					net.minecraft.core.Direction facing = sst.getValue(ChargerBlock.FACING);
					net.minecraft.world.phys.Vec3 front = new net.minecraft.world.phys.Vec3(st.getX() + 0.5 + facing.getStepX(), st.getY(), st.getZ() + 0.5 + facing.getStepZ());
					if (robot.stuck(front)) {
						robot.unstick(front);
					}
				}
				robot.tickDock(st, sst, this);
				return;
			}
			if (target == null) {
				return;
			}
			// Si está dentro del hangar, desde ahí no encuentra camino: primero sale como tras cargar.
			BlockPos home = robot.findStation();
			if (home != null && robot.isInside(home)) {
				robot.leaveHangar(home);
				return;
			}
			if (!robot.isWork(target)) {
				target = null;
				return;
			}
			if (!robot.inReach(target)) {
				robot.entityData.set(ACTIVITY, 0);
				// Si ya está al lado no es un atasco: simplemente no atina, y esa tarea la dejará sola al rato.
				if (robot.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(target)) > 9.0 && robot.stuck(net.minecraft.world.phys.Vec3.atCenterOf(target))) {
					// Atascado de camino al trabajo: vuelve a su baliza y deja esa tarea para más tarde.
					robot.ignored.put(target, level.getGameTime() + 1200);
					target = null;
					robot.unstick(RobotBeaconBlockEntity.spot(level, robot.beacon));
					return;
				}
				if (robot.getNavigation().isDone() || robot.tickCount % 60 == 0) {
					robot.approach(target);
				}
				if (++timeout > 300) {
					robot.ignored.put(target, level.getGameTime() + 1200);
					target = null;
				}
				return;
			}
			robot.getNavigation().stop();
			robot.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
			robot.entityData.set(ACTIVITY, 1);
			if (++brush >= robot.workTicks()) {
				brush = 0;
				if (robot.costsBattery(target)) {
					robot.spendBattery();
				}
				robot.doWork(target);
				timeout = 0;
				if (robot.getBattery() <= 0 || robot.cargoFull() || !robot.isWork(target)) {
					target = null;
					scanDelay = 0;
				}
			}
		}
	}
}
