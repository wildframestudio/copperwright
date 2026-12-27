package dev.copperworks.pipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ConveyorBlockEntity;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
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
 * Los objetos que van por una tubería. Cada uno entra por una cara, pasa por el centro y sale por otra. Las tolvas
 * pueden meterlos por un hueco de entrada.
 */
public class ItemPipeBlockEntity extends BlockEntity implements WorldlyContainer {
	/** Lo que avanza un objeto en cada tick (una tubería cada 8). */
	public static final float SPEED = 1f / 8f;
	/** Objetos que caben a la vez en una tubería. */
	private static final int CAPACITY = 4;

	public static final class Parcel {
		static final Codec<Parcel> CODEC = RecordCodecBuilder.create(i -> i.group(
				ItemStack.CODEC.fieldOf("item").forGetter(p -> p.stack),
				Direction.CODEC.optionalFieldOf("from").forGetter(p -> Optional.ofNullable(p.from)),
				Direction.CODEC.optionalFieldOf("to").forGetter(p -> Optional.ofNullable(p.to)),
				Codec.FLOAT.fieldOf("at").forGetter(p -> p.progress)).apply(i, (stack, from, to, at) ->
						new Parcel(stack, from.orElse(null), to.orElse(null), at)));

		public ItemStack stack;
		public Direction from, to;
		/** De 0 (la cara de entrada) a 1 (la de salida), pasando por el centro. */
		public float progress, previous;

		Parcel(ItemStack stack, Direction from, Direction to, float progress) {
			this.stack = stack;
			this.from = from;
			this.to = to;
			this.progress = progress;
			this.previous = progress;
		}
	}

	private final List<Parcel> parcels = new ArrayList<>();
	/** Lo que acaba de meter una tolva. */
	private ItemStack intake = ItemStack.EMPTY;
	private Direction intakeSide;
	private boolean dirty;

	public ItemPipeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ITEM_PIPE, pos, state);
	}

	public List<Parcel> parcels() {
		return parcels;
	}

	/** Mete un objeto que llega por esa cara, si la tubería tiene sitio y hay dónde llevarlo. */
	public boolean insert(ItemStack stack, Direction from) {
		if (!(level instanceof ServerLevel server) || stack.isEmpty() || parcels.size() >= CAPACITY) {
			return false;
		}
		Direction to = PipeRoutes.next(server, worldPosition, stack, from);
		if (to == null) {
			return false;
		}
		parcels.add(new Parcel(stack.copy(), from, to, 0f));
		changed();
		return true;
	}

	private void changed() {
		dirty = true;
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ItemPipeBlockEntity pipe) {
		ServerLevel server = (ServerLevel) level;
		if (!pipe.intake.isEmpty() && pipe.insert(pipe.intake, pipe.intakeSide)) {
			pipe.intake = ItemStack.EMPTY;
		}
		for (int i = 0; i < pipe.parcels.size(); i++) {
			Parcel parcel = pipe.parcels.get(i);
			parcel.previous = parcel.progress;
			// Sin salida se queda en el centro y lo vuelve a intentar cada segundo.
			if (parcel.to == null) {
				parcel.progress = Math.min(0.5f, parcel.progress + SPEED);
				if (level.getGameTime() % 20 == 0) {
					parcel.to = PipeRoutes.next(server, pos, parcel.stack, null);
					if (parcel.to != null) {
						pipe.changed();
					}
				}
				continue;
			}
			parcel.progress = Math.min(1f, parcel.progress + SPEED);
			if (parcel.progress >= 1f && pipe.deliver(server, parcel)) {
				pipe.parcels.remove(i--);
				pipe.changed();
			}
		}
		if (pipe.dirty) {
			pipe.dirty = false;
			server.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}
	}

	/** El objeto ha llegado al borde: pasa a lo que haya. Cierto si ya no está en esta tubería. */
	private boolean deliver(ServerLevel server, Parcel parcel) {
		BlockPos next = worldPosition.relative(parcel.to);
		if (!server.isLoaded(next)) {
			return false;
		}
		if (server.getBlockEntity(next) instanceof ItemPipeBlockEntity other) {
			if (other.parcels.size() >= CAPACITY) {
				return false;
			}
			Direction from = parcel.to.getOpposite();
			// Si desde allí ya no hay salida, que se quede en el centro de la siguiente y lo reintente.
			other.parcels.add(new Parcel(parcel.stack, from, PipeRoutes.next(server, next, parcel.stack, from), 0f));
			other.changed();
			return true;
		}
		if (parcel.to == Direction.DOWN && server.getBlockEntity(next) instanceof ConveyorBlockEntity belt) {
			return belt.place(parcel.stack.copy(), 0.5f, 0f, false);
		}
		Container container = ArmBlockEntity.containerAt(server, next);
		if (container != null) {
			ItemStack left = HopperBlockEntity.addItem(null, container, parcel.stack.copy(), parcel.to.getOpposite());
			if (left.isEmpty()) {
				return true;
			}
			// Lleno: vuelve al centro a buscar otro sitio.
			parcel.stack = left;
			reroute(parcel);
			return false;
		}
		if (parcel.to == Direction.DOWN && getBlockState().getValue(ItemPipeBlock.DOWN) == ItemPipeBlock.Bottom.OUTLET) {
			ItemEntity dropped = new ItemEntity(server, worldPosition.getX() + 0.5, worldPosition.getY() - 0.3, worldPosition.getZ() + 0.5,
					parcel.stack.copy(), 0.0, -0.05, 0.0);
			server.addFreshEntity(dropped);
			server.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2f, 0.6f);
			return true;
		}
		reroute(parcel);
		return false;
	}

	private void reroute(Parcel parcel) {
		parcel.from = parcel.to;
		parcel.to = null;
		parcel.progress = parcel.previous = 0.5f;
		changed();
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, ItemPipeBlockEntity pipe) {
		for (Parcel parcel : pipe.parcels) {
			parcel.previous = parcel.progress;
			parcel.progress = Math.min(parcel.to == null ? 0.5f : 1f, parcel.progress + SPEED);
		}
	}

	/** Al romperla, lo que llevaba cae al suelo. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level != null && !level.isClientSide()) {
			parcels.forEach(parcel -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), parcel.stack));
			parcels.clear();
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), intake);
			intake = ItemStack.EMPTY;
		}
	}

	// ------------------------------------------------------------ guardado y red

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		// Siempre algo, aunque vaya vacía: un paquete sin datos no le llegaría al cliente.
		output.putInt("Count", parcels.size());
		var list = output.list("Parcels", Parcel.CODEC);
		parcels.forEach(list::add);
		if (!intake.isEmpty()) {
			output.store("Intake", ItemStack.CODEC, intake);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		parcels.clear();
		input.listOrEmpty("Parcels", Parcel.CODEC).forEach(parcels::add);
		intake = input.read("Intake", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	// ------------------------------------------------------------ el hueco de las tolvas

	@Override
	public int[] getSlotsForFace(Direction side) {
		return new int[] { 0 };
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		if (side == null || !intake.isEmpty() || parcels.size() >= CAPACITY || !(level instanceof ServerLevel server)
				|| PipeRoutes.next(server, worldPosition, stack, side) == null) {
			return false;
		}
		intakeSide = side;
		return true;
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return false;
	}

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	public boolean isEmpty() {
		return intake.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return intake;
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
		intake = stack;
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return false;
	}

	@Override
	public void clearContent() {
		intake = ItemStack.EMPTY;
	}
}
