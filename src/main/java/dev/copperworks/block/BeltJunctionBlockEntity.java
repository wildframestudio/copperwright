package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.item.BeltFilterItem;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Lo que lleva un divisor o un unificador. Cada objeto va del borde de entrada al centro, allí se elige salida y sigue
 * hasta el otro borde. Para las tolvas y el brazo es un contenedor en el que solo se puede meter.
 */
public class BeltJunctionBlockEntity extends BlockEntity implements WorldlyContainer {
	/** Qué deja pasar cada salida del divisor inteligente. */
	public enum Filter {
		ANY, NONE,
		/** Ya no se usa (hace lo mismo que ANY); se queda para no cambiar los números de los mundos guardados. */
		UNFILTERED,
		OVERFLOW, ITEM
	}

	/** Las salidas, en el orden de {@link BeltJunctionBlock#outputs}. */
	public static final int LEFT = 0, FRONT = 1, RIGHT = 2;
	private static final float SPEED = 0.5f / 16f;
	/** Si la salida elegida sigue llena este rato, se busca otra. */
	private static final int PATIENCE = 20;

	/** Un objeto dentro. */
	public static final class Parcel {
		static final Codec<Parcel> CODEC = RecordCodecBuilder.create(i -> i.group(
				ItemStack.CODEC.fieldOf("item").forGetter(p -> p.stack),
				Codec.FLOAT.fieldOf("pos").forGetter(p -> p.pos),
				Direction.CODEC.fieldOf("in").forGetter(p -> p.in),
				Direction.CODEC.optionalFieldOf("out").forGetter(p -> Optional.ofNullable(p.out)))
				.apply(i, (stack, pos, in, out) -> new Parcel(stack, pos, in, out.orElse(null))));

		public ItemStack stack;
		public float pos;
		public float prevPos;
		/** Hacia dónde iba al entrar y hacia dónde sale (null: aún no se sabe). */
		public Direction in;
		public Direction out;
		private int blocked;

		Parcel(ItemStack stack, float pos, Direction in, Direction out) {
			this.stack = stack;
			this.pos = pos;
			this.prevPos = pos;
			this.in = in;
			this.out = out;
		}
	}

	private final List<Parcel> parcels = new ArrayList<>();
	private final Filter[] modes = { Filter.ANY, Filter.ANY, Filter.ANY };
	private final ItemStack[] filters = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
	/** El turno: la última salida usada y la última entrada atendida. */
	private int lastOutput = RIGHT;
	private int lastInput = 2;
	/** Hacia dónde apunta la flecha (la última salida). */
	private Direction pointing;

