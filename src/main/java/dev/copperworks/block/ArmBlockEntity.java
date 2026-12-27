package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.List;

import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

public class ArmBlockEntity extends BlockEntity implements dev.copperworks.kinetic.PoweredEntity {
	/** Un ciclo completo (coger, llevar, dejar, volver) dura 60 unidades; con potencia P avanzan P por tick (60/30/20 ticks). */
	public static final int CYCLE = 60;
	/** Momento en que cierra los dedos y coge, y en que los abre y suelta. */
	public static final int GRAB_AT = 8;
	public static final int DROP_AT = 38;

	/** 0 quieto, 1 en pleno ciclo. */
	private int phase;
	/** 0 aún sin coger, 1 con el objeto, 2 ya soltado. */
	private int stage;
	private float progress;
	private float previousProgress;
	private ItemStack held = ItemStack.EMPTY;
	private int powerLevel;
	/** Solo cliente: 0 trabajando, 1 recogido esperando (con transición suave). */
	private float idle = 1f;
	private float previousIdle = 1f;
	private int idleWait = 20;
	/** Dónde coge y dónde deja (null = junto al brazo: detrás y delante). */
	private BlockPos source;
	private BlockPos target;

	public ArmBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ARM, pos, state);
	}

	public void setLinks(BlockPos source, BlockPos target) {
		this.source = source;
		this.target = target;
		setChanged();
	}

	public void setSource(BlockPos pos) {
		source = pos == null ? null : pos.immutable();
		setChanged();
	}

	public void setTarget(BlockPos pos) {
		target = pos == null ? null : pos.immutable();
		setChanged();
	}

	/** ¿Se le ha elegido de dónde coger o dónde dejar? */
	public boolean custom() {
		return source != null || target != null;
	}

	public BlockPos getSource() {
		return source != null ? source : worldPosition.relative(getBlockState().getValue(ArmBlock.FACING).getOpposite());
	}

	public BlockPos getTarget() {
		return target != null ? target : worldPosition.relative(getBlockState().getValue(ArmBlock.FACING));
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ArmBlockEntity arm) {
		if (level.getGameTime() % 10 == 0) {
			int newPower = KineticNetwork.tickSync(level, pos);
			if (newPower != arm.powerLevel) {
				arm.powerLevel = newPower;
				arm.setChanged();
			}
		}
		if (state.getValue(ArmBlock.POWER) != arm.powerLevel) {
			level.setBlock(pos, state.setValue(ArmBlock.POWER, arm.powerLevel), Block.UPDATE_ALL);
		}
		if (arm.powerLevel == 0) {
			return;
		}
		Direction facing = state.getValue(ArmBlock.FACING);
		if (arm.phase == 0) {
			// Solo empieza si hay algo que coger y sitio donde dejarlo.
			if (level.getGameTime() % 5 == 0) {
				ItemStack candidate = arm.peek(level, pos, facing);
				if (!candidate.isEmpty() && arm.canDeliver(level, pos, facing, candidate)) {
					arm.phase = 1;
					arm.stage = 0;
					arm.progress = 0;
					arm.previousProgress = 0;
					arm.sync(level, pos, state);
				}
			}
			return;
		}
		float next = arm.progress + Kinetics.pace(arm);
		if (arm.stage == 0 && next >= GRAB_AT) {
			arm.held = arm.grab(level, pos, facing);
			arm.stage = 1;
			if (!arm.held.isEmpty()) {
				level.playSound(null, pos, SoundEvents.COPPER_HIT, SoundSource.BLOCKS, 0.25f, 1.4f);
			}
			arm.sync(level, pos, state);
		}
		if (arm.stage == 1 && next >= DROP_AT) {
			if (arm.held.isEmpty() || arm.drop(level, pos, facing)) {
				if (!arm.held.isEmpty()) {
					level.playSound(null, pos, SoundEvents.COPPER_HIT, SoundSource.BLOCKS, 0.25f, 1.1f);
				}
				arm.held = ItemStack.EMPTY;
				arm.stage = 2;
				arm.sync(level, pos, state);
			} else {
				// El destino está lleno: espera con el objeto en la mano.
				next = DROP_AT;
				if (arm.progress != DROP_AT) {
					arm.progress = DROP_AT;
					arm.sync(level, pos, state);
				}
				return;
			}
		}
		arm.previousProgress = arm.progress;
		arm.progress = next;
		if (arm.progress >= CYCLE) {
			arm.progress = 0;
			arm.previousProgress = 0;
			arm.phase = 0;
			arm.stage = 0;
			arm.sync(level, pos, state);
		} else if (level.getGameTime() % 10 == 0) {
			arm.sync(level, pos, state);
		}
	}

	private void sync(Level level, BlockPos pos, BlockState state) {
		setChanged();
		level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
	}

	/** Caras por las que se prueba a sacar de un contenedor (la que mira al brazo, abajo y arriba). */
	private Direction[] faces(BlockPos from) {
		Direction toArm = Direction.getApproximateNearest(worldPosition.getX() - from.getX(), worldPosition.getY() - from.getY(), worldPosition.getZ() - from.getZ());
		return new Direction[] { toArm, Direction.DOWN, Direction.UP };
	}

	/** Contenedor de ese bloque; la mitad de arriba de la prensa lleva a la de abajo. */
	public static Container containerAt(Level level, BlockPos pos) {
		Container found = HopperBlockEntity.getContainerAt(level, PressBlock.lowerOf(level, pos));
		// Sin contenedor en el bloque, puede haber un vagón de carga parado encima.
		if (found == null && level instanceof net.minecraft.server.level.ServerLevel server) {
			return dev.copperworks.entity.Locomotive.wagonAt(server, pos);
		}
		return found;
	}

	private static boolean loaded(Level level, BlockPos pos) {
		return level.isLoaded(pos);
	}

	/** Mira (sin coger) qué objeto hay para coger. */
	private ItemStack peek(Level level, BlockPos pos, Direction facing) {
		BlockPos from = getSource();
		if (!loaded(level, from)) {
			return ItemStack.EMPTY;
		}
		Container container = containerAt(level, from);
		if (container != null) {
			int slot = findSlot(container, from);
			return slot >= 0 ? container.getItem(slot) : ItemStack.EMPTY;
		}
		if (level.getBlockEntity(from) instanceof ConveyorBlockEntity belt) {
			ConveyorBlockEntity.Held first = belt.first();
			return first != null ? first.stack : ItemStack.EMPTY;
		}
		return ItemStack.EMPTY;
	}

	private int findSlot(Container container, BlockPos from) {
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			ItemStack stack = container.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			if (!(container instanceof WorldlyContainer sided)) {
				return slot;
			}
			for (Direction face : faces(from)) {
				if (sided.canTakeItemThroughFace(slot, stack, face)) {
					return slot;
				}
			}
		}
		return -1;
	}

	/** Cara por la que el destino acepta este objeto (null si no lo acepta). */
	private Direction acceptFace(Container container, BlockPos at, ItemStack stack) {
		Direction toArm = Direction.getApproximateNearest(worldPosition.getX() - at.getX(), worldPosition.getY() - at.getY(), worldPosition.getZ() - at.getZ());
		for (Direction face : new Direction[] { Direction.UP, toArm, Direction.DOWN }) {
			for (int slot = 0; slot < container.getContainerSize(); slot++) {
				if (!container.canPlaceItem(slot, stack)) {
					continue;
				}
				if (container instanceof WorldlyContainer sided && !sided.canPlaceItemThroughFace(slot, stack, face)) {
					continue;
				}
				ItemStack existing = container.getItem(slot);
				if (existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < Math.min(existing.getMaxStackSize(), container.getMaxStackSize()))) {
					return face;
				}
			}
		}
		return null;
	}

	/** ¿Se puede dejar este objeto en el destino? (no coge nada que el destino no pueda aceptar) */
	private boolean canDeliver(Level level, BlockPos pos, Direction facing, ItemStack stack) {
		BlockPos to = getTarget();
		if (!loaded(level, to)) {
			return false;
		}
		Container container = containerAt(level, to);
		if (container != null) {
			return acceptFace(container, to, stack) != null;
		}
		return level.getBlockEntity(to) instanceof ConveyorBlockEntity belt && belt.canPlace(stack, 0.5f);
	}

	/** Coge un objeto del contenedor o de la cinta de origen. */
	private ItemStack grab(Level level, BlockPos pos, Direction facing) {
		BlockPos from = getSource();
		if (!loaded(level, from)) {
			return ItemStack.EMPTY;
		}
		Container container = containerAt(level, from);
		if (container != null) {
			int slot = findSlot(container, from);
			if (slot < 0) {
				return ItemStack.EMPTY;
			}
			ItemStack taken = container.removeItem(slot, 1);
			container.setChanged();
			return taken;
		}
		if (level.getBlockEntity(from) instanceof ConveyorBlockEntity belt) {
			ConveyorBlockEntity.Held first = belt.first();
			return first != null ? belt.takeOne(first) : ItemStack.EMPTY;
		}
		return ItemStack.EMPTY;
	}

	/** Deja el objeto en el contenedor o la cinta de destino. */
	private boolean drop(Level level, BlockPos pos, Direction facing) {
		BlockPos to = getTarget();
		if (!loaded(level, to)) {
			return false;
		}
		Container container = containerAt(level, to);
		if (container != null) {
			Direction face = acceptFace(container, to, held);
			if (face == null) {
				return false;
			}
			ItemStack rest = HopperBlockEntity.addItem(null, container, held.copy(), face);
			if (rest.isEmpty()) {
				return true;
			}
			held = rest;
			return false;
		}
		if (level.getBlockEntity(to) instanceof ConveyorBlockEntity belt) {
			// Si la cinta se ha llenado mientras venía, se hace sitio: el brazo no se queda con el objeto colgando.
			return belt.place(held.copy(), 0.5f, 0f, true);
		}
		return false;
	}

	/** Solo cliente: sigue el ciclo entre sincronizaciones con la misma cuenta que el servidor. */
	public static void clientTick(Level level, BlockPos pos, BlockState state, ArmBlockEntity arm) {
		arm.previousProgress = arm.progress;
		arm.previousIdle = arm.idle;
		// Solo se recoge tras ~1 s sin trabajo (así no se mueve entre objeto y objeto); se despliega rápido.
		arm.idleWait = arm.phase == 0 ? arm.idleWait + 1 : 0;
		float target = arm.idleWait >= 20 ? 1f : 0f;
		arm.idle += Math.max(-0.34f, Math.min(0.1f, target - arm.idle));
		if (arm.phase == 1) {
			float next = arm.progress + Kinetics.pace(arm);
			// Con el objeto en la mano espera a que el servidor confirme que lo ha soltado.
			if (!arm.held.isEmpty() && arm.progress <= DROP_AT && next > DROP_AT) {
				next = DROP_AT;
			}
			arm.progress = Math.min(next, CYCLE);
		}
	}

	public float getIdle(float partialTick) {
		return Mth.lerp(partialTick, previousIdle, idle);
	}

	public float getProgress(float partialTick) {
		return Mth.lerp(partialTick, previousProgress, progress);
	}

	public ItemStack getHeld() {
		return held;
	}

	public int getPowerLevel() {
		return powerLevel;
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Phase", phase);
		output.putInt("Stage", stage);
		output.putFloat("Progress", progress);
		output.putInt("Power", powerLevel);
		if (source != null) {
			output.putIntArray("Src", new int[] { source.getX(), source.getY(), source.getZ() });
		}
		if (target != null) {
			output.putIntArray("Dst", new int[] { target.getX(), target.getY(), target.getZ() });
		}
		if (!held.isEmpty()) {
			output.store("Held", ItemStack.CODEC, held);
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		phase = in.getIntOr("Phase", 0);
		stage = in.getIntOr("Stage", 0);
		float newProgress = in.getFloatOr("Progress", 0f);
		// Al sincronizar seguimos sin saltos si estamos cerca; si no, saltamos al valor del servidor.
		if (Math.abs(newProgress - progress) > 6f) {
			previousProgress = newProgress;
		}
		progress = newProgress;
		powerLevel = in.getIntOr("Power", 0);
		source = in.getIntArray("Src").filter(a -> a.length == 3).map(a -> new BlockPos(a[0], a[1], a[2])).orElse(null);
		target = in.getIntArray("Dst").filter(a -> a.length == 3).map(a -> new BlockPos(a[0], a[1], a[2])).orElse(null);
		held = in.read("Held", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !held.isEmpty()) {
			Block.popResource(level, pos, held);
			held = ItemStack.EMPTY;
		}
		super.preRemoveSideEffects(pos, state);
	}

	@Override
	public void setPowerLevel(int level) {
		if (powerLevel != level) {
			powerLevel = level;
			setChanged();
		}
	}
}
