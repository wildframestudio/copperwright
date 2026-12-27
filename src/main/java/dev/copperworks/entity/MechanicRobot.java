package dev.copperworks.entity;

import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.Upgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Robot mecánico: espera en su baliza hospital y, cuando se rompe un robot de su misma base, sale a buscarlo esté
 * donde esté, lo suelda y lo pone en pie gastando placas de cobre del cofre. No tiene rango.
 */
public class MechanicRobot extends CleanerRobot {

	/** Está soldando: para la animación y las chispas. */
	private static final EntityDataAccessor<Boolean> WELDING = SynchedEntityData.defineId(MechanicRobot.class, EntityDataSerializers.BOOLEAN);

	/** Placas por robot revivido. */
	public static final int PLATES = 4;
	/** Lo que tarda en soldar. */
	public static final int REPAIR_TICKS = 60;
	private static final int REPAIR_COST = 2;
	/** Grados que se gira para que el soplete, que va en la mano derecha, quede sobre el robot. */
	private static final float TORCH_TURN = 30f;
	/** Dónde está la punta del soplete al soldar, en bloques: delante, a su derecha y de alto. */
	private static final double TORCH_AHEAD = 0.49, TORCH_RIGHT = 0.46, TORCH_UP = 0.22;

	/** El robot al que va o está reparando (solo en el servidor). */
	private CleanerRobot patient;
	private int weldTicks;
	/** Hay robots rotos pero no le llegan las placas. */
	private boolean starved;
	/** Solo en el cliente, para animar. */
	private int weldStart = -1;

	public MechanicRobot(EntityType<? extends MechanicRobot> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return CleanerRobot.createAttributes().add(Attributes.MAX_HEALTH, 20.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(WELDING, false);
	}

	@Override
	protected int baseBattery() {
		return 30;
	}

	@Override
	protected BlockPos findWork(BlockPos centre) {
		return null;
	}

	@Override
	protected boolean isWork(BlockPos pos) {
		return false;
	}

	/** Sale de su zona a por cualquiera de la base. */
	@Override
	protected boolean keepsHome() {
		return false;
	}

	/** Dos balizas de la misma base pueden estar a un alcance de base cada una, más el radio de trabajo. */
	@Override
	protected double leash() {
		return RobotBeaconBlockEntity.PAIR_RANGE * 2 + MAX_RADIUS + 8;
	}

	/** Sin nada que hacer no pasea: espera junto a su hospital. */
	@Override
	protected Goal idleGoal() {
		return new HomeGoal();
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// Por delante de la carga: un robot roto no espera.
		goalSelector.addGoal(-1, new RepairGoal());
	}

	@Override
	protected boolean urgent() {
		return patient != null;
	}

	@Override
	public int displayActivity() {
		int activity = super.displayActivity();
		if (activity == 4 || activity == 3) {
			return activity;
		}
		return patient != null ? 8 : starved ? 9 : activity;
	}

	/** Verde de camino o reparando, amarillo esperando (o sin placas), rojo roto. */
	@Override
	protected void updateLamp() {
		if (beacon == null || !level().isLoaded(beacon)) {
			return;
		}
		BlockState state = level().getBlockState(beacon);
		if (state.getBlock() instanceof RobotBeaconBlock) {
			int lamp = isBroken() ? 2 : patient != null ? 1 : 0;
			if (state.getValue(RobotBeaconBlock.LAMP) != lamp) {
				level().setBlock(beacon, state.setValue(RobotBeaconBlock.LAMP, lamp), 2);
			}
		}
	}

	@Override
	protected void onBreak() {
		patient = null;
		weldTicks = 0;
		entityData.set(WELDING, false);
	}

	/** El robot que está atendiendo, o nada. */
	public CleanerRobot patient() {
		return patient;
	}

	public boolean isWelding() {
		return entityData.get(WELDING);
	}

	/** Segundos desde que empezó a soldar, o -1 (para la animación). */
	public float getWeldTime(float partialTick) {
		return weldStart < 0 ? -1f : (tickCount - weldStart + partialTick) / 20f;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide()) {
			if (!isWelding()) {
				weldStart = -1;
			} else if (weldStart < 0) {
				weldStart = tickCount;
			}
		}
	}

	/** Los robots rotos de la base de esa baliza que estén en zona cargada. */
	public static List<CleanerRobot> brokenRobots(ServerLevel level, RobotBeaconBlockEntity beacon) {
		List<CleanerRobot> broken = new ArrayList<>();
		BlockPos base = beacon.base();
		if (base == null || !level.isLoaded(base) || !(level.getBlockEntity(base) instanceof ChargerBlockEntity station)) {
			return broken;
		}
		for (BlockPos post : station.beacons()) {
			if (level.isLoaded(post) && level.getBlockEntity(post) instanceof RobotBeaconBlockEntity other) {
				CleanerRobot robot = other.robot(level);
				if (robot != null && robot.isAlive() && robot.isBroken()) {
					broken.add(robot);
				}
			}
		}
		return broken;
	}

	/** Placas que gasta por robot el mecánico de esa baliza. */
	public static int plateCost(ServerLevel level, RobotBeaconBlockEntity beacon) {
		BlockPos base = beacon.base();
		boolean savings = base != null && level.isLoaded(base) && level.getBlockEntity(base) instanceof ChargerBlockEntity station
				&& station.has(Upgrade.SAVINGS);
		return savings ? PLATES / 2 : PLATES;
	}

	private int repairTicks() {
		int ticks = has(Upgrade.FAST_REPAIR) ? REPAIR_TICKS / 2 : REPAIR_TICKS;
		return has(Upgrade.SPEED) ? ticks * 2 / 3 : ticks;
	}

