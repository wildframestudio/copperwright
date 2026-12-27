package dev.copperworks.entity;

import dev.copperworks.registry.ModEntities;
import dev.copperworks.train.CarGeometry;
import dev.copperworks.train.CarGeometry.CarPose;
import dev.copperworks.train.Wagon;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Un vagón del tren. El servidor decide dónde va (lo lleva la locomotora) y lo manda como datos propios: así posición,
 * giro y cuesta llegan juntos y el cliente los suaviza igual, que es lo que permite ir de pie dentro.
 */
public class TrainCar extends Entity {
	private static final EntityDataAccessor<BlockPos> ANCHOR = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Vector3fc> OFFSET = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SLOPE = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);
	/** Puesto en el tren: -1 la locomotora, -2 el ténder, 0 el primer vagón. */
	private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
	/** Id del coche de delante, para dibujar el enganche; -1 en la locomotora. */
	private static final EntityDataAccessor<Integer> AHEAD = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);
	/** Bloques recorridos (con signo), para girar las ruedas. */
	private static final EntityDataAccessor<Float> ROLLED = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.FLOAT);

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(TrainCar.class, EntityDataSerializers.INT);

	/** En el servidor, la locomotora que lleva a este vagón. */
	Locomotive engine;
	/** Dónde está ahora y dónde estaba en el tick anterior, en el lado que lo mira. */
	private CarPose pose;
	private CarPose previous;
	private float rolled;
	private float previousRolled;
	/** La posición llega en los datos propios: se ignoran los avisos normales de movimiento. */
	private final InterpolationHandler still = new InterpolationHandler(this) {
		@Override
		public void interpolateTo(Vec3 position, float yRot, float xRot) {
		}
	};

	public TrainCar(EntityType<? extends TrainCar> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(ANCHOR, BlockPos.ZERO);
		builder.define(OFFSET, new Vector3f());
		builder.define(HEADING, 0f);
		builder.define(SLOPE, 0f);
		builder.define(INDEX, -1);
		builder.define(AHEAD, -1);
		builder.define(ROLLED, 0f);
		builder.define(KIND, 0);
	}

	public boolean isLoco() {
		return getType() == ModEntities.TRAIN_LOCO;
	}

	public int index() {
		return entityData.get(INDEX);
	}

	public void setSlot(int index, TrainCar ahead) {
		entityData.set(INDEX, index);
		entityData.set(AHEAD, ahead == null ? -1 : ahead.getId());
	}

	/** Qué vagón es: de carga, de pasajeros o cisterna. */
	public Wagon.Kind kind() {
		return Wagon.Kind.values()[entityData.get(KIND)];
	}

	public void setKind(Wagon.Kind kind) {
		entityData.set(KIND, kind.ordinal());
	}

	/** El coche que va delante, si lo hay. */
	public TrainCar ahead() {
		return level().getEntity(entityData.get(AHEAD)) instanceof TrainCar car && !car.isRemoved() ? car : null;
	}

	public CarPose pose() {
		return pose;
	}

	public CarPose previousPose() {
		return previous == null ? pose : previous;
	}

	/** Bloques recorridos, entre el tick anterior y este: con ellos giran las ruedas. */
	public float rolled(float partialTick) {
		return Mth.lerp(partialTick, previousRolled, rolled);
	}

	/** En el servidor: pone el vagón en su sitio. */
	public void place(CarPose next, float distance) {
		previous = pose == null ? next : pose;
		pose = next;
		BlockPos anchor = BlockPos.containing(next.x(), next.y(), next.z());
		entityData.set(ANCHOR, anchor);
		entityData.set(OFFSET, new Vector3f((float) (next.x() - anchor.getX()), (float) (next.y() - anchor.getY()), (float) (next.z() - anchor.getZ())));
		entityData.set(HEADING, next.yaw());
		entityData.set(SLOPE, next.slope());
		entityData.set(ROLLED, distance);
		previousRolled = rolled;
		rolled = distance;
		move(next, previous);
	}

	/** Mueve la entidad dejando apuntado de dónde venía, para que se dibuje sin saltos. */
	private void move(CarPose to, CarPose from) {
		setPos(to.x(), to.y(), to.z());
		xo = xOld = from.x();
		yo = yOld = from.y();
		zo = zOld = from.z();
		setYRot(to.yaw());
		yRotO = to.yaw() - Mth.wrapDegrees(to.yaw() - from.yaw());
		setXRot((float) Math.toDegrees(Math.atan(to.slope())));
		xRotO = (float) Math.toDegrees(Math.atan(from.slope()));
	}

	private CarPose received() {
		BlockPos anchor = entityData.get(ANCHOR);
		Vector3fc offset = entityData.get(OFFSET);
		if (anchor.equals(BlockPos.ZERO) && offset.x() == 0 && offset.z() == 0) {
			return null;
		}
		return new CarPose(anchor.getX() + offset.x(), anchor.getY() + offset.y(), anchor.getZ() + offset.z(), entityData.get(HEADING),
				entityData.get(SLOPE));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			follow();
		} else if (!isLoco() && (engine == null || engine.isRemoved())) {
			// Sin locomotora que lo lleve (descargada o quitada), el vagón sobra.
			discard();
		}
	}

	private void follow() {
		CarPose target = received();
		if (target == null) {
			return;
		}
		float distance = entityData.get(ROLLED);
		if (pose == null || Math.abs(target.x() - pose.x()) + Math.abs(target.y() - pose.y()) + Math.abs(target.z() - pose.z()) > 6) {
			pose = previous = target;
			rolled = previousRolled = distance;
		} else {
			// Se acerca la mitad cada tick: un tick de retraso y sin tirones aunque los paquetes lleguen desparejos.
			previous = pose;
			pose = new CarPose(Mth.lerp(0.5, pose.x(), target.x()), Mth.lerp(0.5, pose.y(), target.y()), Mth.lerp(0.5, pose.z(), target.z()),
					Mth.rotLerp(0.5f, pose.yaw(), target.yaw()), Mth.lerp(0.5f, pose.slope(), target.slope()));
			previousRolled = rolled;
			rolled = Mth.lerp(0.5f, rolled, distance);
		}
		move(pose, previous);
	}

	@Override
	public InterpolationHandler getInterpolation() {
		return still;
	}

	@Override
	public boolean isPickable() {
		return false;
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

	/** Los vagones no se guardan: la locomotora los vuelve a crear. */
	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	/** Lo que mide de largo. */
	public double length() {
		return CarGeometry.length(isLoco() ? CarGeometry.LOCO : index());
	}
}