	public BeltJunctionBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BELT_JUNCTION, pos, state);
	}

	private BeltJunctionBlock junction() {
		return (BeltJunctionBlock) getBlockState().getBlock();
	}

	public List<Parcel> parcels() {
		return parcels;
	}

	public Direction pointing() {
		return pointing != null ? pointing : getBlockState().getValue(BeltJunctionBlock.FACING);
	}

	// --- Los filtros ---

	public Filter mode(int output) {
		return modes[output];
	}

	public ItemStack filter(int output) {
		return filters[output];
	}

	/** Pone el objeto del filtro (vacío lo quita y deja la salida abierta a todo). */
	public void setFilter(int output, ItemStack stack) {
		filters[output] = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
		modes[output] = stack.isEmpty() ? Filter.ANY : Filter.ITEM;
		sync();
	}

	public void cycleMode(int output) {
		Filter next = Filter.values()[(modes[output].ordinal() + 1) % Filter.values().length];
		if (next == Filter.UNFILTERED) {
			next = Filter.OVERFLOW;
		}
		if (next == Filter.ITEM && filters[output].isEmpty()) {
			next = Filter.ANY;
		}
		modes[output] = next;
		sync();
	}

	// --- Entrar ---

	private boolean room(float at) {
		return parcels.stream().noneMatch(p -> Math.abs(p.pos - at) < ConveyorBlockEntity.SPACING);
	}

	/** ¿Puede entrar algo que va en esta dirección? */
	public boolean canAccept(Direction travel) {
		return junction().inputs(getBlockState()).contains(travel) && room(0f);
	}

	/**
	 * Una cinta (u otra pieza) entrega un objeto que va hacia {@code travel}. En el unificador se entra por turnos:
	 * si le toca a otra entrada que también está esperando, hay que aguardar.
	 */
	public boolean offer(ItemStack stack, Direction travel, BlockPos from) {
		if (stack.isEmpty() || !canAccept(travel)) {
			return false;
		}
		if (junction().kind() == BeltJunctionBlock.Kind.MERGER) {
			List<Direction> inputs = junction().inputs(getBlockState());
			int mine = inputs.indexOf(travel);
			for (int k = 1; k <= inputs.size(); k++) {
				int turn = (lastInput + k) % inputs.size();
				if (turn == mine) {
					break;
				}
				if (waiting(inputs.get(turn))) {
					return false;
				}
			}
			lastInput = mine;
		}
		Parcel parcel = new Parcel(stack.copy(), 0f, travel, null);
		parcel.prevPos = -0.03f;
		parcels.add(parcel);
		sync();
		return true;
	}

	/** ¿Hay algo parado delante de la entrada de los que van hacia {@code travel}? */
	private boolean waiting(Direction travel) {
		BlockPos at = worldPosition.relative(travel.getOpposite());
		if (!level.isLoaded(at)) {
			return false;
		}
		if (level.getBlockEntity(at) instanceof ConveyorBlockEntity belt) {
			ConveyorBlockEntity.Held first = belt.first();
			BlockState state = belt.getBlockState();
			return first != null && first.pos >= 1f && state.getValue(ConveyorBlock.FACING) == travel;
		}
		return level.getBlockEntity(at) instanceof BeltJunctionBlockEntity other
				&& other.parcels.stream().anyMatch(p -> p.pos >= 1f && p.out == travel);
	}

	// --- Salir ---

	/** ¿Hay algo en esa dirección a lo que entregar, quepa ahora o no? */
	public boolean hasTarget(Direction out) {
		BlockPos at = worldPosition.relative(out);
		if (!level.isLoaded(at)) {
			return false;
		}
		BlockState state = level.getBlockState(at);
		if (state.getBlock() instanceof ConveyorBlock) {
			return state.getValue(ConveyorBlock.SLOPE) != ConveyorBlock.Slope.DOWN
					&& (state.getValue(ConveyorBlock.TURN) == ConveyorBlock.Turn.STRAIGHT ? state.getValue(ConveyorBlock.FACING) != out.getOpposite()
							: ConveyorBlock.travelIn(state) == out);
		}
		if (state.getBlock() instanceof BeltJunctionBlock other) {
			return other.inputs(state).contains(out);
		}
		if (downBelt(at.below(), out)) {
			return true;
		}
		return HopperBlockEntity.getContainerAt(level, at) != null;
	}

	/** Una cuesta que baja justo delante y un bloque más abajo. */
	private boolean downBelt(BlockPos at, Direction out) {
		BlockState state = level.getBlockState(at);
		return state.getBlock() instanceof ConveyorBlock && state.getValue(ConveyorBlock.FACING) == out
				&& state.getValue(ConveyorBlock.SLOPE) == ConveyorBlock.Slope.DOWN;
	}

	/** Entrega el objeto en esa dirección; con {@code simulate} solo mira si cabe. Devuelve lo que sobra. */
	private ItemStack deliver(Direction out, ItemStack stack, boolean simulate) {
		if (!hasTarget(out)) {
			return stack;
		}
		BlockPos at = worldPosition.relative(out);
		BlockState state = level.getBlockState(at);
		if (!(state.getBlock() instanceof ConveyorBlock) && !(state.getBlock() instanceof BeltJunctionBlock) && downBelt(at.below(), out)) {
			at = at.below();
			state = level.getBlockState(at);
		}
		if (level.getBlockEntity(at) instanceof ConveyorBlockEntity belt) {
			// De frente entra por el principio; de lado, por la mitad.
			boolean along = ConveyorBlock.travelIn(state) == out;
			float start = along ? 0f : 0.5f;
			if (!belt.hasRoom(start)) {
				return stack;
			}
			if (!simulate) {
				Direction right = state.getValue(ConveyorBlock.FACING).getClockWise();
				belt.enter(stack.copy(), start, along ? 0f : -0.5f * (out.getStepX() * right.getStepX() + out.getStepZ() * right.getStepZ()));
			}
			return ItemStack.EMPTY;
		}
		if (level.getBlockEntity(at) instanceof BeltJunctionBlockEntity other) {
			if (simulate) {
				return other.canAccept(out) ? ItemStack.EMPTY : stack;
			}
			return other.offer(stack, out, worldPosition) ? ItemStack.EMPTY : stack;
		}
		Container container = HopperBlockEntity.getContainerAt(level, at);
		if (container == null) {
			return stack;
		}
		if (simulate) {
			return fits(container, stack, out.getOpposite()) ? ItemStack.EMPTY : stack;
		}
		return HopperBlockEntity.addItem(null, container, stack.copy(), out.getOpposite());
	}

	private static boolean fits(Container container, ItemStack stack, Direction face) {
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (!container.canPlaceItem(slot, stack) || container instanceof WorldlyContainer sided && !sided.canPlaceItemThroughFace(slot, stack, face)) {
				continue;
			}
			ItemStack there = container.getItem(slot);
			if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < Math.min(there.getMaxStackSize(), container.getMaxStackSize())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * ¿Esa salida está atascada? Que acabe de pasar otro objeto no cuenta: mientras este llega al borde, el anterior ya
	 * habrá avanzado y habrá sitio. Solo cuenta lo que está parado.
	 */
	private boolean backedUp(Direction out, ItemStack stack) {
		if (!hasTarget(out) || parcels.stream().anyMatch(p -> p.out == out && p.blocked > 5)) {
			return true;
		}
		BlockPos at = worldPosition.relative(out);
		if (level.getBlockEntity(at) instanceof ConveyorBlockEntity belt) {
			float start = ConveyorBlock.travelIn(belt.getBlockState()) == out ? 0f : 0.5f;
			return belt.getItems().stream().anyMatch(h -> Math.abs(h.pos - start) < ConveyorBlockEntity.SPACING && h.pos <= h.prevPos);
		}
		if (level.getBlockEntity(at) instanceof BeltJunctionBlockEntity other) {
			return other.parcels.stream().anyMatch(p -> p.pos < ConveyorBlockEntity.SPACING && p.pos <= p.prevPos);
		}
		return !deliver(out, stack, true).isEmpty();
	}

	/** La siguiente salida en el turno, de las candidatas, que no esté atascada. */
	private int next(boolean[] candidate, List<Direction> outputs, ItemStack stack) {
		for (int k = 1; k <= outputs.size(); k++) {
			int i = (lastOutput + k) % outputs.size();
			if (candidate[i] && !backedUp(outputs.get(i), stack)) {
				return i;
			}
		}
		return -1;
	}

	/** Por dónde sale este objeto, o null si ahora no puede salir por ningún lado. */
	private Direction choose(ItemStack stack) {
		List<Direction> outputs = junction().outputs(getBlockState());
		if (outputs.size() == 1) {
			return hasTarget(outputs.getFirst()) ? outputs.getFirst() : null;
		}
		boolean[] candidate = { true, true, true };
		boolean[] overflow = { false, false, false };
		if (junction().kind() == BeltJunctionBlock.Kind.SMART) {
			boolean named = false;
			for (int i = 0; i < 3; i++) {
				named |= modes[i] == Filter.ITEM && BeltFilterItem.matches(filters[i], stack);
			}
			// Lo que pide algún filtro solo sale por ahí (y espera si está lleno); "Cualquiera" es para lo demás.
			for (int i = 0; i < 3; i++) {
				candidate[i] = named ? modes[i] == Filter.ITEM && BeltFilterItem.matches(filters[i], stack) : modes[i] == Filter.ANY;
				overflow[i] = modes[i] == Filter.OVERFLOW;
			}
		}
		int chosen = next(candidate, outputs, stack);
		if (chosen < 0) {
			chosen = next(overflow, outputs, stack);
		}
		if (chosen < 0) {
			return null;
		}
		// El turno solo pasa si había entre qué elegir: si no, lo filtrado dejaría siempre a lo demás la misma salida.
		if (!candidate[chosen] || (candidate[0] ? 1 : 0) + (candidate[1] ? 1 : 0) + (candidate[2] ? 1 : 0) > 1) {
			lastOutput = chosen;
		}
		return outputs.get(chosen);
	}

	// --- Avanzar ---

	/** Adelanta los objetos; sin salida elegida no pasan del centro. */
	private void advance(float power, boolean overshoot) {
		float step = power * SPEED;
		for (Parcel p : parcels) {
			p.prevPos = p.pos;
		}
		parcels.sort((a, b) -> Float.compare(b.pos, a.pos));
		float ahead = Float.MAX_VALUE;
		for (Parcel p : parcels) {
			float limit = p.out == null ? 0.5f : overshoot ? 1f + step : 1f;
			p.pos = Math.max(p.pos, Math.min(p.pos + step, Math.min(limit, ahead)));
			ahead = p.pos - ConveyorBlockEntity.SPACING;
		}
	}

	// --- La pieza que gira encima (solo en el cliente) ---

	/** Lo que dura el giro de la flecha y la sacudida de rechazo, en ticks. */
	private static final float SWING = 6f, SHAKE = 8f;
	private float topAngle, previousTopAngle, from, target;
	private float swung = SWING, shaken = SHAKE;
	private boolean refusing;

	public float topAngle(float partialTick) {
		return previousTopAngle + (topAngle - previousTopAngle) * partialTick;
	}

	/** La flecha va hacia la última salida pasándose un poco; el engranaje del unificador gira mientras haya fuerza. */
	private void turnTop(float power) {
		previousTopAngle = topAngle;
		if (junction().kind() == BeltJunctionBlock.Kind.MERGER) {
			topAngle -= 6f * power;
			if (topAngle <= -360f) {
				topAngle += 360f;
				previousTopAngle += 360f;
			}
			return;
		}
		Direction facing = getBlockState().getValue(BeltJunctionBlock.FACING);
		Direction way = pointing();
		float wanted = way == facing.getCounterClockWise() ? 90f : way == facing.getClockWise() ? -90f : 0f;
		if (wanted != target) {
			from = topAngle;
			target = wanted;
			swung = 0f;
		}
		swung = Math.min(SWING, swung + 1f);
		float t = swung / SWING - 1f;
		float eased = 1f + 2.2f * t * t * t + 1.2f * t * t;
		topAngle = from + (target - from) * eased;
		// Si algo se queda en el centro sin salida, el inteligente se sacude.
		boolean stuck = junction().kind() == BeltJunctionBlock.Kind.SMART && power > 0
				&& parcels.stream().anyMatch(p -> p.out == null && p.pos >= 0.5f && p.prevPos >= 0.5f);
		if (stuck && !refusing) {
			shaken = 0f;
		}
		refusing = stuck;
		if (shaken < SHAKE) {
			shaken++;
			topAngle += 12f * (float) Math.sin(shaken / SHAKE * Math.PI * 4) * (1f - shaken / SHAKE);
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, BeltJunctionBlockEntity junction) {
		junction.advance(Kinetics.pace(junction), true);
		junction.turnTop(Kinetics.pace(junction));
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, BeltJunctionBlockEntity junction) {
		float power = Kinetics.pace(junction);
		if (junction.parcels.isEmpty() || power == 0) {
			return;
		}
		junction.advance(power, false);
		boolean changed = false;
		for (Parcel p : new ArrayList<>(junction.parcels)) {
			if (p.out == null && p.pos >= 0.5f) {
				p.out = junction.choose(p.stack);
				if (p.out != null) {
					junction.pointing = p.out;
					p.blocked = 0;
					changed = true;
				}
			}
			if (p.out != null && p.pos >= 1f) {
				ItemStack rest = junction.deliver(p.out, p.stack, false);
				if (rest.isEmpty()) {
					junction.parcels.remove(p);
					changed = true;
				} else {
					if (rest.getCount() != p.stack.getCount()) {
						p.stack = rest;
						changed = true;
					}
					// Lleno mucho rato: vuelve al centro a buscar otra salida.
					if (++p.blocked >= PATIENCE && junction.junction().outputs(state).size() > 1) {
						p.blocked = 0;
						p.out = null;
						p.pos = 0.5f;
						changed = true;
					}
				}
			}
		}
		if (changed || level.getGameTime() % 10 == 0) {
			junction.sync();
		}
	}

	private void sync() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	public ItemStack takeFirst() {
		Parcel first = parcels.stream().max((a, b) -> Float.compare(a.pos, b.pos)).orElse(null);
		if (first == null) {
			return ItemStack.EMPTY;
		}
		parcels.remove(first);
		sync();
		return first.stack;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			for (Parcel p : parcels) {
				Block.popResource(level, pos, p.stack);
			}
			parcels.clear();
		}
	}

	// --- Como contenedor: solo para meter, y lo metido va directo al centro ---

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	public boolean isEmpty() {
		return parcels.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		return ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (!stack.isEmpty() && level != null && !level.isClientSide()) {
			parcels.add(new Parcel(stack.copy(), 0.5f, getBlockState().getValue(BeltJunctionBlock.FACING), null));
			sync();
		}
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return room(0.5f);
	}

	@Override
	public int[] getSlotsForFace(Direction face) {
		return new int[] { 0 };
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction face) {
		return canPlaceItem(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction face) {
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return false;
	}

	@Override
	public void clearContent() {
		parcels.clear();
	}

	// --- Guardar y avisar al cliente ---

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
		var list = output.list("Items", Parcel.CODEC);
		parcels.forEach(list::add);
		for (int i = 0; i < 3; i++) {
			output.putInt("Mode" + i, modes[i].ordinal());
			if (!filters[i].isEmpty()) {
				output.store("Filter" + i, ItemStack.CODEC, filters[i]);
			}
		}
		output.putInt("LastOutput", lastOutput);
		output.putInt("LastInput", lastInput);
		if (pointing != null) {
			output.store("Pointing", Direction.CODEC, pointing);
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		List<Parcel> old = new ArrayList<>(parcels);
		parcels.clear();
		for (Parcel p : in.listOrEmpty("Items", Parcel.CODEC)) {
			// El que ya teníamos casi en el mismo sitio se conserva, sin tirones.
			Parcel keep = old.stream().filter(o -> ItemStack.isSameItemSameComponents(o.stack, p.stack) && o.in == p.in
					&& Math.abs(o.pos - p.pos) < 0.1f).findFirst().orElse(null);
			if (keep != null) {
				old.remove(keep);
				keep.stack = p.stack;
				keep.out = p.out;
				parcels.add(keep);
			} else {
				parcels.add(p);
			}
		}
		for (int i = 0; i < 3; i++) {
			modes[i] = Filter.values()[Math.floorMod(in.getIntOr("Mode" + i, 0), Filter.values().length)];
			if (modes[i] == Filter.UNFILTERED) {
				modes[i] = Filter.ANY;
			}
			filters[i] = in.read("Filter" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY);
		}
		lastOutput = Math.floorMod(in.getIntOr("LastOutput", RIGHT), 3);
		lastInput = Math.floorMod(in.getIntOr("LastInput", 2), 3);
		pointing = in.read("Pointing", Direction.CODEC).orElse(null);
	}
}