	private RobotBeaconBlockEntity hospital() {
		return beacon != null && level().getBlockEntity(beacon) instanceof RobotBeaconBlockEntity be ? be : null;
	}

	/** A qué distancia se queda: sin meterse encima del robot, con el soplete llegando a él. */
	private double reach(CleanerRobot robot) {
		return (getBbWidth() + robot.getBbWidth()) / 2.0 + 0.55;
	}

	/** Distancia en el suelo (al cuadrado) hasta ese robot, o enorme si está a otra altura. */
	private double gap(CleanerRobot robot) {
		double dx = robot.getX() - getX();
		double dz = robot.getZ() - getZ();
		return Math.abs(robot.getY() - getY()) <= 1.5 ? dx * dx + dz * dz : Double.MAX_VALUE;
	}

	private void weld(ServerLevel level) {
		float yaw = (float) (Mth.atan2(patient.getZ() - getZ(), patient.getX() - getX()) * Mth.RAD_TO_DEG) - 90f - TORCH_TURN;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		Vec3 at = position().add(Vec3.directionFromRotation(0f, yaw).scale(TORCH_AHEAD)).add(Vec3.directionFromRotation(0f, yaw + 90f).scale(TORCH_RIGHT))
				.add(0, TORCH_UP, 0);
		if (weldTicks % 3 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.06, 0.05, 0.06, 0.1);
			level.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 1, 0.03, 0.02, 0.03, 0.01);
		}
		if (weldTicks % 10 == 0) {
			playSound(SoundEvents.FIRE_EXTINGUISH, 0.25f, 1.8f);
			playSound(SoundEvents.COPPER_HIT, 0.6f, 1.2f + random.nextFloat() * 0.4f);
		}
	}

	private class RepairGoal extends Goal {
		private long nextScan;
		/** Ticks ya al lado sin poder pegarse del todo (hay algo en medio). */
		private int nearTicks;

		RepairGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (beacon == null || isBroken() || !(level() instanceof ServerLevel level) || level.getGameTime() < nextScan) {
				return false;
			}
			nextScan = level.getGameTime() + 10;
			patient = null;
			starved = false;
			RobotBeaconBlockEntity mine = hospital();
			if (mine == null) {
				return false;
			}
			List<CleanerRobot> broken = brokenRobots(level, mine);
			broken.remove(MechanicRobot.this);
			if (broken.isEmpty()) {
				return false;
			}
			if (mine.plateCount() < plateCost(level, mine)) {
				starved = true;
				return false;
			}
			// Cargando y casi vacío, primero se llena un poco.
			if (getBattery() <= 0 || getDock() != 0 && getBattery() * 3 < maxBattery()) {
				return false;
			}
			broken.sort(Comparator.comparingDouble(MechanicRobot.this::distanceToSqr));
			for (CleanerRobot robot : broken) {
				if (robot.claim(getUUID())) {
					patient = robot;
					return true;
				}
			}
			return false;
		}

		@Override
		public boolean canContinueToUse() {
			return patient != null && patient.isAlive() && patient.isBroken() && !isBroken() && getBattery() > 0;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			weldTicks = 0;
			nearTicks = 0;
			updateLamp();
		}

		@Override
		public void stop() {
			patient = null;
			weldTicks = 0;
			entityData.set(WELDING, false);
			endDock();
			getNavigation().stop();
			updateLamp();
		}

		@Override
		public void tick() {
			if (stepOut() || !(level() instanceof ServerLevel level) || patient == null) {
				return;
			}
			if (!patient.claim(getUUID())) {
				patient = null;
				return;
			}
			double gap = gap(patient);
			// Se pega a él; si algo se lo impide, desde un poco más lejos también llega con el soldador.
			double reach = reach(patient);
			if (gap > reach * reach && !(gap <= 5.0 && ++nearTicks > 30)) {
				entityData.set(WELDING, false);
				weldTicks = 0;
				if (stuck(patient.position())) {
					// No encuentra cómo llegar: aparece a su lado.
					unstick(patient.position());
				} else if (gap < 7.0) {
					// El último paso, en línea recta: el camino se da por terminado un bloque antes.
					getNavigation().stop();
					getMoveControl().setWantedPosition(patient.getX(), patient.getY(), patient.getZ(), 1.0);
				} else if (getNavigation().isDone() || tickCount % 20 == 0) {
					approach(patient.blockPosition());
				}
				return;
			}
			getNavigation().stop();
			getMoveControl().setWait();
			entityData.set(WELDING, true);
			weld(level);
			if (++weldTicks < repairTicks()) {
				return;
			}
			RobotBeaconBlockEntity mine = hospital();
			if (mine != null && mine.takePlates(plateCost(level, mine))) {
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, patient.getX(), patient.getY() + 0.8, patient.getZ(), 10, 0.35, 0.3, 0.35, 0.0);
				patient.revive();
				// Con autonomía solo cuenta una de las dos cargas.
				for (int i = 0; i < REPAIR_COST; i++) {
					spendBattery();
				}
			}
			patient = null;
		}
	}

	/** Vuelve junto a su baliza y se queda allí. */
	private class HomeGoal extends Goal {
		private Vec3 spot;

		HomeGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return beacon != null && getDock() == 0 && !isBroken() && getBattery() > 0 && beacon.distToCenterSqr(position()) > 9.0;
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			spot = RobotBeaconBlockEntity.spot(level(), beacon);
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			if (stuck(spot)) {
				unstick(spot);
			} else if (getNavigation().isDone() || tickCount % 40 == 0) {
				getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0);
			}
		}
	}
}
