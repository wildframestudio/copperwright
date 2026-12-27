package dev.copperworks.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class BoilerBlockEntity extends BlockEntity implements Container {
	/** Ticks encendida que aguanta con un cubo de agua: 10 segundos. */
	public static final int TICKS_PER_BUCKET = 200;
	public static final int TANK_BUCKETS = 8;
	private static final int WATER_CAPACITY = TANK_BUCKETS * TICKS_PER_BUCKET;
	/** Cuántas calderas aprovecha un motor. */
	public static final int PER_ENGINE = 4;
	private static final int MAX_CLUSTER = 64;

	private ItemStack fuel = ItemStack.EMPTY;
	private int burn;
	private int water;
	/** Algún motor cuenta con ella. */
	private boolean wanted;

	public BoilerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BOILER, pos, state);
	}

	/** Cubos de agua que le quedan. */
	public int buckets() {
		return (water + TICKS_PER_BUCKET - 1) / TICKS_PER_BUCKET;
	}

	/** Segundos que le quedan a lo que está ardiendo. */
	public int burnSeconds() {
		return burn / 20;
	}

	public boolean wanted() {
		return wanted;
	}

	/** Tiene agua y algo que quemar, y nadie la ha apagado. */
	private boolean ready() {
		return water > 0 && (burn > 0 || !fuel.isEmpty()) && level != null && !level.hasNeighborSignal(worldPosition);
	}

	/** En qué está, para las gafas y para quien la toca. */
	public String state() {
		if (getBlockState().getValue(BoilerBlock.LIT)) {
			return "burning";
		}
		if (water <= 0) {
			return "no_water";
		}
		if (burn <= 0 && fuel.isEmpty()) {
			return "no_fuel";
		}
		return wanted ? "off" : "no_engine";
	}

	public Component status() {
		return Component.translatable("block.copperworks.boiler.status", Component.translatable("goggles.copperworks.row." + state()),
				buckets(), TANK_BUCKETS, fuel.isEmpty() ? Component.literal("-") : Component.literal(fuel.getCount() + " × ").append(fuel.getHoverName()));
	}

	public boolean pourBucket() {
		if (water > WATER_CAPACITY - TICKS_PER_BUCKET) {
			return false;
		}
		water += TICKS_PER_BUCKET;
		changed();
		return true;
	}

	/** Mete lo que quepa del montón y dice cuántos ha cogido. */
	public int addFuel(ItemStack stack) {
		if (!fuel.isEmpty() && !ItemStack.isSameItemSameComponents(fuel, stack)) {
			return 0;
		}
		int put = Math.min(stack.getCount(), stack.getMaxStackSize() - fuel.getCount());
		if (put <= 0) {
			return 0;
		}
		fuel = stack.copyWithCount(fuel.getCount() + put);
		changed();
		return put;
	}

	// ------------------------------------------------------------ calderas y motores

	/**
	 * Las calderas que le tocan a un motor: las que están pegadas a él, directamente o a través de otras, quedándole más
	 * cerca que a cualquier otro motor. Solo las que pasen {@code usable} y cuatro como mucho.
	 */
	public static List<BlockPos> boilersOf(Level level, BlockPos engine, Predicate<BlockPos> usable) {
		Set<BlockPos> cluster = new HashSet<>();
		List<BlockPos> engines = new ArrayList<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		cluster.add(engine);
		queue.add(engine);
		while (!queue.isEmpty() && cluster.size() <= MAX_CLUSTER) {
			BlockPos pos = queue.poll();
			if (level.getBlockState(pos).getBlock() instanceof SteamEngineBlock) {
				engines.add(pos);
			}
			for (Direction dir : Direction.values()) {
				BlockPos next = pos.relative(dir);
				Block block = level.getBlockState(next).getBlock();
				if ((block instanceof BoilerBlock || block instanceof SteamEngineBlock) && cluster.add(next)) {
					queue.add(next);
				}
			}
		}
		engines.sort(BlockPos::compareTo);
		// Todos los motores avanzan a la vez por las calderas; cada una es del primero que llega.
		Set<BlockPos> taken = new HashSet<>();
		ArrayDeque<BlockPos[]> front = new ArrayDeque<>();
		engines.forEach(pos -> front.add(new BlockPos[] { pos, pos }));
		List<BlockPos> mine = new ArrayList<>();
		while (!front.isEmpty()) {
			BlockPos[] step = front.poll();
			for (Direction dir : Direction.values()) {
				BlockPos next = step[0].relative(dir);
				if (!cluster.contains(next) || !(level.getBlockState(next).getBlock() instanceof BoilerBlock) || !taken.add(next)) {
					continue;
				}
				front.add(new BlockPos[] { next, step[1] });
				if (step[1].equals(engine) && mine.size() < PER_ENGINE && usable.test(next)) {
					mine.add(next);
				}
			}
		}
		return mine;
	}

	/** ¿Algún motor cuenta con esta caldera? */
	private static boolean isWanted(Level level, BlockPos boiler) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		seen.add(boiler);
		queue.add(boiler);
		Predicate<BlockPos> usable = pos -> pos.equals(boiler)
				|| level.getBlockEntity(pos) instanceof BoilerBlockEntity other && other.ready();
		while (!queue.isEmpty() && seen.size() <= MAX_CLUSTER) {
			BlockPos pos = queue.poll();
			for (Direction dir : Direction.values()) {
				BlockPos next = pos.relative(dir);
				Block block = level.getBlockState(next).getBlock();
				if (block instanceof SteamEngineBlock && seen.add(next)) {
					if (boilersOf(level, next, usable).contains(boiler)) {
						return true;
					}
				} else if (block instanceof BoilerBlock && seen.add(next)) {
					queue.add(next);
				}
			}
		}
		return false;
	}

	// ------------------------------------------------------------ funcionamiento

	public static void serverTick(Level level, BlockPos pos, BlockState state, BoilerBlockEntity boiler) {
		ServerLevel server = (ServerLevel) level;
		long time = level.getGameTime();
		if (time % 20 == 0) {
			boiler.refill(level, pos);
		}
		if (time % 10 == 0) {
			boolean wanted = isWanted(level, pos);
			if (wanted != boiler.wanted) {
				boiler.wanted = wanted;
				boiler.changed();
			}
		}
		boolean lit = boiler.wanted && boiler.ready();
		if (lit && boiler.burn <= 0) {
			boiler.burn = level.fuelValues().burnDuration(boiler.fuel);
			boolean lava = boiler.fuel.is(Items.LAVA_BUCKET);
			boiler.fuel.shrink(1);
			if (lava) {
				boiler.fuel = new ItemStack(Items.BUCKET);
			}
			// Un cubo vacío no arde: se queda en la caldera para sacarlo.
			lit = boiler.burn > 0;
		}
		if (lit) {
			boiler.burn--;
			boiler.water--;
			boiler.setChanged();
			if (time % 400 == 0) {
				steam(server, pos);
			}
		} else if (boiler.wanted && boiler.water <= 0 && (boiler.burn > 0 || !boiler.fuel.isEmpty()) && time % 100 == 0) {
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 0.6f, 2f);
			server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
					4, 0.15, 0.05, 0.15, 0.02);
		}
		if (state.getValue(BoilerBlock.LIT) != lit) {
			level.setBlock(pos, state.setValue(BoilerBlock.LIT, lit), Block.UPDATE_ALL);
			boiler.changed();
		} else if (lit && time % 20 == 0) {
			boiler.changed();
		}
	}

	/** El vapor oxida antes lo que no está encerado: la caldera o una pieza del mod pegada a ella. */
	private static void steam(ServerLevel level, BlockPos pos) {
		if (level.getRandom().nextInt(4) != 0) {
			return;
		}
		int side = level.getRandom().nextInt(7);
		BlockPos at = side == 6 ? pos : pos.relative(Direction.values()[side]);
		BlockState state = level.getBlockState(at);
		if (state.hasProperty(Oxidation.STAGE) && Oxidation.canAdvance(state)) {
			level.setBlock(at, state.setValue(Oxidation.STAGE, state.getValue(Oxidation.STAGE) + 1), Block.UPDATE_ALL);
		}
	}

	/** Se llena desde la tubería, un cubo por segundo: de una bomba en marcha o, si no la hay, de un tanque de agua. */
	private void refill(Level level, BlockPos pos) {
		if (water > WATER_CAPACITY - TICKS_PER_BUCKET) {
			return;
		}
		WaterNetwork.Result network = WaterNetwork.search(level, pos);
		boolean got = false;
		for (BlockPos pump : network.pumps()) {
			if (WaterPumpBlockEntity.isPumping(level, pump)) {
				got = true;
				break;
			}
		}
		if (!got) {
			for (BlockPos tank : network.tanks()) {
				if (WaterTankBlockEntity.extract(level, tank)) {
					got = true;
					break;
				}
			}
		}
		if (got) {
			water += TICKS_PER_BUCKET;
			changed();
		}
	}

	private void changed() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	// ------------------------------------------------------------ el hueco del combustible (tubos y tolvas)

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	public boolean isEmpty() {
		return fuel.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return fuel;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack taken = fuel.split(amount);
		changed();
		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack taken = fuel;
		fuel = ItemStack.EMPTY;
		changed();
		return taken;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		fuel = stack;
		changed();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return level != null && level.fuelValues().isFuel(stack);
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		fuel = ItemStack.EMPTY;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !fuel.isEmpty()) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), fuel);
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!fuel.isEmpty()) {
			output.store("Fuel", ItemStack.CODEC, fuel);
		}
		output.putInt("Burn", burn);
		output.putInt("Water", water);
		output.putBoolean("Wanted", wanted);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		fuel = input.read("Fuel", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		burn = input.getIntOr("Burn", 0);
		water = input.getIntOr("Water", 0);
		wanted = input.getBooleanOr("Wanted", false);
	}
}
