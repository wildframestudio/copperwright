package dev.copperworks.entity;

import dev.copperworks.train.CarGeometry;
import dev.copperworks.train.CarGeometry.CarPose;
import java.util.function.BooleanSupplier;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Las piezas de un coche con las que se interactúa: los asientos, donde se va sentado (no se pulsan), y el casco, que
 * recoge los clics. Qué hace cada clic depende de dónde caiga. No se guardan.
 */
public class TrainPart extends Entity {
	public enum Role {
		SEAT(0.6f, 0.4f), HULL(3.0f, 2.8f);

		final float width;
		final float height;

		Role(float width, float height) {
			this.width = width;
			this.height = height;
		}
	}

	/** En el cliente: ¿va el jugador local sentado en un tren? Entonces el casco no puede tapar lo demás. */
	public static BooleanSupplier localAboard = () -> false;

	private static final EntityDataAccessor<Integer> CAR = SynchedEntityData.defineId(TrainPart.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(TrainPart.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(TrainPart.class, EntityDataSerializers.INT);

	private final InterpolationHandler still = new InterpolationHandler(this) {
		@Override
		public void interpolateTo(Vec3 position, float yRot, float xRot) {
		}
	};

	public TrainPart(EntityType<? extends TrainPart> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(CAR, -1);
		builder.define(ROLE, Role.HULL.ordinal());
		builder.define(SLOT, 0);
	}

	public void attach(TrainCar car, Role role, int slot) {
		entityData.set(CAR, car.getId());
		entityData.set(ROLE, role.ordinal());
		entityData.set(SLOT, slot);
		refreshDimensions();
		follow(car);
	}

	public Role role() {
		return Role.values()[entityData.get(ROLE)];
	}

	public int slot() {
		return entityData.get(SLOT);
	}

	public TrainCar car() {
		return level().getEntity(entityData.get(CAR)) instanceof TrainCar car && !car.isRemoved() ? car : null;
	}

	/** Los seis asientos del vagón de pasajeros: tres filas de dos. */
	static Vec3 seat(int slot) {
		return new Vec3(slot % 2 == 0 ? -0.625 : 0.625, 1.0, (slot / 2 - 1) * 1.5);
	}

	/** Sitio dentro del coche (x a la derecha, z hacia la cola). El cojín queda media altura por encima del asiento. */
	private Vec3 local(TrainCar car) {
		if (role() == Role.SEAT && !car.isLoco()) {
			return seat(slot());
		}
		if (role() == Role.SEAT) {
			// Los dos asientos de la cabina, a un bloque sobre la vía.
			return new Vec3(slot() == 0 ? -0.625 : 0.625, 1.0, 2.125);
		}
		if (car.isLoco()) {
			return new Vec3(0, 0.1, (slot() - 1) * 1.5);
		}
		return new Vec3(0, 0.1, car.index() == CarGeometry.TENDER ? 0 : slot() - 1);
	}

	/** Se coloca en su sitio del vagón. */
	public void follow(TrainCar car) {
		CarPose now = car.pose();
		if (now == null) {
			return;
		}
		Vec3 local = local(car);
		Vec3 to = now.toWorld(local.x, local.y, local.z);
		Vec3 from = car.previousPose().toWorld(local.x, local.y, local.z);
		setPos(to);
		xo = xOld = from.x;
		yo = yOld = from.y;
		zo = zOld = from.z;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		// El coche siempre llega; la clase de pieza, solo si no es la de por defecto.
		if (CAR.equals(accessor) || ROLE.equals(accessor)) {
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		Role role = role();
		return EntityDimensions.fixed(role.width, role.height);
	}

	@Override
	public void tick() {
		super.tick();
		TrainCar car = car();
		if (level().isClientSide()) {
			if (car != null) {
				follow(car);
			}
		} else if (car == null) {
			discard();
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (player instanceof ServerPlayer user) {
			TrainCar car = car();
			Locomotive engine = car == null ? null : Locomotive.of(car);
			if (engine != null) {
				// Dónde ha caído el clic, en coordenadas del coche.
				engine.use(user, hand, car, this, car.pose().toLocal(position().add(location)));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InterpolationHandler getInterpolation() {
		return still;
	}

	@Override
	public Vec3 getPassengerRidingPosition(Entity passenger) {
		// El cojín queda a media altura del asiento.
		return position().add(0, 0.55, 0);
	}

	/** Al levantarse, al lado del coche: donde quepa de pie, mejor a la altura del andén. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		TrainCar car = car();
		if (car == null || car.pose() == null) {
			return super.getDismountLocationForPassenger(passenger);
		}
		double along = car.pose().toLocal(position()).z;
		for (double height : new double[] { 0.9, 0.0, -0.1, 1.0, 2.0 }) {
			for (double side : new double[] { 2.0, -2.0 }) {
				Vec3 at = car.pose().toWorld(side, height, along);
				if (level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(at))
						&& !level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(at.add(0, -0.6, 0)))) {
					return at;
				}
			}
		}
		return car.pose().toWorld(2.0, 0, along);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && role() == Role.HULL && !(level().isClientSide() && localAboard.getAsBoolean());
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	/** No se guarda (la locomotora las vuelve a crear). El tipo no puede ser "sin guardado": no dejaría sentarse. */
	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean saveAsPassenger(ValueOutput output) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
