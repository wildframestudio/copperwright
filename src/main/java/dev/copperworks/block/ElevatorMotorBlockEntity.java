package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import dev.copperworks.entity.ElevatorPlatform;
import dev.copperworks.paint.Paint;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/** Lleva la cuenta de su columna de raíles y de su plataforma. */
public class ElevatorMotorBlockEntity extends BlockEntity {
	/** Columna de raíles más larga que se mira. */
	public static final int MAX_HEIGHT = 96;
	/** Bloques por tick con potencia baja, media y alta: 1, 2 y 4 bloques por segundo. */
	/** Bloques por tick a ritmo ×1 (32 RPM). */
	public static final float SPEED = 0.07f;

	private UUID platform;
	/** Solo en el cliente: bloques que ha recorrido la plataforma (para el giro del tambor y la polea). */
	public double travel;
	public double travelTime;

	public ElevatorMotorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ELEVATOR_MOTOR, pos, state);
	}

	public Direction facing() {
		return getBlockState().getValue(ElevatorMotorBlock.FACING);
	}

	public float speed() {
		return SPEED * Kinetics.pace(this);
	}

	/** El motor que hay al final de la columna a la que pertenece este raíl, o nada. */
	public static ElevatorMotorBlockEntity motorOf(Level level, BlockPos guide) {
		Direction facing = level.getBlockState(guide).getValue(ElevatorGuideBlock.FACING);
		BlockPos pos = guide;
		for (int i = 0; i <= MAX_HEIGHT; i++) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof ElevatorMotorBlock) {
				return state.getValue(ElevatorMotorBlock.FACING) == facing && level.getBlockEntity(pos) instanceof ElevatorMotorBlockEntity motor ? motor : null;
			}
			if (!(state.getBlock() instanceof ElevatorGuideBlock) || state.getValue(ElevatorGuideBlock.FACING) != facing) {
				return null;
			}
			pos = pos.above();
		}
		return null;
	}

	/** Los raíles que cuelgan del motor, de abajo arriba. */
	public List<BlockPos> column() {
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos pos = worldPosition.below(); found.size() < MAX_HEIGHT; pos = pos.below()) {
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof ElevatorGuideBlock) || state.getValue(ElevatorGuideBlock.FACING) != facing()) {
				break;
			}
			found.add(pos);
		}
		Collections.reverse(found);
		return found;
	}

	/** Altura de la cubierta de la plataforma en el piso que marca un botón: el suelo, un bloque por debajo de él. */
	private static double floorTop(BlockPos call, double lowest) {
		return Math.max(call.getY() - 1, lowest);
	}

	/** Alturas (de la cubierta) donde puede parar: abajo del todo, cada botón y arriba del todo; de menor a mayor. */
	public List<Double> floors() {
		List<BlockPos> column = column();
		List<Double> floors = new ArrayList<>();
		if (column.isEmpty()) {
			return floors;
		}
		double lowest = column.getFirst().getY() + ElevatorPlatform.THICKNESS;
		floors.add(lowest);
		for (BlockPos pos : column) {
			if (level.getBlockState(pos).getBlock() instanceof ElevatorCallBlock) {
				add(floors, floorTop(pos, lowest));
			}
		}
		add(floors, Math.max(worldPosition.getY() - 1, lowest));
		Collections.sort(floors);
		return floors;
	}

	private static void add(List<Double> floors, double height) {
		if (floors.stream().noneMatch(other -> Math.abs(other - height) < 0.5)) {
			floors.add(height);
		}
	}

	public ElevatorPlatform platform() {
		return platform != null && level instanceof ServerLevel server && server.getEntity(platform) instanceof ElevatorPlatform found
				&& !found.isRemoved() ? found : null;
	}

	public boolean hasPlatform() {
		return platform() != null;
	}

	/** Botón de piso: manda la plataforma a su altura. */
	public boolean call(BlockPos button) {
		ElevatorPlatform found = platform();
		List<BlockPos> column = column();
		if (found == null || column.isEmpty() || speed() == 0f) {
			return false;
		}
		found.goTo(floorTop(button, column.getFirst().getY() + ElevatorPlatform.THICKNESS));
		return true;
	}

	/** El hueco de 3×3 que ocupa la plataforma con la cubierta a esa altura. */
	public AABB platformBox(double top) {
		Direction facing = facing();
		double x = worldPosition.getX() + 0.5 + facing.getStepX() * 2;
		double z = worldPosition.getZ() + 0.5 + facing.getStepZ() * 2;
		return new AABB(x - 1.5, top - ElevatorPlatform.THICKNESS, z - 1.5, x + 1.5, top, z + 1.5);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ElevatorMotorBlockEntity motor) {
		if (level.getGameTime() % 10 != 0 || !(level instanceof ServerLevel server)) {
			return;
		}
		KineticNetwork.tickSync(level, pos);
		ElevatorPlatform found = motor.platform();
		if (found == null) {
			motor.spawn(server);
			found = motor.platform();
		}
		motor.lights(found);
		motor.paintColumn();
	}

	/** Los raíles que se añadan después cogen el color del motor. */
	private void paintColumn() {
		DyeColor color = Paint.color(level, worldPosition);
		for (BlockPos pos : column()) {
			Paint.set(level, pos, color == null ? Paint.NONE : color.getId());
		}
	}

	private void spawn(ServerLevel server) {
		AABB area = platformBox(worldPosition.getY()).inflate(2);
		for (int x = (int) Math.floor(area.minX) >> 4; x <= (int) Math.floor(area.maxX) >> 4; x++) {
			for (int z = (int) Math.floor(area.minZ) >> 4; z <= (int) Math.floor(area.maxZ) >> 4; z++) {
				// Sin las entidades cargadas no se sabe si ya hay una: podría salir duplicada.
				if (!server.areEntitiesLoaded(ChunkPos.pack(x, z))) {
					return;
				}
			}
		}
		for (double top : floors()) {
			AABB box = platformBox(top);
			if (!server.getBlockCollisions(null, box.deflate(0.01)).iterator().hasNext()) {
				ElevatorPlatform fresh = ModEntities.ELEVATOR_PLATFORM.create(server, EntitySpawnReason.TRIGGERED);
				if (fresh != null) {
					fresh.attach(worldPosition, facing(), box.getCenter().x, top - ElevatorPlatform.THICKNESS, box.getCenter().z);
					server.addFreshEntity(fresh);
					platform = fresh.getUUID();
					setChanged();
				}
				return;
			}
		}
	}

	/** Cada botón se enciende cuando la plataforma está en su piso o va hacia él. */
	private void lights(ElevatorPlatform found) {
		List<BlockPos> column = column();
		for (BlockPos pos : column) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof ElevatorCallBlock) {
				double top = floorTop(pos, column.getFirst().getY() + ElevatorPlatform.THICKNESS);
				boolean lit = found != null && Math.abs(found.target() - top) < 0.3;
				if (state.getValue(ElevatorCallBlock.LIT) != lit) {
					level.setBlock(pos, state.setValue(ElevatorCallBlock.LIT, lit), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		ElevatorPlatform found = platform();
		if (found != null) {
			found.discard();
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (platform != null) {
			output.store("Platform", UUIDUtil.CODEC, platform);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		platform = input.read("Platform", UUIDUtil.CODEC).orElse(null);
	}
}
