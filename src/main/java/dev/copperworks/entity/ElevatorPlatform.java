package dev.copperworks.entity;

import java.util.List;

import dev.copperworks.block.ElevatorMotorBlock;
import dev.copperworks.block.ElevatorMotorBlockEntity;
import dev.copperworks.paint.Paint;
import dev.copperworks.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Plataforma de 3×3 del ascensor. Se mueve igual en el servidor y en el cliente a partir de la altura de destino y la
 * velocidad; cada lado lleva a lo que le toca (el cliente a su jugador, el servidor a animales y objetos).
 */
public class ElevatorPlatform extends Entity {
	public static final float THICKNESS = 0.25f;
	/** Altura de la cubierta a la que va. */
	private static final EntityDataAccessor<Float> TARGET = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Direction> FACING = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.DIRECTION);

	/** Altura del motor, para colgar la cadena. */
	private static final EntityDataAccessor<Integer> MOTOR_Y = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.INT);

	private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.INT);

	/** Óxido del motor: la plataforma envejece con él. */
	private static final EntityDataAccessor<Integer> OXIDATION = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.INT);

	/** Color de la pintura del motor, o -1: la plataforma se pinta con él. */
	private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(ElevatorPlatform.class, EntityDataSerializers.INT);

	private BlockPos motor = BlockPos.ZERO;
	/** Solo en el servidor: su panel de botones. */
	private ElevatorPanel panel;
	private boolean moving;

	public ElevatorPlatform(EntityType<? extends ElevatorPlatform> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(TARGET, 0f);
		builder.define(SPEED, 0f);
		builder.define(FACING, Direction.NORTH);
		builder.define(MOTOR_Y, 0);
		builder.define(MOVE, 0);
		builder.define(OXIDATION, 0);
		builder.define(PAINT, -1);
	}

	/** Solo para la maqueta de la guía, que no está en ningún mundo: enciende la flecha del panel. */
	public void preview(int move) {
		entityData.set(MOVE, move);
	}

	public DyeColor paint() {
		int id = entityData.get(PAINT);
		return id < 0 ? null : DyeColor.byId(id);
	}

	public void attach(BlockPos at, Direction facing, double x, double y, double z) {
		motor = at.immutable();
		entityData.set(MOTOR_Y, at.getY());
		entityData.set(FACING, facing);
		entityData.set(TARGET, (float) (y + THICKNESS));
		snapTo(x, y, z);
	}

	public Direction facing() {
		return entityData.get(FACING);
	}

	public int motorY() {
		return entityData.get(MOTOR_Y);
	}

	public float target() {
		return entityData.get(TARGET);
	}

	public void goTo(double top) {
		entityData.set(TARGET, (float) top);
	}

	public double top() {
		return getY() + THICKNESS;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server && !serverUpdate(server)) {
			return;
		}
		double top = top();
		double step = Math.clamp(target() - top, -entityData.get(SPEED), entityData.get(SPEED));
		List<Entity> riders = riders();
		// El cliente también frena él solo: si esperase al servidor se pasaría y metería al jugador en el techo.
		if (level().isClientSide() && obstructed(step, riders)) {
			step = 0;
		}
		moving = Math.abs(step) > 1.0e-4;
		if (moving) {
			setPos(getX(), getY() + step, getZ());
			for (Entity rider : riders) {
				carry(rider, top, top + step);
			}
		}
		settle(riders);
		if (level() instanceof ServerLevel server) {
			drive(server, riders, step);
		}
	}

	/** Lee al motor y frena si hay algo en medio. Devuelve false si la plataforma ya no existe. */
	private boolean serverUpdate(ServerLevel server) {
		if (!server.isLoaded(motor)) {
			entityData.set(SPEED, 0f);
			return true;
		}
		if (!(server.getBlockEntity(motor) instanceof ElevatorMotorBlockEntity engine) || engine.facing() != facing()) {
			discard();
			return false;
		}
		float speed = engine.speed();
		entityData.set(SPEED, speed);
		entityData.set(OXIDATION, engine.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE));
		DyeColor color = Paint.color(server, motor);
		entityData.set(PAINT, color == null ? -1 : color.getId());
		double top = top();
		double step = Math.clamp(target() - top, -speed, speed);
		if (obstructed(step, riders())) {
			entityData.set(TARGET, (float) top);
		}
		return true;
	}

	/** ¿Con ese paso chocaría con un bloque la plataforma o la cabeza de quien va encima? Entonces se queda donde está. */
	private boolean obstructed(double step, List<Entity> riders) {
		if (Math.abs(step) <= 1.0e-4) {
			return false;
		}
		AABB next = getBoundingBox().move(0, step, 0).deflate(0.01);
		boolean blocked = level().getBlockCollisions(this, next).iterator().hasNext();
		if (step > 0) {
			double top = top();
			for (Entity rider : riders) {
				Vec3 inside = inside(rider);
				AABB head = rider.getBoundingBox().move(inside.x - rider.getX(), top + step - rider.getY(), inside.z - rider.getZ());
				blocked |= level().getBlockCollisions(rider, head.deflate(0.01)).iterator().hasNext();
			}
		}
		return blocked;
	}

	/** Nadie se queda con los pies por debajo de la cubierta: desde dentro de ella se colaría al vacío. */
	private void settle(List<Entity> riders) {
		double top = top();
		for (Entity rider : riders) {
			if (mine(rider) && rider.getY() < top - 1.0e-4 && !(rider instanceof Player player && player.getAbilities().flying)) {
				rider.setPos(rider.getX(), top, rider.getZ());
				Vec3 motion = rider.getDeltaMovement();
				rider.setDeltaMovement(motion.x, 0, motion.z);
				rider.setOnGround(true);
			}
		}
	}

	/** Cada lado mueve lo suyo: el cliente a su jugador, el servidor al resto. */
	private boolean mine(Entity rider) {
		return level().isClientSide() ? rider instanceof Player player && player.isLocalPlayer() : !(rider instanceof Player);
	}

	/** Lo que va encima (o a punto de posarse). */
	private List<Entity> riders() {
		double top = top();
		AABB above = new AABB(getX() - 1.5, top - 0.5, getZ() - 1.5, getX() + 1.5, top + 0.6, getZ() + 1.5);
		return level().getEntities(this, above, entity -> !(entity instanceof ElevatorPlatform) && !(entity instanceof ElevatorPanel) && !entity.isSpectator()
				&& !entity.isPassenger() && entity.getY() > top - 0.5 && entity.getY() < top + 0.55
				&& Math.abs(entity.getX() - getX()) <= 1.5 && Math.abs(entity.getZ() - getZ()) <= 1.5);
	}

	/** Dónde queda quien va encima con el cuerpo entero dentro del hueco: en marcha no puede asomar fuera. */
	private Vec3 inside(Entity rider) {
		double room = Math.max(0, 1.5 - rider.getBbWidth() / 2 - 0.02);
		return new Vec3(Math.clamp(rider.getX(), getX() - room, getX() + room), rider.getY(), Math.clamp(rider.getZ(), getZ() - room, getZ() + room));
	}

	private void carry(Entity rider, double from, double to) {
		boolean mine = mine(rider);
		if (rider instanceof Player player && player.getAbilities().flying) {
			return;
		}
		if (mine) {
			Vec3 inside = inside(rider);
			rider.setPos(inside.x, rider.getY(), inside.z);
		}
		// Quien está saltando se deja en el aire, salvo que la plataforma le alcance.
		boolean jumping = rider.getDeltaMovement().y > 0.05 && rider.getY() > to + 0.01;
		if (mine && !jumping && (rider.getY() <= to + 0.05 || rider.getY() <= from + 0.12)) {
			rider.setPos(rider.getX(), to, rider.getZ());
			Vec3 motion = rider.getDeltaMovement();
			rider.setDeltaMovement(motion.x, 0, motion.z);
			rider.setOnGround(true);
		}
		if (mine) {
			rider.resetFallDistance();
		}
	}

	/** El cliente de cada jugador lo mueve; aquí se evita que eso cuente como volar, y se anima el motor. */
	private void drive(ServerLevel server, List<Entity> riders, double step) {
		for (Entity rider : riders) {
			if (rider instanceof ServerPlayer player) {
				player.resetFallDistance();
				player.connection.resetFlyingTicks();
			}
		}
		if (moving && tickCount % 8 == 0) {
			server.playSound(null, motor, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.7f, 0.7f);
		}
		int move = !moving ? 0 : step > 0 ? 1 : 2;
		entityData.set(MOVE, move);
		var state = server.getBlockState(motor);
		if (state.getBlock() instanceof ElevatorMotorBlock && state.getValue(ElevatorMotorBlock.MOVE) != move) {
			server.setBlock(motor, state.setValue(ElevatorMotorBlock.MOVE, move), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
		}
		if (panel == null || panel.isRemoved()) {
			panel = ModEntities.ELEVATOR_PANEL.create(server, EntitySpawnReason.TRIGGERED);
			if (panel != null) {
				panel.attach(this);
				server.addFreshEntity(panel);
			}
		}
	}

	/** Botón del panel: va al piso siguiente (o anterior) respecto a donde ya iba, así dos toques son dos pisos. */
	public void press(ServerPlayer player, boolean up) {
		ServerLevel server = player.level();
		if (!(server.getBlockEntity(motor) instanceof ElevatorMotorBlockEntity engine) || engine.speed() == 0f) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.elevator_no_power"));
			return;
		}
		double from = target();
		Double next = null;
		for (double floor : engine.floors()) {
			if (up && floor > from + 0.5 && next == null) {
				next = floor;
			} else if (!up && floor < from - 0.5) {
				next = floor;
			}
		}
		if (next == null) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.elevator_" + (up ? "top" : "bottom")));
		} else {
			goTo(next);
		}
		server.playSound(null, player.blockPosition(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 1f, up ? 1.2f : 0.9f);
	}

	public int oxidation() {
		return entityData.get(OXIDATION);
	}

	/** 0 parada, 1 subiendo, 2 bajando. */
	public int move() {
		return entityData.get(MOVE);
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		// En el servidor no frena a los jugadores: su posición la decide su propio cliente, donde sí es sólida.
		return !(other instanceof ServerPlayer);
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
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		motor = input.read("Motor", BlockPos.CODEC).orElse(BlockPos.ZERO);
		entityData.set(MOTOR_Y, motor.getY());
		entityData.set(FACING, input.read("Facing", Direction.CODEC).orElse(Direction.NORTH));
		entityData.set(TARGET, input.getFloatOr("Target", (float) top()));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("Motor", BlockPos.CODEC, motor);
		output.store("Facing", Direction.CODEC, facing());
		output.putFloat("Target", target());
	}
}
