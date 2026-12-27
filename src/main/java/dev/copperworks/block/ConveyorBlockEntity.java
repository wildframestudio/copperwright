package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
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

/**
 * La cinta es dueña de lo que lleva: una lista de objetos con su posición (0 = inicio, 1 = final) que avanzan solos.
 * Admite cualquier objeto o pila. El cliente simula el mismo avance entre sincronizaciones.
 */
public class ConveyorBlockEntity extends BlockEntity {
	/** Píxeles por tick con potencia 1; los rodillos miden 1,5 píxeles de radio. */
	private static final float DEGREES_PER_TICK = (float) Math.toDegrees(0.5 / 1.5);
	/** Distancia mínima entre dos objetos (en bloques). */
	public static final float SPACING = 0.5f;
	private static final float SPEED = 0.5f / 16f;
	/** Tope de objetos apretados en un mismo bloque cuando ya no queda hueco. */
	private static final int CROWD = 8;

	/** Un objeto sobre la cinta. */
	public static final class Held {
		public static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(
				ItemStack.CODEC.fieldOf("item").forGetter(h -> h.stack),
				Codec.FLOAT.fieldOf("pos").forGetter(h -> h.pos),
				Codec.FLOAT.fieldOf("side").forGetter(h -> h.side)).apply(i, Held::new));

		public ItemStack stack;
		public float pos;
		public float prevPos;
		/** Desplazamiento lateral (bloques) respecto al centro, hacia la derecha de la cinta. */
		public float side;
		public float prevSide;
		public final float yaw;

		public Held(ItemStack stack, float pos, float side) {
			this.stack = stack;
			this.pos = pos;
			this.prevPos = pos;
			this.side = side;
			this.prevSide = side;
			this.yaw = (Math.floorMod(stack.getItem().hashCode(), 40) - 20) * 1f;
		}
	}

	private final List<Held> items = new ArrayList<>();
	private float angle;
	private float previousAngle;

	public ConveyorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CONVEYOR, pos, state);
	}

	public List<Held> getItems() {
		return items;
	}

	public float getAngle(float partialTick) {
		return Mth.rotLerp(partialTick, previousAngle, angle);
	}

	/** ¿Hay sitio para un objeto nuevo a esta distancia? */
	public boolean hasRoom(float at) {
		for (Held h : items) {
			if (Math.abs(h.pos - at) < SPACING) {
				return false;
			}
		}
		return true;
	}

	public boolean add(ItemStack stack, float at, float side) {
		if (stack.isEmpty() || !hasRoom(at)) {
			return false;
		}
		items.add(new Held(stack, at, side));
		items.sort(Comparator.comparingDouble((Held h) -> -h.pos));
		sync();
		return true;
	}

	/** ¿Se puede dejar aquí, aunque sea en otro punto del bloque o amontonado con otro igual? */
	public boolean canPlace(ItemStack stack, float at) {
		return freeSpot(at) >= 0f || pile(stack, at) != null;
	}

	/**
	 * Deja un objeto lo más cerca posible de {@code at}: en un hueco libre del bloque o, si no lo hay, sumado a una pila
	 * igual. Con {@code squeeze}, si tampoco, se aprieta entre los demás y avanzará cuando se abra sitio.
	 */
	public boolean place(ItemStack stack, float at, float side, boolean squeeze) {
		if (stack.isEmpty()) {
			return false;
		}
		float spot = freeSpot(at);
		if (spot >= 0f) {
			return add(stack, spot, side);
		}
		Held same = pile(stack, at);
		if (same != null) {
			same.stack.grow(stack.getCount());
			sync();
			return true;
		}
		if (!squeeze || items.size() >= CROWD) {
			return false;
		}
		// A un lado, para que se vean los dos.
		items.add(new Held(stack, at, side != 0f ? side : items.size() % 2 == 0 ? 0.25f : -0.25f));
		items.sort(Comparator.comparingDouble((Held h) -> -h.pos));
		sync();
		return true;
	}

	/** El punto libre más cercano a {@code at} dentro del bloque, o -1. */
	private float freeSpot(float at) {
		for (int k = 0; k <= 20; k++) {
			float ahead = at + k * 0.05f;
			if (ahead <= 1f && hasRoom(ahead)) {
				return ahead;
			}
			float behind = at - k * 0.05f;
			if (behind >= 0f && hasRoom(behind)) {
				return behind;
			}
		}
		return -1f;
	}

	/** La pila del mismo objeto más cercana en la que todavía cabe, o null. */
	private Held pile(ItemStack stack, float at) {
		Held best = null;
		for (Held h : items) {
			if (ItemStack.isSameItemSameComponents(h.stack, stack) && h.stack.getCount() + stack.getCount() <= h.stack.getMaxStackSize()
					&& (best == null || Math.abs(h.pos - at) < Math.abs(best.pos - at))) {
				best = h;
			}
		}
		return best;
	}

	/** Entra un objeto que venía de otra pieza, sin que se note el paso. */
	void enter(ItemStack stack, float at, float side) {
		Held moved = new Held(stack, at, side);
		moved.prevPos = at - 0.03f;
		items.add(moved);
		items.sort(Comparator.comparingDouble((Held h) -> -h.pos));
		sync();
	}

	/** El objeto que está más adelante, o null. */
	public Held first() {
		Held best = null;
		for (Held h : items) {
			if (best == null || h.pos > best.pos) {
				best = h;
			}
		}
		return best;
	}

	/** Quita varias unidades del objeto dado (se las lleva una máquina). */
	public void take(Held held, int amount) {
		held.stack.shrink(amount);
		if (held.stack.isEmpty()) {
			items.remove(held);
		}
		sync();
	}

	/** Quita una unidad del objeto dado. */
	public ItemStack takeOne(Held held) {
		ItemStack taken = held.stack.split(1);
		if (held.stack.isEmpty()) {
			items.remove(held);
		}
		sync();
		return taken;
	}

	private void sync() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void advance(BlockState state, boolean overshoot) {
		float power = Kinetics.pace(this);
		float step = power * SPEED / (state.getValue(ConveyorBlock.SLOPE) != ConveyorBlock.Slope.FLAT ? 1.414f
				: state.getValue(ConveyorBlock.TURN) != ConveyorBlock.Turn.STRAIGHT ? ConveyorBlock.CURVE_LENGTH : 1f);
		float limit = overshoot ? 1f + step : 1f;
		for (Held h : items) {
			h.prevPos = h.pos;
			h.prevSide = h.side;
			h.pos = Math.max(h.pos, Math.min(h.pos + step, limit));
			limit = h.pos - SPACING;
			if (power > 0 && h.side != 0f) {
				float ease = Math.min(Math.abs(h.side), 0.02f * power);
				h.side -= Math.signum(h.side) * ease;
			}
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, ConveyorBlockEntity belt) {
		belt.previousAngle = belt.angle;
		// Negativo: la parte de arriba del rodillo avanza hacia donde mira la cinta.
		belt.angle = (belt.angle - DEGREES_PER_TICK * Kinetics.pace(belt)) % 360f;
		// El cliente deja que se pase un pelo del final: así no se frena mientras llega el aviso de que ya está en la siguiente cinta.
		belt.advance(state, true);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ConveyorBlockEntity belt) {
		if (belt.placed == 0) {
			// Recién puesta (o de antes de que se guardara): apunta cuándo y que se elija la entrada de eje.
			belt.placed = level.getGameTime();
			belt.setChanged();
			level.scheduleTick(pos, state.getBlock(), 1);
		}
		belt.absorb(level, pos, state);
		if (belt.items.isEmpty()) {
			return;
		}
		belt.advance(state, true);
		boolean changed = false;
		// Solo el primero puede salir.
		Held head = belt.first();
		if (head != null && head.pos >= 1f && state.getValue(ConveyorBlock.POWER) > 0) {
			changed = belt.passOn(level, pos, state, head);
			if (!changed && head.pos > 1f) {
				head.pos = 1f;
			}
		}
		if (changed) {
			belt.sync();
		} else if (level.getGameTime() % 10 == 0) {
			belt.sync();
		}
	}

	/** Recoge los objetos sueltos que caen o se dejan sobre la cinta. */
	private void absorb(Level level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(ConveyorBlock.FACING);
		for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).expandTowards(0, 0.6, 0))) {
			// Al momento, pero solo lo que tiene el centro en este bloque: lo que la cinta acaba de lanzar queda fuera.
			if (!entity.isAlive() || entity.getItem().isEmpty() || Mth.floor(entity.getX()) != pos.getX()
					|| Mth.floor(entity.getZ()) != pos.getZ()) {
				continue;
			}
			double lx = entity.getX() - pos.getX();
			double lz = entity.getZ() - pos.getZ();
			float along = (float) Mth.clamp(switch (facing) {
				case NORTH -> 1 - lz;
				case SOUTH -> lz;
				case EAST -> lx;
				default -> 1 - lx;
			}, 0.0, 1.0);
			float lateral = (float) switch (facing) {
				case NORTH -> lx - 0.5;
				case SOUTH -> 0.5 - lx;
				case EAST -> lz - 0.5;
				default -> 0.5 - lz;
			};
			float surface = (state.getValue(ConveyorBlock.SLOPE) == ConveyorBlock.Slope.UP ? 7 + 16 * along
					: state.getValue(ConveyorBlock.SLOPE) == ConveyorBlock.Slope.DOWN ? 23 - 16 * along : 7) / 16f;
			if (entity.getY() > pos.getY() + surface + 0.5) {
				continue;
			}
			if (state.getValue(ConveyorBlock.TURN) != ConveyorBlock.Turn.STRAIGHT) {
				along = 0.5f;
				lateral = 0f;
			}
			if (place(entity.getItem().copy(), along, Mth.clamp(lateral, -0.3f, 0.3f), true)) {
				entity.discard();
			}
		}
	}

	/** Intenta pasar el primer objeto a lo que haya al final. Devuelve si algo cambió. */
	private boolean passOn(Level level, BlockPos pos, BlockState state, Held head) {
		Direction facing = state.getValue(ConveyorBlock.FACING);
		ConveyorBlock.Slope slope = state.getValue(ConveyorBlock.SLOPE);
		boolean up = slope == ConveyorBlock.Slope.UP;
		BlockPos front = pos.relative(facing);
		BlockPos exit = up ? front.above() : front;
		BlockPos nextBelt = null;
		// 1) Otra cinta a la que pasa.
		if (up) {
			if (beltAccepts(level, front.above(), facing, true)) {
				nextBelt = front.above();
			} else if (isBelt(level, front, facing, ConveyorBlock.Slope.DOWN)) {
				nextBelt = front;
			}
		} else if (beltAccepts(level, front, facing, true)) {
			nextBelt = front;
		} else if (isBelt(level, front.below(), facing, ConveyorBlock.Slope.DOWN)) {
			nextBelt = front.below();
		}
		// Un divisor o un unificador.
		BlockPos junction = up ? front.above() : front;
		if (nextBelt == null && level.isLoaded(junction) && level.getBlockEntity(junction) instanceof BeltJunctionBlockEntity next) {
			if (!next.offer(head.stack, facing, worldPosition)) {
				return false;
			}
			items.remove(head);
			return true;
		}
		if (nextBelt != null) {
			if (!level.isLoaded(nextBelt) || !(level.getBlockEntity(nextBelt) instanceof ConveyorBlockEntity next)) {
				return false;
			}
			BlockState nextState = level.getBlockState(nextBelt);
			Direction nextFacing = nextState.getValue(ConveyorBlock.FACING);
			float at;
			float side = head.side;
			if (ConveyorBlock.travelIn(nextState) == facing) {
				at = Math.max(0f, head.pos - 1f);
			} else {
				at = 0.5f;
				Direction right = nextFacing.getClockWise();
				side = -0.5f * (facing.getStepX() * right.getStepX() + facing.getStepZ() * right.getStepZ());
			}
			if (!next.hasRoom(at)) {
				return false;
			}
			next.enter(head.stack, at, side);
			items.remove(head);
			return true;
		}
		// 2) Un contenedor.
		for (BlockPos candidate : up ? new BlockPos[] { front.above(), front } : new BlockPos[] { front }) {
			if (!level.isLoaded(candidate)) {
				return false;
			}
			Container target = HopperBlockEntity.getContainerAt(level, candidate);
			if (target != null) {
				ItemStack rest = HopperBlockEntity.addItem(null, target, head.stack.copy(), facing.getOpposite());
				if (rest.getCount() == head.stack.getCount()) {
					return false;
				}
				if (rest.isEmpty()) {
					items.remove(head);
				} else {
					head.stack = rest;
				}
				return true;
			}
		}
		// 3) Si no hay nada, cae al suelo.
		if (!level.isLoaded(exit) || !level.getBlockState(exit).getCollisionShape(level, exit).isEmpty()) {
			return false;
		}
		double y = pos.getY() + (up ? 23 : 7) / 16.0 + 0.1;
		ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5 + facing.getStepX() * 0.55, y, pos.getZ() + 0.5 + facing.getStepZ() * 0.55, head.stack.copy());
		// Sale disparado: más lejos cuanta más potencia lleve la cinta.
		int pw = Math.max(1, Math.min(3, state.getValue(ConveyorBlock.POWER))) - 1;
		double launch = new double[] { 0.12, 0.15, 0.18 }[pw];
		double lift = switch (slope) {
			case UP -> new double[] { 0.16, 0.19, 0.22 }[pw];
			case DOWN -> 0.0;
			default -> new double[] { 0.06, 0.07, 0.08 }[pw];
		};
		entity.setDeltaMovement(facing.getStepX() * launch, lift, facing.getStepZ() * launch);
		level.addFreshEntity(entity);
		items.remove(head);
		return true;
	}

	private static boolean isBelt(Level level, BlockPos at, Direction facing, ConveyorBlock.Slope slope) {
		BlockState s = level.getBlockState(at);
		return s.getBlock() instanceof ConveyorBlock && s.getValue(ConveyorBlock.FACING) == facing && s.getValue(ConveyorBlock.SLOPE) == slope;
	}

	/** Cinta plana (de cualquier lado menos de frente) o cuesta que sube en el mismo sentido. */
	private static boolean beltAccepts(Level level, BlockPos at, Direction facing, boolean allowUp) {
		BlockState s = level.getBlockState(at);
		if (!(s.getBlock() instanceof ConveyorBlock)) {
			return false;
		}
		Direction f = s.getValue(ConveyorBlock.FACING);
		ConveyorBlock.Slope sl = s.getValue(ConveyorBlock.SLOPE);
		// A una curva solo se entra por su entrada.
		if (s.getValue(ConveyorBlock.TURN) != ConveyorBlock.Turn.STRAIGHT) {
			return ConveyorBlock.travelIn(s) == facing;
		}
		if (f == facing) {
			return sl == ConveyorBlock.Slope.FLAT || (allowUp && sl == ConveyorBlock.Slope.UP);
		}
		return f != facing.getOpposite() && sl == ConveyorBlock.Slope.FLAT;
	}

	public void dropAll(Level level, BlockPos pos) {
		for (Held h : items) {
			Block.popResource(level, pos, h.stack);
		}
		items.clear();
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			dropAll(level, pos);
		}
		super.preRemoveSideEffects(pos, state);
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	private long placed;
	/** Cuándo se eligió a mano como entrada de eje (0, nunca). */
	private long chosen;

	long chosen() {
		return chosen;
	}

	void choose(long time) {
		chosen = time;
		setChanged();
	}

	/** Cuándo se colocó; las que aún no lo saben cuentan como las últimas. */
	long placed() {
		return placed == 0 ? Long.MAX_VALUE - 1 : placed;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putLong("Placed", placed);
		output.putLong("Chosen", chosen);
		var list = output.list("Items", Held.CODEC);
		for (Held h : items) {
			list.add(h);
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		placed = in.getLongOr("Placed", 0);
		chosen = in.getLongOr("Chosen", 0);
		List<Held> old = new ArrayList<>(items);
		items.clear();
		for (Held h : in.listOrEmpty("Items", Held.CODEC)) {
			// Si ya teníamos ese objeto casi en el mismo sitio, se conserva (sin saltos ni tirones).
			Held keep = null;
			for (Held o : old) {
				if (ItemStack.isSameItemSameComponents(o.stack, h.stack) && Math.abs(o.pos - h.pos) < 0.1f) {
					keep = o;
					break;
				}
			}
			if (keep != null) {
				old.remove(keep);
				keep.stack = h.stack;
				keep.side = h.side;
				items.add(keep);
			} else {
				items.add(h);
			}
		}
		items.sort(Comparator.comparingDouble((Held h) -> -h.pos));
	}
}
